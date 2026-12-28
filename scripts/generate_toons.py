"""
ToonNews Automated Multi-Agent Ingestion & Cartoon Synthesis Worker
Mirrors scripts/ingest_news.py for scheduled GitHub Actions execution:
- Fetches live RSS feeds across all 11 ToonNews categories
- Resolves destination article URLs and skips prohibited/duplicate stories
- Agent 1 (Triage, Safety & Facts): vets stories, sets toneSafety, extracts 3 neutral facts
- Agent 2 (Comedy Writer & Art Director): crafts headline, 3 speech tones, visual gag, artType
- Agent 3 (Cartoon Packager & Guardrails): validates schema, generates safe SVG + image fallback,
  and upserts into Supabase `toon_news` table
- Multi-LLM fallback: Primary Gemini -> Fallback Gemini -> Grok (xAI)
- Optional Sentry error tracking when SENTRY_DSN is configured

Usage:
  python scripts/generate_toons.py            # Production cron run (upserts to Supabase)
  python scripts/generate_toons.py --dry-run  # Local test (skips Supabase, writes feed.json)
"""

import argparse
import datetime
import hashlib
import html
import json
import os
import sys
import feedparser
import requests
import sentry_sdk
from google import genai
from supabase import Client, create_client

# Initialize Environment Variables
SUPABASE_URL = os.environ.get("SUPABASE_URL")
SUPABASE_SERVICE_ROLE_KEY = os.environ.get("SUPABASE_SERVICE_ROLE_KEY")
SENTRY_DSN = os.environ.get("SENTRY_DSN")

sentry_sdk.init(
    dsn=SENTRY_DSN,
    traces_sample_rate=1.0,
)

GEMINI_API_KEY = os.environ.get("GEMINI_API_KEY")
GEMINI_API_KEY_FALLBACK = os.environ.get("GEMINI_API_KEY_FALLBACK")
GROK_API_KEY = os.environ.get("GROK_API_KEY")

VALID_CATEGORIES = [
    "Politics",
    "Tech",
    "Economy",
    "World",
    "Sports",
    "Pop Culture",
    "Science",
    "Health",
    "Gaming",
    "Travel",
    "Climate",
]

VALID_ART_TYPES = {"chart", "robot", "globe", "trophy", "rocket", "gamepad", "leaf"}

RSS_FEEDS = {
    "Politics": [
        "https://news.google.com/rss/search?q=Politics+Policy&hl=en-US&gl=US&ceid=US:en",
        "https://feeds.bbci.co.uk/news/politics/rss.xml",
    ],
    "Tech": [
        "https://techcrunch.com/feed/",
        "https://feeds.bbci.co.uk/news/technology/rss.xml",
    ],
    "Economy": [
        "https://feeds.bbci.co.uk/news/business/rss.xml",
        "https://www.cnbc.com/id/100003114/device/rss/rss.xml",
    ],
    "World": [
        "https://feeds.bbci.co.uk/news/world/rss.xml",
        "https://feeds.npr.org/1004/rss.xml",
    ],
    "Sports": [
        "https://feeds.bbci.co.uk/news/sport/rss.xml",
        "https://www.espn.com/espn/rss/news",
    ],
    "Pop Culture": [
        "https://feeds.bbci.co.uk/news/entertainment_and_arts/rss.xml",
        "https://news.google.com/rss/search?q=Pop+Culture+Movies+Music&hl=en-US&gl=US&ceid=US:en",
    ],
    "Science": [
        "https://www.sciencedaily.com/rss/top/science.xml",
        "https://www.wired.com/feed/category/science/latest/rss",
    ],
    "Health": [
        "https://www.who.int/rss-feeds/news-english.xml",
        "https://news.google.com/rss/search?q=Health+Wellness+Study&hl=en-US&gl=US&ceid=US:en",
    ],
    "Gaming": [
        "https://www.gamespot.com/feeds/news/",
        "https://news.google.com/rss/search?q=Video+Games+Esports&hl=en-US&gl=US&ceid=US:en",
    ],
    "Travel": [
        "https://news.google.com/rss/search?q=Travel+Airlines+Tourism&hl=en-US&gl=US&ceid=US:en",
    ],
    "Climate": [
        "https://electrek.co/feed/",
        "https://news.google.com/rss/search?q=Climate+Clean+Energy+Environment&hl=en-US&gl=US&ceid=US:en",
    ],
}

