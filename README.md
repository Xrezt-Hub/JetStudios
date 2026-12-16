# JetStudios

A clean-room, native Android 3D creation studio and Luau / `.rbxl` workspace built with **Kotlin Jetpack Compose (Material 3)** + **Rust JNI** (`wgpu`, `rbx_dom_weak`, `rbx_binary`, `rbx_xml`) and a **Cloudflare Workers MCP + ForgeGUI OAuth 2.1** relay.

## Architecture

| Module | Stack | Responsibility |
| :--- | :--- | :--- |
| `app/` | Kotlin DSL, Jetpack Compose, Material 3, MVVM | Obsidian dark landscape workspace (Explorer, Properties, Output, Virtual Joystick, SAF `.rbxl`/`.rbxlx` file picker, `SurfaceView` viewport host) |
| `rust-core/` | Rust `cdylib` + JNI, `wgpu`, `glam`, `rbx_dom_weak`, `rbx_binary`, `rbx_xml` | Hardware-accelerated Vulkan 1.1+ / GLES 3 3D viewport, clean-room WGSL shaders, `.rbxl`/`.rbxlx` place loader & saver, scene graph bridge |
| `mcp-relay/` | Cloudflare Workers, TypeScript, KV (`TUNNELS`) | Unified MCP relay with per-user MCP OAuth 2.1 ForgeGUI account linking |

## License Hygiene

Every third-party Rust dependency is strictly permissive (**MIT / Apache-2.0 / BSD / ISC / Zlib**), enforced from commit #1 by [`deny.toml`](deny.toml). Zero GPL/LGPL/AGPL code and zero third-party proprietary assets are included.

## Roadmap

- **Phase 1 (Current):** Bootable Android Compose + Rust `wgpu` viewport (Baseplate + sky + grid + touch orbit/pinch/joystick), `.rbxl`/`.rbxlx` open & save, Explorer/Properties/Output panels, Cloudflare Workers MCP + ForgeGUI OAuth relay.
- **Phase 2:** 3D Move/Scale/Rotate gizmos, Undo/Redo history, Luau Script Editor, and live local Android MCP server wired into `mcp-relay/`.
- **Phase 3:** Embedded Luau VM (`mlua`) + `rapier3d` physics stepping and Playtest character controller.
- **Phase 4:** 2D `ScreenGui` editor, `.glb`/`.obj` 3D importer, and keyframe animation timeline.
