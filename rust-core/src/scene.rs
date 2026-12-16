//! Clean-room `.rbxl` / `.rbxlx` scene document backed by `rbx_dom_weak` (MIT).

use glam::{Mat3, Mat4, Vec3};
use rbx_dom_weak::types::{CFrame, Color3, Enum, Matrix3, Ref, Variant, Vector3};
use rbx_dom_weak::{InstanceBuilder, WeakDom};
use serde::Serialize;
use std::io::Cursor;

const HISTORY_LIMIT: usize = 100;
/// Hidden folder that holds deleted instances so that undo can bring them back.
const TRASH_NAME: &str = "__JetStudiosTrash";

/// Editor material index -> Roblox `Enum.Material` value.
/// 0 Smooth = SmoothPlastic, 1 Studded = Plastic, 2 Metallic = Metal, 3 Matte = Fabric.
pub const MATERIALS: [u32; 4] = [272, 256, 1088, 1312];

#[derive(Clone, Debug)]
pub struct RenderPart {
    pub id: String,
    pub name: String,
    pub transform: Mat4,
    pub size: Vec3,
    pub color: [f32; 4],
    pub material: u32,
    pub selected: bool,
}

#[derive(Clone, Debug, Serialize)]
pub struct ExplorerNode {
    pub id: String,
    pub name: String,
    pub class_name: String,
    pub children: Vec<ExplorerNode>,
}

#[derive(Clone, Debug, Serialize)]
pub struct PartInspector {
    pub id: String,
    pub name: String,
    pub class_name: String,
    pub position: [f32; 3],
    pub size: [f32; 3],
    pub color: [f32; 3],
    pub anchored: bool,
    pub material: u32,
    pub is_part: bool,
}

/// Full editable state of one part, used for undo/redo and gizmo drags.
#[derive(Clone, Debug)]
pub struct PartState {
    pub name: String,
    pub position: [f32; 3],
    pub orientation: Matrix3,
    pub size: [f32; 3],
    pub color: [f32; 3],
    pub anchored: bool,
    pub material: u32,
}

impl PartState {
    pub fn differs_from(&self, o: &PartState) -> bool {
        self.name != o.name
            || self.position != o.position
            || self.size != o.size
            || self.color != o.color
            || self.anchored != o.anchored
            || self.material != o.material
            || !same_orientation(&self.orientation, &o.orientation)
    }
}

fn same_orientation(a: &Matrix3, b: &Matrix3) -> bool {
    let close = |u: &Vector3, v: &Vector3| {
        (u.x - v.x).abs() < 1e-6 && (u.y - v.y).abs() < 1e-6 && (u.z - v.z).abs() < 1e-6
    };
    close(&a.x, &b.x) && close(&a.y, &b.y) && close(&a.z, &b.z)
}

enum HistoryEntry {
    Edit { target: Ref, before: Box<PartState>, after: Box<PartState> },
    Create { target: Ref, parent: Ref },
    Delete { target: Ref, parent: Ref },
}

pub struct PlaceDocument {
    pub dom: WeakDom,
    pub title: String,
    pub selected: Option<Ref>,
    pub dirty: bool,
    undo_stack: Vec<HistoryEntry>,
    redo_stack: Vec<HistoryEntry>,
    trash: Option<Ref>,
}

impl PlaceDocument {
    /// A place with every standard service and an empty Workspace.
    pub fn empty() -> Self {
        let mut dom = WeakDom::new(InstanceBuilder::new("DataModel").with_name("JetStudios Place"));
        let root = dom.root_ref();
        for service in [
            "Workspace", "Players", "Lighting", "MaterialService", "ReplicatedFirst",
            "ReplicatedStorage", "ServerScriptService", "ServerStorage", "StarterGui",
            "StarterPack", "StarterPlayer", "Teams", "SoundService", "TextChatService",
        ] {
            dom.insert(root, InstanceBuilder::new(service).with_name(service));
        }
        Self {
            dom,
            title: "Baseplate".to_string(),
            selected: None,
            dirty: false,
            undo_stack: Vec::new(),
            redo_stack: Vec::new(),
            trash: None,
        }
    }

