import {
  CORS_HEADERS,
  type Env,
  TTL_SECONDS,
  type TunnelRecord,
  checkStorageHealth,
  deleteTunnel,
  getStorageBackend,
  getTunnel,
  invalidateCachedTunnel,
  isUsingKv,
  jsonResponse,
  saveTunnel,
  validateKey,
  validateTunnelUrl,
} from "./store";
import {
  callForgeTool,
  forgeEnabled,
  getForgeUrl,
  isForgeToolName,
  listForgeTools,
  mergeToolsIntoBody,
} from "./forge";
import {
  OAUTH_ACCESS_PREFIX,
  handleAuthServerMetadata,
  handleOAuthAuthorize,
  handleOAuthRegister,
  handleOAuthToken,
  handleProtectedResourceMetadata,
  unauthorizedMcpResponse,
  verifyOAuthRequest,
} from "./oauth";

const UPSTREAM_TIMEOUT_MS = 55_000;

const INDEX_HTML = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>JetStudios + ForgeGUI MCP Relay</title>
  <style>
    body { font-family: system-ui, -apple-system, sans-serif; background: #0f1117; color: #e6edf3; display: grid; place-items: center; min-height: 100vh; margin: 0; }
    .card { max-width: 480px; padding: 28px; border-radius: 14px; background: #161b22; border: 1px solid #30363d; }
    .pill { display: inline-block; padding: 3px 10px; border-radius: 999px; font-size: 12px; font-weight: 600; background: #133929; color: #48c774; margin-bottom: 12px; }
    h1 { margin: 0 0 8px; font-size: 20px; }
    p { margin: 0 0 12px; color: #9aa4b2; line-height: 1.5; font-size: 14px; }
    code { background: #0d1117; padding: 2px 6px; border-radius: 6px; font-size: 12px; color: #79c0ff; }
  </style>
</head>
<body>
  <div class="card">
    <span class="pill">CLOUDFLARE WORKERS · OAUTH READY</span>
    <h1>JetStudios + ForgeGUI MCP Relay</h1>
    <p>Unified HTTPS relay for connecting Claude to JetStudios Android with per-user ForgeGUI account linking via MCP OAuth 2.1.</p>
    <p>Claude MCP URL: <code>/api/mcp/&lt;your-connect-code&gt;</code></p>
  </div>
</body>
</html>`;

function isGatewayError(status: number): boolean {
  return status === 502 || status === 503 || status === 504;
}

function extractJsonRpcId(rawText?: string): string | number | null {
  if (!rawText) return null;
  try {
    const parsed = JSON.parse(rawText) as { id?: unknown };
    if (typeof parsed?.id === "string" || typeof parsed?.id === "number") {
      return parsed.id;
    }
  } catch {
    // ignore
  }
  return null;
}

function parseRpcRequest(
  rawText?: string
): { id?: string | number | null; method?: string; params?: Record<string, unknown> } | null {
  if (!rawText) return null;
  try {
    const parsed = JSON.parse(rawText) as {
      id?: unknown;
      method?: unknown;
      params?: unknown;
    };
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) return null;
    const id =
      typeof parsed.id === "string" || typeof parsed.id === "number"
        ? parsed.id
        : undefined;
    return {
      id,
      method: typeof parsed.method === "string" ? parsed.method : undefined,
      params:
        parsed.params && typeof parsed.params === "object"
          ? (parsed.params as Record<string, unknown>)
          : undefined,
    };
  } catch {
    return null;
  }
}

async function handleOfflineMcpFallback(
  request: Request,
  env: Env,
  key: string,
  userForgeToken: string | null,
  rpcReq: { id?: string | number | null; method?: string; params?: Record<string, unknown> } | null,
  rpcId: string | number | null,
  offlineReason: string
): Promise<Response> {
  if (request.method === "DELETE") {
    return new Response(null, { status: 204, headers: CORS_HEADERS });
  }
  if (request.method === "GET") {
    return jsonResponse(
      {
        jsonrpc: "2.0",
        id: null,
        error: { code: -32000, message: "SSE stream unavailable while JetStudios is offline." },
      },
      405,
      { Allow: "POST, DELETE, OPTIONS" }
    );
  }

  const method = rpcReq?.method;
  if (method && method.startsWith("notifications/")) {
    return new Response(null, { status: 202, headers: CORS_HEADERS });
  }

  if (method === "initialize") {
    const requestedVersion =
      typeof rpcReq?.params?.protocolVersion === "string"
        ? rpcReq.params.protocolVersion
        : "2025-03-26";
    return jsonResponse(
      {
        jsonrpc: "2.0",
        id: rpcId,
        result: {
          protocolVersion: requestedVersion,
          capabilities: { tools: { listChanged: true } },
          serverInfo: { name: "jetstudios-forgegui-relay", version: "2.1.0" },
          instructions: forgeEnabled(env, userForgeToken)
            ? "JetStudios Android is offline. Your linked ForgeGUI tools (forge_*) are available now."
            : "JetStudios Android is offline. Open JetStudios and toggle MCP ON to use Studio tools.",
        },
      },
      200,
      {
        "Mcp-Session-Id": `offline-${key.slice(0, 16)}`,
        "MCP-Protocol-Version": requestedVersion,
      }
    );
  }

  if (method === "ping") {
    return jsonResponse({ jsonrpc: "2.0", id: rpcId, result: {} }, 200);
  }

  if (method === "tools/list") {
    const forgeTools = forgeEnabled(env, userForgeToken)
      ? await listForgeTools(env, userForgeToken)
      : [];
    return jsonResponse({ jsonrpc: "2.0", id: rpcId, result: { tools: forgeTools } }, 200);
  }

  if (method === "resources/list") {
    return jsonResponse({ jsonrpc: "2.0", id: rpcId, result: { resources: [] } }, 200);
  }

  if (method === "prompts/list") {
    return jsonResponse({ jsonrpc: "2.0", id: rpcId, result: { prompts: [] } }, 200);
  }

  if (method === "tools/call") {
    return jsonResponse(
      {
        jsonrpc: "2.0",
        id: rpcId,
        result: { isError: true, content: [{ type: "text", text: offlineReason }] },
      },
      200
    );
  }

  return jsonResponse({ jsonrpc: "2.0", id: rpcId, error: { code: -32001, message: offlineReason } }, 503);
}

async function handleHealth(request: Request, env: Env): Promise<Response> {
  if (request.method !== "GET" && request.method !== "HEAD") {
    return jsonResponse({ ok: false, error: "Method not allowed. Use GET." }, 405);
  }
  const url = new URL(request.url);
  const probe = url.searchParams.get("probe") === "1" || url.searchParams.get("probe") === "true";
  const storage = getStorageBackend(env);

  if (!probe) {
    return jsonResponse({
      ok: true,
      runtime: "cloudflare-workers",
      oauthEnabled: true,
      storage,
      kvConfigured: isUsingKv(env),
      forgeUrl: getForgeUrl(env),
      forgeGlobalTokenConfigured: Boolean(env.FORGE_MCP_TOKEN?.trim()),
    });
  }

  const health = await checkStorageHealth(env);
  return jsonResponse(
    {
      ok: health.ok,
      runtime: "cloudflare-workers",
      oauthEnabled: true,
      storage: health.backend,
      kvConfigured: isUsingKv(env),
      forgeUrl: getForgeUrl(env),
      forgeGlobalTokenConfigured: Boolean(env.FORGE_MCP_TOKEN?.trim()),
      ...(health.error ? { error: health.error } : {}),
    },
    health.ok ? 200 : 503
  );
}

async function handleRegister(request: Request, env: Env): Promise<Response> {
  const url = new URL(request.url);
  const baseUrl = url.origin;

  if (request.method === "POST") {
    let body: { key?: unknown; tunnelUrl?: unknown; token?: unknown } = {};
    try {
      body = (await request.json()) as typeof body;
    } catch {
      body = {};
    }

    const keyCheck = validateKey(body.key);
    if (!keyCheck.ok) return jsonResponse({ ok: false, error: keyCheck.error }, 400);

    const urlCheck = validateTunnelUrl(body.tunnelUrl);
    if (!urlCheck.ok) return jsonResponse({ ok: false, error: urlCheck.error }, 400);

    let token: string | undefined;
    if (typeof body.token === "string" && body.token.trim().length > 0) {
      if (body.token.trim().length > 512) {
        return jsonResponse({ ok: false, error: "token must be <= 512 characters." }, 400);
      }
      token = body.token.trim();
    }

    await saveTunnel(env, keyCheck.key, {
      tunnelUrl: urlCheck.tunnelUrl,
      token,
      updatedAt: Date.now(),
    });

    return jsonResponse({
      ok: true,
      permanentMcpUrl: `${baseUrl}/api/mcp/${keyCheck.key}`,
      storage: getStorageBackend(env),
      ttlSeconds: TTL_SECONDS,
    });
  }

  if (request.method === "DELETE") {
    let body: { key?: unknown } = {};
    try {
      body = (await request.json()) as typeof body;
    } catch {
      body = {};
    }
    const rawKey = body.key ?? url.searchParams.get("key") ?? undefined;
    const keyCheck = validateKey(rawKey);
    if (!keyCheck.ok) return jsonResponse({ ok: false, error: keyCheck.error }, 400);

    const deleted = await deleteTunnel(env, keyCheck.key);
    return jsonResponse({ ok: true, deleted });
  }

  return jsonResponse({ ok: false, error: "Method not allowed. Use POST or DELETE." }, 405);
}

function buildUpstreamHeaders(request: Request, record: TunnelRecord): Headers {
  const upstreamHeaders = new Headers();
  upstreamHeaders.set("bypass-tunnel-reminder", "true");

  const forwardHeaderNames = [
    "content-type",
    "accept",
    "mcp-session-id",
    "last-event-id",
    "mcp-protocol-version",
  ] as const;

  for (const name of forwardHeaderNames) {
    const val = request.headers.get(name);
    if (val) {
      if (name === "mcp-session-id" && val.startsWith("offline-")) continue;
      upstreamHeaders.set(name, val);
    }
  }

  const incomingAuth = request.headers.get("authorization");
  const isRelayOAuth =
    incomingAuth !== null &&
    incomingAuth.toLowerCase().startsWith(`bearer ${OAUTH_ACCESS_PREFIX}`);

  if (incomingAuth && !isRelayOAuth) {
    upstreamHeaders.set("authorization", incomingAuth);
  } else if (record.token) {
    upstreamHeaders.set("authorization", `Bearer ${record.token}`);
  }

  return upstreamHeaders;
}

async function handleMcpProxy(request: Request, env: Env, rawKey: string): Promise<Response> {
  if (request.method !== "POST" && request.method !== "GET" && request.method !== "DELETE") {
    return jsonResponse(
      { jsonrpc: "2.0", id: null, error: { code: -32600, message: "Method not allowed." } },
      405
    );
  }

  const keyCheck = validateKey(rawKey);
  if (!keyCheck.ok) {
    return jsonResponse(
      { jsonrpc: "2.0", id: null, error: { code: -32602, message: `Invalid MCP key: ${keyCheck.error}` } },
      400
    );
  }

  const oauthSession = await verifyOAuthRequest(request, env);
  if (!oauthSession) return unauthorizedMcpResponse(request);
  const userForgeToken = oauthSession.forgeToken;

  const hasBody = request.method !== "GET";
  const rawBodyText = hasBody ? await request.text() : undefined;
  const rpcId = extractJsonRpcId(rawBodyText);
  const rpcReq = request.method === "POST" ? parseRpcRequest(rawBodyText) : null;

  const forgeToolName = rpcReq?.params?.name;
  if (
    forgeEnabled(env, userForgeToken) &&
    rpcReq?.method === "tools/call" &&
    isForgeToolName(forgeToolName)
  ) {
    try {
      const result = await callForgeTool(env, forgeToolName, rpcReq.params?.arguments, userForgeToken);
      return jsonResponse({ jsonrpc: "2.0", id: rpcId, result }, 200);
    } catch (err) {
      const detail = err instanceof Error ? err.message : "ForgeGUI call failed.";
      return jsonResponse(
        {
          jsonrpc: "2.0",
          id: rpcId,
          result: { isError: true, content: [{ type: "text", text: `ForgeGUI error: ${detail}` }] },
        },
        200
      );
    }
  }

  const shouldMergeForgeTools =
    forgeEnabled(env, userForgeToken) && rpcReq?.method === "tools/list";

  let record = await getTunnel(env, keyCheck.key);
  if (!record) {
    return handleOfflineMcpFallback(
      request,
      env,
      keyCheck.key,
      userForgeToken,
      rpcReq,
      rpcId,
      "JetStudios is offline. Open JetStudios on Android and toggle MCP ON to use Studio tools."
    );
  }

  const controller = new AbortController();
  const timeoutHandle = setTimeout(() => controller.abort(), UPSTREAM_TIMEOUT_MS);

  const callUpstream = (rec: TunnelRecord): Promise<Response> =>
    fetch(rec.tunnelUrl, {
      method: request.method,
      headers: buildUpstreamHeaders(request, rec),
      body: rawBodyText,
      redirect: "follow",
      signal: controller.signal,
    });

  try {
    let upstream: Response | null = null;
    try {
      upstream = await callUpstream(record);
    } catch {
      upstream = null;
    }

    if ((!upstream || isGatewayError(upstream.status)) && !controller.signal.aborted) {
      invalidateCachedTunnel(keyCheck.key);
      const freshRecord = await getTunnel(env, keyCheck.key, { bypassCache: true }).catch(() => null);
      if (freshRecord && (freshRecord.tunnelUrl !== record.tunnelUrl || freshRecord.token !== record.token)) {
        if (upstream?.body) upstream.body.cancel().catch(() => undefined);
        record = freshRecord;
        upstream = await callUpstream(record);
      }
    }

    if (!upstream) {
      return handleOfflineMcpFallback(
        request,
        env,
        keyCheck.key,
        userForgeToken,
        rpcReq,
        rpcId,
        "Could not reach your JetStudios device. Toggle MCP OFF and ON to refresh the tunnel."
      );
    }

    const outHeaders = new Headers(CORS_HEADERS);
    for (const h of ["content-type", "mcp-session-id", "mcp-protocol-version", "allow"] as const) {
      const val = upstream.headers.get(h);
      if (val) outHeaders.set(h, val);
    }

    const contentType = upstream.headers.get("content-type") ?? "";
    if (shouldMergeForgeTools && upstream.ok && upstream.body) {
      const originalText = await upstream.text();
      const forgeTools = await listForgeTools(env, userForgeToken);
      const merged = mergeToolsIntoBody(originalText, contentType, forgeTools) ?? originalText;
      return new Response(merged, { status: upstream.status, headers: outHeaders });
    }

    return new Response(upstream.body, { status: upstream.status, headers: outHeaders });
  } catch (err) {
    const detail = err instanceof Error ? err.message : "Upstream tunnel unreachable.";
    return handleOfflineMcpFallback(
      request,
      env,
      keyCheck.key,
      userForgeToken,
      rpcReq,
      rpcId,
      `Could not reach JetStudios (${detail}).`
    );
  } finally {
    clearTimeout(timeoutHandle);
  }
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    const url = new URL(request.url);
    const pathname = url.pathname.replace(/\/+$/, "") || "/";

    if (pathname === "/") {
      return new Response(INDEX_HTML, {
        status: 200,
        headers: { ...CORS_HEADERS, "Content-Type": "text/html; charset=utf-8" },
      });
    }

    if (
      pathname === "/.well-known/oauth-protected-resource" ||
      pathname.startsWith("/.well-known/oauth-protected-resource/")
    ) {
      return handleProtectedResourceMetadata(request);
    }

    if (
      pathname === "/.well-known/oauth-authorization-server" ||
      pathname === "/.well-known/openid-configuration"
    ) {
      return handleAuthServerMetadata(request);
    }

    if (pathname === "/oauth/register") return handleOAuthRegister(request, env);
    if (pathname === "/oauth/authorize") return handleOAuthAuthorize(request, env);
    if (pathname === "/oauth/token") return handleOAuthToken(request, env);
    if (pathname === "/api/health") return handleHealth(request, env);
    if (pathname === "/api/register") return handleRegister(request, env);

    const mcpMatch = pathname.match(/^\/(?:api\/)?mcp\/([^/]+)$/);
    if (mcpMatch) {
      return handleMcpProxy(request, env, decodeURIComponent(mcpMatch[1]));
    }

    return jsonResponse({ ok: false, error: `Not found: ${pathname}` }, 404);
  },
};
