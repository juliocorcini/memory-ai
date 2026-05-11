import type {
  DailyInsightMemory,
  DailyInsightsProviderResult,
  ProviderResult,
} from './types.js';
import { BaseProvider } from '../providers/BaseProvider.js';
import { GeminiProvider } from '../providers/GeminiProvider.js';
import { GroqProvider } from '../providers/GroqProvider.js';
import { CerebrasProvider } from '../providers/CerebrasProvider.js';
import { MistralProvider } from '../providers/MistralProvider.js';
import { CloudflareProvider } from '../providers/CloudflareProvider.js';
import { OpenRouterProvider } from '../providers/OpenRouterProvider.js';
import { buildMemoryAnalysisPrompt } from '../prompts/memoryAnalysis.js';
import { buildDailyInsightsPrompt } from '../prompts/dailyInsights.js';
import { normalizeAnalysisResponse } from '../lib/parseAnalysisJson.js';
import { parseDailyInsightsJson } from '../lib/parseDailyInsightsJson.js';

class CloudAiRouter {
  private criticalProviders: BaseProvider[];
  private auxiliaryProviders: BaseProvider[];

  constructor() {
    const gemini = new GeminiProvider();
    const groqScout = new GroqProvider('meta-llama/llama-4-scout-17b-16e-instruct');
    const groq8b = new GroqProvider('llama-3.1-8b-instant');
    const cerebras = new CerebrasProvider();
    const mistral = new MistralProvider();
    const cloudflare = new CloudflareProvider();
    const openRouter = new OpenRouterProvider();

    this.criticalProviders = [gemini, groqScout, cerebras, mistral];
    this.auxiliaryProviders = [groq8b, cerebras, cloudflare, openRouter, mistral];
  }

  async analyzeMemory(
    text: string,
    language: string = 'pt-BR',
    date?: string,
    taskType: 'critical' | 'auxiliary' = 'critical'
  ): Promise<ProviderResult> {
    const today = date || new Date().toISOString().slice(0, 10);
    const systemPrompt = buildMemoryAnalysisPrompt(language, today);
    const providers = taskType === 'critical'
      ? this.criticalProviders
      : this.auxiliaryProviders;

    const errors: string[] = [];

    for (const provider of providers) {
      if (!provider.isAvailable()) {
        errors.push(`${provider.name}: unavailable (limit or cooldown)`);
        continue;
      }

      const startMs = Date.now();
      try {
        const response = normalizeAnalysisResponse(
          await provider.analyze(text, language, today, systemPrompt)
        );
        provider.markUsed();

        return {
          provider: provider.name,
          response,
          latencyMs: Date.now() - startMs,
        };
      } catch (err: unknown) {
        const msg = err instanceof Error ? err.message : String(err);
        errors.push(`${provider.name}: ${msg}`);

        if (msg.startsWith('RATE_LIMITED')) {
          continue;
        }

        if (msg === 'NO_JSON_IN_RESPONSE') {
          provider.markFailure('Invalid JSON output');
          continue;
        }

        provider.markFailure(msg);
        continue;
      }
    }

    throw new Error(
      `ALL_PROVIDERS_EXHAUSTED: ${errors.join(' | ')}`
    );
  }

  async dailyInsights(
    memories: DailyInsightMemory[],
    language: string = 'pt-BR',
    date?: string
  ): Promise<DailyInsightsProviderResult> {
    const today = date || new Date().toISOString().slice(0, 10);
    const systemPrompt = buildDailyInsightsPrompt(language, today);
    const providers = [
      ...this.auxiliaryProviders,
      ...this.criticalProviders.filter((provider) => !this.auxiliaryProviders.includes(provider)),
    ];
    const allowedMemoryIds = new Set(memories.map((memory) => memory.id));
    const compactMemories = memories.map((memory) => ({
      id: memory.id,
      title: memory.title,
      text: memory.text,
      category: memory.category ?? undefined,
      urgency: memory.urgency ?? undefined,
      due: memory.due ?? memory.due_date ?? memory.dueDate ?? undefined,
      action_flags: memory.action_flags ?? memory.actionFlags ?? undefined,
      has_actions: memory.has_actions ?? memory.hasActions ?? undefined,
      has_pending_action: memory.has_pending_action ?? memory.hasPendingAction ?? undefined,
      updatedAt: memory.updatedAt,
    }));
    const userPayload = JSON.stringify({
      date: today,
      language,
      memories: compactMemories,
    });
    const errors: string[] = [];

    for (const provider of providers) {
      if (!provider.isAvailable()) {
        errors.push(`${provider.name}: unavailable`);
        continue;
      }

      const startMs = Date.now();
      try {
        const rawText = await provider.chatRaw(userPayload, systemPrompt);
        const response = parseDailyInsightsJson(rawText, allowedMemoryIds);
        if (response.insights.length === 0) {
          throw new Error('NO_VALID_DAILY_INSIGHTS');
        }
        provider.markUsed();

        return {
          provider: provider.name,
          response,
          latencyMs: Date.now() - startMs,
        };
      } catch (err: unknown) {
        const msg = err instanceof Error ? err.message : String(err);
        errors.push(`${provider.name}: ${msg}`);
        if (msg.startsWith('RATE_LIMITED')) continue;
        provider.markFailure(msg);
        continue;
      }
    }

    throw new Error(`ALL_PROVIDERS_EXHAUSTED: ${errors.join(' | ')}`);
  }

  async chat(
    userMessage: string,
    memoryContext: string,
    language: string = 'pt-BR'
  ): Promise<ProviderResult> {
    const systemPrompt = `You are Memory AI, a helpful personal assistant. Answer in the same language as the user.
When your answer relates to a memory, reference it by number.
NOTE: Both the user's question and the memory texts may contain voice transcription errors. Infer the correct intended meaning from context rather than interpreting the text literally.

${memoryContext ? `User's memories:\n${memoryContext}\n` : ''}`;

    const providers = this.criticalProviders;
    const errors: string[] = [];

    for (const provider of providers) {
      if (!provider.isAvailable()) {
        errors.push(`${provider.name}: unavailable`);
        continue;
      }

      const startMs = Date.now();
      try {
        const rawText = await provider.chatRaw(userMessage, systemPrompt);
        provider.markUsed();
        return {
          provider: provider.name,
          response: { chatReply: rawText } as unknown as import('./types.js').AnalysisResponse,
          latencyMs: Date.now() - startMs,
        };
      } catch (err: unknown) {
        const msg = err instanceof Error ? err.message : String(err);
        errors.push(`${provider.name}: ${msg}`);
        if (msg.startsWith('RATE_LIMITED')) continue;
        provider.markFailure(msg);
        continue;
      }
    }

    throw new Error(`ALL_PROVIDERS_EXHAUSTED: ${errors.join(' | ')}`);
  }

  getStatus(): Record<string, { available: boolean; dailyUsed: number; dailyLimit: number }> {
    const all = [...new Set([...this.criticalProviders, ...this.auxiliaryProviders])];
    const status: Record<string, { available: boolean; dailyUsed: number; dailyLimit: number }> = {};
    for (const p of all) {
      status[p.name] = {
        available: p.isAvailable(),
        dailyUsed: (p as unknown as { dailyUsed: number }).dailyUsed,
        dailyLimit: p.dailyLimit,
      };
    }
    return status;
  }
}

let routerInstance: CloudAiRouter | null = null;

export function getRouter(): CloudAiRouter {
  if (!routerInstance) {
    routerInstance = new CloudAiRouter();
  }
  return routerInstance;
}
