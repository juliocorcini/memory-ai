import type { VercelRequest, VercelResponse } from '@vercel/node';
import { GoogleGenerativeAI } from '@google/generative-ai';
import { getRouter } from '../src/router/CloudAiRouter.js';
import { buildMemoryAnalysisPrompt } from '../src/prompts/memoryAnalysis.js';
import { transcribeAudioBase64 } from '../src/lib/transcribeBase64.js';
import { parseAnalysisJson } from '../src/lib/parseAnalysisJson.js';
import type { AnalysisResponse } from '../src/router/types.js';

export const config = {
  api: { bodyParser: { sizeLimit: '25mb' } },
};

const MAX_AUDIO_BASE64_BYTES = 20 * 1024 * 1024;

const GEMINI_AUDIO_MODEL = 'gemini-3.1-flash-lite-preview';

function estimateDecodedBytes(base64: string): number {
  const len = base64.length;
  const padding = base64.endsWith('==') ? 2 : base64.endsWith('=') ? 1 : 0;
  return Math.floor((len * 3) / 4) - padding;
}

type AudioStrategy = 'auto' | 'gemini_multimodal' | 'fast_split';

function normalizeAudioStrategy(raw: unknown): AudioStrategy {
  if (raw === 'gemini_multimodal' || raw === 'fast_split' || raw === 'auto') {
    return raw;
  }
  return 'auto';
}

export default async function handler(
  req: VercelRequest,
  res: VercelResponse
): Promise<void> {
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Access-Control-Allow-Methods', 'POST, OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type');

  if (req.method === 'OPTIONS') {
    res.status(200).end();
    return;
  }
  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Method not allowed' });
    return;
  }

  try {
    const { audio, mimeType, language, date, strategy: strategyRaw } = req.body as {
      audio?: string;
      mimeType?: string;
      language?: string;
      date?: string;
      strategy?: string;
    };

    if (!audio || typeof audio !== 'string') {
      res.status(400).json({ error: 'Missing audio field (base64-encoded)' });
      return;
    }

    const decodedLen = estimateDecodedBytes(audio);
    if (decodedLen > MAX_AUDIO_BASE64_BYTES) {
      res.status(413).json({ error: 'Audio too large (max 20MB decoded)' });
      return;
    }

    const lang = language || 'pt-BR';
    const today = date || new Date().toISOString().slice(0, 10);
    const mime = typeof mimeType === 'string' && mimeType.trim().length > 0 ? mimeType.trim() : 'audio/mp4';
    const strategy = normalizeAudioStrategy(strategyRaw);

    if (strategy === 'fast_split') {
      const { transcription, analysis } = await fallbackTranscribeThenAnalyze(audio, lang, today);
      res.status(200).json({ transcription, analysis });
      return;
    }

    if (strategy === 'gemini_multimodal') {
      try {
        const geminiResult = await analyzeWithGeminiMultimodal(audio, mime, lang, today);
        res.status(200).json(geminiResult);
      } catch (geminiErr: unknown) {
        const msg = geminiErr instanceof Error ? geminiErr.message : String(geminiErr);
        console.error('analyze-audio Gemini-only path failed:', msg);
        res.status(502).json({
          error: 'Gemini multimodal analysis failed',
          detail: msg,
        });
      }
      return;
    }

    try {
      const geminiResult = await analyzeWithGeminiMultimodal(audio, mime, lang, today);
      res.status(200).json(geminiResult);
      return;
    } catch (geminiErr: unknown) {
      const msg = geminiErr instanceof Error ? geminiErr.message : String(geminiErr);
      console.error('analyze-audio Gemini path failed, falling back:', msg);
    }

    const { transcription, analysis } = await fallbackTranscribeThenAnalyze(audio, lang, today);
    res.status(200).json({ transcription, analysis });
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : String(err);
    console.error('analyze-audio error:', msg);

    if (msg.startsWith('ALL_PROVIDERS_EXHAUSTED')) {
      res.status(503).json({
        error: 'All AI providers are currently unavailable. Try again later.',
        code: 'ALL_PROVIDERS_EXHAUSTED',
      });
      return;
    }

    res.status(500).json({ error: 'Internal processing error', detail: msg });
  }
}