    /// The default Baseplate place.
    pub fn default_baseplate() -> Self {
        crate::templates::build("baseplate")
    }

    /// Adds a template part to Workspace (no undo entry).
    pub(crate) fn add_part(&mut self, name: &str, pos: [f32; 3], size: [f32; 3], color: [f32; 3], material: u32) {
        self.add_instance("Part", name, pos, size, color, material);
    }

    pub(crate) fn add_spawn(&mut self, pos: [f32; 3], size: [f32; 3], color: [f32; 3]) {
        self.add_instance("SpawnLocation", "SpawnLocation", pos, size, color, 256);
    }

    fn add_instance(&mut self, class: &str, name: &str, pos: [f32; 3], size: [f32; 3], color: [f32; 3], material: u32) {
        let workspace = self.service("Workspace").unwrap_or_else(|| self.dom.root_ref());
        self.dom.insert(
            workspace,
            InstanceBuilder::new(class)
                .with_name(name)
                .with_property("Size", Vector3::new(size[0], size[1], size[2]))
                .with_property(
                    "CFrame",
                    CFrame::new(Vector3::new(pos[0], pos[1], pos[2]), Matrix3::identity()),
                )
                .with_property("Color", Color3::new(color[0], color[1], color[2]))
                .with_property("Material", Enum::from_u32(material))
                .with_property("Anchored", true),
        );
    }

    /// Decodes a binary `.rbxl` or XML `.rbxlx` buffer into a `PlaceDocument`.
    pub fn from_bytes(title: String, bytes: &[u8]) -> Result<Self, String> {
        let is_binary = bytes.starts_with(b"<roblox!");
        let dom = if is_binary {
            rbx_binary::from_reader(Cursor::new(bytes))
                .map_err(|e| format!("Failed to decode binary .rbxl: {e}"))?
        } else {
            rbx_xml::from_reader_default(Cursor::new(bytes))
                .map_err(|e| format!("Failed to decode XML .rbxlx: {e}"))?
        };
        Ok(Self {
            dom,
            title,
            selected: None,
            dirty: false,
            undo_stack: Vec::new(),
            redo_stack: Vec::new(),
            trash: None,
        })
    }

    /// Encodes the current document to `.rbxl` (binary) or `.rbxlx` (XML).
    pub fn to_bytes(&self, xml: bool) -> Result<Vec<u8>, String> {
        let root_children: Vec<Ref> = self
            .dom
            .root()
            .children()
            .iter()
            .copied()
            .filter(|&r| Some(r) != self.trash)
            .collect();
        let mut out = Vec::new();
        if xml {
            rbx_xml::to_writer_default(&mut out, &self.dom, &root_children)
                .map_err(|e| format!("Failed to encode .rbxlx: {e}"))?;
        } else {
            rbx_binary::to_writer(&mut out, &self.dom, &root_children)
                .map_err(|e| format!("Failed to encode .rbxl: {e}"))?;
        }
        Ok(out)
    }

    /// Inserts a new default `Part` into `Workspace` and selects it.
    pub fn insert_part(&mut self, name: &str, pos: Vec3) -> String {
        let workspace = self
            .dom
            .root()
            .children()
            .iter()
            .copied()
            .find(|&r| self.dom.get_by_ref(r).is_some_and(|i| i.class == "Workspace"))
            .unwrap_or_else(|| self.dom.root_ref());

        let new_ref = self.dom.insert(
            workspace,
            InstanceBuilder::new("Part")
                .with_name(name)
                .with_property("Size", Vector3::new(4.0, 4.0, 4.0))
                .with_property(
                    "CFrame",
                    CFrame::new(Vector3::new(pos.x, pos.y, pos.z), Matrix3::identity()),
                )
                .with_property("Color", Color3::new(0.64, 0.67, 0.72))
                .with_property("Anchored", true),
        );
        self.selected = Some(new_ref);
        self.dirty = true;
        self.push_history(HistoryEntry::Create { target: new_ref, parent: workspace });
        ref_to_id(new_ref)
    }

