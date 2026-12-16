# JetStudios: AI Handoff / Feature Status

Repo: Xrezt-Hub/JetStudios
Stack: Rust core (wgpu renderer) in `rust-core/`, Kotlin + Jetpack Compose app in `app/`
Checked against: default branch, commit 81c92e7

## Planned upgrades: NOT YET ADDED

### 1. Ground grid, axes, selection wireframe
Files: rust-core/src/renderer.rs, rust-core/src/shaders/viewport.wgsl
- renderer.rs has one pipeline that draws instanced unit cubes. No line pipeline, grid or axes.
- viewport.wgsl only has a faint stud pattern on top faces and a 22% blue tint when selected. No outline.

### 2. Interactive 3D gizmos + undo/redo
Files: rust-core/src/renderer.rs, rust-core/src/lib.rs, app/src/main/java/com/jetstudios/app/ui/StudioViewModel.kt
- No gizmo handles and no touch-picking or dragging in the viewport.
- StudioViewModel.updateSelected() applies edits directly. No history stack.

### 3. Color picker + material presets
File: app/src/main/java/com/jetstudios/app/ui/StudioWorkspaceScreen.kt
- PropertiesPanel has Name, Position, Size and Anchored only.
- Color exists in PartInspectorDto.color but is passed back unchanged. No UI to edit it.
- No material field anywhere (Smooth, Studded, Metallic, Matte are missing).

### 4. Luau script editor + output filters
Files: app/src/main/java/com/jetstudios/app/ui/ (new files), StudioWorkspaceScreen.kt
- No script editor.
- Output console is a plain list of strings with a line count. No Info/Warn/Error levels or filter chips.

### 5. Splash screen + collapsible/resizable panels
Files: app/src/main/java/com/jetstudios/app/MainActivity.kt, StudioWorkspaceScreen.kt
- MainActivity goes straight to the workspace. No splash.
- Explorer and Properties panels can be toggled from the header. Fixed widths (215dp and 245dp), not resizable or collapsible to an edge.

## Already working
- Instanced cube rendering, camera orbit and move, virtual joystick
- Explorer tree, part insert, property editing (name, position, size, anchored)
- Open and save of .rbxl and .rbxlx files
- Header with logo and GPU status

## Suggested order
1 -> 2 -> 3 -> 4 -> 5 (gizmos and selection outline build on the line pipeline from #1)

## Rules for any AI editing this repo
- Give the full edited file, not snippets.
- Work on a feature branch, not main.
- Update this file when a feature is finished.
