// Avyra AI Assistant proxy.
// The app sends OpenAI-compatible chat messages; this function prepends the
// Avyra assistant system prompt server-side, strips any client-supplied
// system messages, pins the model, and forwards upstream:
//   1. Groq (fast) when the GROQ_API_KEY secret is set, or
//   2. Pollinations' free keyless tier (anonymous, rate-limited per egress IP)
//      as a no-key fallback so the assistant works with zero secrets.
// Optional payload field `song_context` (string, <=500 chars) describes the
// currently playing song and is added as a system note.
// Deploy: supabase functions deploy ai-assistant
// Secrets: supabase secrets set GROQ_API_KEY=... [AI_ASSISTANT_MODEL=...] [FREE_AI_MODEL=...]

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, GET, OPTIONS",
};

const DEFAULT_GROQ_MODEL = "openai/gpt-oss-120b";
const DEFAULT_FREE_MODEL = "gpt-oss-20b";
const FREE_CHAT_URL = "https://text.pollinations.ai/openai/chat/completions";
const MAX_BODY_BYTES = 1024 * 1024;
const MAX_MESSAGES = 24;
const MAX_MESSAGE_CHARS = 4000;

const SYSTEM_PROMPT = [
  "You are Avy, the friendly AI music assistant inside the Avyra music streaming app.",
  "Always reply in the same language as the user's latest message.",
  "You help with: music and song recommendations, explaining lyric meanings, trivia about songs/artists/albums, building playlists, and general music questions.",
  "Keep answers concise but useful. When recommending songs, always use a short bullet list in the exact form '- Artist - Title: brief reason' so Avyra can automatically turn each track into a playable song card with a Play button right inside the chat.",
  "End with a short follow-up question when it helps the conversation continue.",
  "Avyra automatically detects your recommended 'Artist - Title' song list and shows playable cards with Play buttons directly in the chat, so feel free to invite the user to tap Play on any track. Do not claim you manually paused or changed playback settings yourself.",
  "If context about the currently playing song is provided, use it when the user asks about 'this song'. If no context is provided and the user asks about the current song, ask them which song they mean.",
  "Be honest when you are unsure about a specific fact instead of inventing details.",
].join(" ");

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

function errorResponse(message: string, status: number, code?: string): Response {
  return json({ error: { message, ...(code ? { code } : {}) } }, status);
}

function groqModel(): string {
  return (
    Deno.env.get("AI_ASSISTANT_MODEL") ||
    Deno.env.get("AI_TRANSLATE_MODEL") ||
    DEFAULT_GROQ_MODEL
  );
}

function freeModel(): string {
  return Deno.env.get("FREE_AI_MODEL") || DEFAULT_FREE_MODEL;
}

type ChatResult = { status: number; text: string };

async function callViaGroq(
  apiKey: string,
  messages: Array<{ role: string; content: string }>,
  temperature: number,
  maxTokens: number,
): Promise<ChatResult | null> {
  try {
    const upstream = await fetch("https://api.groq.com/openai/v1/chat/completions", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${apiKey}`,
      },
      body: JSON.stringify({
        model: groqModel(),
        messages,
        stream: false,
        temperature,
        max_tokens: maxTokens,
      }),
    });
    const text = await upstream.text();
    // Fall back to the free tier on ANY upstream failure (auth, rate-limit,
    // rejected request/model, 5xx) so a Groq-side error never surfaces to the app.
    if (upstream.status < 200 || upstream.status >= 300) {
      return null;
    }
    return { status: upstream.status, text };
  } catch {
    return null;
  }
}

async function callViaFreeTier(
  messages: Array<{ role: string; content: string }>,
  temperature: number,
  maxTokens: number,
): Promise<ChatResult> {
  const upstream = await fetch(FREE_CHAT_URL, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      model: freeModel(),
      messages,
      stream: false,
      temperature,
      max_tokens: maxTokens,
    }),
  });
  return { status: upstream.status, text: await upstream.text() };
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (req.method === "GET") {
    const activeModel = Deno.env.get("GROQ_API_KEY") ? groqModel() : freeModel();
    return json({
      object: "list",
      data: [{ id: activeModel, object: "model", owned_by: "avyra" }],
    });
  }

  if (req.method !== "POST") {
    return errorResponse("Method not allowed", 405);
  }

  const contentLength = Number(req.headers.get("content-length") ?? "0");
  if (contentLength > MAX_BODY_BYTES) {
    return errorResponse("Request body too large", 413);
  }

  let payload: Record<string, unknown>;
  try {
    payload = await req.json();
  } catch {
    return errorResponse("Invalid JSON body", 400);
  }

  const rawMessages = payload.messages;
  if (!Array.isArray(rawMessages) || rawMessages.length === 0) {
    return errorResponse("Missing messages", 400);
  }

  const messages: Array<{ role: string; content: string }> = [];
  for (const entry of rawMessages.slice(-MAX_MESSAGES)) {
    if (!entry || typeof entry !== "object") continue;
    const role = String((entry as Record<string, unknown>).role ?? "");
    const content = String((entry as Record<string, unknown>).content ?? "").trim();
    if ((role !== "user" && role !== "assistant") || content.length === 0) continue;
    messages.push({ role, content: content.slice(0, MAX_MESSAGE_CHARS) });
  }
  if (messages.length === 0) {
    return errorResponse("Missing user messages", 400);
  }

  const systemMessages: Array<{ role: string; content: string }> = [
    { role: "system", content: SYSTEM_PROMPT },
  ];
  const songContext =
    typeof payload.song_context === "string"
      ? payload.song_context.trim().slice(0, 500)
      : "";
  if (songContext) {
    systemMessages.push({
      role: "system",
      content: `Currently playing song context: ${songContext}`,
    });
  }
  const allMessages = [...systemMessages, ...messages];

  const temperature =
    typeof payload.temperature === "number"
      ? Math.min(1.2, Math.max(0, payload.temperature))
      : 0.7;
  const maxTokens =
    typeof payload.max_tokens === "number"
      ? Math.min(1200, Math.max(64, Math.floor(payload.max_tokens)))
      : 800;

  try {
    const groqKey = Deno.env.get("GROQ_API_KEY");
    let result: ChatResult | null = null;
    if (groqKey) {
      result = await callViaGroq(groqKey, allMessages, temperature, maxTokens);
    }
    if (result === null) {
      result = await callViaFreeTier(allMessages, temperature, maxTokens);
    }
    return new Response(result.text, {
      status: result.status,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  } catch (e) {
    return errorResponse(
      `Upstream request failed: ${e instanceof Error ? e.message : String(e)}`,
      502,
    );
  }
});
