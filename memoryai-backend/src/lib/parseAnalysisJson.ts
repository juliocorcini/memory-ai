import type { Action, AnalysisResponse, AnalyzedSegment } from '../router/types.js';

export function parseAnalysisJson(raw: string): AnalysisResponse {
  let cleaned = raw.trim();
  if (cleaned.startsWith('```json')) cleaned = cleaned.slice(7);
  if (cleaned.startsWith('```')) cleaned = cleaned.slice(3);
  if (cleaned.endsWith('```')) cleaned = cleaned.slice(0, -3);
  cleaned = cleaned.trim();

  try {
    return normalizeAnalysisResponse(JSON.parse(cleaned));
  } catch {
    const jsonMatch = cleaned.match(/\{[\s\S]*\}/);
    if (!jsonMatch) throw new Error('NO_JSON_IN_RESPONSE');
    try {
      return normalizeAnalysisResponse(JSON.parse(jsonMatch[0]));
    } catch {
      const repaired = jsonMatch[0]
        .replace(/,\s*([}\]])/g, '$1')
        .replace(/([{,]\s*)(\w+)\s*:/g, '$1"$2":')
        .replace(/:\s*'([^']*)'/g, ':"$1"');
      return normalizeAnalysisResponse(JSON.parse(repaired));
    }
  }
}

export function normalizeAnalysisResponse(value: unknown): AnalysisResponse {
  const record = asRecord(value);
  const rawSegments = Array.isArray(record.segments) ? record.segments : [];
  const transcription = nullableString(record.transcription);
  const summary = stringValue(record.summary) ?? '';

  const segments = rawSegments.map((segment) =>
    normalizeSegment(segment, summary, transcription ?? null)
  );

  const titleFallback = segments.length > 1
    ? segments.map((segment) => segment.title).filter(Boolean).join(' + ')
    : segments[0]?.title || summary || transcription || segments[0]?.text;

  return {
    ...(record as Partial<AnalysisResponse>),
    transcription: transcription ?? null,
    is_single_topic: typeof record.is_single_topic === 'boolean'
      ? record.is_single_topic
      : segments.length <= 1,
    title: normalizeTitle(record.title, titleFallback),
    summary,
    segments,
  };
}

function normalizeSegment(
  value: unknown,
  rootSummary: string,
  transcription: string | null
): AnalyzedSegment {
  const record = asRecord(value);
  const text = stringValue(record.text) ?? '';
  const title = normalizeTitle(record.title, text || rootSummary || transcription);
  const category = stringValue(record.category) ?? 'general';
  const normalizedActions = normalizeActions(record.actions);
  const fallbackAction = normalizedActions.length === 0
    ? buildRequiredPendingAction(
        category,
        record.intent,
        text,
        title,
        rootSummary,
        transcription,
        record.dates
      )
    : null;
  const actions = fallbackAction ? [fallbackAction] : normalizedActions;

  return {
    ...(record as Partial<AnalyzedSegment>),
    title,
    text,
    category,
    category_confidence: typeof record.category_confidence === 'number'
      ? record.category_confidence
      : 0,
    ...(hasOwn(record, 'actions') || actions.length > 0 ? { actions } : {}),
  };
}

function normalizeActions(value: unknown): Action[] {
  if (!Array.isArray(value)) return [];
  return value
    .map(normalizeAction)
    .filter((action): action is Action => action !== null);
}

function normalizeAction(value: unknown): Action | null {
  const record = asRecord(value);
  const text = stringValue(record.text);
  if (!text) return null;

  const normalizedText = collapseWhitespace(text);

  return {
    ...(record as Partial<Action>),
    text: normalizedText,
    verb: stringValue(record.verb) ?? inferActionVerb(normalizedText, 'task'),
    status: stringValue(record.status) ?? 'pending',
    assigned_to: nullableString(record.assigned_to) ?? null,
    due_date: nullableString(record.due_date) ?? null,
  };
}

function buildRequiredPendingAction(
  category: string,
  intent: unknown,
  text: string,
  title: string,
  rootSummary: string,
  transcription: string | null,
  dates: unknown
): Action | null {
  if (!requiresPendingAction(category, intent)) return null;

  const actionText = firstPresentText(text, title, rootSummary, transcription);
  if (!actionText) return null;

  return {
    text: actionText,
    verb: inferActionVerb(actionText, category),
    status: 'pending',
    assigned_to: null,
    due_date: firstResolvedDate(dates),
  };
}

function requiresPendingAction(category: string, intent: unknown): boolean {
  const normalizedCategory = category.toLowerCase();
  const normalizedIntent = stringValue(intent)?.toLowerCase();
  return normalizedCategory === 'shopping'
    || normalizedCategory === 'task'
    || normalizedIntent === 'track_action';
}

function firstPresentText(...values: Array<string | null | undefined>): string | null {
  for (const value of values) {
    if (!value) continue;
    const normalized = collapseWhitespace(value);
    if (normalized) return normalized;
  }
  return null;
}

function inferActionVerb(actionText: string, category: string): string {
  const normalized = collapseWhitespace(actionText);
  const firstSpace = normalized.indexOf(' ');
  const firstWord = firstSpace >= 0 ? normalized.slice(0, firstSpace) : normalized;
  if (firstWord) return firstWord.toLowerCase();
  return category.toLowerCase() === 'shopping' ? 'comprar' : 'fazer';
}

function firstResolvedDate(value: unknown): string | null {
  if (!Array.isArray(value)) return null;

  for (const item of value) {
    const date = stringValue(asRecord(item).resolved_date);
    if (date) return date;
  }

  return null;
}

function normalizeTitle(value: unknown, fallback: unknown): string {
  const explicit = stringValue(value);
  if (explicit) return truncateTitle(explicit);
  return truncateTitle(stringValue(fallback) ?? 'Memory');
}

function truncateTitle(value: string): string {
  const cleaned = trimTrailingTitlePunctuation(collapseWhitespace(value));
  if (!cleaned) return 'Memory';

  const words = cleaned.split(/\s+/);
  const picked: string[] = [];
  let length = 0;

  for (const word of words) {
    const nextLength = length + (picked.length > 0 ? 1 : 0) + word.length;
    if (picked.length >= 8 || nextLength > 80) break;
    picked.push(word);
    length = nextLength;
  }

  return trimTrailingTitlePunctuation(picked.join(' ')) || cleaned.slice(0, 80);
}

function collapseWhitespace(value: string): string {
  return value.split(/\s+/).join(' ').trim();
}

function trimTrailingTitlePunctuation(value: string): string {
  let end = value.length;
  const trailing = '.,;:!?- ';
  while (end > 0 && trailing.includes(value[end - 1])) {
    end--;
  }
  return value.slice(0, end).trim();
}

function stringValue(value: unknown): string | undefined {
  return typeof value === 'string' && value.trim().length > 0 ? value.trim() : undefined;
}

function nullableString(value: unknown): string | null | undefined {
  if (value === null) return null;
  return stringValue(value);
}

function asRecord(value: unknown): Record<string, unknown> {
  return value && typeof value === 'object' ? value as Record<string, unknown> : {};
}

function hasOwn(record: Record<string, unknown>, key: string): boolean {
  return Object.prototype.hasOwnProperty.call(record, key);
}
