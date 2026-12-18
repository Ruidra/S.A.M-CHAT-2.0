-- Milestone 3: Secure AI Proxy Usage & Rate Limit Metadata (No private messages or API keys logged)

CREATE TABLE IF NOT EXISTS public.ai_usage_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    client_key_hash TEXT NOT NULL,
    provider TEXT NOT NULL CHECK (provider IN ('gemini', 'groq', 'openrouter')),
    model TEXT NOT NULL,
    status_code INT NOT NULL,
    latency_ms INT NOT NULL DEFAULT 0,
    prompt_chars INT NOT NULL DEFAULT 0,
    response_chars INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ai_usage_logs_rate_window
    ON public.ai_usage_logs(client_key_hash, created_at DESC);

ALTER TABLE public.ai_usage_logs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "ai_usage_logs_owner_select" ON public.ai_usage_logs;
CREATE POLICY "ai_usage_logs_owner_select"
    ON public.ai_usage_logs FOR SELECT
    USING (auth.uid() = user_id);
