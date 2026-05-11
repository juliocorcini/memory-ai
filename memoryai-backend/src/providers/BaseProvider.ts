import type { AnalysisResponse } from '../router/types.js';

export abstract class BaseProvider {
  readonly name: string;
  readonly priority: number;
  readonly dailyLimit: number;
  readonly supportsStructuredJson: boolean;
  protected hasApiKey: boolean = true;

  protected dailyUsed = 0;
  protected cooldownUntil: number | null = null;
  protected lastResetDay: string = '';

  constructor(config: {
    name: string;
    priority: number;
    dailyLimit: number;
    supportsStructuredJson: boolean;
  }) {
    this.name = config.name;
    this.priority = config.priority;
    this.dailyLimit = config.dailyLimit;
    this.supportsStructuredJson = config.supportsStructuredJson;
  }

  isAvailable(): boolean {
    if (!this.hasApiKey) return false;
    this.resetDailyIfNeeded();
    if (this.dailyUsed >= this.dailyLimit) return false;
    if (this.cooldownUntil && Date.now() < this.cooldownUntil) return false;
    return true;
  }

  markUsed(): void {
    this.dailyUsed++;
  }

  markCooldown(durationMs: number = 60_000): void {
    this.cooldownUntil = Date.now() + durationMs;
  }

  markFailure(error: string): void {
    console.error(`[${this.name}] failure: ${error}`);
  }

  protected resetDailyIfNeeded(): void {
    const today = new Date().toISOString().slice(0, 10);
    if (today !== this.lastResetDay) {
      this.dailyUsed = 0;
      this.lastResetDay = today;
    }
  }

  abstract analyze(
    text: string,
    language: string,
    date: string,
    systemPrompt: string
  ): Promise<AnalysisResponse>;

  abstract chatRaw(
    userMessage: string,
    systemPrompt: string
  ): Promise<string>;
}
