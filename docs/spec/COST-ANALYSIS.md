# Memory AI — Cost Analysis v5

**Version:** 5.0 (AI-First Redesign)
**Date:** 2026-04-25

---

## 1. Per-Feature Cost Breakdown

| Feature | Free Tier (On-Device) | Cost | Pro Tier (Cloud) | Cost/user/mo |
|---------|----------------------|------|------------------|-------------|
| F01: Voice Capture | MediaRecorder + Gemma 4 (native audio) | $0 | + cloud backup | Storage $ |
| F02: Text Input | EditText | $0 | Same | $0 |
| F03: Stream Splitting | **On-device LLM (Gemma 4 E2B)** | $0 | Cloud LLM (higher quality) | ~$0.05 |
| F04: Categorization | **On-device LLM (Gemma 4 E2B)** | $0 | Cloud LLM | ~$0.10 |
| F05: Full-Text Search | SQLite FTS5 | $0 | Same | $0 |
| F06: Export & Backup | Local file operations | $0 | Same | $0 |
| F07: Meaning Engine | **On-device LLM (Gemma 4 E2B)** | $0 | Cloud LLM-enhanced | ~$0.20 |
| F08: Time Intelligence | **On-device LLM (Gemma 4 E2B)** | $0 | Same (on-device sufficient) | $0 |
| F09: Entity Extraction | **On-device LLM (Gemma 4 E2B)** | $0 | Cloud LLM NER | ~$0.05 |
| F10: Semantic Search | EmbeddingGemma/MiniLM on-device | $0 | Cloud embeddings | ~$0.05 |
| F11: Memory Chains | Embedding similarity (batch) | $0 | Same | $0 |
| F12: Conversational Asst. | **On-device LLM (basic)** | $0 | Full RAG + Cloud LLM | **~$0.50** |
| F13: People Hub | SQL queries | $0 | Same | $0 |
| F14: Smart Reminders | AlarmManager / WorkManager | $0 | Same | $0 |
| F15: Memory Conflicts | **On-device LLM entity matching** | $0 | Cloud LLM comparison | ~$0.02 |
| F16: Weekly Digest | **On-device Gemma 4** | $0 | Cloud LLM-generated | ~$0.05 |
| F17: Share Intent | Android Intent Filter | $0 | Same | $0 |
| F18: Photo + OCR | ML Kit on-device | $0 | Cloud vision | ~$0.10 |
| F19: On-Demand Reports | **On-device Gemma 4** | $0 | Cloud LLM (richer insights) | ~$0.10 |
| F20: Android Widgets | AppWidgetProvider + Room queries | $0 | Same | $0 |
| F21: Meeting Mode | **Gemma 4 E4B (progressive chunks)** | $0 | Cloud transcription | ~$0.50 |
| F22: Bulk Import | **Gemma 4 E2B text separation** | $0 | Cloud LLM | ~$0.05 |
| F23: Processing Notifs | NotificationCompat (local) | $0 | Same | $0 |
| F24: Location Tagging | FusedLocationProvider + Geocoder | $0 | Same | $0 |

### Key Insight

**ALL 24 features cost $0 on the free tier.** The on-device LLM (Gemma 4 E2B) handles ALL intelligence features at zero infrastructure cost. Pro tier adds cloud-enhanced quality for features like the Conversational Assistant and enhanced Meaning Engine.

### What Changed from v3 (Regex/Rules-based)

| Feature | v3 (old) | v4 (new) |
|---------|----------|----------|
| F03 Stream Splitting | VAD + regex discourse markers | On-device LLM |
| F04 Categorization | Keyword rules + TFLite | On-device LLM |
| F07 Meaning Engine | Rule patterns + keyword matching | On-device LLM |
| F08 Time Intelligence | Regex date parser per language | On-device LLM |
| F09 Entity Extraction | Regex + small ONNX NER | On-device LLM |
| F12 Conversational Asst. | Template-based queries | On-device LLM (basic) |

**Cost impact:** Still $0 for all free tier — the LLM runs on the user's phone. No server costs.

---

## 2. New Cost: Model Storage

The AI-first approach trades model download size for quality and simplicity.

