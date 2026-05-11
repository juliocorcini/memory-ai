import type { VercelRequest, VercelResponse } from '@vercel/node';

interface BetaCheckinPayload {
  install_id: string;
  name?: string;
  email?: string;
  device: {
    manufacturer: string;
    model: string;
    android_sdk: number | string;
    os_version: string;
  };
  app: {
    version_name: string;
    version_code: number | string;
    build_type: string;
  };
  locale?: string;
  timezone?: string;
  created_at?: string;
}

class BadRequestError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'BadRequestError';
  }
}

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
    const payload = parseBetaCheckinPayload(parseJsonBody(req.body));
    const receivedAt = new Date().toISOString();

    // Whitelist only beta check-in fields; never log IMEI, phone number, hardware serial, or tokens.
    console.info(JSON.stringify({
      event: 'beta_checkin',
      received_at: receivedAt,
      checkin: payload,
    }));

    res.status(200).json({ ok: true });
  } catch (err: unknown) {
    if (err instanceof BadRequestError) {
      res.status(400).json({ error: err.message });
      return;
    }

    const msg = err instanceof Error ? err.message : String(err);
    console.error('beta-checkin error:', msg);
    res.status(500).json({ error: 'Internal processing error' });
  }
}

function parseJsonBody(value: unknown): Record<string, unknown> {
  if (typeof value === 'string') {
    try {
      return asRequestRecord(JSON.parse(value));
    } catch {
      throw new BadRequestError('Invalid JSON body');
    }
  }

  return asRequestRecord(value);
}

function parseBetaCheckinPayload(body: Record<string, unknown>): BetaCheckinPayload {
  const device = requireRecord(body, 'device');
  const app = requireRecord(body, 'app');

  const payload: BetaCheckinPayload = {
    install_id: requireString(body, 'install_id', 128),
    device: {
      manufacturer: requireString(device, 'manufacturer', 80),
      model: requireString(device, 'model', 120),
      android_sdk: requireNumberLike(device, 'android_sdk'),
      os_version: requireString(device, 'os_version', 80),
    },
    app: {
      version_name: requireString(app, 'version_name', 80),
      version_code: requireNumberLike(app, 'version_code'),
      build_type: requireString(app, 'build_type', 40),
    },
  };

  const name = optionalString(body, 'name', 120);
  if (name) payload.name = name;
  const email = optionalString(body, 'email', 254);
  if (email) payload.email = email;
  const locale = optionalString(body, 'locale', 40);
  if (locale) payload.locale = locale;
  const timezone = optionalString(body, 'timezone', 80);
  if (timezone) payload.timezone = timezone;
  const createdAt = optionalString(body, 'created_at', 80);
  if (createdAt) payload.created_at = createdAt;

  return payload;
}

function asRequestRecord(value: unknown): Record<string, unknown> {
  if (!value || typeof value !== 'object' || Array.isArray(value)) {
    throw new BadRequestError('Request body must be a JSON object');
  }
  return value as Record<string, unknown>;
}

function requireRecord(record: Record<string, unknown>, key: string): Record<string, unknown> {
  const value = record[key];
  if (!value || typeof value !== 'object' || Array.isArray(value)) {
    throw new BadRequestError(`Missing or invalid ${key}`);
  }
  return value as Record<string, unknown>;
}

function requireString(record: Record<string, unknown>, key: string, maxLength: number): string {
  const value = record[key];
  if (typeof value !== 'string') {
    throw new BadRequestError(`Missing or invalid ${key}`);
  }

  const trimmed = value.trim();
  if (!trimmed) {
    throw new BadRequestError(`Missing or invalid ${key}`);
  }

  return truncate(trimmed, maxLength);
}

function optionalString(
  record: Record<string, unknown>,
  key: string,
  maxLength: number
): string | undefined {
  const value = record[key];
  if (value === undefined || value === null) return undefined;
  if (typeof value !== 'string') {
    throw new BadRequestError(`Invalid ${key}`);
  }

  const trimmed = value.trim();
  return trimmed ? truncate(trimmed, maxLength) : undefined;
}

function requireNumberLike(record: Record<string, unknown>, key: string): number | string {
  const value = record[key];
  if (typeof value === 'number' && Number.isFinite(value)) return value;

  if (typeof value === 'string') {
    const trimmed = value.trim();
    if (trimmed) return truncate(trimmed, 40);
  }

  throw new BadRequestError(`Missing or invalid ${key}`);
}

function truncate(value: string, maxLength: number): string {
  return value.length > maxLength ? value.slice(0, maxLength) : value;
}
