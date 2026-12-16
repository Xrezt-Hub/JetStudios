//! JetStudios Rust Core — JNI bridge for Kotlin Jetpack Compose + `wgpu` viewport.

pub mod renderer;
pub mod scene;

use crate::renderer::{CameraState, ViewportRenderer};
use crate::scene::PlaceDocument;
use glam::Vec3;
use std::sync::{Mutex, OnceLock};

struct EngineState {
    doc: PlaceDocument,
    camera: CameraState,
    renderer: Option<ViewportRenderer>,
    #[cfg(target_os = "android")]
    native_window: *mut ndk_sys::ANativeWindow,
}

unsafe impl Send for EngineState {}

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
        if let Some(r) = st.renderer.as_mut() {
            if let Err(e) = r.render(&cam, &parts) {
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
    ) -> jboolean {
        let part_name: String = env.get_string(&name).map(Into::into).unwrap_or_default();
        let mut st = engine().lock().unwrap_or_else(|e| e.into_inner());
        let ok = st.doc.update_selected_transform(
            Some(&part_name),
            [px, py, pz],
            [sx, sy, sz],
            [cr, cg, cb],
            anchored != 0,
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

    fn make_jstring(env: &JNIEnv, s: &str) -> jstring {
        env.new_string(s)
            .map(|js| js.into_raw())
            .unwrap_or(std::ptr::null_mut())
    }
}