    pub fn select_by_id(&mut self, id: &str) -> bool {
        let found = self.find_ref_by_id(self.dom.root_ref(), id);
        if found.is_some() {
            self.selected = found;
            true
        } else {
            false
        }
    }

    // ----- Part state capture / apply (used by gizmos and undo/redo) -----

    pub fn capture_state(&self, r: Ref) -> Option<PartState> {
        let inst = self.dom.get_by_ref(r)?;
        let (pos, _) = extract_cframe(inst);
        let orientation = match inst.properties.get("CFrame") {
            Some(Variant::CFrame(cf)) => cf.orientation,
            _ => Matrix3::identity(),
        };
        let size = extract_size(inst);
        let color = extract_color(inst);
        let anchored = matches!(inst.properties.get("Anchored"), Some(Variant::Bool(true)));
        Some(PartState {
            name: inst.name.clone(),
            position: [pos.x, pos.y, pos.z],
            orientation,
            size: [size.x, size.y, size.z],
            color: [color[0], color[1], color[2]],
            anchored,
            material: extract_material(inst),
        })
    }

    /// Writes a state onto a part WITHOUT touching the undo history.
    pub fn apply_state(&mut self, r: Ref, s: &PartState) -> bool {
        let Some(inst) = self.dom.get_by_ref_mut(r) else { return false };
        inst.name = s.name.clone();
        if !is_renderable_part(&inst.class) {
            self.dirty = true;
            return true;
        }
        inst.properties.insert(
            "Material".into(),
            Variant::Enum(Enum::from_u32(s.material)),
        );
        inst.properties.insert(
            "CFrame".into(),
            Variant::CFrame(CFrame::new(
                Vector3::new(s.position[0], s.position[1], s.position[2]),
                s.orientation,
            )),
        );
        inst.properties.insert(
            "Size".into(),
            Variant::Vector3(Vector3::new(
                s.size[0].max(0.1),
                s.size[1].max(0.1),
                s.size[2].max(0.1),
            )),
        );
        inst.properties.insert(
            "Color".into(),
            Variant::Color3(Color3::new(
                s.color[0].clamp(0.0, 1.0),
                s.color[1].clamp(0.0, 1.0),
                s.color[2].clamp(0.0, 1.0),
            )),
        );
        inst.properties
            .insert("Anchored".into(), Variant::Bool(s.anchored));
        self.dirty = true;
        true
    }

    /// Pushes one finished edit onto the undo stack (clears redo).
    pub fn record_edit(&mut self, target: Ref, before: PartState, after: PartState) {
        if !before.differs_from(&after) {
            return;
        }
        self.push_history(HistoryEntry::Edit {
            target,
            before: Box::new(before),
            after: Box::new(after),
        });
    }

    fn push_history(&mut self, entry: HistoryEntry) {
        self.undo_stack.push(entry);
        if self.undo_stack.len() > HISTORY_LIMIT {
            self.undo_stack.remove(0);
        }
        self.redo_stack.clear();
    }

    pub fn undo(&mut self) -> bool {
        let Some(entry) = self.undo_stack.pop() else { return false };
        match &entry {
            HistoryEntry::Edit { target, before, .. } => {
                self.apply_state(*target, before);
                self.selected = Some(*target);
            }
            HistoryEntry::Create { target, .. } => self.move_to_trash(*target),
            HistoryEntry::Delete { target, parent } => self.restore(*target, *parent),
        }
        self.redo_stack.push(entry);
        true
    }

    pub fn redo(&mut self) -> bool {
        let Some(entry) = self.redo_stack.pop() else { return false };
        match &entry {
            HistoryEntry::Edit { target, after, .. } => {
                self.apply_state(*target, after);
                self.selected = Some(*target);
            }
            HistoryEntry::Create { target, parent } => self.restore(*target, *parent),
            HistoryEntry::Delete { target, .. } => self.move_to_trash(*target),
        }
        self.undo_stack.push(entry);
        true
    }

