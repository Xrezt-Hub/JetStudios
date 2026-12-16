//! JetStudios Rust Core — JNI bridge for Kotlin Jetpack Compose + `wgpu` viewport.

pub mod gizmo;
pub mod renderer;
pub mod scene;
pub mod script;
pub mod templates;

use crate::gizmo::GizmoMode;
use crate::renderer::{CameraState, ViewportRenderer};
use crate::scene::{PartState, PlaceDocument};
use glam::{Vec2, Vec3};
use rbx_dom_weak::types::Ref;
use std::sync::{Mutex, OnceLock};

const SCALE_SNAP: f32 = 1.0; // studs
const PICK_RADIUS_PX: f32 = 48.0;

struct DragSession {
    axis: usize,
    mode: GizmoMode,
    accum: f32,
    target: Ref,
    start: PartState,
    readout: String,
}

struct EngineState {
    doc: PlaceDocument,
    camera: CameraState,
    renderer: Option<ViewportRenderer>,
    gizmo_mode: GizmoMode,
    snap: bool,
    move_step: f32,
    rotate_step: f32,
    drag: Option<DragSession>,
    #[cfg(target_os = "android")]
    native_window: *mut ndk_sys::ANativeWindow,
}

unsafe impl Send for EngineState {}

fn snap_to(v: f32, step: f32) -> f32 {
    (v / step).round() * step
}

impl EngineState {
    fn viewport(&self) -> Option<(f32, f32)> {
        self.renderer.as_ref().map(|r| {
            let (w, h) = r.size();
            (w as f32, h as f32)
        })
    }

    /// Gizmo center, world-space axes and on-screen-constant scale for the selected part.
    fn gizmo_frame(&self) -> Option<(Vec3, [Vec3; 3], f32)> {
        if self.gizmo_mode == GizmoMode::None {
            return None;
        }
        let (center, rot) = self.doc.selected_frame()?;
        let axes = if self.gizmo_mode == GizmoMode::Scale {
            [rot.x_axis, rot.y_axis, rot.z_axis] // local axes
        } else {
            [Vec3::X, Vec3::Y, Vec3::Z] // global axes
        };
        let dist = (center - self.camera.pos).length().max(1.0);
        let scale = (dist * 0.16).max(0.6);
        Some((center, axes, scale))
    }

    fn gizmo_begin(&mut self, x: f32, y: f32) -> bool {
        let Some((w, h)) = self.viewport() else { return false };
        let Some((center, axes, scale)) = self.gizmo_frame() else { return false };
        let vp = self.camera.view_proj(w / h.max(1.0));
        let Some(axis) = gizmo::pick_axis(
            self.gizmo_mode,
            &vp,
            w,
            h,
            center,
            &axes,
            scale,
            Vec2::new(x, y),
            PICK_RADIUS_PX,
        ) else {
            return false;
        };
        let Some(target) = self.doc.selected else { return false };
        let Some(start) = self.doc.capture_state(target) else { return false };
        self.drag = Some(DragSession {
            axis,
            mode: self.gizmo_mode,
            accum: 0.0,
            target,
            start,
            readout: String::new(),
        });
        true
    }

