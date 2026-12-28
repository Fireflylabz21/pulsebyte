-- ==========================================
-- ToonNews — Supabase Database Schema & RLS Policies
-- Matches the story_clusters pattern used by ingest_news.py
-- Run once in Supabase SQL Editor before enabling the cron workflow.
-- ==========================================

CREATE TABLE IF NOT EXISTS public.toon_news (
    id TEXT PRIMARY KEY,
    category VARCHAR(50) NOT NULL,
    headline TEXT NOT NULL,
    speech_roast TEXT NOT NULL,
    speech_deadpan TEXT NOT NULL,
    speech_eli5 TEXT NOT NULL,
    visual_gag TEXT NOT NULL,
    image_url TEXT,
    svg_markup TEXT,
    art_type VARCHAR(30) NOT NULL DEFAULT 'globe',
    source TEXT NOT NULL,
    source_url TEXT UNIQUE NOT NULL,
    facts TEXT[] NOT NULL,
    tone_safety VARCHAR(30) NOT NULL DEFAULT 'ok',
    laugh_count INTEGER NOT NULL DEFAULT 0,
    fire_count INTEGER NOT NULL DEFAULT 0,
    mind_blown_count INTEGER NOT NULL DEFAULT 0,
    clap_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS toon_news_created_at_idx
    ON public.toon_news (created_at DESC);

CREATE INDEX IF NOT EXISTS toon_news_category_idx
    ON public.toon_news (category);

ALTER TABLE public.toon_news ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Allow public read access on toon_news" ON public.toon_news;
CREATE POLICY "Allow public read access on toon_news"
    ON public.toon_news FOR SELECT
    USING (true);
