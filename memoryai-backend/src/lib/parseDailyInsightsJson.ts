import type {
  DailyInsight,
  DailyInsightPriority,
  DailyInsightsResponse,
} from '../router/types.js';

export function parseDailyInsightsJson(
  raw: string,
  allowedMemoryIds?: Set<string>
): DailyInsightsResponse {
  const parsed = parseModelJson(raw);
  return normalizeDailyInsightsResponse(parsed, allowedMemoryIds);
}

export function normalizeDailyInsightsResponse(
  value: unknown,
  allowedMemoryIds?: Set<string>
): DailyInsightsResponse {
  const record = asRecord(value);
  if (!Array.isArray(record.insights)) {
    throw new Error('NO_DAILY_INSIGHTS_IN_RESPONSE');
  }

  const insights = record.insights
    .map((insight) => normalizeInsight(insight, allowedMemoryIds))
    .filter((insight): insight is DailyInsight => insight !== null)
    .slice(0, 5);

  return { insights };
}

function parseModelJson(raw: string): unknown {
  let cleaned = raw.trim();
  if (cleaned.startsWith('```json')) cleaned = cleaned.slice(7);
  if (cleaned.startsWith('```')) cleaned = cleaned.slice(3);
  if (cleaned.endsWith('```')) cleaned = cleaned.slice(0, -3);
  cleaned = cleaned.trim();

  try {
    return JSON.parse(cleaned);
  } catch {
    const jsonMatch = cleaned.match(/\{[\s\S]*\}/);
    if (!jsonMatch) throw new Error('NO_JSON_IN_RESPONSE');
    try {
      return JSON.parse(jsonMatch[0]);
    } catch {
      const repaired = jsonMatch[0]
        .replace(/,\s*([}\]])/g, '$1')
        .replace(/([{,]\s*)(\w+)\s*:/g, '$1"$2":')
        .replace(/:\s*'([^']*)'/g, ':"$1"');
      return JSON.parse(repaired);
    }
  }
}

function normalizeInsight(
  value: unknown,
  allowedMemoryIds?: Set<string>
): DailyInsight | null {
  const record = asRecord(value);
  const title = stringValue(record.title);
  const body = stringValue(record.body);
  if (!title || !body) return null;

  const sourceIds = Array.isArray(record.source_memory_ids)
    ? record.source_memory_ids
        .map((id) => stringValue(id))
        .filter((id): id is string => !!id)
        .filter((id) => !allowedMemoryIds || allowedMemoryIds.has(id))
    : [];

  if (sourceIds.length === 0) return null;

  const actionLabel = stringValue(record.action_label);

  return {
    title: truncateText(title, 80),
    body: truncateText(body, 360),
    ...(actionLabel ? { action_label: truncateText(actionLabel, 48) } : {}),
    source_memory_ids: [...new Set(sourceIds)],
    priority: normalizePriority(record.priority),
  };
}

function normalizePriority(value: unknown): DailyInsightPriority {
  const priority = stringValue(value);
  if (priority === 'high' || priority === 'medium' || priority === 'low') {
    return priority;
  }
  return 'medium';
}

function truncateText(value: string, maxChars: number): string {
  const cleaned = value.split(/\s+/).join(' ').trim();
  if (cleaned.length <= maxChars) return cleaned;

  const words = cleaned.split(/\s+/);
  const picked: string[] = [];
  let length = 0;

  for (const word of words) {
    const nextLength = length + (picked.length > 0 ? 1 : 0) + word.length;
    if (nextLength > maxChars) break;
    picked.push(word);
    length = nextLength;
  }

  return picked.join(' ') || cleaned.slice(0, maxChars).trim();
}

function stringValue(value: unknown): string | undefined {
  return typeof value === 'string' && value.trim().length > 0 ? value.trim() : undefined;
}

function asRecord(value: unknown): Record<string, unknown> {
  return value && typeof value === 'object' ? value as Record<string, unknown> : {};
}
