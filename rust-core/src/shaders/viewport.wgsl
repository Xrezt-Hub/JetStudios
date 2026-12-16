// Clean-room JetStudios 3D Viewport WGSL shader
// Designed for Android Vulkan 1.1+ and OpenGL ES 3.0+ (no @invariant attributes).

struct CameraUniform {
    view_proj: mat4x4<f32>,
    camera_pos: vec4<f32>,
    sun_dir: vec4<f32>,
};

@group(0) @binding(0)
var<uniform> u_cam: CameraUniform;

struct VertexIn {
    @location(0) pos: vec3<f32>,
    @location(1) normal: vec3<f32>,
};

struct InstanceIn {
    @location(2) model_0: vec4<f32>,
    @location(3) model_1: vec4<f32>,
    @location(4) model_2: vec4<f32>,
    @location(5) model_3: vec4<f32>,
    @location(6) color: vec4<f32>,
    @location(7) selected: f32,
};

struct VertexOut {
    @builtin(position) clip_pos: vec4<f32>,
    @location(0) world_pos: vec3<f32>,
    @location(1) world_normal: vec3<f32>,
    @location(2) color: vec4<f32>,
    @location(3) selected: f32,
};

@vertex
fn vs_main(v: VertexIn, inst: InstanceIn) -> VertexOut {
    let model = mat4x4<f32>(inst.model_0, inst.model_1, inst.model_2, inst.model_3);
    let world = model * vec4<f32>(v.pos, 1.0);
    let normal_mat = mat3x3<f32>(inst.model_0.xyz, inst.model_1.xyz, inst.model_2.xyz);

    var out: VertexOut;
    out.clip_pos = u_cam.view_proj * world;
    out.world_pos = world.xyz;
    out.world_normal = normalize(normal_mat * v.normal);
    out.color = inst.color;
    out.selected = inst.selected;
    return out;
}

@fragment
fn fs_main(in: VertexOut) -> @location(0) vec4<f32> {
    let n = normalize(in.world_normal);
    let l = normalize(u_cam.sun_dir.xyz);
    let ndotl = max(dot(n, l), 0.0);

    // Subtle procedural studio stud/grid lines on horizontal top surfaces
    var base_rgb = in.color.rgb;
    if (n.y > 0.85) {
        let gx = abs(fract(in.world_pos.x * 0.25) - 0.5);
        let gz = abs(fract(in.world_pos.z * 0.25) - 0.5);
        if (gx > 0.485 || gz > 0.485) {
            base_rgb = base_rgb * 0.86;
        }
    }

    let ambient = vec3<f32>(0.24, 0.27, 0.34);
    let diffuse = vec3<f32>(0.95, 0.94, 0.90) * ndotl * 0.82;
    var lit = base_rgb * (ambient + diffuse);

    // Selection tint highlight
    if (in.selected > 0.5) {
        lit = mix(lit, vec3<f32>(0.25, 0.62, 1.0), 0.22);
    }

    // Gentle distance fog into obsidian sky horizon
    let dist = length(in.world_pos - u_cam.camera_pos.xyz);
    let fog = clamp((dist - 120.0) / 360.0, 0.0, 1.0);
    let sky = vec3<f32>(0.08, 0.11, 0.17);
    let final_rgb = mix(lit, sky, fog);

    return vec4<f32>(final_rgb, in.color.a);
}
