import { BaseProvider } from './BaseProvider.js';
import { parseAnalysisJson } from '../lib/parseAnalysisJson.js';

export class GeminiProvider extends BaseProvider {
  private apiKey: string;

  constructor() {
    super({
      name: 'gemini',
      priority: 1,
      dailyLimit: 500,
      supportsStructuredJson: true,
    });
    this.apiKey = process.env.GEMINI_API_KEY || '';
    this.hasApiKey = !!this.apiKey;
  }

  async analyze(
    text: string,
    language: string,
    date: string,
    systemPrompt: string
  ): Promise<AnalysisResponse> {
    const url = `https://generativelanguage.googleapis.com/v1beta/models/gemini-3.1-flash-lite-preview:generateContent?key=${this.apiKey}`;

    const response = await fetch(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        systemInstruction: { parts: [{ text: systemPrompt }] },
        contents: [{ parts: [{ text: `Note: "${text.slice(0, 4000)}"` }] }],
        generationConfig: {
          temperature: 0.3,
          maxOutputTokens: 800,
          responseMimeType: 'application/json',
        },
      }),
    });

    if (!response.ok) {
      const status = response.status;
      if (status === 429) {
        this.markCooldown(120_000);
        throw new Error(`RATE_LIMITED:${status}`);
      }
      throw new Error(`HTTP_${status}`);
    }

    const data = await response.json();
    const raw = data.candidates?.[0]?.content?.parts?.[0]?.text || '';
    return parseAnalysisJson(raw);
  }

  async chatRaw(userMessage: string, systemPrompt: string): Promise<string> {
    const url = `https://generativelanguage.googleapis.com/v1beta/models/gemini-3.1-flash-lite-preview:generateContent?key=${this.apiKey}`;

    const response = await fetch(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        systemInstruction: { parts: [{ text: systemPrompt }] },
        contents: [{ parts: [{ text: userMessage }] }],
        generationConfig: { temperature: 0.7, maxOutputTokens: 1024 },
      }),
    });

    if (!response.ok) {
      if (response.status === 429) {
        this.markCooldown(120_000);
        throw new Error(`RATE_LIMITED:${response.status}`);
      }
      throw new Error(`HTTP_${response.status}`);
    }

    const data = await response.json();
    return data.candidates?.[0]?.content?.parts?.[0]?.text || 'No response generated.';
  }
}
