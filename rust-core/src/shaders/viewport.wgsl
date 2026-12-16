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
    @location(8) material: f32,
};

struct VertexOut {
    @builtin(position) clip_pos: vec4<f32>,
    @location(0) world_pos: vec3<f32>,
    @location(1) world_normal: vec3<f32>,
    @location(2) color: vec4<f32>,
    @location(3) selected: f32,
    @location(4) material: f32,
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
    out.material = inst.material;
    return out;
}

@fragment
fn fs_main(in: VertexOut) -> @location(0) vec4<f32> {
    let n = normalize(in.world_normal);
    let l = normalize(u_cam.sun_dir.xyz);
    let ndotl = max(dot(n, l), 0.0);

    // 0 = Smooth, 1 = Studded, 2 = Metallic, 3 = Matte
    var base_rgb = in.color.rgb;
    if (in.material > 0.5 && in.material < 1.5 && n.y > 0.85) {
        // One round stud per stud of surface, faded out in the distance.
        let cell = fract(in.world_pos.xz) - vec2<f32>(0.5, 0.5);
        let near = 1.0 - clamp((length(in.world_pos - u_cam.camera_pos.xyz) - 40.0) / 80.0, 0.0, 1.0);
        let r = length(cell);
        if (r < 0.30) {
            base_rgb = base_rgb * (1.0 + 0.14 * near);
        } else if (r < 0.37) {
            base_rgb = base_rgb * (1.0 - 0.22 * near);
        }
    }

    let ambient = vec3<f32>(0.36, 0.39, 0.46);
    var diffuse = vec3<f32>(0.95, 0.94, 0.90) * ndotl * 0.75;
    if (in.material > 2.5) {
        diffuse = vec3<f32>(0.75, 0.75, 0.73) * (0.25 + ndotl * 0.45);
    }
    var lit = base_rgb * (ambient + diffuse);

    if (in.material > 1.5 && in.material < 2.5) {
        let view_dir = normalize(u_cam.camera_pos.xyz - in.world_pos);
        let spec = pow(max(dot(n, normalize(l + view_dir)), 0.0), 40.0);
        let rim = pow(1.0 - max(dot(n, view_dir), 0.0), 3.0);
        lit = lit * 0.72 + vec3<f32>(spec * 0.9) + base_rgb * rim * 0.5;
    }

    // Selection tint highlight
    if (in.selected > 0.5) {
        lit = mix(lit, vec3<f32>(0.25, 0.62, 1.0), 0.22);
    }

    // Gentle distance fog into obsidian sky horizon
    let dist = length(in.world_pos - u_cam.camera_pos.xyz);
    let fog = clamp((dist - 140.0) / 420.0, 0.0, 1.0);
    let sky = vec3<f32>(0.23, 0.48, 0.66);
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
