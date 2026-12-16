export interface KVNamespaceLike {
  get(key: string): Promise<string | null>;
  put(key: string, value: string, options?: { expirationTtl?: number }): Promise<void>;
  delete(key: string): Promise<void>;
}

export interface Env {
  TUNNELS?: KVNamespaceLike;
  FORGE_MCP_URL?: string;
  FORGE_MCP_TOKEN?: string;
}

export interface TunnelRecord {
  tunnelUrl: string;
  token?: string;
  updatedAt: number;
}

export type StorageBackend = "kv" | "memory";

export const TTL_SECONDS = 86_400; // 24 hours
const KEY_PREFIX = "jetstudios:mcp:";
const KEY_REGEX = /^[A-Za-z0-9_-]{32,128}$/;
const WARM_CACHE_TTL_MS = 45_000;
const WARM_CACHE_MAX_ENTRIES = 2_000;

interface CachedTunnel {
  record: TunnelRecord;
  cachedAt: number;
}

interface MemoryKvEntry {
  value: string;
  expiresAt: number | null;
}

const memoryStore = new Map<string, TunnelRecord>();
const memoryKvStore = new Map<string, MemoryKvEntry>();
const readCache = new Map<string, CachedTunnel>();

export const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, DELETE, OPTIONS",
  "Access-Control-Allow-Headers":
    "Content-Type, Authorization, Accept, Mcp-Session-Id, Last-Event-ID, MCP-Protocol-Version",
  "Access-Control-Expose-Headers":
    "Mcp-Session-Id, Content-Type, MCP-Protocol-Version, WWW-Authenticate",
};

export function jsonResponse(
  body: unknown,
  status = 200,
  extraHeaders?: Record<string, string>
): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      ...CORS_HEADERS,
      "Content-Type": "application/json; charset=utf-8",
      ...extraHeaders,
    },
  });
}

export async function kvPutJson(
  env: Env,
  key: string,
  value: unknown,
  ttlSeconds?: number
): Promise<void> {
  const serialized = JSON.stringify(value);
  if (env.TUNNELS) {
    await env.TUNNELS.put(
      key,
      serialized,
      ttlSeconds ? { expirationTtl: Math.max(60, Math.trunc(ttlSeconds)) } : undefined
    );
    return;
  }
  memoryKvStore.set(key, {
    value: serialized,
    expiresAt: ttlSeconds ? Date.now() + ttlSeconds * 1000 : null,
  });
}

export async function kvGetJson<T>(env: Env, key: string): Promise<T | null> {
  if (env.TUNNELS) {
    const raw = await env.TUNNELS.get(key);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as T;
    } catch {
      return null;
    }
  }
  const entry = memoryKvStore.get(key);
  if (!entry) return null;
  if (entry.expiresAt !== null && Date.now() > entry.expiresAt) {
    memoryKvStore.delete(key);
    return null;
  }
  try {
    return JSON.parse(entry.value) as T;
  } catch {
    return null;
  }
}

export async function kvDelete(env: Env, key: string): Promise<void> {
  if (env.TUNNELS) {
    await env.TUNNELS.delete(key);
    return;
  }
  memoryKvStore.delete(key);
}

function isRecordExpired(record: TunnelRecord, now = Date.now()): boolean {
  return now - record.updatedAt > TTL_SECONDS * 1000;
}

function getCachedTunnel(key: string): TunnelRecord | null {
  const entry = readCache.get(key);
  if (!entry) return null;
  const now = Date.now();
  if (now - entry.cachedAt > WARM_CACHE_TTL_MS || isRecordExpired(entry.record, now)) {
    readCache.delete(key);
    return null;
  }
  return entry.record;
}

function setCachedTunnel(key: string, record: TunnelRecord): void {
  if (readCache.size >= WARM_CACHE_MAX_ENTRIES) {
    const oldestKey = readCache.keys().next().value;
    if (oldestKey !== undefined) {
      readCache.delete(oldestKey);
    }
  }
  readCache.set(key, { record, cachedAt: Date.now() });
}

export function invalidateCachedTunnel(key: string): void {
  readCache.delete(key);
}

export function isUsingKv(env: Env): boolean {
  return Boolean(env.TUNNELS);
}

export function getStorageBackend(env: Env): StorageBackend {
  return env.TUNNELS ? "kv" : "memory";
}

export async function checkStorageHealth(env: Env): Promise<{
  backend: StorageBackend;
  ok: boolean;
  error?: string;
}> {
  const backend = getStorageBackend(env);
  try {
    if (backend === "kv" && env.TUNNELS) {
      await env.TUNNELS.get("__health_probe__");
    }
    return { backend, ok: true };
  } catch (err) {
    return {
      backend,
      ok: false,
      error: err instanceof Error ? err.message : "Unknown storage error",
    };
  }
}

