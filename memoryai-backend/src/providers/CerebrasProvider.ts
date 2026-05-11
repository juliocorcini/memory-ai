import { BaseProvider } from './BaseProvider.js';
import type { AnalysisResponse } from '../router/types.js';

export class CerebrasProvider extends BaseProvider {
  private apiKey: string;

  constructor() {
    super({
      name: 'cerebras',
      priority: 3,
      dailyLimit: 14400,
      supportsStructuredJson: true,
    });
    this.apiKey = process.env.CEREBRAS_API_KEY || '';
    this.hasApiKey = !!this.apiKey;
  }

  async analyze(
    text: string,
    language: string,
    date: string,
    systemPrompt: string
  ): Promise<AnalysisResponse> {
    const response = await fetch('https://api.cerebras.ai/v1/chat/completions', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${this.apiKey}`,
      },
      body: JSON.stringify({
        model: 'gpt-oss-120b',
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: `Note: "${text.slice(0, 4000)}"` },
        ],
        max_tokens: 800,
        temperature: 0.3,
      }),
    });

    if (!response.ok) {
      if (response.status === 429) {
        this.markCooldown(60_000);
        throw new Error('RATE_LIMITED:429');
      }
      throw new Error(`HTTP_${response.status}`);
    }

    const data = await response.json();
    const raw = data.choices?.[0]?.message?.content || '';
    const jsonMatch = raw.match(/\{[\s\S]*\}/);
    if (!jsonMatch) throw new Error('NO_JSON_IN_RESPONSE');
    return JSON.parse(jsonMatch[0]) as AnalysisResponse;
  }

  async chatRaw(userMessage: string, systemPrompt: string): Promise<string> {
    const response = await fetch('https://api.cerebras.ai/v1/chat/completions', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${this.apiKey}`,
      },
      body: JSON.stringify({
        model: 'gpt-oss-120b',
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: userMessage },
        ],
        max_tokens: 1024,
        temperature: 0.7,
      }),
    });
    if (!response.ok) {
      if (response.status === 429) { this.markCooldown(60_000); throw new Error('RATE_LIMITED:429'); }
      throw new Error(`HTTP_${response.status}`);
    }
    const data = await response.json();
    return data.choices?.[0]?.message?.content || 'No response generated.';
  }
}
