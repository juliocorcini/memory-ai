import Groq from 'groq-sdk';
import { BaseProvider } from './BaseProvider.js';
import type { AnalysisResponse } from '../router/types.js';

export class GroqProvider extends BaseProvider {
  private client: Groq;
  private model: string;

  constructor(model: string = 'meta-llama/llama-4-scout-17b-16e-instruct') {
    super({
      name: 'groq',
      priority: 2,
      dailyLimit: 1000,
      supportsStructuredJson: true,
    });
    this.client = new Groq({ apiKey: process.env.GROQ_API_KEY || '' });
    this.model = model;
    this.hasApiKey = !!process.env.GROQ_API_KEY;
  }

  async analyze(
    text: string,
    language: string,
    date: string,
    systemPrompt: string
  ): Promise<AnalysisResponse> {
    try {
      const completion = await this.client.chat.completions.create({
        model: this.model,
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: `Note: "${text.slice(0, 4000)}"` },
        ],
        max_tokens: 800,
        temperature: 0.3,
      });

      const raw = completion.choices[0]?.message?.content || '';
      const jsonMatch = raw.match(/\{[\s\S]*\}/);
      if (!jsonMatch) throw new Error('NO_JSON_IN_RESPONSE');
      return JSON.parse(jsonMatch[0]) as AnalysisResponse;
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : String(err);
      if (msg.includes('429') || msg.includes('rate')) {
        this.markCooldown(60_000);
        throw new Error(`RATE_LIMITED:429`);
      }
      throw err;
    }
  }

  async chatRaw(userMessage: string, systemPrompt: string): Promise<string> {
    try {
      const completion = await this.client.chat.completions.create({
        model: this.model,
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: userMessage },
        ],
        max_tokens: 1024,
        temperature: 0.7,
      });
      return completion.choices[0]?.message?.content || 'No response generated.';
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : String(err);
      if (msg.includes('429') || msg.includes('rate')) {
        this.markCooldown(60_000);
        throw new Error('RATE_LIMITED:429');
      }
      throw err;
    }
  }
}
