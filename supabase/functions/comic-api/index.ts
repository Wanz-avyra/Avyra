// Avyra Comic Reading backend (Supabase cache & sync).
// Single endpoint, action-based, zero external imports.
// Deploy: supabase functions deploy comic-api (verify_jwt = false)

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, GET, OPTIONS",
};

const SB_URL = Deno.env.get("SUPABASE_URL") ?? "";
const SB_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
const COMIC_BASE = "https://www.sankavollerei.web.id/comic";
const COMIC_HTML_BASE = "https://komiku.org";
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

function safeSlug(raw: unknown): string | null {
  if (typeof raw !== "string") return null;
  const s = raw.trim().replace(/^\/+|\/+$/g, "");
  if (!s || s.length > 180) return null;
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

function safeUrl(raw: unknown): string {
  const s = cleanText(raw, 600);
  return s.startsWith("https://") || s.startsWith("http://") ? s : "";
}

async function readCache(cacheKey: string): Promise<{ payload: any; ageMs: number } | null> {
  const res = await sb(`avyra_comic_cache?select=payload,fetched_at&${q({ cache_key: `eq.${cacheKey}` })}&limit=1`);
  if (res.status >= 400 || !Array.isArray(res.data) || !res.data[0]) return null;
  const row = res.data[0];
  const ageMs = Date.now() - Date.parse(row.fetched_at);
  return { payload: row.payload, ageMs: Number.isFinite(ageMs) ? ageMs : Number.MAX_SAFE_INTEGER };
}

async function writeCache(cacheKey: string, payload: any): Promise<void> {
  try {
    await sb("avyra_comic_cache?on_conflict=cache_key", {
      method: "POST",
      headers: { Prefer: "resolution=merge-duplicates,return=minimal" },
      body: JSON.stringify({
        cache_key: cacheKey,
        payload,
        fetched_at: new Date().toISOString(),
      }),
    });
  } catch {
    // Non-fatal
  }
}

async function fetchUpstream(path: string): Promise<any> {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), UPSTREAM_TIMEOUT_MS);
  try {
    const res = await fetch(`${COMIC_BASE}${path}`, {
      signal: ctrl.signal,
      headers: {
        Accept: "application/json",
        "User-Agent": "Mozilla/5.0 (Linux; Android 14) AvyraComic/1.0",
      },
    });
    if (!res.ok) throw new Error(`Upstream HTTP ${res.status}`);
    return await res.json();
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
    const out = { ok: true, data: fresh };
    await writeCache(cacheKey, out);
    return { ...out, _cached: false };
  } catch (e) {
    if (cached) return { ...cached.payload, _cached: true, _stale: true };
    throw e;
  }
}

