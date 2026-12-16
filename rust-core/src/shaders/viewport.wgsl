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

// ---------------------------------------------------------------------------
// Selection outline (inverted-hull): selected parts are redrawn slightly
// larger with front faces culled, so only a rim around the silhouette shows.
// ---------------------------------------------------------------------------

struct OutlineOut {
    @builtin(position) clip_pos: vec4<f32>,
};

@vertex
fn vs_outline(v: VertexIn, inst: InstanceIn) -> OutlineOut {
    var out: OutlineOut;

    // Not selected: push the vertex outside the clip volume so it is discarded.
    if (inst.selected < 0.5) {
        out.clip_pos = vec4<f32>(2.0, 2.0, 2.0, 1.0);
        return out;
    }

    let model = mat4x4<f32>(inst.model_0, inst.model_1, inst.model_2, inst.model_3);
    let center = inst.model_3.xyz;
    let dist = length(center - u_cam.camera_pos.xyz);

    // Outline width in world studs, grows a little with distance so it stays visible.
    let w = 0.06 + dist * 0.006;

    // Part scale per axis, so the outline has the same thickness on every side.
    let sx = max(length(inst.model_0.xyz), 0.001);
    let sy = max(length(inst.model_1.xyz), 0.001);
    let sz = max(length(inst.model_2.xyz), 0.001);

    let dir = vec3<f32>(
        select(-1.0, 1.0, v.pos.x >= 0.0),
        select(-1.0, 1.0, v.pos.y >= 0.0),
        select(-1.0, 1.0, v.pos.z >= 0.0),
    );
    let local = v.pos + dir * vec3<f32>(w / sx, w / sy, w / sz);

    out.clip_pos = u_cam.view_proj * (model * vec4<f32>(local, 1.0));
    return out;
}

@fragment
fn fs_outline() -> @location(0) vec4<f32> {
    return vec4<f32>(0.35, 0.70, 1.0, 1.0);
}

// ---------------------------------------------------------------------------
// Ground grid + XYZ axes (line list)
// ---------------------------------------------------------------------------

struct LineIn {
    @location(0) pos: vec3<f32>,
    @location(1) color: vec4<f32>,
};

struct LineOut {
    @builtin(position) clip_pos: vec4<f32>,
    @location(0) world_pos: vec3<f32>,
    @location(1) color: vec4<f32>,
};

@vertex
fn vs_line(v: LineIn) -> LineOut {
    var out: LineOut;
    var clip = u_cam.view_proj * vec4<f32>(v.pos, 1.0);
    // Nudge toward the camera so lines don't z-fight with a baseplate at y = 0.
    clip.z = clip.z - 0.0002 * clip.w;
    out.clip_pos = clip;
    out.world_pos = v.pos;
    out.color = v.color;
    return out;
}

@fragment
fn fs_line(in: LineOut) -> @location(0) vec4<f32> {
    let dist = length(in.world_pos - u_cam.camera_pos.xyz);
    let fade = 1.0 - clamp((dist - 60.0) / 180.0, 0.0, 1.0);
    return vec4<f32>(in.color.rgb, in.color.a * fade);
}