    fn move_to_trash(&mut self, target: Ref) {
        let trash = match self.trash {
            Some(t) => t,
            None => {
                let root = self.dom.root_ref();
                let t = self
                    .dom
                    .insert(root, InstanceBuilder::new("Folder").with_name(TRASH_NAME));
                self.trash = Some(t);
                t
            }
        };
        self.dom.transfer_within(target, trash);
        self.selected = None;
        self.dirty = true;
    }

    fn restore(&mut self, target: Ref, parent: Ref) {
        self.dom.transfer_within(target, parent);
        self.selected = Some(target);
        self.dirty = true;
    }

    /// The selected instance, if it is something the user may delete or copy (not a service).
    fn selected_child(&self) -> Option<(Ref, Ref)> {
        let r = self.selected?;
        let parent = self.dom.get_by_ref(r)?.parent();
        (parent != self.dom.root_ref() && Some(parent) != self.trash).then_some((r, parent))
    }

    pub fn delete_selected(&mut self) -> bool {
        let Some((target, parent)) = self.selected_child() else { return false };
        self.move_to_trash(target);
        self.push_history(HistoryEntry::Delete { target, parent });
        true
    }

    pub fn duplicate_selected(&mut self) -> bool {
        let Some((source, parent)) = self.selected_child() else { return false };
        let Some(builder) = self.clone_builder(source) else { return false };
        let copy = self.dom.insert(parent, builder);
        // Offset the copy so it does not hide inside the original.
        if let Some(mut state) = self.capture_state(copy) {
            if self.selected_is_part() {
                state.position[0] += state.size[0];
                self.apply_state(copy, &state);
            }
        }
        self.selected = Some(copy);
        self.dirty = true;
        self.push_history(HistoryEntry::Create { target: copy, parent });
        true
    }

    fn clone_builder(&self, r: Ref) -> Option<InstanceBuilder> {
        let inst = self.dom.get_by_ref(r)?;
        let mut builder = InstanceBuilder::new(inst.class.as_str()).with_name(inst.name.as_str());
        for (key, value) in &inst.properties {
            if matches!(value, Variant::UniqueId(_) | Variant::Ref(_)) {
                continue;
            }
            builder = builder.with_property(key.as_str(), value.clone());
        }
        for &child in inst.children() {
            if let Some(c) = self.clone_builder(child) {
                builder = builder.with_child(c);
            }
        }
        Some(builder)
    }

    fn selected_is_part(&self) -> bool {
        self.selected
            .and_then(|r| self.dom.get_by_ref(r))
            .is_some_and(|i| is_renderable_part(&i.class))
    }

    // ----- Tap to select -----

    /// Selects the nearest part hit by a world-space ray. A miss clears the selection.
    pub fn pick(&mut self, origin: Vec3, dir: Vec3) -> bool {
        let mut best: Option<(f32, Ref)> = None;
        for part in self.collect_render_parts() {
            let inv = part.transform.inverse();
            let o = inv.transform_point3(origin);
            let d = inv.transform_vector3(dir);
            if let Some(t) = ray_unit_cube(o, d) {
                if best.map_or(true, |(bt, _)| t < bt) {
                    if let Some(r) = self.find_ref_by_id(self.dom.root_ref(), &part.id) {
                        best = Some((t, r));
                    }
                }
            }
        }
        self.selected = best.map(|(_, r)| r);
        self.selected.is_some()
    }

    // ----- Scripts -----

    /// Creates a script inside the selected container, or ServerScriptService.
    pub fn create_script(&mut self, class: &str) -> String {
        let class = match class {
            "LocalScript" => "LocalScript",
            "ModuleScript" => "ModuleScript",
            _ => "Script",
        };
        let parent = self
            .selected
            .filter(|&r| {
                self.dom.get_by_ref(r).is_some_and(|i| {
                    matches!(
                        i.class.as_str(),
                        "ServerScriptService" | "ReplicatedStorage" | "Folder" | "Model" | "Part" | "StarterGui"
                    )
                })
            })
            .or_else(|| self.service("ServerScriptService"))
            .unwrap_or_else(|| self.dom.root_ref());
        let new_ref = self.dom.insert(
            parent,
            InstanceBuilder::new(class)
                .with_name(class)
                .with_property("Source", Variant::String("print(\"Hello world!\")\n".to_string())),
        );
        self.selected = Some(new_ref);
        self.dirty = true;
        self.push_history(HistoryEntry::Create { target: new_ref, parent });
        ref_to_id(new_ref)
    }

