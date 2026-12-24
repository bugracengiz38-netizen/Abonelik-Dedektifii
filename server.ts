import 'dotenv/config';
import express from 'express';
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';
import { scanInvoiceWithGemini, type ScanInvoiceRequestBody } from './api/scan-invoice.ts';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const PORT = Number(process.env.PORT) || 3000;
const isProd = process.env.NODE_ENV === 'production';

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
          error: 'Dosya boyutu çok büyük (413). Daha küçük bir fotoğraf veya PDF seç.',
        });
        return;
      }
      if (err.type === 'entity.parse.failed' || err.status === 400 || err.statusCode === 400) {
        res.status(400).json({
          error: 'Gönderilen dosya verisi okunamadı (400). Lütfen tekrar dene.',
        });
        return;
      }
      res.status(500).json({
        error: 'İstek işlenirken bir sunucu hatası oluştu (500).',
      });
      return;
    }
    next(err);
  }
);

app.post('/api/scan-invoice', async (req, res) => {
  const outcome = await scanInvoiceWithGemini(req.body as ScanInvoiceRequestBody);
  res.status(outcome.status).json(outcome.payload);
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
