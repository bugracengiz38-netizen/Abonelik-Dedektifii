import { GoogleGenAI } from '@google/genai';

const ALLOWED_MIME_TYPES = new Set([
  'image/jpeg',
  'image/jpg',
  'image/png',
  'image/webp',
  'image/heic',
  'image/heif',
  'application/pdf',
]);

const VALID_CATEGORIES = [
  'Yayın & Dizi',
  'Müzik',
  'Bulut & Depolama',
  'Yapay Zekâ',
  'Oyun',
  'Spor & Sağlık',
  'Üretkenlik',
  'Alışveriş',
  'Haber & Okuma',
  'Diğer',
];

const MAX_BASE64_LENGTH = 20 * 1024 * 1024; // ~15MB decoded
const SCAN_TIMEOUT_MS = 45000;

export interface ScanInvoiceRequestBody {
  mimeType?: unknown;
  data?: unknown;
  fileName?: unknown;
}

export interface ScanInvoiceOutcome {
  status: number;
  payload: Record<string, unknown>;
}

interface ServerlessRequest {
  method?: string;
  body?: unknown;
  headers?: Record<string, string | string[] | undefined>;
  on?: (event: string, listener: (chunk?: unknown) => void) => void;
}

interface ServerlessResponse {
  status?: (code: number) => ServerlessResponse;
  json?: (body: unknown) => void;
  setHeader?: (name: string, value: string) => void;
  end?: (body?: string) => void;
  statusCode?: number;
}

export const config = {
  api: {
    bodyParser: {
      sizeLimit: '12mb',
    },
  },
};

let cachedKey = '';
let cachedAi: GoogleGenAI | null = null;

function getAiClient(apiKey: string): GoogleGenAI {
  if (!cachedAi || cachedKey !== apiKey) {
    cachedKey = apiKey;
    cachedAi = new GoogleGenAI({
      apiKey,
      httpOptions: { headers: { 'User-Agent': 'aistudio-build' } },
    });
  }
  return cachedAi;
}

function resolveMimeType(rawMime: string, fileName: string): string {
  const cleaned = rawMime.trim().toLowerCase().split(';')[0];
  if (cleaned === 'image/jpg') return 'image/jpeg';
  if (ALLOWED_MIME_TYPES.has(cleaned)) return cleaned;

  const lowerName = fileName.trim().toLowerCase();
  if (lowerName.endsWith('.pdf')) return 'application/pdf';
  if (lowerName.endsWith('.png')) return 'image/png';
  if (lowerName.endsWith('.webp')) return 'image/webp';
  if (lowerName.endsWith('.heic')) return 'image/heic';
  if (lowerName.endsWith('.heif')) return 'image/heif';
  if (lowerName.endsWith('.jpg') || lowerName.endsWith('.jpeg')) return 'image/jpeg';
  return cleaned;
}

function stripJsonFences(text: string): string {
  const trimmed = text.trim();
  const match = trimmed.match(/^```(?:json)?\s*([\s\S]*?)\s*```$/i);
  return match ? match[1].trim() : trimmed;
}

function extractInteractionText(interaction: {
  output_text?: string;
  steps?: Array<{ type?: string; content?: Array<{ type?: string; text?: string }> }>;
}): string {
  const direct = interaction.output_text?.trim();
  if (direct) return direct;
  const steps = interaction.steps;
  if (!Array.isArray(steps)) return '';
  for (let i = steps.length - 1; i >= 0; i -= 1) {
    const step = steps[i];
    if (step?.type === 'model_output' && Array.isArray(step.content)) {
      const text = step.content
        .filter((c) => c?.type === 'text' && typeof c.text === 'string')
        .map((c) => c.text ?? '')
        .join('')
        .trim();
      if (text) return text;
    }
  }
  return '';
}

function getUpstreamErrorInfo(err: unknown): { status?: number; message: string } {
  if (err && typeof err === 'object') {
    const rec = err as { status?: number; code?: number; message?: string };
    const status =
      typeof rec.status === 'number'
        ? rec.status
        : typeof rec.code === 'number'
          ? rec.code
          : undefined;
    const message = typeof rec.message === 'string' ? rec.message : 'Bilinmeyen hata';
    return { status, message };
  }
  return { message: err instanceof Error ? err.message : 'Bilinmeyen hata' };
}

function isTransientError(err: unknown): boolean {
  const { status, message } = getUpstreamErrorInfo(err);
  if (status === 503 || status === 502 || status === 504 || status === 500) return true;
  const lower = message.toLowerCase();
  return (
    lower.includes('unavailable') ||
    lower.includes('overloaded') ||
    lower.includes('econnreset') ||
    lower.includes('etimedout') ||
    lower.includes('fetch failed')
  );
}

async function runWithTimeout<T>(promise: Promise<T>, ms: number): Promise<T> {
  let timer: ReturnType<typeof setTimeout> | undefined;
  try {
    return await Promise.race([
      promise,
      new Promise<T>((_, reject) => {
        timer = setTimeout(() => {
          reject(new Error('SCAN_TIMEOUT'));
        }, ms);
      }),
    ]);
  } finally {
    if (timer) clearTimeout(timer);
  }
}

