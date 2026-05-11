import Groq from 'groq-sdk';

const WHISPER_LANG_MAP: Record<string, string> = {
  'pt-br': 'pt', 'pt-pt': 'pt', 'brazilian portuguese': 'pt',
  'en-us': 'en', 'en-gb': 'en', 'es-es': 'es', 'es-mx': 'es',
  'fr-fr': 'fr', 'de-de': 'de', 'it-it': 'it', 'ja-jp': 'ja',
  'ko-kr': 'ko', 'zh-cn': 'zh', 'zh-tw': 'zh',
};

function normalizeWhisperLang(lang?: string): string {
  if (!lang) return 'pt';
  const lower = lang.toLowerCase().trim();
  if (WHISPER_LANG_MAP[lower]) return WHISPER_LANG_MAP[lower];
  const short = lower.slice(0, 2);
  if (short.length === 2 && /^[a-z]{2}$/.test(short)) return short;
  return 'pt';
}

export async function transcribeAudioBase64(
  audioBase64: string,
  language?: string
): Promise<{ transcription: string; provider: string }> {
  const apiKey = process.env.GROQ_API_KEY;
  if (!apiKey) {
    return transcribeWithGeminiRest(audioBase64, language);
  }

  const whisperLang = normalizeWhisperLang(language);
  const audioBuffer = Buffer.from(audioBase64, 'base64');
  const audioFile = new File([audioBuffer], 'audio.m4a', { type: 'audio/mp4' });

  const groq = new Groq({ apiKey });
  const result = await groq.audio.transcriptions.create({
    file: audioFile,
    model: 'whisper-large-v3',
    language: whisperLang,
    response_format: 'verbose_json',
  });

  return {
    transcription: result.text || '',
    provider: 'groq-whisper',
  };
}

async function transcribeWithGeminiRest(
  audioBase64: string,
  language?: string
): Promise<{ transcription: string; provider: string }> {
  const geminiKey = process.env.GEMINI_API_KEY;
  if (!geminiKey) {
    throw new Error('No transcription provider configured');
  }

  const url =
    `https://generativelanguage.googleapis.com/v1beta/models/gemini-3.1-flash-lite-preview:generateContent?key=${geminiKey}`;

  const response = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      systemInstruction: {
        parts: [
          {
            text: `Transcribe the following audio accurately. Return ONLY the transcribed text, nothing else. Language: ${language || 'pt-BR'}`,
          },
        ],
      },
      contents: [
        {
          parts: [
            { inlineData: { mimeType: 'audio/mp4', data: audioBase64 } },
            { text: 'Transcribe this audio.' },
          ],
        },
      ],
      generationConfig: { temperature: 0.1, maxOutputTokens: 2048 },
    }),
  });

  if (!response.ok) {
    throw new Error(`Gemini transcription failed: HTTP ${response.status}`);
  }

  const data = (await response.json()) as {
    candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
  };
  const text = data.candidates?.[0]?.content?.parts?.[0]?.text || '';

  return {
    transcription: text,
    provider: 'gemini-audio',
  };
}
