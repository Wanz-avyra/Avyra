// Avyra AI lyric translation proxy.
// The app sends OpenAI-compatible chat-completion requests here; this function
// forwards them upstream:
//   1. Groq (fast) when the GROQ_API_KEY secret is set, or
//   2. Pollinations' free keyless tier (anonymous, rate-limited per egress IP)
//      as a no-key fallback so translation works with zero secrets.
// The model is pinned server-side (AI_TRANSLATE_MODEL / FREE_AI_MODEL secrets)
// so clients cannot pick arbitrary models. GET returns a model list.
//
// Deploy: supabase functions deploy translate-lyrics
// Secrets: supabase secrets set GROQ_API_KEY=... [AI_TRANSLATE_MODEL=...] [FREE_AI_MODEL=...]

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, GET, OPTIONS",
};

const DEFAULT_GROQ_MODEL = "openai/gpt-oss-120b";
const DEFAULT_FREE_MODEL = "gpt-oss-20b";
const FREE_CHAT_URL = "https://text.pollinations.ai/openai/chat/completions";
const MAX_BODY_BYTES = 1024 * 1024;
const PASSTHROUGH_FIELDS = [
  "temperature",
  "max_tokens",
  "max_completion_tokens",
  "response_format",
  "top_p",
  "frequency_penalty",
  "presence_penalty",
  "seed",
  "stop",
] as const;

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
  return Deno.env.get("AI_TRANSLATE_MODEL") || DEFAULT_GROQ_MODEL;
}

function freeModel(): string {
  return Deno.env.get("FREE_AI_MODEL") || DEFAULT_FREE_MODEL;
}

type ChatResult = { status: number; text: string };

async function callViaGroq(
  apiKey: string,
  modelBody: Record<string, unknown>,
): Promise<ChatResult | null> {
  try {
    const upstream = await fetch("https://api.groq.com/openai/v1/chat/completions", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${apiKey}`,
      },
      body: JSON.stringify({ ...modelBody, model: groqModel() }),
    });
    const text = await upstream.text();
    // Fall back to the free tier on ANY upstream failure so a Groq-side
    // rejection (auth, rate-limit, bad model, 5xx) never surfaces to the app.
    if (upstream.status < 200 || upstream.status >= 300) {
      return null;
    }
    return { status: upstream.status, text };
  } catch {
    return null;
  }
}

async function callViaFreeTier(
  modelBody: Record<string, unknown>,
): Promise<ChatResult> {
  const upstream = await fetch(FREE_CHAT_URL, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ ...modelBody, model: freeModel() }),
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

  const messages = payload.messages;
  if (!Array.isArray(messages) || messages.length === 0) {
    return errorResponse("Missing messages", 400);
  }

  const modelBody: Record<string, unknown> = { messages, stream: false };
  for (const field of PASSTHROUGH_FIELDS) {
    if (payload[field] !== undefined) modelBody[field] = payload[field];
  }

  try {
    const groqKey = Deno.env.get("GROQ_API_KEY");
    let result: ChatResult | null = null;
    if (groqKey) {
      result = await callViaGroq(groqKey, modelBody);
    }
    if (result === null) {
      result = await callViaFreeTier(modelBody);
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