    fn service(&self, class: &str) -> Option<Ref> {
        self.dom
            .root()
            .children()
            .iter()
            .copied()
            .find(|&r| self.dom.get_by_ref(r).is_some_and(|i| i.class == class))
    }

    pub fn script_source(&self, id: &str) -> Option<String> {
        let r = self.find_ref_by_id(self.dom.root_ref(), id)?;
        match self.dom.get_by_ref(r)?.properties.get("Source") {
            Some(Variant::String(s)) => Some(s.clone()),
            _ => Some(String::new()),
        }
    }

    pub fn set_script_source(&mut self, id: &str, source: String) -> bool {
        let Some(r) = self.find_ref_by_id(self.dom.root_ref(), id) else { return false };
        let Some(inst) = self.dom.get_by_ref_mut(r) else { return false };
        if !is_script(&inst.class) {
            return false;
        }
        inst.properties.insert("Source".into(), Variant::String(source));
        self.dirty = true;
        true
    }

    /// Name and source of every runnable (non-module) script outside the trash.
    pub fn runnable_scripts(&self) -> Vec<(String, String)> {
        let mut out = Vec::new();
        let mut stack = vec![self.dom.root_ref()];
        while let Some(r) = stack.pop() {
            if Some(r) == self.trash {
                continue;
            }
            let Some(inst) = self.dom.get_by_ref(r) else { continue };
            if inst.class == "Script" || inst.class == "LocalScript" {
                if let Some(Variant::String(s)) = inst.properties.get("Source") {
                    out.push((inst.name.clone(), s.clone()));
                }
            }
            stack.extend(inst.children().iter().rev().copied());
        }
        out
    }

    pub fn can_undo(&self) -> bool {
        !self.undo_stack.is_empty()
    }

    pub fn can_redo(&self) -> bool {
        !self.redo_stack.is_empty()
    }

    /// World position + rotation of the selected part (None if nothing selectable is selected).
    pub fn selected_frame(&self) -> Option<(Vec3, Mat3)> {
        let r = self.selected?;
        let inst = self.dom.get_by_ref(r)?;
        if !is_renderable_part(&inst.class) {
            return None;
        }
        Some(extract_cframe(inst))
    }

    pub fn update_selected_transform(
        &mut self,
        name: Option<&str>,
        pos: [f32; 3],
        size: [f32; 3],
        color: [f32; 3],
        anchored: bool,
        material: u32,
    ) -> bool {
        let Some(r) = self.selected else { return false };
        let Some(before) = self.capture_state(r) else { return false };
        let mut after = before.clone();
        if let Some(n) = name {
            if !n.trim().is_empty() {
                after.name = n.trim().to_string();
            }
        }
        after.position = pos;
        after.size = [size[0].max(0.1), size[1].max(0.1), size[2].max(0.1)];
        after.color = [
            color[0].clamp(0.0, 1.0),
            color[1].clamp(0.0, 1.0),
            color[2].clamp(0.0, 1.0),
        ];
        after.anchored = anchored;
        after.material = material;
        if !self.apply_state(r, &after) {
            return false;
        }
        self.record_edit(r, before, after);
        true
    }

    pub fn explorer_tree(&self) -> Vec<ExplorerNode> {
        self.dom
            .root()
            .children()
            .iter()
            .filter(|&&r| Some(r) != self.trash)
            .filter_map(|&r| self.build_node(r))
            .collect()
    }

    pub fn selected_inspector(&self) -> Option<PartInspector> {
        let r = self.selected?;
        let inst = self.dom.get_by_ref(r)?;
        let (pos, _) = extract_cframe(inst);
        let size = extract_size(inst);
        let color = extract_color(inst);
        let anchored = matches!(inst.properties.get("Anchored"), Some(Variant::Bool(true)));
        Some(PartInspector {
            id: ref_to_id(r),
            name: inst.name.clone(),
            class_name: inst.class.clone(),
            position: [pos.x, pos.y, pos.z],
            size: [size.x, size.y, size.z],
            color: [color[0], color[1], color[2]],
            anchored,
            material: extract_material(inst),
            is_part: is_renderable_part(&inst.class),
        })
    }