function mapScanErrorToResponse(err: unknown): ScanInvoiceOutcome {
  const { status, message } = getUpstreamErrorInfo(err);
  const lower = message.toLowerCase();

  if (message === 'SCAN_TIMEOUT') {
    return {
      status: 504,
      payload: {
        error: 'Fatura okuma zaman aşımına uğradı (504). Daha net ve küçük bir fotoğraf veya PDF ile tekrar dene.',
      },
    };
  }
  if (
    status === 403 ||
    lower.includes('permission_denied') ||
    lower.includes('api_key_invalid') ||
    lower.includes('api key not valid')
  ) {
    return {
      status: 502,
      payload: {
        error: 'Fatura okuma servisi yetkilendirilemedi (API anahtarı geçersiz veya yetkisiz). Ortam değişkeni GEMINI_API_KEY kontrol edilmeli.',
      },
    };
  }
  if (
    status === 429 ||
    lower.includes('resource_exhausted') ||
    lower.includes('quota') ||
    lower.includes('rate limit')
  ) {
    return {
      status: 429,
      payload: {
        error: 'Fatura okuma servisi kota limitine ulaştı (429). Biraz sonra tekrar dene.',
      },
    };
  }
  if (
    status === 400 ||
    lower.includes('unsupported') ||
    lower.includes('mime') ||
    lower.includes('unable to process') ||
    lower.includes('invalid argument')
  ) {
    return {
      status: 400,
      payload: {
        error: 'Bu dosya biçimi veya içeriği sunucu tarafından okunamadı (400). JPEG/PNG fotoğraf veya metin içeren bir PDF dene.',
      },
    };
  }
  return {
    status: 500,
    payload: {
      error: `Fatura taranırken sunucu hatası oluştu (${status ?? 500}).`,
    },
  };
}

export async function scanInvoiceWithGemini(body: ScanInvoiceRequestBody | null | undefined): Promise<ScanInvoiceOutcome> {
  try {
    const apiKey = process.env.GEMINI_API_KEY?.trim();
    if (!apiKey) {
      return {
        status: 503,
        payload: {
          error: 'GEMINI_API_KEY ortam değişkeni tanımlı değil (503).',
        },
      };
    }

    const rawMime = typeof body?.mimeType === 'string' ? body.mimeType : '';
    const fileName = typeof body?.fileName === 'string' ? body.fileName : '';
    let base64Data = typeof body?.data === 'string' ? body.data.trim() : '';

    if (base64Data.startsWith('data:')) {
      const commaIndex = base64Data.indexOf(',');
      if (commaIndex >= 0) {
        base64Data = base64Data.slice(commaIndex + 1).trim();
      }
    }

    if (!base64Data) {
      return {
        status: 400,
        payload: { error: 'Görsel veya PDF dosyası boş veya eksik (400).' },
      };
    }
    if (base64Data.length > MAX_BASE64_LENGTH) {
      return {
        status: 413,
        payload: { error: 'Dosya boyutu çok büyük (413). Daha küçük bir fotoğraf veya PDF seç.' },
      };
    }

    const mimeType = resolveMimeType(rawMime, fileName);
    if (!ALLOWED_MIME_TYPES.has(mimeType)) {
      return {
        status: 400,
        payload: {
          error: 'Desteklenmeyen dosya türü (400). PNG, JPEG, WEBP, HEIC veya PDF yükleyebilirsin.',
        },
      };
    }

    const isPdf = mimeType === 'application/pdf';
    const mediaBlock = isPdf
      ? { type: 'document' as const, mime_type: 'application/pdf', data: base64Data }
      : { type: 'image' as const, mime_type: mimeType, data: base64Data };

    const promptText = [
      'Bu fatura, dekont veya ekran görüntüsünü oku.',
      '1. rawText alanına belgedeki tüm okunabilir metni satır satır aynen yaz.',
      '2. Abonelik servis adını (ör. Netflix, Spotify, iCloud+, ChatGPT Plus), toplam ödenecek/ödenen tutarı (KDV veya ara toplam DEĞİL, genel toplamı kuruş cinsinden tam sayı: ör. 299,90 TL -> 29990), para birimini (TRY, USD, EUR, GBP), fatura/ödeme tarihini (YYYY-MM-DD), fatura döngüsünü (MONTHLY veya YEARLY) ve en uygun kategoriyi çıkar.',
      `3. category alanı yalnızca şu Türkçe listeden birebir biri olmalı: ${VALID_CATEGORIES.join(', ')}.`,
      '4. Her alan için 0 ile 1 arasında güven skoru ver. Belge okunaksız veya fatura değilse rawText boş veya kısa bırak ve confidence değerini 0.2 altında ver.',
    ].join('\n');

    const ai = getAiClient(apiKey);
    const callModel = () =>
      runWithTimeout(
        ai.interactions.create({
          model: 'gemini-3.5-flash-lite',
          input: [mediaBlock, { type: 'text', text: promptText }],
          store: false,
          generation_config: {
            thinking_level: 'minimal',
          },
          response_format: {
            type: 'text',
            mime_type: 'application/json',
            schema: {
              type: 'object',
              properties: {
                rawText: { type: 'string' },
                serviceName: { type: 'string' },
                category: { type: 'string' },
                amountMinor: { type: 'integer' },
                currency: { type: 'string' },
                billingDate: { type: 'string' },
                billingCycle: { type: 'string' },
                serviceConfidence: { type: 'number' },
                amountConfidence: { type: 'number' },
                dateConfidence: { type: 'number' },
                currencyConfidence: { type: 'number' },
                cycleConfidence: { type: 'number' },
              },
              required: ['rawText'],
            },
          },
        }),
        SCAN_TIMEOUT_MS
      );

    let interaction;
    try {
      interaction = await callModel();
    } catch (firstErr) {
      if (isTransientError(firstErr)) {
        await new Promise((resolve) => setTimeout(resolve, 800));
        interaction = await callModel();
      } else {
        throw firstErr;
      }
    }

    const rawOutput = extractInteractionText(interaction);
    if (!rawOutput) {
      return {
        status: 502,
        payload: {
          error: 'Model boş yanıt döndürdü (502). Daha net bir fotoğraf veya PDF dene.',
        },
      };
    }

    const cleanedJson = stripJsonFences(rawOutput);
    let parsed: Record<string, unknown>;
    try {
      const candidate = JSON.parse(cleanedJson) as unknown;
      if (!candidate || typeof candidate !== 'object' || Array.isArray(candidate)) {
        throw new Error('Not a JSON object');
      }
      parsed = candidate as Record<string, unknown>;
    } catch {
      console.error('Invoice scan invalid JSON:', rawOutput.slice(0, 300));
      return {
        status: 502,
        payload: {
          error: 'Model yanıtı geçerli JSON olarak ayrıştırılamadı (502).',
        },
      };
    }

    return { status: 200, payload: parsed };
  } catch (err: unknown) {
    const { status, message } = getUpstreamErrorInfo(err);
    console.error('Invoice scan error:', status ?? '-', message);
    return mapScanErrorToResponse(err);
  }
}

