# JetStudios + ForgeGUI MCP Relay (Cloudflare Workers)

Unified **Cloudflare Workers** MCP relay for **JetStudios Android** + **ForgeGUI MCP** with **per-user MCP OAuth 2.1 login** so every user links their own ForgeGUI account and uses their own credits through a single Claude MCP URL.

## Endpoints
- `GET /` — Relay status page
- `GET /api/health?probe=1` — Live KV & OAuth health check
- `POST / DELETE /api/register` — Register/unregister device tunnel
- `POST / GET / DELETE /api/mcp/:connectCode` — OAuth-protected unified MCP proxy
- `GET /.well-known/oauth-protected-resource` (and `/*`)
- `GET /.well-known/oauth-authorization-server`
- `POST /oauth/register`
- `GET / POST /oauth/authorize`
- `POST /oauth/token`