CATEGORY_MEDIA = {
    "Politics": ("#fecaca", "https://images.unsplash.com/photo-1540910419892-4a36d2c3266c?auto=format&fit=crop&w=800&q=80"),
    "Tech": ("#bae6fd", "https://images.unsplash.com/photo-1518770660439-4636190af475?auto=format&fit=crop&w=800&q=80"),
    "Economy": ("#fef08a", "https://images.unsplash.com/photo-1542838132-92c53300491e?auto=format&fit=crop&w=800&q=80"),
    "World": ("#fef9c3", "https://images.unsplash.com/photo-1599839575945-a9e5af0c3fa5?auto=format&fit=crop&w=800&q=80"),
    "Sports": ("#fed7aa", "https://images.unsplash.com/photo-1530549387789-4c1017266635?auto=format&fit=crop&w=800&q=80"),
    "Pop Culture": ("#fbcfe8", "https://images.unsplash.com/photo-1492684223066-81342ee5ff30?auto=format&fit=crop&w=800&q=80"),
    "Science": ("#e9d5ff", "https://images.unsplash.com/photo-1507668077129-56e32842fceb?auto=format&fit=crop&w=800&q=80"),
    "Health": ("#c7d2fe", "https://images.unsplash.com/photo-1541781774459-bb2af2f05b55?auto=format&fit=crop&w=800&q=80"),
    "Gaming": ("#a7f3d0", "https://images.unsplash.com/photo-1538481199705-c710c4e965fc?auto=format&fit=crop&w=800&q=80"),
    "Travel": ("#fed7aa", "https://images.unsplash.com/photo-1436491865332-7a61a109cc05?auto=format&fit=crop&w=800&q=80"),
    "Climate": ("#e0f2fe", "https://images.unsplash.com/photo-1589465849834-0b190ffb972d?auto=format&fit=crop&w=800&q=80"),
}

PROHIBITED_KEYWORDS = [
    "porn", "porno", "pornography", "csam", "child sexual", "child abuse",
    "pedophile", "incest", "erotic", "nsfw", "rape", "sexually explicit",
]

STOP_WORDS = {
    "the", "a", "an", "and", "or", "but", "in", "on", "at", "to", "for",
    "with", "by", "from", "is", "are", "was", "were", "it", "this", "that",
    "as", "says", "said", "over", "after", "new", "just",
}

TRIAGE_PROMPT = """
You are Agent 1: the Editorial Triage & Safety Director for ToonNews.
Given a list of candidate raw news items, return a JSON array of up to 12 unique, high-interest stories balanced across categories.

STRICT EDITORIAL & SAFETY RULES:
- Reject duplicates, clickbait, NSFW/CSAM, and low-substance promotional items.
- Set `toneSafety` to:
  - "skip" for mass tragedies, graphic violence, active grief, self-harm, or sensitive crimes (exclude from output).
  - "neutral-explainer" for serious geopolitical, disaster, or public-health stories.
  - "ok" for tech, economy, sports, pop culture, science, gaming, travel, climate, and lighthearted politics.
- Preserve the exact `category`, `source`, and `sourceUrl` from the input item.
- For each kept story, extract EXACTLY 3 concise, strictly neutral factual bullet points (`facts`) grounded only in the provided headline/summary.

Output valid JSON array ONLY. Schema per item:
[
  {
    "category": "Politics|Tech|Economy|World|Sports|Pop Culture|Science|Health|Gaming|Travel|Climate",
    "rawHeadline": "string",
    "source": "string",
    "sourceUrl": "string",
    "facts": ["string", "string", "string"],
    "toneSafety": "ok|neutral-explainer"
  }
]
"""

COMEDY_WRITER_PROMPT = """
You are Agent 2: the Lead Comedy Writer & Art Director for ToonNews, a sharp daily editorial cartoon app in the spirit of The New Yorker meets modern internet memes.

Given ONE vetted news story (including its `toneSafety` and factual `facts`), return a JSON OBJECT only (not an array) containing:
1. `headline`: a punchy, scroll-stopping satirical headline (max 14 words, no clickbait, no punching down).
2. `speech`: an object with 3 distinct speech-bubble captions (max 14 words each, wrapped in curly quotes):
   - `roast`: dry, witty satire (keep respectful if `toneSafety` is "neutral-explainer").
   - `deadpan`: understated, matter-of-fact irony.
   - `eli5`: playful, plain-English explanation.
3. `visualGag`: one concrete, funny visual scene description for an illustrator. NO text, NO labels, NO speech bubbles inside the scene.
4. `artType`: choose EXACTLY one of `chart|robot|globe|trophy|rocket|gamepad|leaf`.

Output valid JSON object ONLY:
{
  "headline": "string",
  "speech": {
    "roast": "“string”",
    "deadpan": "“string”",
    "eli5": "“string”"
  },
  "visualGag": "string",
  "artType": "chart|robot|globe|trophy|rocket|gamepad|leaf"
}
"""


