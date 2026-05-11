import { BaseProvider } from './BaseProvider.js';
import type { AnalysisResponse } from '../router/types.js';

export class CloudflareProvider extends BaseProvider {
  private apiToken: string;
  private accountId: string;

  constructor() {
    super({
      name: 'cloudflare',
      priority: 5,
      dailyLimit: 877,
      supportsStructuredJson: false,
    });
    this.apiToken = process.env.CF_API_TOKEN || '';
    this.accountId = process.env.CF_ACCOUNT_ID || '';
    this.hasApiKey = !!(this.apiToken && this.accountId);
  }

  async analyze(
    text: string,
    language: string,
    date: string,
    systemPrompt: string
  ): Promise<AnalysisResponse> {
    const url = `https://api.cloudflare.com/client/v4/accounts/${this.accountId}/ai/run/@cf/meta/llama-3.1-8b-instruct-fp8-fast`;

    const response = await fetch(url, {
      method: 'POST',
      headers: {
        'Authorization': `Bearer ${this.apiToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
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
        this.markCooldown(300_000);
        throw new Error('RATE_LIMITED:429');
      }
      throw new Error(`HTTP_${response.status}`);
    }

    const data = await response.json();
    const raw = data.result?.response || '';
    const jsonMatch = raw.match(/\{[\s\S]*\}/);
    if (!jsonMatch) throw new Error('NO_JSON_IN_RESPONSE');
    return JSON.parse(jsonMatch[0]) as AnalysisResponse;
  }

  async chatRaw(userMessage: string, systemPrompt: string): Promise<string> {
    const url = `https://api.cloudflare.com/client/v4/accounts/${this.accountId}/ai/run/@cf/meta/llama-3.1-8b-instruct-fp8-fast`;
    const response = await fetch(url, {
      method: 'POST',
      headers: {
        'Authorization': `Bearer ${this.apiToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: userMessage },
        ],
        max_tokens: 1024,
        temperature: 0.7,
      }),
    });
    if (!response.ok) {
      if (response.status === 429) { this.markCooldown(300_000); throw new Error('RATE_LIMITED:429'); }
      throw new Error(`HTTP_${response.status}`);
    }
    const data = await response.json();
    return data.result?.response || 'No response generated.';
  }
}