async function scrapeChapterFallback(slug: string): Promise<any | null> {
  const candidates = [slug];
  const decimalSlug = slug.replace(/-(\d+)-(\d+)$/, "-$1.$2");
  if (decimalSlug !== slug) candidates.push(decimalSlug);

  for (const cand of candidates) {
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), UPSTREAM_TIMEOUT_MS);
    let html = "";
    try {
      const res = await fetch(`${COMIC_HTML_BASE}/${encodeURIComponent(cand).replace(/%2E/gi, ".")}/`, {
        signal: ctrl.signal,
        headers: {
          "User-Agent":
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
          Accept: "text/html,application/xhtml+xml",
          "Accept-Language": "id-ID,id;q=0.9,en;q=0.8",
        },
      });
      if (!res.ok) continue;
      html = await res.text();
    } catch {
      continue;
    } finally {
      clearTimeout(timer);
    }

    const seen = new Set<string>();
    const images: string[] = [];
    const pushImg = (raw: string) => {
      const u = raw.trim().replaceAll("&amp;", "&");
      if (!u.startsWith("http://") && !u.startsWith("https://")) return;
      if (/(?:\/pub\/site\/|\/cover\/|logo|avatar|icon|lazy\.jpg|w96|w160|w183)/i.test(u)) return;
      if (!/\.(?:jpg|jpeg|png|webp)(?:\?|$)/i.test(u)) return;
      if (seen.has(u)) return;
      seen.add(u);
      images.push(u);
    };

    for (const m of html.matchAll(/data-page="\d+"[\s\S]{0,600}?<img[^>]+(?:src|data-src)="(https?:\/\/[^"]+)"/gi)) {
      pushImg(m[1]);
    }

    if (images.length === 0) {
      const baca = html.match(/id="Baca_Komik"[^>]*>([\s\S]*?)<\/div>/i);
      if (baca) {
        for (const m of baca[1].matchAll(/<img[^>]+(?:src|data-src)="(https?:\/\/[^"]+)"/gi)) {
          pushImg(m[1]);
        }
      }
    }

    if (images.length === 0) continue;

    const h1 = html.match(/<h1[^>]*>([\s\S]*?)<\/h1>/i)?.[1]?.replace(/<[^>]+>/g, "").trim() ?? "";
    const chLabel = h1.match(/chapter\s+[0-9.]+/i)?.[0] ?? cand.split("-").slice(-2).join(" ");
    const mangaTitle = h1.replace(/\s*chapter\s+[0-9.]+.*$/i, "").replace(/^komik\s+/i, "").trim();

    const chNumMatch = cand.match(/-chapter-([0-9]+(?:\.[0-9]+)?)$/i);
    const curNum = chNumMatch ? parseFloat(chNumMatch[1]) : NaN;
    const prefix = cand.replace(/-chapter-[0-9.]+$/i, "");
    let prevSlug: string | null = null;
    let nextSlug: string | null = null;
    if (prefix && Number.isFinite(curNum)) {
      const navSet = new Set<string>();
      for (const m of html.matchAll(/href="\/([a-z0-9-]+-chapter-[0-9.]+)\/?"/gi)) {
        const s = m[1].toLowerCase();
        if (s.startsWith(`${prefix.toLowerCase()}-chapter-`)) navSet.add(s);
      }
      let bestPrev = -Infinity;
      let bestNext = Infinity;
      for (const s of navSet) {
        const num = parseFloat(s.split("-chapter-")[1] ?? "");
        if (!Number.isFinite(num)) continue;
        if (num < curNum && num > bestPrev) {
          bestPrev = num;
          prevSlug = s;
        }
        if (num > curNum && num < bestNext) {
          bestNext = num;
          nextSlug = s;
        }
      }
    }

    const imagesproxy = images.map((u) => `https://images.weserv.nl/?url=${encodeURIComponent(u)}`);
    return {
      manga_title: mangaTitle,
      chapter_title: chLabel,
      navigation: {
        previousChapter: prevSlug,
        nextChapter: nextSlug,
        chapterList: prefix ? `/manga/${prefix}/` : null,
      },
      images,
      imagesproxy,
    };
  }

  return null;
}