def contains_prohibited_content(text):
    """Checks for NSFW, CSAM, or prohibited harmful keywords."""
    if not text:
        return False
    lower_text = str(text).lower()
    return any(kw in lower_text for kw in PROHIBITED_KEYWORDS)


def resolve_final_url(url):
    """Follows redirects to resolve actual destination article URLs."""
    if not url:
        return url
    headers = {"User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"}
    for method in (requests.head, requests.get):
        try:
            response = method(url, headers=headers, allow_redirects=True, timeout=5)
            final_url = response.url
            if final_url and "news.google.com" not in final_url:
                return final_url
        except Exception:
            continue
    return url


def is_duplicate_toon(title, existing_titles):
    """Checks similarity against existing headlines using Jaccard token overlap (>= 0.35)."""
    def tokenize(text):
        words = "".join(c.lower() for c in text if c.isalnum() or c.isspace()).split()
        return {w for w in words if w not in STOP_WORDS}

    tokens_a = tokenize(title)
    if not tokens_a:
        return False

    for existing in existing_titles:
        tokens_b = tokenize(existing)
        if not tokens_b:
            continue
        intersection = tokens_a.intersection(tokens_b)
        union = tokens_a.union(tokens_b)
        jaccard = len(intersection) / len(union) if union else 0.0
        if jaccard >= 0.35 or tokens_a == tokens_b:
            return True
    return False


def strip_json_fences(raw_text):
    """Strips markdown code fences around JSON output."""
    text = raw_text.strip()
    if text.startswith("```json"):
        text = text[7:]
    elif text.startswith("```"):
        text = text[3:]
    if text.endswith("```"):
        text = text[:-3]
    return text.strip()


def call_gemini(api_key, prompt):
    """Calls Gemini using google-genai SDK with model fallbacks."""
    client = genai.Client(api_key=api_key.strip())
    models_to_try = ["gemini-2.5-flash", "gemini-2.0-flash", "gemini-1.5-flash"]
    last_error = None

    for model_name in models_to_try:
        try:
            print(f"Attempting ToonNews generation with model '{model_name}'...")
            response = client.models.generate_content(
                model=model_name,
                contents=prompt,
            )
            return json.loads(strip_json_fences(response.text))
        except Exception as e:
            print(f"Model '{model_name}' failed: {e}")
            last_error = e

    raise last_error


def call_grok(api_key, prompt):
    """Calls Grok (xAI) as fallback LLM."""
    headers = {
        "Content-Type": "application/json",
        "Authorization": f"Bearer {api_key.strip()}",
    }
    payload = {
        "model": "grok-beta",
        "messages": [
            {"role": "system", "content": "You are a ToonNews editorial agent that outputs strictly valid JSON only."},
            {"role": "user", "content": prompt},
        ],
        "temperature": 0.4,
    }
    response = requests.post("https://api.x.ai/v1/chat/completions", headers=headers, json=payload, timeout=30)
    response.raise_for_status()
    content = response.json()["choices"][0]["message"]["content"]
    return json.loads(strip_json_fences(content))


def call_llm_with_fallback(prompt, step_name):
    """Tries Primary Gemini -> Alternate Gemini -> Grok (xAI)."""
    if GEMINI_API_KEY:
        try:
            print(f"[{step_name}] Using Primary Gemini API key...")
            return call_gemini(GEMINI_API_KEY, prompt)
        except Exception as e:
            print(f"[{step_name}] Primary Gemini key failed: {e}")

    if GEMINI_API_KEY_FALLBACK:
        try:
            print(f"[{step_name}] Using Alternate Gemini API key...")
            return call_gemini(GEMINI_API_KEY_FALLBACK, prompt)
        except Exception as e:
            print(f"[{step_name}] Alternate Gemini key failed: {e}")

    if GROK_API_KEY:
        try:
            print(f"[{step_name}] Using Grok (xAI) fallback key...")
            return call_grok(GROK_API_KEY, prompt)
        except Exception as e:
            print(f"[{step_name}] Grok fallback key failed: {e}")

    raise RuntimeError(f"Critical Error: All LLM providers failed during {step_name}.")