    fn gizmo_drag(&mut self, dx: f32, dy: f32) {
        let Some((w, h)) = self.viewport() else { return };
        let Some((center, axes, scale)) = self.gizmo_frame() else { return };
        let vp = self.camera.view_proj(w / h.max(1.0));
        let snap = self.snap;
        let (move_step, rotate_step) = (self.move_step, self.rotate_step);
        let Some(drag) = self.drag.as_mut() else { return };

        let amount = gizmo::drag_amount(
            drag.mode,
            &vp,
            w,
            h,
            center,
            &axes,
            scale,
            drag.axis,
            Vec2::new(dx, dy),
        );
        drag.accum += amount;

        let mut s = drag.start.clone();
        match drag.mode {
            GizmoMode::Move => {
                let v = if snap { snap_to(drag.accum, move_step) } else { drag.accum };
                let p = Vec3::from(s.position) + axes[drag.axis] * v;
                s.position = p.to_array();
                drag.readout = format!("Move {} {v:+.2} studs", ["X", "Y", "Z"][drag.axis]);
            }
            GizmoMode::Scale => {
                let raw = drag.accum * 2.0;
                let v = if snap { snap_to(raw, SCALE_SNAP) } else { raw };
                s.size[drag.axis] = (s.size[drag.axis] + v).max(0.1);
                drag.readout = format!("Size {} {:.2} studs", ["X", "Y", "Z"][drag.axis], s.size[drag.axis]);
            }
            GizmoMode::Rotate => {
                let a = if snap { snap_to(drag.accum, rotate_step) } else { drag.accum };
                s.orientation = scene::rotate_orientation(&s.orientation, axes[drag.axis], a);
                drag.readout = format!("Rotate {} {:+.1}°", ["X", "Y", "Z"][drag.axis], a.to_degrees());
            }
            GizmoMode::None => return,
        }
        let target = drag.target;
        self.doc.apply_state(target, &s);
    }

    /// World-space ray under a screen point.
    fn screen_ray(&self, x: f32, y: f32) -> Option<(Vec3, Vec3)> {
        let (w, h) = self.viewport()?;
        let inv = self.camera.view_proj(w / h.max(1.0)).inverse();
        let ndc_x = x / w * 2.0 - 1.0;
        let ndc_y = 1.0 - y / h * 2.0;
        let near = inv.project_point3(Vec3::new(ndc_x, ndc_y, 0.0));
        let far = inv.project_point3(Vec3::new(ndc_x, ndc_y, 1.0));
        Some((near, (far - near).normalize_or_zero()))
    }

    fn gizmo_end(&mut self) {
        if let Some(d) = self.drag.take() {
            if let Some(after) = self.doc.capture_state(d.target) {
                self.doc.record_edit(d.target, d.start, after);
            }
        }
    }
}

static ENGINE: OnceLock<Mutex<EngineState>> = OnceLock::new();

fn engine() -> &'static Mutex<EngineState> {
    ENGINE.get_or_init(|| {
        #[cfg(target_os = "android")]
        android_logger::init_once(
            android_logger::Config::default()
                .with_max_level(log::LevelFilter::Info)
                .with_tag("JetStudiosCore"),
        );
        Mutex::new(EngineState {
            doc: PlaceDocument::default_baseplate(),
            camera: CameraState::default(),
            renderer: None,
            gizmo_mode: GizmoMode::Move,
            snap: true,
            move_step: 1.0,
            rotate_step: std::f32::consts::PI / 12.0,
            drag: None,
            #[cfg(target_os = "android")]
            native_window: std::ptr::null_mut(),
        })
    })
}

