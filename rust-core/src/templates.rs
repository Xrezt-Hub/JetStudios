//! Original starter places, generated in code.

use crate::scene::PlaceDocument;

pub const IDS: [&str; 12] = [
    "baseplate", "classic", "flat", "platformer", "lasertag", "obby",
    "racing", "village", "castle", "suburban", "island", "starting",
];

const SMOOTH: u32 = 272;
const STUDDED: u32 = 256;
const METAL: u32 = 1088;
const MATTE: u32 = 1312;

type Rgb = [f32; 3];
const GREY: Rgb = [0.39, 0.40, 0.42];
const LIGHT: Rgb = [0.80, 0.82, 0.86];
const DARK: Rgb = [0.16, 0.17, 0.20];
const WHITE: Rgb = [0.95, 0.95, 0.95];
const GRASS: Rgb = [0.30, 0.55, 0.22];
const WOOD: Rgb = [0.45, 0.29, 0.16];
const WALL: Rgb = [0.83, 0.76, 0.62];
const ROOF: Rgb = [0.55, 0.20, 0.16];
const STONE: Rgb = [0.52, 0.52, 0.54];
const WATER: Rgb = [0.12, 0.45, 0.70];
const SAND: Rgb = [0.86, 0.76, 0.50];
const PURPLE: Rgb = [0.48, 0.26, 0.70];
const TEAL: Rgb = [0.12, 0.62, 0.60];
const RED: Rgb = [0.80, 0.18, 0.18];
const BLUE: Rgb = [0.16, 0.40, 0.85];

fn ground(d: &mut PlaceDocument, color: Rgb, material: u32) {
    d.add_part("Baseplate", [0.0, -4.0, 0.0], [256.0, 8.0, 256.0], color, material);
}

fn spawn(d: &mut PlaceDocument, x: f32, y: f32, z: f32) {
    d.add_spawn([x, y + 0.5, z], [12.0, 1.0, 12.0], LIGHT);
}

fn tree(d: &mut PlaceDocument, x: f32, z: f32) {
    d.add_part("Trunk", [x, 3.0, z], [2.0, 6.0, 2.0], WOOD, MATTE);
    for (i, w) in [8.0_f32, 6.0, 3.0].iter().enumerate() {
        d.add_part("Leaves", [x, 7.0 + i as f32 * 2.5, z], [*w, 2.5, *w], [0.13, 0.40, 0.18], MATTE);
    }
}

fn house(d: &mut PlaceDocument, x: f32, z: f32, wall: Rgb) {
    d.add_part("House", [x, 6.0, z], [18.0, 12.0, 14.0], wall, MATTE);
    d.add_part("Roof", [x, 13.0, z], [20.0, 2.0, 16.0], ROOF, MATTE);
    d.add_part("RoofTop", [x, 15.0, z], [20.0, 2.0, 8.0], ROOF, MATTE);
    d.add_part("Door", [x, 3.5, z + 7.1], [4.0, 7.0, 0.4], WOOD, SMOOTH);
    for side in [-5.5, 5.5] {
        d.add_part("Window", [x + side, 6.5, z + 7.1], [3.0, 3.0, 0.4], WATER, SMOOTH);
    }
}