async function handle(action: string, body: Record<string, unknown>): Promise<Response> {
  if (action === "home") {
    const cached = await readCache("home:v1");
    if (cached && cached.ageMs < 5 * 60_000) {
      return json({ ...cached.payload, _cached: true });
    }
    try {
      const [trending, populer, terbaru] = await Promise.all([
        fetchUpstream("/trending"),
        fetchUpstream("/populer"),
        fetchUpstream("/terbaru"),
      ]);
      const out = {
        ok: true,
        data: {
          trending: trending?.trending ?? [],
          popular: populer?.comics ?? [],
          latest: terbaru?.comics ?? [],
        },
      };
      await writeCache("home:v1", out);
      return json({ ...out, _cached: false });
    } catch (e) {
      if (cached) return json({ ...cached.payload, _cached: true, _stale: true });
      throw e;
    }
  }

  if (action === "latest") {
    const out = await cachedUpstream("latest:v1", "/terbaru", 5 * 60_000);
    return json(out);
  }

  if (action === "popular") {
    const out = await cachedUpstream("popular:v1", "/populer", 10 * 60_000);
    return json(out);
  }

  if (action === "pustaka") {
    const page = safePage(body.page);
    const out = await cachedUpstream(`pustaka:${page}`, `/pustaka/${page}`, 10 * 60_000);
    return json(out);
  }

  if (action === "genres") {
    const out = await cachedUpstream("genres:v1", "/genres", 6 * 60 * 60_000);
    return json(out);
  }

  if (action === "genre") {
    const slug = safeSlug(body.genre_id);
    if (!slug) return err("Invalid genre_id", 400, "INVALID_GENRE");
    const out = await cachedUpstream(`genre:${slug}`, `/genre/${encodeURIComponent(slug)}`, 10 * 60_000);
    return json(out);
  }

  if (action === "search") {
    const query = cleanText(body.query, 80);
    if (query.length < 2) return json({ ok: true, data: { data: [] } });
    const fresh = await fetchUpstream(`/search?q=${encodeURIComponent(query)}`);
    return json({ ok: true, data: fresh });
  }

  if (action === "detail") {
    const slug = safeSlug(body.comic_slug);
    if (!slug) return err("Invalid comic_slug", 400, "INVALID_SLUG");
    const out = await cachedUpstream(`detail:${slug}`, `/comic/${encodeURIComponent(slug)}`, 15 * 60_000);
    return json(out);
  }

  if (action === "chapter") {
    const slug = safeSlug(body.chapter_slug);
    if (!slug) return err("Invalid chapter_slug", 400, "INVALID_CHAPTER");

    const cacheKey = `chapter:v2:${slug}`;
    const cached = await readCache(cacheKey);
    const cachedImgs = cached?.payload?.data?.images;
    if (cached && cached.ageMs < 30 * 60_000 && Array.isArray(cachedImgs) && cachedImgs.length > 0) {
      return json({ ...cached.payload, _cached: true });
    }

    // 1) Try upstream JSON API first
    let result: any = null;
    try {
      const fresh = await fetchUpstream(`/chapter/${encodeURIComponent(slug)}`);
      const imgs = fresh?.images;
      if (Array.isArray(imgs) && imgs.length > 0) {
        result = fresh;
      }
    } catch {
      // Fall through to HTML reader fallback below
    }

    // 2) Self-healing HTML reader fallback (handles modern markup & decimal chapters like 410-5 -> 410.5)
    if (!result) {
      result = await scrapeChapterFallback(slug);
    }

    if (result && Array.isArray(result.images) && result.images.length > 0) {
      const out = { ok: true, data: result };
      await writeCache(cacheKey, out);
      return json({ ...out, _cached: false });
    }

    if (cached && Array.isArray(cachedImgs) && cachedImgs.length > 0) {
      return json({ ...cached.payload, _cached: true, _stale: true });
    }
    return err("Halaman chapter belum tersedia saat ini", 404, "CHAPTER_EMPTY");
  }

  // -------- Bookmarks (Supabase sync) --------
  if (action === "bookmarks_list") {
    const token = safeToken(body.device_token);
    if (!token) return err("Missing device_token", 400, "INVALID_TOKEN");
    const res = await sb(
      `avyra_comic_bookmarks?select=*&${q({ device_token: `eq.${token}`, order: "created_at.desc", limit: "200" })}`,
    );
    if (res.status >= 400) return err("Database error", 500, "DB_ERROR");
    return json({ ok: true, items: Array.isArray(res.data) ? res.data : [] });
  }

  if (action === "bookmark_toggle") {
    const token = safeToken(body.device_token);
    if (!token) return err("Missing device_token", 400, "INVALID_TOKEN");
    const slug = safeSlug(body.comic_slug);
    if (!slug) return err("Invalid comic_slug", 400, "INVALID_SLUG");

    const existing = await sb(
      `avyra_comic_bookmarks?select=comic_slug&${q({ device_token: `eq.${token}`, comic_slug: `eq.${slug}` })}&limit=1`,
    );
    if (Array.isArray(existing.data) && existing.data.length > 0) {
      await sb(`avyra_comic_bookmarks?${q({ device_token: `eq.${token}`, comic_slug: `eq.${slug}` })}`, {
        method: "DELETE",
      });
      return json({ ok: true, bookmarked: false });
    }

    const title = cleanText(body.title, 200);
    if (!title) return err("Missing title", 400, "INVALID_TITLE");
    const ins = await sb("avyra_comic_bookmarks", {
      method: "POST",
      body: JSON.stringify({
        device_token: token,
        comic_slug: slug,
        title,
        cover: safeUrl(body.cover),
        comic_type: cleanText(body.comic_type, 32),
        latest_chapter: cleanText(body.latest_chapter, 64),
      }),
    });
    if (ins.status >= 400) return err("Could not save bookmark", 500, "DB_ERROR");
    return json({ ok: true, bookmarked: true, item: Array.isArray(ins.data) ? ins.data[0] : null });
  }

  // -------- Reading History (Supabase sync) --------
  if (action === "history_list") {
    const token = safeToken(body.device_token);
    if (!token) return err("Missing device_token", 400, "INVALID_TOKEN");
    const res = await sb(
      `avyra_comic_history?select=*&${q({ device_token: `eq.${token}`, order: "updated_at.desc", limit: "100" })}`,
    );
    if (res.status >= 400) return err("Database error", 500, "DB_ERROR");
    return json({ ok: true, items: Array.isArray(res.data) ? res.data : [] });
  }

  if (action === "history_upsert") {
    const token = safeToken(body.device_token);
    if (!token) return err("Missing device_token", 400, "INVALID_TOKEN");
    const comicSlug = safeSlug(body.comic_slug);
    const chapterSlug = safeSlug(body.chapter_slug);
    if (!comicSlug || !chapterSlug) return err("Invalid slug", 400, "INVALID_SLUG");
    const title = cleanText(body.title, 200);
    if (!title) return err("Missing title", 400, "INVALID_TITLE");

    const cur = await sb(
      `avyra_comic_history?select=read_chapters&${q({ device_token: `eq.${token}`, comic_slug: `eq.${comicSlug}` })}&limit=1`,
    );
    const prevList: string[] = Array.isArray(cur.data?.[0]?.read_chapters)
      ? cur.data[0].read_chapters.filter((x: unknown) => typeof x === "string")
      : [];
    const merged = Array.from(new Set([...prevList, chapterSlug])).slice(-800);

    const up = await sb("avyra_comic_history?on_conflict=device_token,comic_slug", {
      method: "POST",
      headers: { Prefer: "resolution=merge-duplicates,return=representation" },
      body: JSON.stringify({
        device_token: token,
        comic_slug: comicSlug,
        title,
        cover: safeUrl(body.cover),
        last_chapter_slug: chapterSlug,
        last_chapter_title: cleanText(body.chapter_title, 120),
        read_chapters: merged,
        updated_at: new Date().toISOString(),
      }),
    });
    if (up.status >= 400) return err("Could not save history", 500, "DB_ERROR");
    return json({ ok: true, item: Array.isArray(up.data) ? up.data[0] : null });
  }

  if (action === "history_remove") {
    const token = safeToken(body.device_token);
    if (!token) return err("Missing device_token", 400, "INVALID_TOKEN");
    const slug = safeSlug(body.comic_slug);
    if (!slug) return err("Invalid comic_slug", 400, "INVALID_SLUG");
    await sb(`avyra_comic_history?${q({ device_token: `eq.${token}`, comic_slug: `eq.${slug}` })}`, {
      method: "DELETE",
    });
    return json({ ok: true });
  }

  if (action === "history_clear") {
    const token = safeToken(body.device_token);
    if (!token) return err("Missing device_token", 400, "INVALID_TOKEN");
    await sb(`avyra_comic_history?${q({ device_token: `eq.${token}` })}`, {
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
