# JetStudios: AI Handoff / Feature Status

Repo: Xrezt-Hub/JetStudios
Stack: Rust core (wgpu renderer, mlua/Luau) in `rust-core/`, Kotlin + Jetpack Compose app in `app/`

## Added on `feature/studio-upgrades` (confirm on a device before calling finished)
- Home screen: template cards with categories, search, open from file, recent files
- 12 original templates generated in `rust-core/src/templates.rs`
- One compact header row with menus and tabs, plus a collapsible ribbon
- Header Select/Move/Scale/Rotate drive the gizmo
- Explorer with original line icons, expand/collapse, search
- Docked or floating Explorer and Properties drawers
- Materials (Smooth, Studded, Metallic, Matte) and RGB/Hex colour
- Delete, duplicate, tap-to-select, undo/redo for insert/delete/duplicate
- Readout while dragging, editable snap steps, view shortcuts, status bar
- Script tabs, syntax highlighting, scripts saved into the place
- Sandboxed Luau (`print`/`warn`, 2 s limit, 32 MB). No Roblox API.

## Not added
- Roblox API in scripts (`game`, `workspace`, `Instance`, events)
- Play mode, physics, terrain voxels, meshes, textures
- Toolbox, Assets, Avatar/UI/Plugins tabs, Group and Lock
- Open by place ID or URL, sign in
- Template thumbnails are drawings, not renders of the place

## Material mapping
Smooth = SmoothPlastic, Studded = Plastic, Metallic = Metal, Matte = Fabric

## Rules for any AI editing this repo
- Give the full edited file, not snippets.
- Work on a feature branch, not main.
- Update this file when a feature is finished.