async function analyzeWithGeminiMultimodal(
  audioBase64: string,
  mimeType: string,
  language: string,
  date: string
): Promise<{ transcription: string; analysis: AnalysisResponse & { _meta?: { provider: string; latencyMs: number } } }> {
  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) {
    throw new Error('GEMINI_API_KEY not set');
  }

  const systemPrompt = buildMemoryAnalysisPrompt(language, date);
  const genAI = new GoogleGenerativeAI(apiKey);
  const model = genAI.getGenerativeModel({
    model: GEMINI_AUDIO_MODEL,
    systemInstruction: systemPrompt,
    generationConfig: {
      temperature: 0.3,
      maxOutputTokens: 8192,
      responseMimeType: 'application/json',
    },
  });

  const userText = [
    'Listen to this audio recording of a personal note.',
    'First transcribe it accurately, then analyze the content.',
    '',
    'CRITICAL: The speaker may mumble, use informal speech, mix languages, or speak unclearly.',
    'Produce a CLEAN, CORRECTED transcription — fix grammar, add punctuation, and resolve unclear words using context.',
    'Similar-sounding wrong words MUST be fixed (e.g. "fundo de olvido"→"fone de ouvido").',
    'The "transcription" field must contain what the person MEANT to say, not a raw literal transcript.',
    '',
    'SUMMARY: Write in FIRST PERSON ("Vou comprar...", "Preciso..."). NEVER use "A pessoa" or third person.',
    'TITLE: Include a short, specific, display-ready root "title" and a short independent "title" for every segment.',
    '',
    'Return a single JSON object with this exact shape (root keys):',
    '{"transcription":"<FIXED, clean transcript>","is_single_topic":true,"title":"<short title>","summary":"<1st person summary>","segments":[{"title":"<segment title>","text":"<segment text>"}]}',
    'Each segment "text" must also contain corrected text. Follow the field names and rules from your system instructions.',
  ].join('\n');

  const startMs = Date.now();
  const result = await model.generateContent([
    { inlineData: { mimeType, data: audioBase64 } },
    { text: userText },
  ]);

  const raw = result.response.text();
  const parsed = parseAnalysisJson(raw);
  const transcription =
    typeof parsed.transcription === 'string' && parsed.transcription.trim().length > 0
      ? parsed.transcription.trim()
      : '';

  if (!transcription) {
    throw new Error('GEMINI_AUDIO_NO_TRANSCRIPTION');
  }

  const analysisBody: AnalysisResponse = {
    transcription: parsed.transcription,
    is_single_topic: parsed.is_single_topic,
    title: parsed.title,
    summary: parsed.summary,
    segments: parsed.segments,
  };

  const latencyMs = Date.now() - startMs;
  return {
    transcription,
    analysis: {
      ...analysisBody,
      _meta: { provider: 'gemini-multimodal-audio', latencyMs },
    },
  };
}

async function fallbackTranscribeThenAnalyze(
  audioBase64: string,
  language: string,
  date: string
): Promise<{
  transcription: string;
  analysis: AnalysisResponse & { _meta?: { provider: string; latencyMs: number } };
}> {
  const tr = await transcribeAudioBase64(audioBase64, language);
  const text = (tr.transcription || '').trim();
  if (!text) {
    throw new Error('Transcription produced empty text');
  }

  const router = getRouter();
  const analyzed = await router.analyzeMemory(text, language, date, 'critical');

  return {
    transcription: text,
    analysis: {
      ...analyzed.response,
      _meta: { provider: `${tr.provider}+${analyzed.provider}`, latencyMs: analyzed.latencyMs },
    },
  };
}
