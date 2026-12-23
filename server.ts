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

const app = express();
app.use(express.json({ limit: '15mb' }));

app.post('/api/scan-invoice', async (req, res) => {
  try {
    if (!process.env.GEMINI_API_KEY) {
      res.status(503).json({
        error: 'Fatura okuma servisi şu anda yapılandırılmamış. Metin yapıştırarak veya manuel olarak devam edebilirsin.',
      });
      return;
    }

    const body = req.body as { mimeType?: string; data?: string };
    const rawMime = typeof body?.mimeType === 'string' ? body.mimeType.trim().toLowerCase() : '';
    const base64Data = typeof body?.data === 'string' ? body.data.trim() : '';

    if (!rawMime || !base64Data) {
      res.status(400).json({ error: 'Görsel veya PDF dosyası eksik.' });
      return;
    }

    const mimeType = rawMime === 'image/jpg' ? 'image/jpeg' : rawMime;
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
      `3. Kategori yalnızca şu listeden biri olmalı: ${VALID_CATEGORIES.join(', ')}.`,
      '4. Her alan için 0 ile 1 arasında güven skoru ver. Belge okunaksız veya fatura değilse rawText boş veya kısa bırak ve confidence değerini 0.2 altında ver.',
    ].join('\n');

    const interaction = await ai.interactions.create({
      model: 'gemini-helium',
      input: [mediaBlock, { type: 'text', text: promptText }],
      store: false,
      generation_config: {
        thinking_level: 'low',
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
    });

    const text = interaction.output_text?.trim();
    if (!text) {
      res.status(502).json({ error: 'Belge okunamadı. Lütfen daha net bir fotoğraf veya PDF dene.' });
      return;
    }

    const parsed = JSON.parse(text) as Record<string, unknown>;
    res.json(parsed);
  } catch (err: unknown) {
    const message = err instanceof Error ? err.message : 'Bilinmeyen hata';
    console.error('Invoice scan error:', message);
    res.status(500).json({
      error: 'Fatura taranırken bir sorun oluştu. Metin yapıştırarak veya manuel olarak devam edebilirsin.',
    });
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