export function validateKey(
  key: unknown
): { ok: true; key: string } | { ok: false; error: string } {
  if (typeof key !== "string") {
    return { ok: false, error: "key must be a string." };
  }
  const trimmed = key.trim();
  if (!KEY_REGEX.test(trimmed)) {
    return {
      ok: false,
      error: "key must be 32-128 URL-safe characters (letters, digits, '_' or '-').",
    };
  }
  return { ok: true, key: trimmed };
}

function isPrivateOrReservedIpv4(octets: number[]): boolean {
  const [a, b] = octets;
  if (a === 0 || a === 10 || a === 127 || a >= 224) return true;
  if (a === 100 && b >= 64 && b <= 127) return true;
  if (a === 169 && b === 254) return true;
  if (a === 172 && b >= 16 && b <= 31) return true;
  if (a === 192 && b === 168) return true;
  if (a === 198 && (b === 18 || b === 19)) return true;
  return false;
}

function isBlockedHost(hostname: string): boolean {
  const normalized = hostname.toLowerCase().replace(/\.$/, "");
  if (!normalized) return true;
  if (
    normalized === "localhost" ||
    normalized.endsWith(".localhost") ||
    normalized.endsWith(".local") ||
    normalized.endsWith(".internal")
  ) {
    return true;
  }
  const ipv4Match = normalized.match(/^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/);
  if (ipv4Match) {
    const octets = ipv4Match.slice(1).map((part) => Number(part));
    if (octets.some((n) => n < 0 || n > 255)) return true;
    return isPrivateOrReservedIpv4(octets);
  }
  if (/^(0x[0-9a-f]+|\d+)$/i.test(normalized) || !normalized.includes(".")) {
    return true;
  }
  return false;
}

export function validateTunnelUrl(
  rawUrl: unknown
): { ok: true; tunnelUrl: string } | { ok: false; error: string } {
  if (typeof rawUrl !== "string") {
    return { ok: false, error: "tunnelUrl must be a string." };
  }
  const trimmed = rawUrl.trim();
  if (!trimmed || trimmed.length > 2048) {
    return { ok: false, error: "tunnelUrl must be a non-empty HTTPS URL." };
  }
  let parsed: URL;
  try {
    parsed = new URL(trimmed);
  } catch {
    return { ok: false, error: "tunnelUrl is not a valid URL." };
  }
  if (parsed.protocol !== "https:") {
    return { ok: false, error: "tunnelUrl must use the https:// protocol." };
  }
  if (parsed.username || parsed.password) {
    return { ok: false, error: "tunnelUrl must not include embedded credentials." };
  }
  if (isBlockedHost(parsed.hostname)) {
    return {
      ok: false,
      error: "tunnelUrl cannot target localhost, private, or internal addresses.",
    };
  }
  return { ok: true, tunnelUrl: parsed.toString() };
}

export async function saveTunnel(
  env: Env,
  key: string,
  record: TunnelRecord
): Promise<void> {
  if (env.TUNNELS) {
    await env.TUNNELS.put(`${KEY_PREFIX}${key}`, JSON.stringify(record), {
      expirationTtl: TTL_SECONDS,
    });
    setCachedTunnel(key, record);
    return;
  }
  memoryStore.set(key, record);
}

export async function getTunnel(
  env: Env,
  key: string,
  opts?: { bypassCache?: boolean }
): Promise<TunnelRecord | null> {
  const bypassCache = opts?.bypassCache ?? false;
  if (env.TUNNELS) {
    if (!bypassCache) {
      const cached = getCachedTunnel(key);
      if (cached) return cached;
    }
    const raw = await env.TUNNELS.get(`${KEY_PREFIX}${key}`);
    if (!raw) return null;
    try {
      const parsed = JSON.parse(raw) as TunnelRecord;
      if (typeof parsed?.tunnelUrl === "string" && !isRecordExpired(parsed)) {
        setCachedTunnel(key, parsed);
        return parsed;
      }
      return null;
    } catch {
      return null;
    }
  }
  const record = memoryStore.get(key);
  if (!record) return null;
  if (isRecordExpired(record)) {
    memoryStore.delete(key);
    return null;
  }
  return record;
}

export async function deleteTunnel(env: Env, key: string): Promise<boolean> {
  readCache.delete(key);
  if (env.TUNNELS) {
    await env.TUNNELS.delete(`${KEY_PREFIX}${key}`);
    return true;
  }
  return memoryStore.delete(key);
}
