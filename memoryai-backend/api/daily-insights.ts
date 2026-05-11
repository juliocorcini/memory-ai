import type { VercelRequest, VercelResponse } from '@vercel/node';
import { getRouter } from '../src/router/CloudAiRouter.js';
import type { DailyInsightMemory } from '../src/router/types.js';

const MAX_MEMORIES = 60;
const MAX_TITLE_CHARS = 120;
const MAX_TEXT_CHARS = 700;
const MAX_FLAG_CHARS = 48;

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
    const request = validateRequest(req.body);
    const router = getRouter();
    const result = await router.dailyInsights(
      request.memories,
      request.language,
      request.date
    );

    res.setHeader('X-MemoryAI-Provider', result.provider);
    res.setHeader('X-MemoryAI-Latency-Ms', String(result.latencyMs));
    res.status(200).json(result.response);
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : String(err);
    console.error('daily-insights error:', msg);

    if (msg.startsWith('BAD_REQUEST:')) {
      res.status(400).json({ error: msg.slice('BAD_REQUEST:'.length) });
      return;
    }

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

function validateRequest(body: unknown): {
  memories: DailyInsightMemory[];
  language: string;
  date?: string;
} {
  const record = asRecord(body);
  if (!Array.isArray(record.memories)) {
    throw new Error('BAD_REQUEST:Missing memories array');
  }
  if (record.memories.length === 0) {
    throw new Error('BAD_REQUEST:memories must contain at least one item');
  }
  if (record.memories.length > MAX_MEMORIES) {
    throw new Error(`BAD_REQUEST:memories must contain at most ${MAX_MEMORIES} items`);
  }

  const memories = record.memories.map((memory, index) => normalizeMemory(memory, index));
  const language = stringValue(record.language) ?? 'pt-BR';
  const date = stringValue(record.date);

  return { memories, language, date };
}

function normalizeMemory(value: unknown, index: number): DailyInsightMemory {
  const record = asRecord(value);
  const id = stringValue(record.id);
  if (!id) {
    throw new Error(`BAD_REQUEST:memories[${index}].id is required`);
  }

  const title = stringValue(record.title);
  const text = stringValue(record.text);
  if (!title && !text) {
    throw new Error(`BAD_REQUEST:memories[${index}] must include title or text`);
  }

  return {
    id: truncate(id, 120),
    title: truncate(title ?? text ?? 'Memory', MAX_TITLE_CHARS),
    ...(text ? { text: truncate(text, MAX_TEXT_CHARS) } : {}),
    ...optionalStringField('category', record.category),
    ...optionalStringField('urgency', record.urgency),
    ...optionalStringField('due', record.due ?? record.due_date ?? record.dueDate),
    ...optionalStringField('updatedAt', record.updatedAt),
    ...optionalStringArrayField('action_flags', record.action_flags ?? record.actionFlags),
    ...optionalBooleanField('has_actions', record.has_actions ?? record.hasActions),
    ...optionalBooleanField(
      'has_pending_action',
      record.has_pending_action ?? record.hasPendingAction
    ),
  };
}

function optionalStringField(key: string, value: unknown): Record<string, string> {
  const text = stringValue(value);
  return text ? { [key]: truncate(text, MAX_TITLE_CHARS) } : {};
}

function optionalStringArrayField(key: string, value: unknown): Record<string, string[]> {
  if (!Array.isArray(value)) return {};
  const values = value
    .map((item) => stringValue(item))
    .filter((item): item is string => !!item)
    .map((item) => truncate(item, MAX_FLAG_CHARS))
    .slice(0, 8);
  return values.length > 0 ? { [key]: values } : {};
}

function optionalBooleanField(key: string, value: unknown): Record<string, boolean> {
  return typeof value === 'boolean' ? { [key]: value } : {};
}

function truncate(value: string, maxChars: number): string {
  const cleaned = value.split(/\s+/).join(' ').trim();
  return cleaned.length <= maxChars ? cleaned : cleaned.slice(0, maxChars).trim();
}

function stringValue(value: unknown): string | undefined {
  return typeof value === 'string' && value.trim().length > 0 ? value.trim() : undefined;
}

function asRecord(value: unknown): Record<string, unknown> {
  return value && typeof value === 'object' ? value as Record<string, unknown> : {};
}