    pub fn collect_render_parts(&self) -> Vec<RenderPart> {
        let mut parts = Vec::new();
        self.walk_parts(self.dom.root_ref(), &mut parts);
        parts
    }

    fn walk_parts(&self, current: Ref, out: &mut Vec<RenderPart>) {
        if Some(current) == self.trash {
            return;
        }
        let Some(inst) = self.dom.get_by_ref(current) else { return };
        if is_renderable_part(&inst.class) {
            let (pos, rot) = extract_cframe(inst);
            let size = extract_size(inst);
            let color = extract_color(inst);
            let transform = Mat4::from_translation(pos)
                * Mat4::from_mat3(rot)
                * Mat4::from_scale(size);
            out.push(RenderPart {
                id: ref_to_id(current),
                name: inst.name.clone(),
                transform,
                size,
                color,
                material: extract_material(inst),
                selected: self.selected == Some(current),
            });
        }
        for &child in inst.children() {
            self.walk_parts(child, out);
        }
    }

    fn build_node(&self, r: Ref) -> Option<ExplorerNode> {
        let inst = self.dom.get_by_ref(r)?;
        Some(ExplorerNode {
            id: ref_to_id(r),
            name: inst.name.clone(),
            class_name: inst.class.clone(),
            children: inst
                .children()
                .iter()
                .filter_map(|&c| self.build_node(c))
                .collect(),
        })
    }

    fn find_ref_by_id(&self, current: Ref, target: &str) -> Option<Ref> {
        if ref_to_id(current) == target {
            return Some(current);
        }
        let inst = self.dom.get_by_ref(current)?;
        for &child in inst.children() {
            if let Some(hit) = self.find_ref_by_id(child, target) {
                return Some(hit);
            }
        }
        None
    }
}

fn is_script(class: &str) -> bool {
    matches!(class, "Script" | "LocalScript" | "ModuleScript")
}

fn extract_material(inst: &rbx_dom_weak::Instance) -> u32 {
    match inst.properties.get("Material") {
        Some(Variant::Enum(e)) => e.to_u32(),
        _ => 256, // Plastic, the Roblox default
    }
}

/// Slab test against the unit cube centred on the origin. Returns the ray parameter.
fn ray_unit_cube(o: Vec3, d: Vec3) -> Option<f32> {
    let (mut near, mut far) = (f32::MIN, f32::MAX);
    for i in 0..3 {
        if d[i].abs() < 1e-8 {
            if o[i].abs() > 0.5 {
                return None;
            }
            continue;
        }
        let a = (-0.5 - o[i]) / d[i];
        let b = (0.5 - o[i]) / d[i];
        near = near.max(a.min(b));
        far = far.min(a.max(b));
    }
    (near <= far && far > 0.0).then_some(if near > 0.0 { near } else { far })
}

fn ref_to_id(r: Ref) -> String {
    format!("{r:?}")
}

fn is_renderable_part(class: &str) -> bool {
    matches!(
        class,
        "Part" | "SpawnLocation" | "WedgePart" | "CornerWedgePart" | "MeshPart" | "Seat" | "VehicleSeat"
    )
}

/// Roblox row-major orientation -> glam matrix (same mapping the renderer uses).
pub fn orientation_to_mat3(m: &Matrix3) -> Mat3 {
    Mat3::from_cols(
        Vec3::new(m.x.x, m.y.x, m.z.x),
        Vec3::new(m.x.y, m.y.y, m.z.y),
        Vec3::new(m.x.z, m.y.z, m.z.z),
    )
}

/// Inverse of `orientation_to_mat3`.
pub fn mat3_to_orientation(g: Mat3) -> Matrix3 {
    Matrix3::new(
        Vector3::new(g.x_axis.x, g.y_axis.x, g.z_axis.x),
        Vector3::new(g.x_axis.y, g.y_axis.y, g.z_axis.y),
        Vector3::new(g.x_axis.z, g.y_axis.z, g.z_axis.z),
    )
}

