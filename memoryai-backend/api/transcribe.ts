import type { VercelRequest, VercelResponse } from '@vercel/node';
import { transcribeAudioBase64 } from '../src/lib/transcribeBase64.js';

export const config = {
  api: { bodyParser: { sizeLimit: '25mb' } },
};

export default async function handler(
  req: VercelRequest,
  res: VercelResponse
): Promise<void> {
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Access-Control-Allow-Methods', 'POST, OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type');

  if (req.method === 'OPTIONS') { res.status(200).end(); return; }
  if (req.method !== 'POST') { res.status(405).json({ error: 'Method not allowed' }); return; }

  try {
    const { audio, language } = req.body;
    if (!audio || typeof audio !== 'string') {
      res.status(400).json({ error: 'Missing audio field (base64-encoded)' });
      return;
    }

    const startMs = Date.now();
    const { transcription, provider } = await transcribeAudioBase64(audio, language || 'pt');
    const latencyMs = Date.now() - startMs;

    res.status(200).json({
      transcription,
      provider,
      latencyMs,
      language: language || 'pt',
    });
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : String(err);
    console.error('transcribe error:', msg);
    if (msg === 'No transcription provider configured') {
      res.status(503).json({ error: 'No transcription provider configured' });
      return;
    }
    res.status(500).json({ error: 'Transcription failed', detail: msg });
  }
}
