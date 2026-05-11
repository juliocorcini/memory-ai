import type { VercelRequest, VercelResponse } from '@vercel/node';
import { getRouter } from '../src/router/CloudAiRouter.js';

export default async function handler(
  req: VercelRequest,
  res: VercelResponse
): Promise<void> {
  res.setHeader('Access-Control-Allow-Origin', '*');
  const router = getRouter();
  res.status(200).json({
    status: 'ok',
    providers: router.getStatus(),
    timestamp: new Date().toISOString(),
  });
}
