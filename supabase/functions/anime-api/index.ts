// Avyra Anime Streaming backend (Supabase cache & sync).
// Single endpoint, action-based, zero external imports:
// - Public catalog actions proxy & cache upstream anime API in public.avyra_anime_cache
// - Personal actions (bookmarks, watch history) persist per device_token in RLS-locked Postgres tables
// Deploy: supabase functions deploy anime-api (verify_jwt = false)

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, GET, OPTIONS",
};

const SB_URL = Deno.env.get("SUPABASE_URL") ?? "";
const SB_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
const ANIME_BASE = "https://www.sankavollerei.web.id/anime";
const MAX_BODY_BYTES = 64 * 1024;
const UPSTREAM_TIMEOUT_MS = 12_000;

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

function err(message: string, status = 400, code?: string): Response {
  return json({ ok: false, error: message, ...(code ? { code } : {}) }, status);
}

// --- PostgREST helpers -------------------------------------------------------

async function sb(path: string, init: RequestInit = {}): Promise<{ status: number; data: any }> {
  if (!SB_URL || !SB_KEY) return { status: 500, data: null };
  const headers: Record<string, string> = {
    apikey: SB_KEY,
    Authorization: `Bearer ${SB_KEY}`,
    "Content-Type": "application/json",
    Prefer: "return=representation",
    ...((init.headers as Record<string, string> | undefined) ?? {}),
  };
  const res = await fetch(`${SB_URL}/rest/v1/${path}`, { ...init, headers });
  const text = await res.text();
  let data: any = null;
  if (text) {
    try { data = JSON.parse(text); } catch { data = text; }
  }
  return { status: res.status, data };
}

function q(params: Record<string, string>): string {
  return new URLSearchParams(params).toString();
}

// --- Validation helpers ------------------------------------------------------

function safeSlug(raw: unknown): string | null {
  if (typeof raw !== "string") return null;
  const s = raw.trim();
  if (!s || s.length > 160) return null;
  if (!/^[a-zA-Z0-9._-]+$/.test(s)) return null;
  return s;
}

function safePage(raw: unknown): number {
  const n = Math.trunc(Number(raw) || 1);
  return Math.min(200, Math.max(1, n));
}

function safeToken(raw: unknown): string | null {
  if (typeof raw !== "string") return null;
  const t = raw.trim();
  if (t.length < 16 || t.length > 128) return null;
  return t;
}

function cleanText(raw: unknown, max: number): string {
  if (typeof raw !== "string") return "";
  return raw.trim().slice(0, max);
}

function safePoster(raw: unknown): string {
  const s = cleanText(raw, 500);
  return s.startsWith("https://") || s.startsWith("http://") ? s : "";
}

function safeInt(raw: unknown): number {
  const n = Math.trunc(Number(raw) || 0);
  return n < 0 ? 0 : Math.min(100_000, n);
}

// --- Upstream + Postgres Cache -----------------------------------------------

async function readCache(cacheKey: string): Promise<{ payload: any; ageMs: number } | null> {
  const res = await sb(`avyra_anime_cache?select=payload,fetched_at&${q({ cache_key: `eq.${cacheKey}` })}&limit=1`);
  if (res.status >= 400 || !Array.isArray(res.data) || !res.data[0]) return null;
  const row = res.data[0];
  const ageMs = Date.now() - Date.parse(row.fetched_at);
  return { payload: row.payload, ageMs: Number.isFinite(ageMs) ? ageMs : Number.MAX_SAFE_INTEGER };
}

async function writeCache(cacheKey: string, payload: any): Promise<void> {
  try {
    await sb("avyra_anime_cache?on_conflict=cache_key", {
      method: "POST",
      headers: { Prefer: "resolution=merge-duplicates,return=minimal" },
      body: JSON.stringify({
        cache_key: cacheKey,
        payload,
        fetched_at: new Date().toISOString(),
      }),
    });
  } catch {
    // Non-fatal cache write failure
  }
}

async function fetchUpstream(path: string): Promise<any> {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), UPSTREAM_TIMEOUT_MS);
  try {
    const res = await fetch(`${ANIME_BASE}${path}`, {
      signal: ctrl.signal,
      headers: {
        Accept: "application/json",
        "User-Agent": "Mozilla/5.0 (Linux; Android 14) AvyraAnime/1.0",
      },
    });
    if (!res.ok) throw new Error(`Upstream HTTP ${res.status}`);
    const body = await res.json();
    if (!body || (body.ok === false && body.status !== "success")) {
      throw new Error(String(body?.message ?? "Upstream returned error"));
    }
    return body;
  } finally {
    clearTimeout(timer);
  }
}

