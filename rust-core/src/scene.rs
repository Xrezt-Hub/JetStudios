//! Clean-room `.rbxl` / `.rbxlx` scene document backed by `rbx_dom_weak` (MIT).

use glam::{Mat3, Mat4, Vec3};
use rbx_dom_weak::types::{CFrame, Color3, Matrix3, Ref, Variant, Vector3};
use rbx_dom_weak::{InstanceBuilder, WeakDom};
use serde::Serialize;
use std::io::Cursor;

const HISTORY_LIMIT: usize = 100;

#[derive(Clone, Debug)]
pub struct RenderPart {
    pub id: String,
    pub name: String,
    pub transform: Mat4,
    pub size: Vec3,
    pub color: [f32; 4],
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
}

impl PartState {
    pub fn differs_from(&self, o: &PartState) -> bool {
        self.name != o.name
            || self.position != o.position
            || self.size != o.size
            || self.color != o.color
            || self.anchored != o.anchored
            || !same_orientation(&self.orientation, &o.orientation)
    }
}

fn same_orientation(a: &Matrix3, b: &Matrix3) -> bool {
    let close = |u: &Vector3, v: &Vector3| {
        (u.x - v.x).abs() < 1e-6 && (u.y - v.y).abs() < 1e-6 && (u.z - v.z).abs() < 1e-6
    };
    close(&a.x, &b.x) && close(&a.y, &b.y) && close(&a.z, &b.z)
}

struct HistoryEntry {
    target: Ref,
    before: PartState,
    after: PartState,
}

pub struct PlaceDocument {
    pub dom: WeakDom,
    pub title: String,
    pub selected: Option<Ref>,
    pub dirty: bool,
    undo_stack: Vec<HistoryEntry>,
    redo_stack: Vec<HistoryEntry>,
}

impl PlaceDocument {
    /// Creates a clean default Baseplate place in memory.
    pub fn default_baseplate() -> Self {
        let mut dom = WeakDom::new(InstanceBuilder::new("DataModel").with_name("JetStudios Place"));
        let root = dom.root_ref();

        let workspace = dom.insert(root, InstanceBuilder::new("Workspace").with_name("Workspace"));
        let _lighting = dom.insert(root, InstanceBuilder::new("Lighting").with_name("Lighting"));
        let _rep = dom.insert(
            root,
            InstanceBuilder::new("ReplicatedStorage").with_name("ReplicatedStorage"),
        );
        let _sss = dom.insert(
            root,
            InstanceBuilder::new("ServerScriptService").with_name("ServerScriptService"),
        );
        let _sg = dom.insert(
            root,
            InstanceBuilder::new("StarterGui").with_name("StarterGui"),
        );

        let baseplate = dom.insert(
            workspace,
            InstanceBuilder::new("Part")
                .with_name("Baseplate")
                .with_property("Size", Vector3::new(256.0, 8.0, 256.0))
                .with_property(
                    "CFrame",
                    CFrame::new(Vector3::new(0.0, -4.0, 0.0), Matrix3::identity()),
                )
                .with_property("Color", Color3::new(0.24, 0.27, 0.32))
                .with_property("Anchored", true),
        );

        let _spawn = dom.insert(
            workspace,
            InstanceBuilder::new("SpawnLocation")
                .with_name("SpawnLocation")
                .with_property("Size", Vector3::new(12.0, 1.0, 12.0))
                .with_property(
                    "CFrame",
                    CFrame::new(Vector3::new(0.0, 0.5, 0.0), Matrix3::identity()),
                )
                .with_property("Color", Color3::new(0.68, 0.72, 0.78))
                .with_property("Anchored", true),
        );

        let _accent = dom.insert(
            workspace,
            InstanceBuilder::new("Part")
                .with_name("JetBlock")
                .with_property("Size", Vector3::new(6.0, 6.0, 6.0))
                .with_property(
                    "CFrame",
                    CFrame::new(Vector3::new(10.0, 3.0, -6.0), Matrix3::identity()),
                )
                .with_property("Color", Color3::new(0.20, 0.55, 0.96))
                .with_property("Anchored", true),
        );

        Self {
            dom,
            title: "Baseplate".to_string(),
            selected: Some(baseplate),
            dirty: false,
            undo_stack: Vec::new(),
            redo_stack: Vec::new(),
        }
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
        })
    }

    /// Encodes the current document to `.rbxl` (binary) or `.rbxlx` (XML).
    pub fn to_bytes(&self, xml: bool) -> Result<Vec<u8>, String> {
        let root_children = self.dom.root().children().to_vec();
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
        })
    }

    /// Writes a state onto a part WITHOUT touching the undo history.
    pub fn apply_state(&mut self, r: Ref, s: &PartState) -> bool {
        let Some(inst) = self.dom.get_by_ref_mut(r) else { return false };
        inst.name = s.name.clone();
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
        self.undo_stack.push(HistoryEntry {
            target,
            before,
            after,
        });
        if self.undo_stack.len() > HISTORY_LIMIT {
            self.undo_stack.remove(0);
        }
        self.redo_stack.clear();
    }

    pub fn undo(&mut self) -> bool {
        let Some(entry) = self.undo_stack.pop() else { return false };
        if self.apply_state(entry.target, &entry.before) {
            self.selected = Some(entry.target);
            self.redo_stack.push(entry);
            true
        } else {
            false
        }
    }

    pub fn redo(&mut self) -> bool {
        let Some(entry) = self.redo_stack.pop() else { return false };
        if self.apply_state(entry.target, &entry.after) {
            self.selected = Some(entry.target);
            self.undo_stack.push(entry);
            true
        } else {
            false
        }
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
        })
    }

    pub fn collect_render_parts(&self) -> Vec<RenderPart> {
        let mut parts = Vec::new();
        self.walk_parts(self.dom.root_ref(), &mut parts);
        parts
    }

    fn walk_parts(&self, current: Ref, out: &mut Vec<RenderPart>) {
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