def fetch_raw_news(existing_urls, existing_titles, max_per_category=2):
    """Fetches fresh, non-duplicate, safety-screened RSS entries across all 11 categories."""
    items = []
    for category, feed_urls in RSS_FEEDS.items():
        collected_for_cat = 0
        for rss_url in feed_urls:
            if collected_for_cat >= max_per_category:
                break
            try:
                parsed = feedparser.parse(rss_url)
                source_title = parsed.feed.get("title", category)
                for entry in parsed.entries[:5]:
                    if collected_for_cat >= max_per_category:
                        break
                    raw_link = entry.get("link", "").strip()
                    title = entry.get("title", "").strip()
                    summary = entry.get("summary", "").strip()

                    if not raw_link or not title:
                        continue
                    if raw_link in existing_urls:
                        continue
                    if contains_prohibited_content(title) or contains_prohibited_content(summary):
                        print(f"[{category}] Skipping prohibited content: {title}")
                        continue
                    if is_duplicate_toon(title, existing_titles):
                        continue

                    resolved_link = resolve_final_url(raw_link)
                    if resolved_link in existing_urls:
                        continue

                    items.append({
                        "category": category,
                        "rawHeadline": title,
                        "summary": summary[:400],
                        "source": source_title[:80],
                        "sourceUrl": resolved_link,
                    })
                    existing_urls.add(raw_link)
                    existing_urls.add(resolved_link)
                    existing_titles.add(title)
                    collected_for_cat += 1
            except Exception as e:
                print(f"[{category}] Error fetching RSS {rss_url}: {e}")
    return items


def build_svg_markup(category, art_type):
    """Generates clean, XML-escaped category-themed SVG placeholder artwork."""
    bg_color, _ = CATEGORY_MEDIA.get(category, ("#fef08a", ""))
    safe_category = html.escape(category)
    safe_art = html.escape(art_type.upper())
    return (
        f'<svg viewBox="0 0 260 190" xmlns="http://www.w3.org/2000/svg">'
        f'<rect width="260" height="190" rx="16" fill="{bg_color}"/>'
        f'<circle cx="130" cy="82" r="34" fill="#18181b" fill-opacity="0.1"/>'
        f'<text x="130" y="88" font-size="13" font-weight="bold" text-anchor="middle" fill="#18181b">{safe_art}</text>'
        f'<text x="130" y="138" font-size="15" font-weight="bold" text-anchor="middle" fill="#18181b">{safe_category} Toon</text>'
        f'</svg>'
    )


def build_toon_id(source_url):
    """Builds a deterministic date-prefixed ID so reruns stay idempotent."""
    date_part = datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%d")
    url_hash = hashlib.sha256(source_url.encode("utf-8")).hexdigest()[:8]
    return f"toon-{date_part}-{url_hash}"


def validate_toon_record(record):
    """Agent 3 guardrail checks before persisting to Supabase."""
    errors = []
    headline = record.get("headline", "")
    if not headline or len(headline.split()) > 18:
        errors.append("Invalid or overly long headline.")
    if record.get("category") not in VALID_CATEGORIES:
        errors.append(f"Invalid category: {record.get('category')}")
    if record.get("art_type") not in VALID_ART_TYPES:
        errors.append(f"Invalid art_type: {record.get('art_type')}")

    facts = record.get("facts", [])
    if not isinstance(facts, list) or len(facts) != 3 or not all(str(f).strip() for f in facts):
        errors.append("facts must contain exactly 3 non-empty strings.")

    for field_name in ("headline", "speech_roast", "speech_deadpan", "speech_eli5", "visual_gag"):
        value = record.get(field_name, "")
        if not value or not str(value).strip():
            errors.append(f"Missing field: {field_name}")
        elif contains_prohibited_content(value):
            errors.append(f"Prohibited content detected in {field_name}.")

    for fact in facts if isinstance(facts, list) else []:
        if contains_prohibited_content(fact):
            errors.append("Prohibited content detected in facts.")

    return len(errors) == 0, errors


def run_triage_agent(raw_items):
    """Agent 1: vet stories, filter unsafe items, and extract 3 neutral facts."""
    prompt = f"{TRIAGE_PROMPT}\n\nRAW ITEMS:\n{json.dumps(raw_items)}"
    result = call_llm_with_fallback(prompt, "Agent 1 - Triage")
    if not isinstance(result, list):
        raise ValueError("Agent 1 expected a JSON array.")
    return result


def run_comedy_agent(vetted_item):
    """Agent 2: write satirical headline, 3 speech tones, visual gag, and artType."""
    prompt = f"{COMEDY_WRITER_PROMPT}\n\nVETTED ITEM:\n{json.dumps(vetted_item)}"
    result = call_llm_with_fallback(prompt, "Agent 2 - Comedy Writer")
    if isinstance(result, list) and result:
        result = result[0]
    if not isinstance(result, dict):
        raise ValueError("Agent 2 expected a JSON object.")
    return result


