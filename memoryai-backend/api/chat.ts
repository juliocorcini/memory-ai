import type { VercelRequest, VercelResponse } from '@vercel/node';
import { getRouter } from '../src/router/CloudAiRouter.js';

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
    const { message, memoryContext, language } = req.body;

    if (!message || typeof message !== 'string' || message.trim().length === 0) {
      res.status(400).json({ error: 'Missing or empty message field' });
      return;
    }

    const router = getRouter();
    const result = await router.chat(
      message.trim(),
      memoryContext || '',
      language || 'pt-BR'
    );

    const chatReply = (result.response as unknown as { chatReply: string }).chatReply;

    res.status(200).json({
      reply: chatReply,
      provider: result.provider,
      latencyMs: result.latencyMs,
    });
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : String(err);
    console.error('chat error:', msg);

    if (msg.startsWith('ALL_PROVIDERS_EXHAUSTED')) {
      res.status(503).json({
        error: 'All AI providers are currently unavailable. Try again later.',
        code: 'ALL_PROVIDERS_EXHAUSTED',
      });
      return;
    }

    res.status(500).json({ error: 'Internal processing error' });
  }
}
