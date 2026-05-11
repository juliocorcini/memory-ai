export interface AnalyzeMemoryRequest {
  text: string;
  language?: string;
  date?: string;
  taskType?: 'critical' | 'auxiliary';
}

export interface AnalysisResponse {
  transcription: string | null;
  is_single_topic: boolean;
  title: string;
  summary: string;
  segments: AnalyzedSegment[];
}

export interface AnalyzedSegment {
  title: string;
  text: string;
  category: string;
  category_confidence: number;
  secondary_category?: string | null;
  intent?: string;
  urgency?: string;
  sentiment?: string;
  actions?: Action[];
  entities?: Entities;
  dates?: ResolvedDate[];
  follow_up_suggestions?: string[];
}

export interface Action {
  text: string;
  verb?: string;
  status?: string;
  assigned_to?: string | null;
  due_date?: string | null;
}

export interface Entities {
  people?: string[];
  places?: string[];
  amounts?: string[];
  products?: string[];
  organizations?: string[];
}

export interface ResolvedDate {
  original_text: string;
  resolved_date: string;
  resolved_time?: string | null;
  is_all_day: boolean;
  reminder_suggested: boolean;
}

export interface ProviderResult {
  provider: string;
  response: AnalysisResponse;
  latencyMs: number;
  tokensUsed?: number;
}

export interface DailyInsightMemory {
  id: string;
  title: string;
  text?: string;
  category?: string | null;
  urgency?: string | null;
  due?: string | null;
  due_date?: string | null;
  dueDate?: string | null;
  action_flags?: string[];
  actionFlags?: string[];
  has_actions?: boolean;
  hasActions?: boolean;
  has_pending_action?: boolean;
  hasPendingAction?: boolean;
  updatedAt?: string;
}

export interface DailyInsightsRequest {
  memories: DailyInsightMemory[];
  language?: string;
  date?: string;
}

export type DailyInsightPriority = 'low' | 'medium' | 'high';

export interface DailyInsight {
  title: string;
  body: string;
  action_label?: string;
  source_memory_ids: string[];
  priority: DailyInsightPriority;
}

export interface DailyInsightsResponse {
  insights: DailyInsight[];
}

export interface DailyInsightsProviderResult {
  provider: string;
  response: DailyInsightsResponse;
  latencyMs: number;
}

export interface ProviderConfig {
  name: string;
  enabled: boolean;
  priority: number;
  dailyLimit: number;
  supportsStructuredJson: boolean;
  supportsPortuguese: boolean;
}
