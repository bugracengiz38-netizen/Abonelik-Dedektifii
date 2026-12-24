/**
 * Client-side fallback invoice reader (in-thread pdfjs-dist legacy build + same-origin tesseract.js OCR).
 * Bundles the pdfjs worker directly on-thread via globalThis.pdfjsWorker and serves tesseract worker/core
 * from same-origin /tesseract/*.js files so iPhone Safari never fails with "Importing a module script failed."
 */
import * as pdfjsLib from 'pdfjs-dist/legacy/build/pdf.mjs';
import * as pdfjsWorker from 'pdfjs-dist/legacy/build/pdf.worker.mjs';
import { createWorker } from 'tesseract.js';

export interface LocalReadResult {
  rawText: string;
  methodLabel: string;
}

type ProgressCallback = (phaseLabel: string) => void;

const MAX_PDF_PAGES_TO_READ = 3;
const MAX_PDF_PAGES_TO_OCR = 2;

let pdfWorkerConfigured = false;

function getSameOriginUrl(path: string): string {
  if (typeof window !== 'undefined' && window.location?.origin) {
    return new URL(path, window.location.origin).href;
  }
  return path;
}

function ensurePdfWorkerConfigured(): void {
  if (pdfWorkerConfigured) return;
  // Assigning globalThis.pdfjsWorker forces pdfjs-dist v6 to run its worker handler in-thread
  // without spawning a module Worker or calling dynamic import(workerSrc).
  (globalThis as Record<string, unknown>).pdfjsWorker = pdfjsWorker;
  pdfWorkerConfigured = true;
}

function groupPdfItemsIntoLines(items: unknown[]): string {
  const positioned: Array<{ x: number; y: number; text: string }> = [];
  for (const item of items) {
    if (!item || typeof item !== 'object') continue;
    const rec = item as { str?: unknown; transform?: unknown; hasEOL?: unknown };
    if (typeof rec.str !== 'string') continue;
    const text = rec.str.trim();
    if (!text) continue;
    const transform = Array.isArray(rec.transform) ? rec.transform : [];
    const x = typeof transform[4] === 'number' ? transform[4] : 0;
    const y = typeof transform[5] === 'number' ? transform[5] : 0;
    positioned.push({ x, y, text });
  }

  if (positioned.length === 0) return '';

  // Sort top-to-bottom (higher PDF y first), then left-to-right
  positioned.sort((a, b) => {
    const dy = b.y - a.y;
    if (Math.abs(dy) > 4) return dy;
    return a.x - b.x;
  });

  const lines: string[] = [];
  let currentY = positioned[0].y;
  let currentParts: string[] = [positioned[0].text];

  for (let i = 1; i < positioned.length; i += 1) {
    const entry = positioned[i];
    if (Math.abs(entry.y - currentY) > 4) {
      lines.push(currentParts.join(' '));
      currentY = entry.y;
      currentParts = [entry.text];
    } else {
      currentParts.push(entry.text);
    }
  }
  lines.push(currentParts.join(' '));
  return lines.join('\n').trim();
}

async function runTesseractOcr(
  source: HTMLCanvasElement | Blob | string,
  onProgress?: ProgressCallback,
  prefix = 'Cihaz içi OCR çalıştırılıyor'
): Promise<string> {
  const logger = (info: { status?: string; progress?: number }) => {
    if (!onProgress) return;
    if (info.status === 'recognizing text' && typeof info.progress === 'number') {
      onProgress(`${prefix} (%${Math.round(info.progress * 100)})...`);
    } else if (info.status === 'loading language traineddata') {
      onProgress('OCR dil paketi yükleniyor...');
    } else if (info.status === 'loading tesseract core') {
      onProgress('OCR motoru hazırlanıyor...');
    }
  };

  // Serve both worker script and self-contained WASM core from same-origin /tesseract/
  // with workerBlobURL: false so Safari never fails on blob/module/CDN worker scripts.
  const workerOptions = {
    workerPath: getSameOriginUrl('/tesseract/worker.min.js'),
    corePath: getSameOriginUrl('/tesseract/tesseract-core-lstm.wasm.js'),
    workerBlobURL: false,
    logger,
  };

  let worker;
  try {
    worker = await createWorker('tur+eng', undefined, workerOptions);
  } catch {
    worker = await createWorker('eng', undefined, workerOptions);
  }

  try {
    const result = await worker.recognize(source);
    return (result.data?.text ?? '').trim();
  } finally {
    await worker.terminate();
  }
}

export async function extractTextLocallyFromPdf(
  file: File,
  onProgress?: ProgressCallback
): Promise<LocalReadResult> {
  onProgress?.('Cihaz içinde PDF metni okunuyor...');
  ensurePdfWorkerConfigured();

  const data = new Uint8Array(await file.arrayBuffer());
  const loadingTask = pdfjsLib.getDocument({
    data,
    useWorkerFetch: false,
  });
  const pdfDoc = await loadingTask.promise;

  try {
    const pageCount = Math.min(pdfDoc.numPages, MAX_PDF_PAGES_TO_READ);
    const extractedPages: string[] = [];

    for (let pageNum = 1; pageNum <= pageCount; pageNum += 1) {
      const page = await pdfDoc.getPage(pageNum);
      const textContent = await page.getTextContent();
      const pageText = groupPdfItemsIntoLines(textContent.items as unknown[]);
      if (pageText) {
        extractedPages.push(pageText);
      }
    }

    const combinedText = extractedPages.join('\n').trim();
    if (combinedText.length >= 12) {
      return {
        rawText: combinedText,
        methodLabel: 'Cihaz içi PDF Metin Okuma',
      };
    }

    // Scanned/image-only PDF: render pages to canvas and run on-device OCR
    const ocrPages: string[] = [];
    const ocrCount = Math.min(pdfDoc.numPages, MAX_PDF_PAGES_TO_OCR);
    for (let pageNum = 1; pageNum <= ocrCount; pageNum += 1) {
      onProgress?.(`Taranmış PDF sayfası OCR için hazırlanıyor (${pageNum}/${ocrCount})...`);
      const page = await pdfDoc.getPage(pageNum);
      const viewport = page.getViewport({ scale: 2.0 });
      const canvas = document.createElement('canvas');
      canvas.width = Math.ceil(viewport.width);
      canvas.height = Math.ceil(viewport.height);
      const ctx = canvas.getContext('2d');
      if (!ctx) continue;
      ctx.fillStyle = '#ffffff';
      ctx.fillRect(0, 0, canvas.width, canvas.height);
      await page.render({ canvasContext: ctx, viewport, canvas }).promise;
      const text = await runTesseractOcr(
        canvas,
        onProgress,
        `PDF sayfa ${pageNum}/${ocrCount} OCR okunuyor`
      );
      if (text) ocrPages.push(text);
    }

    return {
      rawText: ocrPages.join('\n').trim(),
      methodLabel: 'Cihaz içi PDF OCR',
    };
  } finally {
    await loadingTask.destroy();
  }
}

export async function extractTextLocallyFromImage(
  file: File,
  previewDataUrl: string | null,
  onProgress?: ProgressCallback
): Promise<LocalReadResult> {
  onProgress?.('Cihaz içi OCR başlatılıyor...');
  const source = previewDataUrl ?? file;
  const rawText = await runTesseractOcr(source, onProgress, 'Cihaz içi görsel OCR okunuyor');
  return {
    rawText,
    methodLabel: 'Cihaz içi Görsel OCR',
  };
}
