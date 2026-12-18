-- Phase 1: Phone Number Contact Discovery, Profiles, Direct Conversations & Security
-- Safe, idempotent migration for Supabase (PostgreSQL)

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. User Profiles (private directory by default; discovery only via rate-limited RPC)
CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    phone_e164 TEXT UNIQUE NOT NULL,
    phone_hash TEXT UNIQUE NOT NULL,
    display_name TEXT NOT NULL,
    username TEXT UNIQUE,
    avatar_url TEXT,
    about_text TEXT DEFAULT 'Hey there! I am using S.A.M CHAT.',
    is_online BOOLEAN NOT NULL DEFAULT FALSE,
    last_seen TIMESTAMPTZ DEFAULT NOW(),
    privacy_photo TEXT NOT NULL DEFAULT 'everyone' CHECK (privacy_photo IN ('everyone', 'contacts', 'nobody')),
    privacy_about TEXT NOT NULL DEFAULT 'everyone' CHECK (privacy_about IN ('everyone', 'contacts', 'nobody')),
    privacy_last_seen TEXT NOT NULL DEFAULT 'everyone' CHECK (privacy_last_seen IN ('everyone', 'contacts', 'nobody')),
    privacy_online TEXT NOT NULL DEFAULT 'everyone' CHECK (privacy_online IN ('everyone', 'contacts', 'nobody')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_profiles_phone_e164 ON public.profiles(phone_e164);
CREATE INDEX IF NOT EXISTS idx_profiles_phone_hash ON public.profiles(phone_hash);

-- 2. Rate limiting & abuse prevention for phone-number discovery
CREATE TABLE IF NOT EXISTS public.contact_discovery (
    user_id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    window_start TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    lookup_count INTEGER NOT NULL DEFAULT 0,
    last_lookup_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Saved user contacts (per-owner private list)
CREATE TABLE IF NOT EXISTS public.contacts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    contact_user_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    saved_name TEXT NOT NULL,
    phone_e164 TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(owner_id, phone_e164)
);

CREATE INDEX IF NOT EXISTS idx_contacts_owner ON public.contacts(owner_id);

-- 4. Blocked users
CREATE TABLE IF NOT EXISTS public.blocked_users (
    blocker_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    blocked_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (blocker_id, blocked_id),
    CHECK (blocker_id <> blocked_id)
);

-- 5. Conversations & Members (with direct pair uniqueness to prevent duplicate 1:1 chats)
CREATE TABLE IF NOT EXISTS public.conversations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type TEXT NOT NULL CHECK (type IN ('direct', 'group')),
    direct_pair_key TEXT UNIQUE,
    title TEXT,
    avatar_url TEXT,
    created_by UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.conversation_members (
    conversation_id UUID NOT NULL REFERENCES public.conversations(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    role TEXT NOT NULL DEFAULT 'member' CHECK (role IN ('admin', 'member')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    muted_until TIMESTAMPTZ,
    pinned BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (conversation_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_conv_members_user ON public.conversation_members(user_id);

-- Enable Row Level Security (RLS) on every sensitive table
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.contact_discovery ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.contacts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.blocked_users ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.conversation_members ENABLE ROW LEVEL SECURITY;

-- RLS Policies: Profiles (NO open directory scan)
DROP POLICY IF EXISTS "profiles_select_self_or_shared" ON public.profiles;
CREATE POLICY "profiles_select_self_or_shared"
    ON public.profiles FOR SELECT
    USING (
        auth.uid() = id
        OR EXISTS (
            SELECT 1 FROM public.contacts c
            WHERE c.owner_id = auth.uid() AND c.contact_user_id = profiles.id
        )
        OR EXISTS (
            SELECT 1 FROM public.conversation_members m1
            JOIN public.conversation_members m2 ON m1.conversation_id = m2.conversation_id
            WHERE m1.user_id = auth.uid() AND m2.user_id = profiles.id
        )
    );

DROP POLICY IF EXISTS "profiles_insert_self" ON public.profiles;
CREATE POLICY "profiles_insert_self"
    ON public.profiles FOR INSERT
    WITH CHECK (auth.uid() = id);

DROP POLICY IF EXISTS "profiles_update_self" ON public.profiles;
CREATE POLICY "profiles_update_self"
    ON public.profiles FOR UPDATE
    USING (auth.uid() = id)
    WITH CHECK (auth.uid() = id);

-- RLS Policies: Contact discovery rate limit (self only)
DROP POLICY IF EXISTS "contact_discovery_self" ON public.contact_discovery;
CREATE POLICY "contact_discovery_self"
    ON public.contact_discovery FOR ALL
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- RLS Policies: Contacts (owner only)
DROP POLICY IF EXISTS "contacts_owner_all" ON public.contacts;
CREATE POLICY "contacts_owner_all"
    ON public.contacts FOR ALL
    USING (auth.uid() = owner_id)
    WITH CHECK (auth.uid() = owner_id);

-- RLS Policies: Blocked users (blocker only)
DROP POLICY IF EXISTS "blocked_owner_all" ON public.blocked_users;
CREATE POLICY "blocked_owner_all"
    ON public.blocked_users FOR ALL
    USING (auth.uid() = blocker_id)
    WITH CHECK (auth.uid() = blocker_id);

-- RLS Policies: Conversations & Members
DROP POLICY IF EXISTS "conversations_member_select" ON public.conversations;
CREATE POLICY "conversations_member_select"
    ON public.conversations FOR SELECT
    USING (
        EXISTS (
            SELECT 1 FROM public.conversation_members cm
            WHERE cm.conversation_id = conversations.id AND cm.user_id = auth.uid()
        )
    );

DROP POLICY IF EXISTS "conversation_members_select" ON public.conversation_members;
CREATE POLICY "conversation_members_select"
    ON public.conversation_members FOR SELECT
    USING (
        EXISTS (
            SELECT 1 FROM public.conversation_members cm
            WHERE cm.conversation_id = conversation_members.conversation_id AND cm.user_id = auth.uid()
        )
    );

-- Rate-limited single phone lookup (SECURITY DEFINER; prevents directory enumeration)
CREATE OR REPLACE FUNCTION public.find_user_by_phone(p_phone_e164 TEXT)
RETURNS TABLE (
    user_id UUID,
    display_name TEXT,
    username TEXT,
    avatar_url TEXT,
    about_text TEXT,
    is_online BOOLEAN,
    last_seen TIMESTAMPTZ
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid UUID := auth.uid();
    v_row public.contact_discovery%ROWTYPE;
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501';
    END IF;

    -- Rate limit: max 15 phone lookups per 5-minute window
    SELECT * INTO v_row FROM public.contact_discovery WHERE user_id = v_uid FOR UPDATE;
    IF NOT FOUND THEN
        INSERT INTO public.contact_discovery(user_id, window_start, lookup_count, last_lookup_at)
        VALUES (v_uid, NOW(), 1, NOW());
    ELSIF v_row.window_start < NOW() - INTERVAL '5 minutes' THEN
        UPDATE public.contact_discovery
        SET window_start = NOW(), lookup_count = 1, last_lookup_at = NOW()
        WHERE user_id = v_uid;
    ELSIF v_row.lookup_count >= 15 THEN
        RAISE EXCEPTION 'Rate limit exceeded. Please wait a few minutes before searching again.' USING ERRCODE = 'P0001';
    ELSE
        UPDATE public.contact_discovery
        SET lookup_count = lookup_count + 1, last_lookup_at = NOW()
        WHERE user_id = v_uid;
    END IF;

    RETURN QUERY
    SELECT
        p.id AS user_id,
        p.display_name,
        p.username,
        CASE WHEN p.privacy_photo = 'everyone' OR (
            p.privacy_photo = 'contacts' AND EXISTS (
                SELECT 1 FROM public.contacts c WHERE c.owner_id = p.id AND c.contact_user_id = v_uid
            )
        ) THEN p.avatar_url ELSE NULL END AS avatar_url,
        CASE WHEN p.privacy_about = 'everyone' OR (
            p.privacy_about = 'contacts' AND EXISTS (
                SELECT 1 FROM public.contacts c WHERE c.owner_id = p.id AND c.contact_user_id = v_uid
            )
        ) THEN p.about_text ELSE NULL END AS about_text,
        CASE WHEN p.privacy_online = 'everyone' OR (
            p.privacy_online = 'contacts' AND EXISTS (
                SELECT 1 FROM public.contacts c WHERE c.owner_id = p.id AND c.contact_user_id = v_uid
            )
        ) THEN p.is_online ELSE FALSE END AS is_online,
        CASE WHEN p.privacy_last_seen = 'everyone' OR (
            p.privacy_last_seen = 'contacts' AND EXISTS (
                SELECT 1 FROM public.contacts c WHERE c.owner_id = p.id AND c.contact_user_id = v_uid
            )
        ) THEN p.last_seen ELSE NULL END AS last_seen
    FROM public.profiles p
    WHERE p.phone_e164 = p_phone_e164
      AND NOT EXISTS (
          SELECT 1 FROM public.blocked_users b
          WHERE (b.blocker_id = p.id AND b.blocked_id = v_uid)
             OR (b.blocker_id = v_uid AND b.blocked_id = p.id)
      )
    LIMIT 1;
END;
$$;

-- Privacy-preserving batch contact sync via SHA-256 phone hashes
CREATE OR REPLACE FUNCTION public.match_contact_hashes(p_hashes TEXT[])
RETURNS TABLE (
    user_id UUID,
    phone_hash TEXT,
    display_name TEXT,
    username TEXT,
    avatar_url TEXT,
    about_text TEXT
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid UUID := auth.uid();
BEGIN
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501';
    END IF;

    IF array_length(p_hashes, 1) > 250 THEN
        RAISE EXCEPTION 'Maximum 250 contact hashes allowed per sync batch' USING ERRCODE = 'P0001';
    END IF;

    RETURN QUERY
    SELECT
        p.id AS user_id,
        p.phone_hash,
        p.display_name,
        p.username,
        CASE WHEN p.privacy_photo = 'everyone' THEN p.avatar_url ELSE NULL END AS avatar_url,
        CASE WHEN p.privacy_about = 'everyone' THEN p.about_text ELSE NULL END AS about_text
    FROM public.profiles p
    WHERE p.phone_hash = ANY(p_hashes)
      AND p.id <> v_uid
      AND NOT EXISTS (
          SELECT 1 FROM public.blocked_users b
          WHERE (b.blocker_id = p.id AND b.blocked_id = v_uid)
             OR (b.blocker_id = v_uid AND b.blocked_id = p.id)
      );
END;
$$;

-- Prevent duplicate direct 1-to-1 conversations
CREATE OR REPLACE FUNCTION public.get_or_create_direct_conversation(p_peer_id UUID)
RETURNS UUID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid UUID := auth.uid();
    v_pair_key TEXT;
    v_conv_id UUID;
BEGIN
    IF v_uid IS NULL OR p_peer_id IS NULL OR v_uid = p_peer_id THEN
        RAISE EXCEPTION 'Invalid peer user' USING ERRCODE = '22023';
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.blocked_users b
        WHERE (b.blocker_id = v_uid AND b.blocked_id = p_peer_id)
           OR (b.blocker_id = p_peer_id AND b.blocked_id = v_uid)
    ) THEN
        RAISE EXCEPTION 'Cannot start conversation with blocked user' USING ERRCODE = '42501';
    END IF;

    v_pair_key := LEAST(v_uid::TEXT, p_peer_id::TEXT) || ':' || GREATEST(v_uid::TEXT, p_peer_id::TEXT);

    SELECT id INTO v_conv_id FROM public.conversations WHERE direct_pair_key = v_pair_key;
    IF FOUND THEN
        RETURN v_conv_id;
    END IF;

    INSERT INTO public.conversations(type, direct_pair_key, created_by)
    VALUES ('direct', v_pair_key, v_uid)
    ON CONFLICT (direct_pair_key) DO NOTHING
    RETURNING id INTO v_conv_id;

    IF v_conv_id IS NULL THEN
        SELECT id INTO v_conv_id FROM public.conversations WHERE direct_pair_key = v_pair_key;
    ELSE
        INSERT INTO public.conversation_members(conversation_id, user_id, role)
        VALUES (v_conv_id, v_uid, 'member'), (v_conv_id, p_peer_id, 'member')
        ON CONFLICT DO NOTHING;
    END IF;

    RETURN v_conv_id;
END;
$$;
