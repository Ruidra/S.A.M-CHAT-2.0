// Supabase Edge Function: Secure Multi-Provider AI Proxy
// Secrets required in Supabase Edge Function Secrets (NEVER in Android APK):
//   GROQ_API_KEY, OPENROUTER_API_KEY, (optional) GEMINI_API_KEY
//   SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY

import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.45.0";

const ALLOWED_PROVIDERS = new Set(["groq", "openrouter", "gemini"]);
const RATE_WINDOW_SECONDS = 60;
const RATE_MAX_REQUESTS = 20;
const MAX_PROMPT_CHARS = 16000;

function jsonResponse(body: unknown, status = 200, extraHeaders: Record<string, string> = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json",
      ...extraHeaders,
    },
  });
}

async function sha256Hex(value: string): Promise<string> {
  const bytes = new TextEncoder().encode(value);
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

serve(async (req: Request) => {
  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405);
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
  const authHeader = req.headers.get("Authorization") ?? "";

  if (!authHeader.startsWith("Bearer ")) {
    return jsonResponse({ error: "Missing authorization token" }, 401);
  }
  const token = authHeader.slice("Bearer ".length).trim();

  let userId: string | null = null;
  let adminClient: ReturnType<typeof createClient> | null = null;

  if (supabaseUrl && serviceRoleKey) {
    adminClient = createClient(supabaseUrl, serviceRoleKey);
    const { data } = await adminClient.auth.getUser(token);
    userId = data?.user?.id ?? null;
  }

  const clientKeyHash = await sha256Hex(userId ?? token.slice(0, 24));

  let payload: Record<string, unknown>;
  try {
    payload = await req.json();
  } catch {
    return jsonResponse({ error: "Invalid JSON payload" }, 400);
  }

  const action = String(payload.action ?? "chat");
  const provider = String(payload.provider ?? "").toLowerCase();
  const model = String(payload.model ?? "").trim();

  if (!ALLOWED_PROVIDERS.has(provider)) {
    return jsonResponse({ error: "Unsupported AI provider" }, 400);
  }

  const groqKey = Deno.env.get("GROQ_API_KEY") ?? "";
  const openRouterKey = Deno.env.get("OPENROUTER_API_KEY") ?? "";
  const geminiKey = Deno.env.get("GEMINI_API_KEY") ?? "";

  // Health check never exposes secrets — only reports whether server secret is configured
  if (action === "health") {
    const configured =
      (provider === "groq" && groqKey.length > 0) ||
      (provider === "openrouter" && openRouterKey.length > 0) ||
      (provider === "gemini" && geminiKey.length > 0);
    return jsonResponse({
      configured,
      provider,
      message: configured
        ? `${provider} backend secret configured`
        : `${provider.toUpperCase()}_API_KEY is not set in Edge Function secrets`,
    });
  }

  // Enforce free models only on OpenRouter
  if (provider === "openrouter" && (!model || !model.endsWith(":free"))) {
    return jsonResponse(
      { error: "Only free OpenRouter models ending in ':free' are allowed." },
      400,
    );
  }

  const messages = Array.isArray(payload.messages) ? payload.messages : [];
  if (messages.length === 0) {
    return jsonResponse({ error: "Messages array cannot be empty" }, 400);
  }

  let promptChars = 0;
  for (const m of messages) {
    const content = String((m as Record<string, unknown>)?.content ?? "");
    promptChars += content.length;
  }
  if (promptChars === 0 || promptChars > MAX_PROMPT_CHARS) {
    return jsonResponse({ error: `Prompt length must be between 1 and ${MAX_PROMPT_CHARS} chars` }, 400);
  }

  // Backend Rate Limiting check (metadata only, no message content logged)
  if (adminClient) {
    const sinceIso = new Date(Date.now() - RATE_WINDOW_SECONDS * 1000).toISOString();
    const { count } = await adminClient
      .from("ai_usage_logs")
      .select("id", { count: "exact", head: true })
      .eq("client_key_hash", clientKeyHash)
      .gte("created_at", sinceIso);

    if ((count ?? 0) >= RATE_MAX_REQUESTS) {
      return jsonResponse(
        { error: "Rate limit reached. Please try again shortly." },
        429,
        { "Retry-After": String(RATE_WINDOW_SECONDS) },
      );
    }
  }

  const startedAt = Date.now();
  let upstreamStatus = 500;
  let responseText = "";
  let retryAfterHeader: string | undefined;

  try {
    if (provider === "groq") {
      if (!groqKey) {
        return jsonResponse({ error: "GROQ_API_KEY secret missing on backend" }, 503);
      }
      const upstream = await fetch("https://api.groq.com/openai/v1/chat/completions", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "Authorization": `Bearer ${groqKey}`,
        },
        body: JSON.stringify({
          model: model || "llama-3.3-70b-versatile",
          messages,
          temperature: 0.6,
        }),
      });
      upstreamStatus = upstream.status;
      retryAfterHeader = upstream.headers.get("retry-after") ?? undefined;
      const data = await upstream.json().catch(() => ({}));
      if (!upstream.ok) {
        return jsonResponse(
          { error: data?.error?.message ?? `Groq HTTP ${upstream.status}` },
          upstream.status,
          retryAfterHeader ? { "Retry-After": retryAfterHeader } : {},
        );
      }
      responseText = data?.choices?.[0]?.message?.content ?? "";
    } else if (provider === "openrouter") {
      if (!openRouterKey) {
        return jsonResponse({ error: "OPENROUTER_API_KEY secret missing on backend" }, 503);
      }
      const upstream = await fetch("https://openrouter.ai/api/v1/chat/completions", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "Authorization": `Bearer ${openRouterKey}`,
          "HTTP-Referer": "https://sam-chat.app",
          "X-Title": "S.A.M-CHAT",
        },
        body: JSON.stringify({
          model,
          messages,
        }),
      });
      upstreamStatus = upstream.status;
      retryAfterHeader = upstream.headers.get("retry-after") ?? undefined;
      const data = await upstream.json().catch(() => ({}));
      if (!upstream.ok) {
        return jsonResponse(
          { error: data?.error?.message ?? `OpenRouter HTTP ${upstream.status}` },
          upstream.status,
          retryAfterHeader ? { "Retry-After": retryAfterHeader } : {},
        );
      }
      responseText = data?.choices?.[0]?.message?.content ?? "";
    } else {
      return jsonResponse({ error: "Use Firebase AI Logic for Gemini primary calls." }, 400);
    }

    return jsonResponse({
      text: responseText,
      provider,
      model,
    });
  } finally {
    // Log metadata ONLY — never log API keys or private message text
    if (adminClient) {
      await adminClient.from("ai_usage_logs").insert({
        user_id: userId,
        client_key_hash: clientKeyHash,
        provider,
        model,
        status_code: upstreamStatus,
        latency_ms: Date.now() - startedAt,
        prompt_chars: promptChars,
        response_chars: responseText.length,
      });
    }
  }
});