| Model | Size | When Downloaded | Mandatory |
|-------|------|----------------|-----------|
| Gemma 4 E2B (q4) | ~1.6GB | After first memory saved | Yes (transcription + LLM, Quality mode) |
| **Whisper.cpp** (base Q8_0) | **~78MB** | With Gemma (first-launch WiFi bundle) | Yes (STT for **>30s** + meetings) |
| EmbeddingGemma | ~600MB | After first search | No (semantic search) |
| ML Kit OCR | ~10MB | First photo capture | No |
| **Total (core on-device stack)** | **~2.7GB** order-of-magnitude (Gemma + Whisper + headroom) | Progressive (first week) | |

### User Device Cost
- Storage: **~2.7GB** on device including **Whisper** (acceptable for modern phones with 64-128GB+)
- RAM during inference: ~2-3GB for Gemma; add **~190MB** when **Whisper** STT is active (sequential, not concurrent)
- Battery: higher during AI processing (mitigated by background-only processing)

### Lighter Alternative (Lean Launch)
For users who can't handle the full **~2.7GB** **Gemma + Whisper** download, a **Lean** mode may defer large models and rely on **cloud** understanding when online (Groq free tier, etc.); basic save when offline. Exact lean bundle is a **product decision**—it is **not** the same as the default on-device **Whisper.cpp** + Gemma pipeline in this spec.

---

## 3. Infrastructure Cost by Scale (Unchanged)

### Scenario A: Personal Use (just you)

| Component | Service | Cost |
|-----------|---------|------|
| Everything | On-device | **$0** |

All AI processing is on-device. Zero server, zero API, zero cloud.

### Scenario B: 100 Free Users + 10 Pro

| Component | Service | Monthly cost |
|-----------|---------|-------------|
| Database (accounts) | Supabase free (500MB) | $0 |
| Media backup | Cloudflare R2 free (10GB) | $0 |
| API | Cloudflare Workers free (100K req/day) | $0 |
| LLM (10 Pro users × ~30 queries) | Groq free tier | $0 |
| Push | FCM | $0 |
| **Total** | | **$0** |

### Scenario C: 1,000 Free + 100 Pro

| Component | Service | Monthly cost |
|-----------|---------|-------------|
| Database | Supabase Pro or Turso paid | ~$25 |
| Media backup | R2 (within free or ~$5) | ~$5 |
| API | Workers paid ($5 base) | ~$5 |
| LLM (100 Pro × ~30 queries) | Groq paid (~$0.05/1M tokens) | ~$15 |
| Transcription (cloud fallback) | Groq Whisper | ~$20 |
| Push | FCM | $0 |
| **Total** | | **~$70/mo** |
| **Pro MRR** (100 × $6.99) | | **$699/mo** |
| **Margin** | | **~90%** |

### Scenario D: 10,000 Free + 1,000 Pro

| Component | Service | Monthly cost |
|-----------|---------|-------------|
| Database | Turso/Supabase scaled | ~$50 |
| Media | R2 (~100GB) | ~$15 |
| API | Workers paid | ~$20 |
| LLM | Groq/Gemini paid | ~$200 |
| Transcription | Cloud Whisper (Pro only) | ~$150 |
| Push | FCM | $0 |
| **Total** | | **~$435/mo** |
| **Pro MRR** (1,000 × $6.99) | | **$6,990/mo** |
| **Margin** | | **~94%** |

---

## 4. The $0 Strategy (Updated)

### How to Run Memory AI for Literally $0

1. **ALL AI processing on-device** — Gemma 4 E2B (native audio + LLM) + EmbeddingGemma
2. **No cloud backend** — local-only, no sync, no accounts
3. **No LLM API calls** — on-device LLM handles everything
4. **Distribute via Play Store** — $25 one-time fee only
5. **ML models hosted on GitHub Releases or Hugging Face** — free bandwidth

**Total ongoing cost: $0/month**

This works perfectly for:
- Personal use
- Beta testing with friends
- Initial 100-500 users (all free tier)

### When $0 Breaks

| Trigger | Why | Solution |
|---------|-----|---------|
| Pro users want cloud sync | Need a database + API | Supabase free → $0 until 500MB |
| Pro users want better AI | Need Cloud LLM API | Groq free tier → $0 until rate limits |
| Media backup requested | Need object storage | R2 free → $0 until 10GB |
| > 50K MAU auth | Supabase auth limit | Upgrade → ~$25/mo |

