//! Touch-friendly transform gizmos (move / scale / rotate): geometry, picking and drag math.

use bytemuck::{Pod, Zeroable};
use glam::{Mat4, Vec2, Vec3};
use std::f32::consts::TAU;

#[derive(Copy, Clone, PartialEq, Eq, Debug)]
pub enum GizmoMode {
    None,
    Move,
    Scale,
    Rotate,
}

impl GizmoMode {
    pub fn from_i32(v: i32) -> Self {
        match v {
            1 => GizmoMode::Move,
            2 => GizmoMode::Scale,
            3 => GizmoMode::Rotate,
            _ => GizmoMode::None,
        }
    }
}

#[repr(C)]
#[derive(Copy, Clone, Pod, Zeroable)]
pub struct GizmoVertex {
    pub pos: [f32; 3],
    pub color: [f32; 4],
}

const AXIS_COLORS: [[f32; 3]; 3] = [
    [0.95, 0.25, 0.25], // X red
    [0.30, 0.90, 0.35], // Y green
    [0.25, 0.45, 1.00], // Z blue
];
const ACTIVE_COLOR: [f32; 3] = [1.0, 0.85, 0.2];
const RING_SEGMENTS: usize = 40;

fn axis_color(axis: usize, active: i32) -> [f32; 4] {
    let c = if active == axis as i32 {
        ACTIVE_COLOR
    } else {
        AXIS_COLORS[axis]
    };
    [c[0], c[1], c[2], 1.0]
}

/// Two unit vectors perpendicular to `axis` and to each other.
fn perp_basis(axis: Vec3) -> (Vec3, Vec3) {
    let helper = if axis.y.abs() < 0.9 { Vec3::Y } else { Vec3::X };
    let u = axis.cross(helper).normalize_or_zero();
    let v = axis.cross(u).normalize_or_zero();
    (u, v)
}

fn push_tri(out: &mut Vec<GizmoVertex>, a: Vec3, b: Vec3, c: Vec3, col: [f32; 4]) {
    for p in [a, b, c] {
        out.push(GizmoVertex {
            pos: p.to_array(),
            color: col,
        });
    }
}

fn push_box(out: &mut Vec<GizmoVertex>, c: Vec3, hx: Vec3, hy: Vec3, hz: Vec3, col: [f32; 4]) {
    let mut p = [Vec3::ZERO; 8];
    for (i, slot) in p.iter_mut().enumerate() {
        let sx = if i & 1 != 0 { 1.0 } else { -1.0 };
        let sy = if i & 2 != 0 { 1.0 } else { -1.0 };
        let sz = if i & 4 != 0 { 1.0 } else { -1.0 };
        *slot = c + hx * sx + hy * sy + hz * sz;
    }
    let faces: [([usize; 4], f32); 6] = [
        ([0, 1, 3, 2], 0.70),
        ([4, 5, 7, 6], 1.00),
        ([0, 1, 5, 4], 0.80),
        ([2, 3, 7, 6], 0.90),
        ([0, 2, 6, 4], 0.75),
        ([1, 3, 7, 5], 0.95),
    ];
    for (idx, shade) in faces {
        let c2 = [col[0] * shade, col[1] * shade, col[2] * shade, col[3]];
        push_tri(out, p[idx[0]], p[idx[1]], p[idx[2]], c2);
        push_tri(out, p[idx[0]], p[idx[2]], p[idx[3]], c2);
    }
}

fn push_segment(out: &mut Vec<GizmoVertex>, a: Vec3, b: Vec3, half: f32, col: [f32; 4]) {
    let d = b - a;
    let len = d.length();
    if len < 1e-5 {
        return;
    }
    let (u, v) = perp_basis(d / len);
    push_box(out, (a + b) * 0.5, d * 0.5, u * half, v * half, col);
}

fn push_cone(out: &mut Vec<GizmoVertex>, base: Vec3, tip: Vec3, radius: f32, col: [f32; 4]) {
    let axis = (tip - base).normalize_or_zero();
    if axis == Vec3::ZERO {
        return;
    }
    let (u, v) = perp_basis(axis);
    let q0 = base + u * radius;
    let q1 = base + v * radius;
    let q2 = base - u * radius;
    let q3 = base - v * radius;
    push_tri(out, q0, q1, tip, col);
    push_tri(out, q1, q2, tip, col);
    push_tri(out, q2, q3, tip, col);
    push_tri(out, q3, q0, tip, col);
    push_tri(out, q0, q1, q2, col);
    push_tri(out, q0, q2, q3, col);
}