async function cachedUpstream(cacheKey: string, path: string, ttlMs: number): Promise<any> {
  const cached = await readCache(cacheKey);
  if (cached && cached.ageMs < ttlMs) {
    return { ...cached.payload, _cached: true };
  }
  try {
    const fresh = await fetchUpstream(path);
    const out = { ok: true, data: fresh.data ?? null, pagination: fresh.pagination ?? null };
    await writeCache(cacheKey, out);
    return { ...out, _cached: false };
  } catch (e) {
    if (cached) {
      return { ...cached.payload, _cached: true, _stale: true };
    }
    throw e;
  }
}

// --- Action Handler ----------------------------------------------------------

async function handle(action: string, body: Record<string, unknown>): Promise<Response> {
  // -------- Catalog --------
  if (action === "home") {
    const out = await cachedUpstream("home:v1", "/home", 5 * 60_000);
    return json(out);
  }

  if (action === "ongoing") {
    const page = safePage(body.page);
    const out = await cachedUpstream(`ongoing:${page}`, `/ongoing-anime?page=${page}`, 5 * 60_000);
    return json(out);
  }

  if (action === "completed") {
    const page = safePage(body.page);
    const out = await cachedUpstream(`completed:${page}`, `/complete-anime?page=${page}`, 10 * 60_000);
    return json(out);
  }

  if (action === "schedule") {
    const out = await cachedUpstream("schedule:v1", "/schedule", 30 * 60_000);
    return json(out);
  }

  if (action === "genres") {
    const out = await cachedUpstream("genres:v1", "/genre", 6 * 60 * 60_000);
    return json(out);
  }

  if (action === "genre") {
    const genreId = safeSlug(body.genre_id);
    if (!genreId) return err("Invalid genre_id", 400, "INVALID_GENRE");
    const page = safePage(body.page);
    const out = await cachedUpstream(`genre:${genreId}:${page}`, `/genre/${encodeURIComponent(genreId)}?page=${page}`, 10 * 60_000);
    return json(out);
  }

  if (action === "search") {
    const query = cleanText(body.query, 80);
    if (query.length < 2) return json({ ok: true, data: { animeList: [] } });
    const fresh = await fetchUpstream(`/search/${encodeURIComponent(query)}`);
    return json({ ok: true, data: fresh.data ?? { animeList: [] }, pagination: fresh.pagination ?? null });
  }

  if (action === "detail") {
    const animeId = safeSlug(body.anime_id);
    if (!animeId) return err("Invalid anime_id", 400, "INVALID_ANIME_ID");
    const out = await cachedUpstream(`detail:${animeId}`, `/anime/${encodeURIComponent(animeId)}`, 15 * 60_000);
    return json(out);
  }

  if (action === "episode") {
    const episodeId = safeSlug(body.episode_id);
    if (!episodeId) return err("Invalid episode_id", 400, "INVALID_EPISODE_ID");
    const out = await cachedUpstream(`episode:${episodeId}`, `/episode/${encodeURIComponent(episodeId)}`, 10 * 60_000);
    return json(out);
  }

  if (action === "server") {
    const serverId = safeSlug(body.server_id);
    if (!serverId) return err("Invalid server_id", 400, "INVALID_SERVER_ID");
    const fresh = await fetchUpstream(`/server/${encodeURIComponent(serverId)}`);
    return json({ ok: true, data: fresh.data ?? null });
  }

  // -------- Bookmarks (Supabase sync) --------
  if (action === "bookmarks_list") {
    const token = safeToken(body.device_token);
    if (!token) return err("Missing device_token", 400, "INVALID_TOKEN");
    const res = await sb(
      `avyra_anime_bookmarks?select=*&${q({ device_token: `eq.${token}`, order: "created_at.desc", limit: "200" })}`,
    );
    if (res.status >= 400) return err("Database error", 500, "DB_ERROR");
    return json({ ok: true, items: Array.isArray(res.data) ? res.data : [] });
  }

  if (action === "bookmark_toggle") {
    const token = safeToken(body.device_token);
    if (!token) return err("Missing device_token", 400, "INVALID_TOKEN");
    const animeId = safeSlug(body.anime_id);
    if (!animeId) return err("Invalid anime_id", 400, "INVALID_ANIME_ID");

    const existing = await sb(
      `avyra_anime_bookmarks?select=anime_id&${q({ device_token: `eq.${token}`, anime_id: `eq.${animeId}` })}&limit=1`,
    );
    if (Array.isArray(existing.data) && existing.data.length > 0) {
      await sb(`avyra_anime_bookmarks?${q({ device_token: `eq.${token}`, anime_id: `eq.${animeId}` })}`, {
        method: "DELETE",
      });
      return json({ ok: true, bookmarked: false });
    }

    const title = cleanText(body.title, 200);
    if (!title) return err("Missing title", 400, "INVALID_TITLE");
    const ins = await sb("avyra_anime_bookmarks", {
      method: "POST",
      body: JSON.stringify({
        device_token: token,
        anime_id: animeId,
        title,
        poster: safePoster(body.poster),
        score: cleanText(body.score, 16),
        status: cleanText(body.status, 32),
        episodes_total: safeInt(body.episodes_total),
      }),
    });
    if (ins.status >= 400) return err("Could not save bookmark", 500, "DB_ERROR");
    return json({ ok: true, bookmarked: true, item: Array.isArray(ins.data) ? ins.data[0] : null });
  }

  // -------- Watch History (Supabase sync) --------
  if (action === "history_list") {
    const token = safeToken(body.device_token);
    if (!token) return err("Missing device_token", 400, "INVALID_TOKEN");
    const res = await sb(
      `avyra_anime_history?select=*&${q({ device_token: `eq.${token}`, order: "updated_at.desc", limit: "100" })}`,
    );
    if (res.status >= 400) return err("Database error", 500, "DB_ERROR");
    return json({ ok: true, items: Array.isArray(res.data) ? res.data : [] });
  }

  if (action === "history_upsert") {
    const token = safeToken(body.device_token);
    if (!token) return err("Missing device_token", 400, "INVALID_TOKEN");
    const animeId = safeSlug(body.anime_id);
    const episodeId = safeSlug(body.episode_id);
    if (!animeId || !episodeId) return err("Invalid anime_id or episode_id", 400, "INVALID_ID");
    const title = cleanText(body.title, 200);
    if (!title) return err("Missing title", 400, "INVALID_TITLE");

    const cur = await sb(
      `avyra_anime_history?select=watched_episodes&${q({ device_token: `eq.${token}`, anime_id: `eq.${animeId}` })}&limit=1`,
    );
    const prevList: string[] = Array.isArray(cur.data?.[0]?.watched_episodes)
      ? cur.data[0].watched_episodes.filter((x: unknown) => typeof x === "string")
      : [];
    const merged = Array.from(new Set([...prevList, episodeId])).slice(-500);

    const up = await sb("avyra_anime_history?on_conflict=device_token,anime_id", {
      method: "POST",
      headers: { Prefer: "resolution=merge-duplicates,return=representation" },
      body: JSON.stringify({
        device_token: token,
        anime_id: animeId,
        title,
        poster: safePoster(body.poster),
        last_episode_id: episodeId,
        last_episode_title: cleanText(body.episode_title, 200),
        last_episode_number: safeInt(body.episode_number),
        watched_episodes: merged,
        updated_at: new Date().toISOString(),
      }),
    });
    if (up.status >= 400) return err("Could not save history", 500, "DB_ERROR");
    return json({ ok: true, item: Array.isArray(up.data) ? up.data[0] : null });
  }

  if (action === "history_remove") {
    const token = safeToken(body.device_token);
    if (!token) return err("Missing device_token", 400, "INVALID_TOKEN");
    const animeId = safeSlug(body.anime_id);
    if (!animeId) return err("Invalid anime_id", 400, "INVALID_ANIME_ID");
    await sb(`avyra_anime_history?${q({ device_token: `eq.${token}`, anime_id: `eq.${animeId}` })}`, {
      method: "DELETE",
    });
    return json({ ok: true });
  }

  if (action === "history_clear") {
    const token = safeToken(body.device_token);
    if (!token) return err("Missing device_token", 400, "INVALID_TOKEN");
    await sb(`avyra_anime_history?${q({ device_token: `eq.${token}` })}`, {
      method: "DELETE",
    });
    return json({ ok: true });
  }

  return err("Unknown action", 400, "UNKNOWN_ACTION");
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response(null, { headers: corsHeaders });
  if (req.method !== "POST") return err("Method not allowed", 405, "METHOD_NOT_ALLOWED");
  const raw = await req.text();
  if (raw.length > MAX_BODY_BYTES) return err("Request too large", 413, "TOO_LARGE");
  let body: Record<string, unknown>;
  try {
    body = JSON.parse(raw) as Record<string, unknown>;
  } catch {
    return err("Invalid JSON", 400, "INVALID_JSON");
  }
  const action = typeof body.action === "string" ? body.action : "";
  try {
    return await handle(action, body);
  } catch (e) {
    const message = e instanceof Error ? e.message : "Server error";
    return err(message, 502, "UPSTREAM_ERROR");
  }
});