/// Rotates an orientation by `angle` radians around a world-space `axis`.
pub fn rotate_orientation(o: &Matrix3, axis: Vec3, angle: f32) -> Matrix3 {
    let axis = axis.normalize_or_zero();
    if axis == Vec3::ZERO {
        return *o;
    }
    let rot = Mat3::from_axis_angle(axis, angle);
    mat3_to_orientation(rot * orientation_to_mat3(o))
}

fn extract_cframe(inst: &rbx_dom_weak::Instance) -> (Vec3, Mat3) {
    if let Some(Variant::CFrame(cf)) = inst.properties.get("CFrame") {
        let pos = Vec3::new(cf.position.x, cf.position.y, cf.position.z);
        let rot = orientation_to_mat3(&cf.orientation);
        return (pos, rot);
    }
    (Vec3::ZERO, Mat3::IDENTITY)
}

fn extract_size(inst: &rbx_dom_weak::Instance) -> Vec3 {
    if let Some(Variant::Vector3(v)) = inst.properties.get("Size") {
        return Vec3::new(v.x.max(0.05), v.y.max(0.05), v.z.max(0.05));
    }
    Vec3::new(4.0, 1.0, 2.0)
}

fn extract_color(inst: &rbx_dom_weak::Instance) -> [f32; 4] {
    match inst.properties.get("Color") {
        Some(Variant::Color3(c)) => [c.r, c.g, c.b, 1.0],
        Some(Variant::Color3uint8(c)) => [
            c.r as f32 / 255.0,
            c.g as f32 / 255.0,
            c.b as f32 / 255.0,
            1.0,
        ],
        _ => [0.64, 0.67, 0.72, 1.0],
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn count(doc: &PlaceDocument) -> usize {
        doc.collect_render_parts().len()
    }

    #[test]
    fn insert_delete_duplicate_are_undoable() {
        let mut doc = PlaceDocument::default_baseplate();
        let start = count(&doc);
        doc.insert_part("A", Vec3::new(0.0, 10.0, 0.0));
        assert_eq!(count(&doc), start + 1);
        assert!(doc.undo());
        assert_eq!(count(&doc), start);
        assert!(doc.redo());
        assert!(doc.duplicate_selected());
        assert_eq!(count(&doc), start + 2);
        assert!(doc.delete_selected());
        assert_eq!(count(&doc), start + 1);
        assert!(doc.undo());
        assert_eq!(count(&doc), start + 2);
    }

    #[test]
    fn services_cannot_be_deleted() {
        let mut doc = PlaceDocument::default_baseplate();
        doc.selected = doc.service("Workspace");
        assert!(!doc.delete_selected());
    }

    #[test]
    fn pick_hits_the_top_part() {
        let mut doc = PlaceDocument::default_baseplate();
        doc.insert_part("Top", Vec3::new(40.0, 10.0, 40.0));
        doc.selected = None;
        assert!(doc.pick(Vec3::new(40.0, 50.0, 40.0), Vec3::NEG_Y));
        assert_eq!(doc.selected_inspector().unwrap().name, "Top");
        assert!(!doc.pick(Vec3::new(40.0, 50.0, 40.0), Vec3::Y));
    }

    #[test]
    fn every_template_survives_save_and_load() {
        for id in crate::templates::IDS {
            let mut doc = crate::templates::build(id);
            let script = doc.create_script("Script");
            assert!(doc.set_script_source(&script, "print(1)".into()));
            doc.insert_part("Gone", Vec3::ZERO);
            assert!(doc.delete_selected());
            for xml in [false, true] {
                let bytes = doc.to_bytes(xml).unwrap();
                let back = PlaceDocument::from_bytes(id.to_string(), &bytes).unwrap();
                assert_eq!(count(&back), count(&doc), "{id}");
                assert!(back.runnable_scripts().iter().any(|(_, s)| s == "print(1)"), "{id}");
            }
        }
    }
}