/// Builds the triangle geometry of the gizmo for the current mode.
/// `axes` are world-space directions (global for Move/Rotate, local for Scale).
pub fn build_gizmo(
    mode: GizmoMode,
    center: Vec3,
    axes: &[Vec3; 3],
    scale: f32,
    active: i32,
) -> Vec<GizmoVertex> {
    let mut out: Vec<GizmoVertex> = Vec::new();
    match mode {
        GizmoMode::None => {}
        GizmoMode::Move => {
            for i in 0..3 {
                let d = axes[i];
                let col = axis_color(i, active);
                let shaft_end = center + d * scale * 0.76;
                push_segment(&mut out, center, shaft_end, scale * 0.03, col);
                push_cone(&mut out, shaft_end, center + d * scale, scale * 0.10, col);
            }
        }
        GizmoMode::Scale => {
            for i in 0..3 {
                let d = axes[i];
                let col = axis_color(i, active);
                let shaft_end = center + d * scale * 0.86;
                push_segment(&mut out, center, shaft_end, scale * 0.03, col);
                let h = scale * 0.075;
                push_box(
                    &mut out,
                    center + d * scale * 0.94,
                    axes[0] * h,
                    axes[1] * h,
                    axes[2] * h,
                    col,
                );
            }
        }
        GizmoMode::Rotate => {
            let radius = scale * 0.9;
            for i in 0..3 {
                let col = axis_color(i, active);
                let (u, v) = perp_basis(axes[i]);
                for k in 0..RING_SEGMENTS {
                    let a0 = k as f32 / RING_SEGMENTS as f32 * TAU;
                    let a1 = (k + 1) as f32 / RING_SEGMENTS as f32 * TAU;
                    let p0 = center + (u * a0.cos() + v * a0.sin()) * radius;
                    let p1 = center + (u * a1.cos() + v * a1.sin()) * radius;
                    push_segment(&mut out, p0, p1, scale * 0.03, col);
                }
            }
        }
    }
    out
}

pub fn project(view_proj: &Mat4, p: Vec3, w: f32, h: f32) -> Option<Vec2> {
    let c = *view_proj * p.extend(1.0);
    if c.w <= 0.001 {
        return None;
    }
    let ndc = c.truncate() / c.w;
    Some(Vec2::new(
        (ndc.x * 0.5 + 0.5) * w,
        (1.0 - (ndc.y * 0.5 + 0.5)) * h,
    ))
}

fn dist_point_segment(p: Vec2, a: Vec2, b: Vec2) -> f32 {
    let ab = b - a;
    let len2 = ab.length_squared();
    let t = if len2 < 1e-6 {
        0.0
    } else {
        ((p - a).dot(ab) / len2).clamp(0.0, 1.0)
    };
    (p - (a + ab * t)).length()
}

fn ring_distance(
    view_proj: &Mat4,
    w: f32,
    h: f32,
    center: Vec3,
    axis: Vec3,
    radius: f32,
    touch: Vec2,
) -> Option<f32> {
    let (u, v) = perp_basis(axis);
    let mut prev: Option<Vec2> = None;
    let mut best = f32::MAX;
    for k in 0..=RING_SEGMENTS {
        let a = k as f32 / RING_SEGMENTS as f32 * TAU;
        let p = center + (u * a.cos() + v * a.sin()) * radius;
        let s = project(view_proj, p, w, h);
        if let (Some(p0), Some(p1)) = (prev, s) {
            best = best.min(dist_point_segment(touch, p0, p1));
        }
        prev = s;
    }
    if best == f32::MAX {
        None
    } else {
        Some(best)
    }
}

/// Returns the axis (0 = X, 1 = Y, 2 = Z) whose handle is under the touch point.
#[allow(clippy::too_many_arguments)]
pub fn pick_axis(
    mode: GizmoMode,
    view_proj: &Mat4,
    w: f32,
    h: f32,
    center: Vec3,
    axes: &[Vec3; 3],
    scale: f32,
    touch: Vec2,
    radius_px: f32,
) -> Option<usize> {
    if mode == GizmoMode::None {
        return None;
    }
    let c2 = project(view_proj, center, w, h)?;
    let mut best: Option<(usize, f32)> = None;
    for i in 0..3 {
        let d = match mode {
            GizmoMode::Move | GizmoMode::Scale => {
                let Some(t2) = project(view_proj, center + axes[i] * scale, w, h) else {
                    continue;
                };
                dist_point_segment(touch, c2, t2)
            }
            GizmoMode::Rotate => {
                let Some(d) = ring_distance(view_proj, w, h, center, axes[i], scale * 0.9, touch)
                else {
                    continue;
                };
                d
            }
            GizmoMode::None => continue,
        };
        if d < radius_px && best.map_or(true, |(_, bd)| d < bd) {
            best = Some((i, d));
        }
    }
    best.map(|(i, _)| i)
}

/// Converts a screen-space finger delta (pixels) into a world amount for the dragged axis:
/// world units for Move, half-size units for Scale, radians for Rotate.
#[allow(clippy::too_many_arguments)]
pub fn drag_amount(
    mode: GizmoMode,
    view_proj: &Mat4,
    w: f32,
    h: f32,
    center: Vec3,
    axes: &[Vec3; 3],
    scale: f32,
    axis: usize,
    delta: Vec2,
) -> f32 {
    let (Some(a), Some(b)) = (
        project(view_proj, center, w, h),
        project(view_proj, center + axes[axis] * scale, w, h),
    ) else {
        return 0.0;
    };
    let screen_axis = b - a;
    let len = screen_axis.length();
    match mode {
        GizmoMode::Move | GizmoMode::Scale => {
            if len < 4.0 {
                return 0.0; // axis points straight at the camera: no reliable direction
            }
            let px_per_unit = len / scale.max(0.001);
            delta.dot(screen_axis / len) / px_per_unit
        }
        GizmoMode::Rotate => {
            let perp = if len > 8.0 {
                Vec2::new(-screen_axis.y, screen_axis.x) / len
            } else {
                Vec2::X
            };
            delta.dot(perp) * 0.012
        }
        GizmoMode::None => 0.0,
    }
                  }