function sendJson(res: ServerlessResponse, status: number, payload: Record<string, unknown>): void {
  if (typeof res.setHeader === 'function') {
    res.setHeader('Content-Type', 'application/json; charset=utf-8');
    res.setHeader('Cache-Control', 'no-store');
    res.setHeader('Access-Control-Allow-Methods', 'POST, OPTIONS');
    res.setHeader('Access-Control-Allow-Headers', 'Content-Type');
  }
  if (typeof res.status === 'function') {
    const nextRes = res.status(status);
    if (typeof nextRes?.json === 'function') {
      nextRes.json(payload);
      return;
    }
    if (typeof res.json === 'function') {
      res.json(payload);
      return;
    }
  }
  res.statusCode = status;
  if (typeof res.end === 'function') {
    res.end(JSON.stringify(payload));
  }
}

async function readRawRequestBody(req: ServerlessRequest): Promise<string> {
  return new Promise((resolve, reject) => {
    if (typeof req.on !== 'function') {
      resolve('');
      return;
    }
    const chunks: Buffer[] = [];
    req.on('data', (chunk) => {
      if (chunk === undefined || chunk === null) return;
      chunks.push(Buffer.isBuffer(chunk) ? chunk : Buffer.from(String(chunk), 'utf8'));
    });
    req.on('end', () => resolve(Buffer.concat(chunks).toString('utf8')));
    req.on('error', (err) => reject(err));
  });
}

export default async function handler(req: ServerlessRequest, res: ServerlessResponse): Promise<void> {
  if (req.method === 'OPTIONS') {
    if (typeof res.setHeader === 'function') {
      res.setHeader('Allow', 'POST, OPTIONS');
    }
    sendJson(res, 200, { ok: true });
    return;
  }

  if (req.method !== 'POST') {
    if (typeof res.setHeader === 'function') {
      res.setHeader('Allow', 'POST, OPTIONS');
    }
    sendJson(res, 405, {
      error: `Yalnızca POST isteği destekleniyor (405).`,
    });
    return;
  }

  let parsedBody: ScanInvoiceRequestBody | null = null;
  if (req.body && typeof req.body === 'object' && !Array.isArray(req.body)) {
    parsedBody = req.body as ScanInvoiceRequestBody;
  } else if (typeof req.body === 'string' && req.body.trim()) {
    try {
      parsedBody = JSON.parse(req.body) as ScanInvoiceRequestBody;
    } catch {
      sendJson(res, 400, { error: 'Gönderilen JSON verisi geçersiz (400).' });
      return;
    }
  } else {
    try {
      const raw = await readRawRequestBody(req);
      if (raw.trim()) {
        parsedBody = JSON.parse(raw) as ScanInvoiceRequestBody;
      }
    } catch {
      sendJson(res, 400, { error: 'Gönderilen dosya verisi okunamadı (400).' });
      return;
    }
  }

  const outcome = await scanInvoiceWithGemini(parsedBody);
  sendJson(res, outcome.status, outcome.payload);
}
