// Flat-colored overlay shader for transform gizmos (drawn on top of the scene).

struct CameraUniform {
    view_proj: mat4x4<f32>,
    camera_pos: vec4<f32>,
    sun_dir: vec4<f32>,
};

@group(0) @binding(0)
var<uniform> u_cam: CameraUniform;

struct GizmoIn {
    @location(0) pos: vec3<f32>,
    @location(1) color: vec4<f32>,
};

struct GizmoOut {
    @builtin(position) clip_pos: vec4<f32>,
    @location(0) color: vec4<f32>,
};

@vertex
fn vs_gizmo(v: GizmoIn) -> GizmoOut {
    var out: GizmoOut;
    out.clip_pos = u_cam.view_proj * vec4<f32>(v.pos, 1.0);
    out.color = v.color;
    return out;
}

@fragment
fn fs_gizmo(in: GizmoOut) -> @location(0) vec4<f32> {
    return in.color;
}