pub fn build(id: &str) -> PlaceDocument {
    let mut d = PlaceDocument::empty();
    match id {
        "classic" => {
            ground(&mut d, GREY, STUDDED);
        }
        "flat" => {
            ground(&mut d, GRASS, MATTE);
            spawn(&mut d, 0.0, 0.0, 0.0);
        }
        "platformer" => {
            ground(&mut d, DARK, SMOOTH);
            spawn(&mut d, 0.0, 0.0, 0.0);
            for i in 0..10 {
                let f = i as f32;
                let x = if i % 2 == 0 { -8.0 } else { 8.0 };
                let color = if i % 3 == 0 { TEAL } else { PURPLE };
                d.add_part("Platform", [x, 3.0 + f * 3.0, -14.0 - f * 10.0], [10.0, 2.0, 8.0], color, SMOOTH);
            }
        }
        "lasertag" => {
            ground(&mut d, GREY, SMOOTH);
            for (z, c) in [(-56.0, RED), (56.0, BLUE)] {
                d.add_spawn([0.0, 0.5, z], [12.0, 1.0, 12.0], c);
                d.add_part("Banner", [0.0, 6.0, z + z / 8.0], [24.0, 12.0, 2.0], c, SMOOTH);
            }
            for x in [-30.0, 0.0, 30.0] {
                for z in [-24.0, 0.0, 24.0] {
                    d.add_part("Cover", [x, 3.0, z], [10.0, 6.0, 3.0], WHITE, METAL);
                }
            }
            for x in [-48.0, 48.0] {
                d.add_part("Wall", [x, 6.0, 0.0], [2.0, 12.0, 128.0], [0.85, 0.70, 0.12], SMOOTH);
            }
        }
        "obby" => {
            spawn(&mut d, 0.0, 0.0, 0.0);
            for i in 0..12 {
                let f = i as f32;
                let color = if i % 2 == 0 { PURPLE } else { LIGHT };
                d.add_part("Step", [0.0, f * 1.5, -14.0 - f * 9.0], [8.0, 1.0, 5.0], color, STUDDED);
            }
            d.add_part("Finish", [0.0, 18.0, -126.0], [16.0, 1.0, 16.0], GRASS, STUDDED);
        }
        "racing" => {
            ground(&mut d, GRASS, MATTE);
            for (x, z, w, l) in [(-48.0, 0.0, 20.0, 116.0), (48.0, 0.0, 20.0, 116.0), (0.0, -48.0, 76.0, 20.0), (0.0, 48.0, 76.0, 20.0)] {
                d.add_part("Road", [x, 0.1, z], [w, 0.2, l], DARK, MATTE);
            }
            for i in 0..10 {
                let color = if i % 2 == 0 { WHITE } else { DARK };
                d.add_part("FinishLine", [39.0 + i as f32 * 2.0, 0.3, 0.0], [2.0, 0.2, 2.0], color, SMOOTH);
            }
            d.add_part("CarBody", [52.0, 2.0, 12.0], [6.0, 2.0, 10.0], BLUE, METAL);
            for (x, z) in [(49.0, 9.0), (55.0, 9.0), (49.0, 15.0), (55.0, 15.0)] {
                d.add_part("Wheel", [x, 1.2, z], [1.0, 2.4, 2.4], DARK, MATTE);
            }
            d.add_spawn([48.0, 0.7, 28.0], [12.0, 1.0, 12.0], LIGHT);
        }
        "village" => {
            ground(&mut d, GRASS, MATTE);
            d.add_part("Path", [0.0, 0.1, 0.0], [10.0, 0.2, 120.0], SAND, MATTE);
            for (x, z) in [(-24.0, -24.0), (26.0, -10.0), (-28.0, 18.0), (24.0, 30.0)] {
                house(&mut d, x, z, WALL);
            }
            for (x, z) in [(-48.0, 0.0), (46.0, -36.0), (42.0, 8.0), (-14.0, -48.0), (-44.0, 40.0)] {
                tree(&mut d, x, z);
            }
            spawn(&mut d, 0.0, 0.0, 44.0);
        }
        "castle" => {
            ground(&mut d, GRASS, MATTE);
            d.add_part("Moat", [0.0, 0.1, 44.0], [120.0, 0.2, 16.0], WATER, SMOOTH);
            d.add_part("Bridge", [0.0, 0.6, 44.0], [12.0, 0.8, 18.0], WOOD, MATTE);
            for (x, z) in [(-32.0, -32.0), (32.0, -32.0), (-32.0, 32.0), (32.0, 32.0)] {
                d.add_part("Tower", [x, 16.0, z], [14.0, 32.0, 14.0], STONE, MATTE);
                for (dx, dz) in [(-5.0, -5.0), (5.0, -5.0), (-5.0, 5.0), (5.0, 5.0)] {
                    d.add_part("Battlement", [x + dx, 34.0, z + dz], [4.0, 4.0, 4.0], STONE, MATTE);
                }
            }
            d.add_part("BackWall", [0.0, 10.0, -32.0], [50.0, 20.0, 4.0], STONE, MATTE);
            d.add_part("LeftWall", [-32.0, 10.0, 0.0], [4.0, 20.0, 50.0], STONE, MATTE);
            d.add_part("RightWall", [32.0, 10.0, 0.0], [4.0, 20.0, 50.0], STONE, MATTE);
            for x in [-16.0, 16.0] {
                d.add_part("FrontWall", [x, 10.0, 32.0], [18.0, 20.0, 4.0], STONE, MATTE);
            }
            d.add_part("GateTop", [0.0, 17.0, 32.0], [14.0, 6.0, 4.0], STONE, MATTE);
            spawn(&mut d, 0.0, 0.0, 0.0);
        }
        "suburban" => {
            ground(&mut d, GRASS, MATTE);
            d.add_part("Road", [0.0, 0.1, 0.0], [256.0, 0.2, 24.0], DARK, MATTE);
            for i in -12..=12 {
                d.add_part("LaneMark", [i as f32 * 10.0, 0.25, 0.0], [5.0, 0.1, 0.6], [0.95, 0.80, 0.20], SMOOTH);
            }
            for (i, x) in [-48.0, -8.0, 34.0].into_iter().enumerate() {
                let wall = [WALL, WHITE, [0.55, 0.68, 0.80]][i];
                house(&mut d, x, -30.0, wall);
                tree(&mut d, x + 16.0, -22.0);
            }
            d.add_part("Car", [14.0, 3.0, 6.0], [12.0, 4.0, 6.0], WHITE, METAL);
            spawn(&mut d, 0.0, 0.0, 30.0);
        }
        "island" => {
            d.add_part("Sea", [0.0, -3.0, 0.0], [256.0, 2.0, 256.0], WATER, SMOOTH);
            d.add_part("Beach", [0.0, -1.0, 0.0], [72.0, 4.0, 64.0], SAND, MATTE);
            d.add_part("Hill", [-12.0, 3.0, -8.0], [32.0, 4.0, 28.0], GRASS, MATTE);
            d.add_part("Peak", [-14.0, 7.0, -10.0], [18.0, 4.0, 16.0], STONE, MATTE);
            tree(&mut d, 20.0, -16.0);
            tree(&mut d, 24.0, 14.0);
            d.add_part("Hull", [62.0, 1.0, 10.0], [14.0, 6.0, 40.0], WOOD, MATTE);
            d.add_part("Mast", [62.0, 18.0, 10.0], [1.5, 28.0, 1.5], WOOD, MATTE);
            d.add_part("Sail", [62.0, 20.0, 11.0], [18.0, 16.0, 0.4], WHITE, MATTE);
            spawn(&mut d, 4.0, 1.0, 16.0);
        }
        "starting" => {
            ground(&mut d, GRASS, MATTE);
            house(&mut d, 0.0, -20.0, WOOD);
            for i in -6..=6 {
                d.add_part("FencePost", [i as f32 * 4.0, 2.0, 8.0], [1.0, 4.0, 1.0], WOOD, MATTE);
            }
            d.add_part("FenceRail", [0.0, 3.0, 8.0], [49.0, 0.6, 0.4], WOOD, MATTE);
            tree(&mut d, -26.0, -12.0);
            tree(&mut d, 28.0, -28.0);
            spawn(&mut d, 0.0, 0.0, 24.0);
        }
        _ => {
            ground(&mut d, GREY, SMOOTH);
            spawn(&mut d, 0.0, 0.0, 0.0);
        }
    }
    d.title = id.to_string();
    d
}
