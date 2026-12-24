import 'dotenv/config';
import express from 'express';
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';
import { GoogleGenAI } from '@google/genai';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const PORT = Number(process.env.PORT) || 3000;
const isProd = process.env.NODE_ENV === 'production';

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

const ai = new GoogleGenAI({
  apiKey: process.env.GEMINI_API_KEY,
  httpOptions: { headers: { 'User-Agent': 'aistudio-build' } },
});

const MAX_BASE64_LENGTH = 20 * 1024 * 1024; // ~15MB decoded
const SCAN_TIMEOUT_MS = 45000;

const app = express();
app.use(express.json({ limit: '25mb' }));

// Return JSON instead of HTML for body-parser errors (e.g. 413 payload too large, 400 bad JSON)
app.use(
  (
    err: { type?: string; status?: number; statusCode?: number; message?: string },
    req: express.Request,
    res: express.Response,
    next: express.NextFunction
  ) => {
    if (!err) {
      next();
      return;
    }
    if (req.path.startsWith('/api/')) {
      if (err.type === 'entity.too.large' || err.status === 413 || err.statusCode === 413) {
        res.status(413).json({
          error: 'Dosya boyutu çok büyük. Lütfen daha küçük bir fotoğraf veya PDF seç.',
        });
        return;
      }
      if (err.type === 'entity.parse.failed' || err.status === 400 || err.statusCode === 400) {
        res.status(400).json({
          error: 'Gönderilen dosya verisi okunamadı. Lütfen tekrar dene.',
        });
        return;
      }
      res.status(500).json({
        error: 'İstek işlenirken bir sunucu hatası oluştu. Lütfen tekrar dene.',
      });
      return;
    }
    next(err);
  }
);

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

function mapScanErrorToResponse(err: unknown): { status: number; error: string } {
  const { status, message } = getUpstreamErrorInfo(err);
  const lower = message.toLowerCase();

  if (message === 'SCAN_TIMEOUT') {
    return {
      status: 504,
      error: 'Fatura okuma zaman aşımına uğradı. Daha net ve küçük bir fotoğraf veya PDF ile tekrar dene.',
    };
  }
  if (status === 403 || lower.includes('permission_denied') || lower.includes('api_key_invalid') || lower.includes('api key not valid')) {
    return {
      status: 502,
      error: 'Fatura okuma servisi yetkilendirilemedi. Lütfen uygulama yöneticisinden API anahtarını kontrol etmesini iste.',
    };
  }
  if (status === 429 || lower.includes('resource_exhausted') || lower.includes('quota') || lower.includes('rate limit')) {
    return {
      status: 429,
      error: 'Fatura okuma servisi şu anda yoğun (kota limiti). Biraz sonra tekrar dene veya metin yapıştır.',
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
      error: 'Bu dosya biçimi veya içeriği okunamadı. JPEG/PNG fotoğraf veya metin içeren bir PDF deneyebilirsin.',
    };
  }
  return {
    status: 500,
    error: 'Fatura taranırken bir sorun oluştu. Metin yapıştırarak veya manuel olarak devam edebilirsin.',
  };
}

app.post('/api/scan-invoice', async (req, res) => {
  try {
    if (!process.env.GEMINI_API_KEY) {
      res.status(503).json({
        error: 'Fatura okuma servisi şu anda yapılandırılmamış. Metin yapıştırarak veya manuel olarak devam edebilirsin.',
      });
      return;
    }

    const body = req.body as { mimeType?: string; data?: string; fileName?: string };
    const rawMime = typeof body?.mimeType === 'string' ? body.mimeType : '';
    const fileName = typeof body?.fileName === 'string' ? body.fileName : '';
    let base64Data = typeof body?.data === 'string' ? body.data.trim() : '';

    // Strip optional data URL prefix if present
    if (base64Data.startsWith('data:')) {
      const commaIndex = base64Data.indexOf(',');
      if (commaIndex >= 0) {
        base64Data = base64Data.slice(commaIndex + 1).trim();
      }
    }

    if (!base64Data) {
      res.status(400).json({ error: 'Görsel veya PDF dosyası boş veya eksik.' });
      return;
    }
    if (base64Data.length > MAX_BASE64_LENGTH) {
      res.status(413).json({
        error: 'Dosya boyutu çok büyük. Lütfen daha küçük bir fotoğraf veya PDF seç.',
      });
      return;
    }

    const mimeType = resolveMimeType(rawMime, fileName);
    if (!ALLOWED_MIME_TYPES.has(mimeType)) {
      res.status(400).json({
        error: 'Desteklenmeyen dosya türü. PNG, JPEG, WEBP, HEIC veya PDF yükleyebilirsin.',
      });
      return;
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
        await new Promise((r) => setTimeout(r, 800));
        interaction = await callModel();
      } else {
        throw firstErr;
      }
    }

    const rawOutput = extractInteractionText(interaction);
    if (!rawOutput) {
      res.status(502).json({
        error: 'Belge okunamadı. Lütfen daha net bir fotoğraf veya metin içeren bir PDF dene.',
      });
      return;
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
      res.status(502).json({
        error: 'Belge içeriği ayrıştırılamadı. Lütfen tekrar dene veya metin yapıştır.',
      });
      return;
    }

    res.json(parsed);
  } catch (err: unknown) {
    const { status, message } = getUpstreamErrorInfo(err);
    console.error('Invoice scan error:', status ?? '-', message);
    const mapped = mapScanErrorToResponse(err);
    res.status(mapped.status).json({ error: mapped.error });
  }
});

async function startServer() {
  if (!isProd) {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distPath = path.resolve(__dirname, 'dist');
    app.use(express.static(distPath));
    app.get('*', (_req, res) => {
      const indexFile = path.join(distPath, 'index.html');
      if (fs.existsSync(indexFile)) {
        res.sendFile(indexFile);
      } else {
        res.status(404).send('Build output not found.');
      }
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`Abonelik Dedektifi server listening on http://localhost:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error('Failed to start server:', err);
  process.exit(1);
});