def run_toonnews_pipeline(dry_run=False):
    print("Starting ToonNews Multi-Agent Cron Pipeline (11 categories, Multi-LLM fallback, Supabase sync)...")

    supabase: Client | None = None
    existing_urls: set[str] = set()
    existing_titles: set[str] = set()

    if not dry_run:
        if not SUPABASE_URL or not SUPABASE_SERVICE_ROLE_KEY:
            print("Error: Missing Supabase environment variables (SUPABASE_URL or SUPABASE_SERVICE_ROLE_KEY).")
            sys.exit(1)
        supabase = create_client(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY)

        existing_rows = supabase.table("toon_news").select("source_url, headline").execute()
        if existing_rows.data:
            existing_urls = {row["source_url"] for row in existing_rows.data if row.get("source_url")}
            existing_titles = {row["headline"] for row in existing_rows.data if row.get("headline")}
        print(f"Found {len(existing_urls)} existing ToonNews URLs and {len(existing_titles)} headlines for deduplication.")

    raw_items = fetch_raw_news(existing_urls, existing_titles)
    if not raw_items:
        print("No fresh candidate articles found. Exiting cleanly.")
        return

    print(f"Fetched {len(raw_items)} candidate articles across categories. Running Agent 1 (Triage & Safety)...")
    vetted_items = run_triage_agent(raw_items)
    print(f"Agent 1 vetted {len(vetted_items)} stories. Running Agent 2 (Comedy) & Agent 3 (Packager)...")

    packaged_records = []
    inserted_count = 0

    for item in vetted_items:
        tone_safety = item.get("toneSafety", "ok")
        if tone_safety == "skip":
            continue

        category = item.get("category", "World")
        if category not in VALID_CATEGORIES:
            category = "World"

        source_url = item.get("sourceUrl", "").strip()
        if not source_url:
            continue

        try:
            creative = run_comedy_agent(item)
            speech = creative.get("speech", {}) if isinstance(creative.get("speech"), dict) else {}
            art_type = str(creative.get("artType", "globe")).lower().strip()
            if art_type not in VALID_ART_TYPES:
                art_type = "globe"

            headline = str(creative.get("headline", "")).strip()
            if is_duplicate_toon(headline, existing_titles):
                print(f"[{category}] Duplicate headline after comedy synthesis ('{headline}'). Skipping.")
                continue

            _, image_url = CATEGORY_MEDIA.get(category, ("#fef08a", CATEGORY_MEDIA["Economy"][1]))
            record = {
                "id": build_toon_id(source_url),
                "category": category,
                "headline": headline,
                "speech_roast": str(speech.get("roast", "")).strip(),
                "speech_deadpan": str(speech.get("deadpan", "")).strip(),
                "speech_eli5": str(speech.get("eli5", "")).strip(),
                "visual_gag": str(creative.get("visualGag", "")).strip(),
                "image_url": image_url,
                "svg_markup": build_svg_markup(category, art_type),
                "art_type": art_type,
                "source": str(item.get("source", category)).strip()[:80],
                "source_url": source_url,
                "facts": [str(f).strip() for f in item.get("facts", [])[:3]],
                "tone_safety": tone_safety if tone_safety in ("ok", "neutral-explainer") else "ok",
            }

            is_valid, errors = validate_toon_record(record)
            if not is_valid:
                print(f"[{category}] Guardrails rejected toon ('{headline}'): {', '.join(errors)}")
                continue

            packaged_records.append(record)
            existing_titles.add(headline)

            if not dry_run and supabase is not None:
                supabase.table("toon_news").upsert(record, on_conflict="source_url").execute()
                inserted_count += 1
                print(f"[{category}] Upserted toon {record['id']} - '{headline}'")
            else:
                print(f"[{category}] (dry-run) Validated toon {record['id']} - '{headline}'")

        except Exception as e:
            print(f"[{category}] Failed to generate toon for '{item.get('rawHeadline', 'unknown')}': {e}")
            sentry_sdk.capture_exception(e)

    if dry_run:
        with open("feed.json", "w", encoding="utf-8") as f:
            json.dump(packaged_records, f, indent=2, ensure_ascii=False)
        print(f"Dry run complete! Wrote {len(packaged_records)} validated toons to feed.json.")
    else:
        print(f"Pipeline Execution Complete! Upserted {inserted_count} new ToonNews stories to Supabase.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="ToonNews automated multi-agent ingestion worker")
    parser.add_argument("--dry-run", action="store_true", help="Skip Supabase and write validated output to feed.json")
    args = parser.parse_args()

    try:
        run_toonnews_pipeline(dry_run=args.dry_run)
    except Exception as exc:
        sentry_sdk.capture_exception(exc)
        raise
