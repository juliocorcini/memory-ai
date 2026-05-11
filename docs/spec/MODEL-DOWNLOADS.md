# Model Downloads — Memory AI

## Overview

Memory AI uses on-device AI models for speech-to-text (Whisper) and language understanding (Gemma).
Models are downloaded directly from Hugging Face via HTTPS and stored in the app's internal storage.

## Storage Location

```
context.filesDir/ai_models/
├── ggml-tiny.bin          # Whisper Tiny
├── ggml-base.bin          # Whisper Base
├── ggml-small.bin         # Whisper Small
├── gemma-4-E2B-it.litertlm  # Gemma 4 E2B
└── gemma-4-E4B-it.litertlm  # Gemma 4 E4B
```

## Available Models

### Whisper (Speech-to-Text)

| Model | File | Size | RAM | URL |
|-------|------|------|-----|-----|
| Whisper Tiny | ggml-tiny.bin | ~75 MB | 2 GB+ | `huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin` |
| Whisper Base | ggml-base.bin | ~142 MB | 3 GB+ | `huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin` |
| Whisper Small | ggml-small.bin | ~466 MB | 4 GB+ | `huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small.bin` |

### Gemma (LLM - Language Understanding)

| Model | File | Size | RAM | SHA256 |
|-------|------|------|-----|--------|
| Gemma 4 E2B | gemma-4-E2B-it.litertlm | ~2.77 GB | 6 GB+ | `ab7838cdfc8f77e54d8ca45eadceb20452d9f01e4bfade03e5dce27911b27e42` |
| Gemma 4 E4B | gemma-4-E4B-it.litertlm | ~3.65 GB | 8 GB+ | `f335f2bfd1b758dc6476db16c0f41854bd6237e2658d604cbe566bcefd00a7bc` |

## Download Flow

1. User taps "Download" on AI Status screen
2. App checks available disk space (model size + 100 MB buffer)
3. If not on Wi-Fi and model > 500 MB, show warning
4. Download starts with `.part` extension (atomic rename on success)
5. Progress updates every ~512 KB
6. After download, SHA256 is verified (for Gemma models)
7. `.part` file is renamed to final name
8. Model auto-loads after download

## Cancellation & Retry

- User can cancel an in-progress download (`.part` file is deleted)
- On failure, a "Retry" button appears
- Incomplete `.part` files are cleaned up on failure/cancellation

## Development / ADB Fallback

For development only, models can be pushed via ADB:
```bash
adb push gemma-4-E2B-it.litertlm /data/local/tmp/llm/
adb push ggml-base.bin /data/local/tmp/llm/
```

The `ModelManager.resolveGemmaPath()` and `resolveWhisperPath()` check internal storage first,
then fall back to the ADB path. This ADB path is NOT shown in the production UI.

## Recommendations by Device RAM

| Device RAM | Whisper | Gemma |
|-----------|---------|-------|
| < 4 GB | Tiny | Not supported |
| 4-6 GB | Base | E2B (marginal) |
| 6-8 GB | Base | E2B |
| 8+ GB | Small | E4B |
