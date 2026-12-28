"""
ToonNews Multi-Agent Creative Studio & Automated Cartoon Generator
- Agent 1: Triage, Safety & Facts (Gemini 2.5 Flash)
- Agent 2: Comedy Writer & Art Director (Claude Sonnet / Gemini Pro)
- Agent 3: Cartoon Artist & Packager (Generates feed.json and optional art assets)
"""

import os
import sys
import json
import datetime
import feedparser
from google import genai

GEMINI_API_KEY = os.environ.get("GEMINI_API_KEY")

if not GEMINI_API_KEY:
    print("Error: Missing GEMINI_API_KEY environment variable.")
    sys.exit(1)

client = genai.Client(api_key=GEMINI_API_KEY.strip())

RSS_FEEDS = [
    ("Tech", "https://techcrunch.com/feed/"),
    ("Economy", "https://www.marketwatch.com/rss/topstories"),
    ("Politics", "http://rss.cnn.com/rss/cnn_allpolitics.rss"),
    ("Science", "https://www.sciencedaily.com/rss/top/science.xml"),
    ("Sports", "https://www.espn.com/espn/rss/news"),
    ("World", "http://feeds.bbci.co.uk/news/world/rss.xml")
]

TRIAGE_PROMPT = """
You are the Editorial Triage & Safety Director for ToonNews.
Given a list of raw news items, return a JSON array of up to 12 unique, high-interest stories balanced across categories.

Rules:
- Reject duplicates and low-substance clickbait.
- Set `toneSafety` to:
  - "skip" for mass tragedies, graphic violence, active grief, or sensitive crimes (exclude from output).
  - "neutral-explainer" for serious geopolitical, disaster, or public-health stories.
  - "ok" for tech, economy, sports, pop culture, science, gaming, travel, and lighthearted politics.
- For each kept story, extract exactly 3 concise, strictly neutral factual bullet points (`facts`).

Output valid JSON array only. Schema per item:
[
  {
    "id": "string",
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
You are the Lead Comedy Writer & Art Director for ToonNews, a sharp daily editorial cartoon app in the spirit of The New Yorker meets modern internet memes.

For each vetted news story provided, add:
1. `headline`: a punchy, scroll-stopping headline (max 14 words, no clickbait).
2. `speech`: an object with 3 distinct speech-bubble captions (max 14 words each, wrapped in curly quotes):
   - `roast`: dry, witty satire.
   - `deadpan`: understated, matter-of-fact irony.
   - `eli5`: playful, plain-English explanation.
3. `visualGag`: one concrete, funny visual scene description for an illustrator. NO text, NO labels, NO speech bubbles inside the scene.
4. `artType`: choose from `chart|robot|globe|trophy|rocket|gamepad|leaf`.

Output valid JSON array only.
"""

def fetch_raw_news():
    items = []
    for category, rss_url in RSS_FEEDS:
        try:
            parsed = feedparser.parse(rss_url)
            for entry in parsed.entries[:3]:
                items.append({
                    "category": category,
                    "rawHeadline": entry.get("title", ""),
                    "source": parsed.feed.get("title", "News Feed"),
                    "sourceUrl": entry.get("link", "")
                })
        except Exception as e:
            print(f"Error fetching RSS {rss_url}: {e}")
    return items

def run_triage_agent(raw_items):
    prompt = f"{TRIAGE_PROMPT}\n\nRAW ITEMS:\n{json.dumps(raw_items)}"
    response = client.models.generate_content(
        model="gemini-2.5-flash",
        contents=prompt
    )
    text = response.text.strip()
    if text.startswith("```json"): text = text[7:]
    if text.startswith("```"): text = text[3:]
    if text.endswith("```"): text = text[:-3]
    return json.loads(text.strip())

def run_comedy_agent(vetted_items):
    prompt = f"{COMEDY_WRITER_PROMPT}\n\nVETTED ITEMS:\n{json.dumps(vetted_items)}"
    response = client.models.generate_content(
        model="gemini-2.5-flash",
        contents=prompt
    )
    text = response.text.strip()
    if text.startswith("```json"): text = text[7:]
    if text.startswith("```"): text = text[3:]
    if text.endswith("```"): text = text[:-3]
    return json.loads(text.strip())

def main():
    print("Starting ToonNews Multi-Agent Creative Studio Pipeline...")
    raw_items = fetch_raw_news()
    if not raw_items:
        print("No raw items fetched. Exiting.")
        return

    print(f"Fetched {len(raw_items)} raw items. Running Triage & Safety Agent...")
    vetted_items = run_triage_agent(raw_items)
    print(f"Vetted {len(vetted_items)} stories. Running Comedy Writer & Art Director Agent...")

    final_feed = []
    for i, item in enumerate(vetted_items):
        if item.get("toneSafety") == "skip":
            continue
        try:
            enhanced = run_comedy_agent([item])[0]
            enhanced["id"] = f"toon-{datetime.datetime.utcnow().strftime('%Y%m%d')}-{i+1:03d}"
            enhanced["imageUrl"] = "https://images.unsplash.com/photo-1542838132-92c53300491e?auto=format&fit=crop&w=800&q=80"
            enhanced["svgMarkup"] = f"<svg viewBox=\"0 0 260 190\" xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"260\" height=\"190\" fill=\"#fef08a\"/><text x=\"130\" y=\"95\" font-size=\"14\" text-anchor=\"middle\" fill=\"#18181b\">{enhanced.get('category', 'News')}</text></svg>"
            final_feed.append(enhanced)
        except Exception as e:
            print(f"Error processing item {item.get('rawHeadline')}: {e}")

    output_path = "feed.json"
    with open(output_path, "w", encoding="utf-8") as f:
        json.dump(final_feed, f, indent=2)

    print(f"Successfully generated {len(final_feed)} ToonNews stories and saved to {output_path}!")

if __name__ == "__main__":
    main()