#[cfg(target_os = "android")]
mod android_jni {
    use super::*;
    use jni::objects::{JByteArray, JClass, JObject, JString};
    use jni::sys::{jboolean, jbyteArray, jfloat, jint, jstring};
    use jni::JNIEnv;
    use raw_window_handle::{
        AndroidDisplayHandle, AndroidNdkWindowHandle, RawDisplayHandle, RawWindowHandle,
    };
    use std::ptr::NonNull;

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeInitSurface(
        env: JNIEnv,
        _class: JClass,
        surface: JObject,
        width: jint,
        height: jint,
    ) -> jstring {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let win = unsafe { ndk_sys::ANativeWindow_fromSurface(env.get_raw(), surface.as_raw()) };
        if win.is_null() {
            return make_jstring(&env, "ERR: ANativeWindow_fromSurface returned null");
        }
        if !st.native_window.is_null() {
            st.renderer = None;
            unsafe { ndk_sys::ANativeWindow_release(st.native_window) };
        }
        st.native_window = win;

        let Some(nn) = NonNull::new(win.cast()) else {
            return make_jstring(&env, "ERR: Null ANativeWindow pointer");
        };
        let raw_window = RawWindowHandle::AndroidNdk(AndroidNdkWindowHandle::new(nn));
        let raw_display = RawDisplayHandle::Android(AndroidDisplayHandle::new());
        let target = wgpu::SurfaceTargetUnsafe::RawHandle {
            raw_display_handle: raw_display,
            raw_window_handle: raw_window,
        };

        match ViewportRenderer::new(target, width.max(1) as u32, height.max(1) as u32) {
            Ok(r) => {
                let backend = r.backend_name.clone();
                st.renderer = Some(r);
                make_jstring(&env, &format!("OK:{backend}"))
            }
            Err(e) => make_jstring(&env, &format!("ERR:{e}")),
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeResizeSurface(
        _env: JNIEnv,
        _class: JClass,
        width: jint,
        height: jint,
    ) {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        if let Some(r) = st.renderer.as_mut() {
            r.resize(width.max(1) as u32, height.max(1) as u32);
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeDestroySurface(
        _env: JNIEnv,
        _class: JClass,
    ) {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        st.renderer = None;
        if !st.native_window.is_null() {
            unsafe { ndk_sys::ANativeWindow_release(st.native_window) };
            st.native_window = std::ptr::null_mut();
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeRenderFrame(
        _env: JNIEnv,
        _class: JClass,
    ) {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let parts = st.doc.collect_render_parts();
        let cam = CameraState {
            pos: st.camera.pos,
            yaw: st.camera.yaw,
            pitch: st.camera.pitch,
            fov_deg: st.camera.fov_deg,
        };
        let gizmo_verts = match st.gizmo_frame() {
            Some((center, axes, scale)) => {
                let active = st.drag.as_ref().map(|d| d.axis as i32).unwrap_or(-1);
                gizmo::build_gizmo(st.gizmo_mode, center, &axes, scale, active)
            }
            None => Vec::new(),
        };
        if let Some(r) = st.renderer.as_mut() {
            if let Err(e) = r.render(&cam, &parts, &gizmo_verts) {
                log::warn!("Render frame skipped: {e}");
            }
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeCameraOrbit(
        _env: JNIEnv,
        _class: JClass,
        dx: jfloat,
        dy: jfloat,
    ) {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        st.camera.orbit_delta(dx, dy);
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeCameraMove(
        _env: JNIEnv,
        _class: JClass,
        strafe: jfloat,
        forward: jfloat,
        vertical: jfloat,
    ) {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        st.camera.move_local(strafe, forward, vertical, 0.65);
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeCameraZoom(
        _env: JNIEnv,
        _class: JClass,
        delta: jfloat,
    ) {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        st.camera.zoom(delta);
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeGetExplorerJson(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let json = serde_json::to_string(&st.doc.explorer_tree()).unwrap_or_else(|_| "[]".into());
        make_jstring(&env, &json)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeGetSelectedJson(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let json = match st.doc.selected_inspector() {
            Some(info) => serde_json::to_string(&info).unwrap_or_else(|_| "null".into()),
            None => "null".into(),
        };
        make_jstring(&env, &json)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeSelectInstance(
        mut env: JNIEnv,
        _class: JClass,
        id: JString,
    ) -> jboolean {
        let id_str: String = env.get_string(&id).map(Into::into).unwrap_or_default();
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        u8::from(st.doc.select_by_id(&id_str))
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeInsertPart(
        mut env: JNIEnv,
        _class: JClass,
        name: JString,
    ) -> jstring {
        let part_name: String = env
            .get_string(&name)
            .map(Into::into)
            .unwrap_or_else(|_| "Part".into());
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let spawn_pos = st.camera.pos + st.camera.forward() * 14.0;
        let id = st.doc.insert_part(&part_name, Vec3::new(spawn_pos.x, spawn_pos.y.max(2.0), spawn_pos.z));
        make_jstring(&env, &id)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeUpdateSelected(
        mut env: JNIEnv,
        _class: JClass,
        name: JString,
        px: jfloat,
        py: jfloat,
        pz: jfloat,
        sx: jfloat,
        sy: jfloat,
        sz: jfloat,
        cr: jfloat,
        cg: jfloat,
        cb: jfloat,
        anchored: jboolean,
        material: jint,
    ) -> jboolean {
        let part_name: String = env.get_string(&name).map(Into::into).unwrap_or_default();
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let ok = st.doc.update_selected_transform(
            Some(&part_name),
            [px, py, pz],
            [sx, sy, sz],
            [cr, cg, cb],
            anchored != 0,
            material.max(0) as u32,
        );
        u8::from(ok)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeLoadPlace(
        mut env: JNIEnv,
        _class: JClass,
        title: JString,
        bytes: JByteArray,
    ) -> jstring {
        let title_str: String = env
            .get_string(&title)
            .map(Into::into)
            .unwrap_or_else(|_| "Place".into());
        let Ok(raw) = env.convert_byte_array(bytes) else {
            return make_jstring(&env, "ERR: Failed to read place bytes");
        };
        match PlaceDocument::from_bytes(title_str, &raw) {
            Ok(doc) => {
                let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
                st.doc = doc;
                st.drag = None; // new document = fresh undo history
                make_jstring(&env, "OK")
            }
            Err(e) => make_jstring(&env, &format!("ERR:{e}")),
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeSavePlace(
        env: JNIEnv,
        _class: JClass,
        xml: jboolean,
    ) -> jbyteArray {
        let st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let bytes = st.doc.to_bytes(xml != 0).unwrap_or_default();
        env.byte_array_from_slice(&bytes)
            .map(|a| a.into_raw())
            .unwrap_or(std::ptr::null_mut())
    }

    // ----- Gizmos + undo/redo -----

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeSetGizmoMode(
        _env: JNIEnv,
        _class: JClass,
        mode: jint,
    ) {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        st.gizmo_mode = GizmoMode::from_i32(mode);
        st.drag = None;
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeSetSnap(
        _env: JNIEnv,
        _class: JClass,
        enabled: jboolean,
    ) {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        st.snap = enabled != 0;
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeGizmoBegin(
        _env: JNIEnv,
        _class: JClass,
        x: jfloat,
        y: jfloat,
    ) -> jboolean {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        u8::from(st.gizmo_begin(x, y))
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeGizmoDrag(
        _env: JNIEnv,
        _class: JClass,
        dx: jfloat,
        dy: jfloat,
    ) {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        st.gizmo_drag(dx, dy);
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeGizmoEnd(
        _env: JNIEnv,
        _class: JClass,
    ) {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        st.gizmo_end();
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeUndo(
        _env: JNIEnv,
        _class: JClass,
    ) -> jboolean {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        u8::from(st.doc.undo())
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeRedo(
        _env: JNIEnv,
        _class: JClass,
    ) -> jboolean {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        u8::from(st.doc.redo())
    }

    /// Bit 0 = can undo, bit 1 = can redo.
    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeHistoryFlags(
        _env: JNIEnv,
        _class: JClass,
    ) -> jint {
        let st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let mut flags = 0;
        if st.doc.can_undo() {
            flags |= 1;
        }
        if st.doc.can_redo() {
            flags |= 2;
        }
        flags
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeNewFromTemplate(
        mut env: JNIEnv,
        _class: JClass,
        id: JString,
    ) {
        let id: String = env.get_string(&id).map(Into::into).unwrap_or_default();
        let doc = crate::templates::build(&id);
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        st.doc = doc;
        st.drag = None;
        st.camera = CameraState::default();
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeDeleteSelected(
        _env: JNIEnv,
        _class: JClass,
    ) -> jboolean {
        u8::from(engine().lock().unwrap_or_else(|e| e.into_inner()).doc.delete_selected())
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeDuplicateSelected(
        _env: JNIEnv,
        _class: JClass,
    ) -> jboolean {
        u8::from(engine().lock().unwrap_or_else(|e| e.into_inner()).doc.duplicate_selected())
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativePick(
        _env: JNIEnv,
        _class: JClass,
        x: jfloat,
        y: jfloat,
    ) -> jboolean {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let Some((origin, dir)) = st.screen_ray(x, y) else { return 0 };
        u8::from(st.doc.pick(origin, dir))
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeDragReadout(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let text = st.drag.as_ref().map(|d| d.readout.clone()).unwrap_or_default();
        make_jstring(&env, &text)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeSetSnapSteps(
        _env: JNIEnv,
        _class: JClass,
        move_studs: jfloat,
        rotate_degrees: jfloat,
    ) {
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        st.move_step = move_studs.max(0.01);
        st.rotate_step = rotate_degrees.max(0.1).to_radians();
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeCreateScript(
        mut env: JNIEnv,
        _class: JClass,
        class: JString,
    ) -> jstring {
        let class: String = env.get_string(&class).map(Into::into).unwrap_or_default();
        let id = engine().lock().unwrap_or_else(|e| e.into_inner()).doc.create_script(&class);
        make_jstring(&env, &id)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeGetScriptSource(
        mut env: JNIEnv,
        _class: JClass,
        id: JString,
    ) -> jstring {
        let id: String = env.get_string(&id).map(Into::into).unwrap_or_default();
        let source = engine().lock().unwrap_or_else(|e| e.into_inner()).doc.script_source(&id).unwrap_or_default();
        make_jstring(&env, &source)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeSetScriptSource(
        mut env: JNIEnv,
        _class: JClass,
        id: JString,
        source: JString,
    ) -> jboolean {
        let id: String = env.get_string(&id).map(Into::into).unwrap_or_default();
        let source: String = env.get_string(&source).map(Into::into).unwrap_or_default();
        u8::from(engine().lock().unwrap_or_else(|e| e.into_inner()).doc.set_script_source(&id, source))
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeRunLuau(
        mut env: JNIEnv,
        _class: JClass,
        source: JString,
    ) -> jstring {
        let source: String = env.get_string(&source).map(Into::into).unwrap_or_default();
        // The engine lock is not held, so the viewport keeps rendering.
        make_jstring(&env, &crate::script::run(&source).join("\n"))
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeRunAllScripts(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let scripts = engine().lock().unwrap_or_else(|e| e.into_inner()).doc.runnable_scripts();
        let mut out = Vec::new();
        for (name, source) in scripts {
            out.push(format!("[Luau] Running {name}"));
            out.extend(crate::script::run(&source));
        }
        make_jstring(&env, &out.join("\n"))
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeSceneInfo(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let c = &st.camera;
        let text = format!(
            "{},{},{},{},{},{}",
            st.doc.collect_render_parts().len(),
            c.pos.x, c.pos.y, c.pos.z, c.yaw, c.pitch
        );
        make_jstring(&env, &text)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_jetstudios_app_engine_NativeBridge_nativeSetView(
        _env: JNIEnv,
        _class: JClass,
        yaw: jfloat,
        pitch: jfloat,
    ) {
        // Orbit to the requested angle, keeping the distance to the origin.
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let distance = st.camera.pos.length().max(10.0);
        st.camera.yaw = yaw;
        st.camera.pitch = pitch.clamp(-1.45, 1.45);
        st.camera.pos = -st.camera.forward() * distance;
    }

    fn make_jstring(env: &JNIEnv, s: &str) -> jstring {
        env.new_string(s)
            .map(|js| js.into_raw())
            .unwrap_or(std::ptr::null_mut())
    }
}