---

## 5. On-Device AI Quality Assessment (Updated)

### Transcription Options

| Tier | Engine | When | Footprint (reference) |
|------|--------|------|------------------------|
| **Short** (≤**30s**) | **Gemma 4** native audio | One-call transcription + analysis | Part of E2B download |
| **Long** (>**30s**, ≤**10 min**) | **Whisper.cpp** base **Q8_0** → text → **Gemma 4** | Two-pass: STT then LLM | **~78MB** on disk, **~190MB** RAM at STT (not concurrent with Gemma) |
| **Meeting** (5-min chunks) | **Whisper.cpp** (batch + **30s/5s** stream for partials) → **Gemma 4** | See AI-PIPELINE.md | Same **Whisper** model |

**Recommendation:** Bundle **Gemma 4 E2B + Whisper base Q8_0** for the default **Quality** path (see ARCHITECTURE.md). Cloud STT/LLM remains a **Pro** or **fallback** cost line item, not the primary offline design.

### Unified LLM: Gemma 4 E2B (4-bit quantized)

| Aspect | Assessment |
|--------|-----------|
| Category accuracy | ~85-90% (better than separate classifier) |
| Entity extraction | ~80-85% (better than small ONNX NER for multi-language) |
| Date resolution | ~90%+ (much better than regex across languages) |
| Intent/meaning | ~80-85% (dramatically better than keyword matching) |
| Multi-language | Excellent (no per-language code needed) |
| JSON reliability | ~85-90% valid JSON (repair step handles rest) |
| Inference time | ~5-15s per memory (mid-range device) |
| RAM during inference | ~2-3GB |

**Key advantage over v3 regex approach:** Quality is CONSISTENT across all languages. Portuguese, English, Spanish, French — all work with the SAME quality. No per-language rules to maintain.

### Embeddings: EmbeddingGemma vs MiniLM

| Aspect | EmbeddingGemma | MiniLM-L6-v2 |
|--------|---------------|-------------|
| Size | ~600MB | ~80MB |
| Quality (English) | Excellent | Good |
| Quality (Multilingual) | Excellent | Decent |
| Dimensions | Flexible (64-768) | Fixed 384 |
| Inference | ~100-200ms | ~50-100ms |

**Recommendation:** Start with MiniLM (lighter fallback). Upgrade to EmbeddingGemma when user has many memories and multilingual needs.

---

## 6. Cost Optimization Strategies

### Strategy 1: On-Device First (Foundation)
Free tier users get 100% on-device processing via Gemma 4 E2B. Quality is GREAT (not just "good enough"). Pro users get cloud-enhanced quality for edge cases.

### Strategy 2: Progressive Model Download
Don't download the full **~2.7GB** stack at once if UX requires phasing (policy choice):
1. **Day 1:** **Gemma + Whisper** when ready — core **Quality** path for ≤30s (Gemma) and **>30s** (Whisper → Gemma)
2. **After first search:** EmbeddingGemma/MiniLM (80-600MB) — semantic search

### Strategy 3: Battery-Aware Processing
- When device is charging: process immediately with full LLM
- When on battery: queue processing, run in batches
- User can configure: "Process only while charging" (saves battery)

### Strategy 4: Lean Launch Mode
For initial release, offer two download options:
- **Full AI** (~**2.7GB** w/ Gemma+Whisper): Best quality, fully offline
- **Lean** (smaller subset + cloud): Basic on-device + cloud AI when online (product decision)

---

## 7. Revenue Breakeven (Unchanged)

| Users (Pro) | MRR | Infra cost | Profit/Loss |
|-------------|-----|-----------|-------------|
| 0 | $0 | $0 | $0 (personal use) |
| 10 | $70 | $0 | +$70 |
| 50 | $350 | ~$25 | +$325 |
| 100 | $699 | ~$70 | +$629 |
| 500 | $3,495 | ~$250 | +$3,245 |
| 1,000 | $6,990 | ~$435 | +$6,555 |

**Breakeven: 1 Pro user** (since free tier costs $0).

---

*The AI-first cost architecture maintains the $0 personal use target while delivering dramatically better quality. The tradeoff is a larger on-device download (**~2.7GB** with **Whisper** + Gemma) — acceptable for modern phones and a quality-first app.*
