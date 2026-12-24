import React, { useRef, useState } from 'react';
import {
  Camera,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  ClipboardPaste,
  Download,
  FileText,
  Image as ImageIcon,
  Link2,
  Loader2,
  PenLine,
  RotateCcw,
  ScanLine,
  X,
} from 'lucide-react';
import {
  ALL_CATEGORIES,
  BILLING_CYCLE_LABELS,
  BillingCycle,
  CurrencyCode,
  MatchedSubscription,
  ParsedInvoiceDraft,
  SUPPORTED_CURRENCIES,
  Subscription,
} from '../types.ts';
import { calculatePriceDelta, getTodayIso } from '../domain/billingCalculator.ts';
import {
  formatMinor,
  minorToInputString,
  parseAmountInputToMinor,
} from '../domain/currencyFormatter.ts';
import {
  findBestSubscriptionMatch,
  normalizeCurrencyCode,
  parseInvoiceText,
} from '../domain/invoiceParser.ts';
import { downloadSampleInvoicePdf, downloadSampleInvoicePng } from '../domain/sampleInvoice.ts';
import {
  extractTextLocallyFromImage,
  extractTextLocallyFromPdf,
} from '../domain/localInvoiceOcr.ts';
import { PriceDeltaLabel } from './ui.tsx';

type ApplyAction = 'CREATE_NEW' | 'UPDATE_EXISTING';

interface ReviewFormState {
  draft: ParsedInvoiceDraft;
  previewUrl: string | null;
  previewIsPdf: boolean;
  serviceName: string;
  serviceNameLow: boolean;
  category: string;
  amountInput: string;
  amountLow: boolean;
  currency: CurrencyCode;
  billingDate: string;
  billingDateLow: boolean;
  billingCycle: BillingCycle;
  note: string;
  matched: MatchedSubscription | null;
  applyAction: ApplyAction;
  serviceNameError: string | null;
  amountError: string | null;
}

interface ScanInvoiceViewProps {
  existingSubscriptions: Subscription[];
  onOpenManualFallback: () => void;
  onConfirmCreate: (payload: {
    name: string;
    category: string;
    amountMinor: number;
    currency: CurrencyCode;
    billingCycle: BillingCycle;
    invoiceDate: string;
    note: string | null;
    rawText: string;
    overallConfidence: number;
  }) => void;
  onConfirmUpdate: (payload: {
    existingSubscriptionId: string;
    newAmountMinor: number;
    currency: CurrencyCode;
    billingCycle: BillingCycle;
    invoiceDate: string;
    note: string | null;
    rawText: string;
    overallConfidence: number;
  }) => void;
  onNotify: (message: string) => void;
}

interface ServerScanResponse {
  rawText?: string;
  serviceName?: string;
  category?: string;
  amountMinor?: number;
  currency?: string;
  billingDate?: string;
  billingCycle?: string;
  serviceConfidence?: number;
  amountConfidence?: number;
  dateConfidence?: number;
  currencyConfidence?: number;
  cycleConfidence?: number;
  error?: string;
}

const MAX_IMAGE_DIMENSION = 1600;
const MAX_PDF_BYTES = 12 * 1024 * 1024;
const MAX_FALLBACK_IMAGE_BYTES = 12 * 1024 * 1024;
const CLIENT_SCAN_TIMEOUT_MS = 55000;

interface PreparedUpload {
  base64: string;
  mimeType: string;
  previewUrl: string | null;
}

function inferMimeTypeFromFile(file: File): string {
  const raw = (file.type || '').trim().toLowerCase().split(';')[0];
  if (raw === 'image/jpg') return 'image/jpeg';
  if (raw && raw !== 'application/octet-stream') return raw;
  const name = file.name.toLowerCase();
  if (name.endsWith('.pdf')) return 'application/pdf';
  if (name.endsWith('.png')) return 'image/png';
  if (name.endsWith('.webp')) return 'image/webp';
  if (name.endsWith('.heic')) return 'image/heic';
  if (name.endsWith('.heif')) return 'image/heif';
  return 'image/jpeg';
}

function stripDataUrlPrefix(dataUrl: string): string {
  const commaIndex = dataUrl.indexOf(',');
  return commaIndex >= 0 ? dataUrl.slice(commaIndex + 1) : dataUrl;
}

function readFileAsBase64(file: File): Promise<{ base64: string; dataUrl: string }> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => {
      const dataUrl = typeof reader.result === 'string' ? reader.result : '';
      resolve({
        base64: stripDataUrlPrefix(dataUrl),
        dataUrl,
      });
    };
    reader.onerror = () => reject(new Error('Dosya okunamadı.'));
    reader.readAsDataURL(file);
  });
}

function loadImageElement(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.onload = () => resolve(img);
    img.onerror = () => reject(new Error('Görsel çözümlenemedi.'));
    img.src = src;
  });
}

async function prepareImageForScan(file: File): Promise<PreparedUpload> {
  const fallbackMime = inferMimeTypeFromFile(file);
  const objectUrl = URL.createObjectURL(file);
  try {
    const img = await loadImageElement(objectUrl);
    const width = img.naturalWidth || img.width;
    const height = img.naturalHeight || img.height;
    if (!width || !height) {
      throw new Error('Geçersiz görsel boyutu.');
    }

    const largestSide = Math.max(width, height);
    const scale = largestSide > MAX_IMAGE_DIMENSION ? MAX_IMAGE_DIMENSION / largestSide : 1;
    const targetW = Math.max(1, Math.round(width * scale));
    const targetH = Math.max(1, Math.round(height * scale));

    const canvas = document.createElement('canvas');
    canvas.width = targetW;
    canvas.height = targetH;
    const ctx = canvas.getContext('2d');
    if (!ctx) {
      throw new Error('Canvas kullanılamadı.');
    }

    // Fill white background so transparent PNGs stay legible after JPEG conversion
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(0, 0, targetW, targetH);
    ctx.drawImage(img, 0, 0, targetW, targetH);

    // Keep sharp OCR text while shrinking 12MP-48MP iPhone photos from ~8MB to ~200-350KB
    const quality = largestSide > MAX_IMAGE_DIMENSION ? 0.85 : 0.88;
    const jpegDataUrl = canvas.toDataURL('image/jpeg', quality);
    return {
      base64: stripDataUrlPrefix(jpegDataUrl),
      mimeType: 'image/jpeg',
      previewUrl: jpegDataUrl,
    };
  } catch {
    if (file.size > MAX_FALLBACK_IMAGE_BYTES) {
      throw new Error('Görsel boyutu çok büyük ve küçültülemedi. Lütfen ekran görüntüsü veya daha küçük bir JPEG/PNG seç.');
    }
    const { base64, dataUrl } = await readFileAsBase64(file);
    return {
      base64,
      mimeType: fallbackMime,
      previewUrl: fallbackMime === 'image/heic' || fallbackMime === 'image/heif' ? null : dataUrl,
    };
  } finally {
    URL.revokeObjectURL(objectUrl);
  }
}

function getHttpErrorFallback(status: number): string {
  if (status === 404) {
    return 'Sunucu rotası bulunamadı (404). /api/scan-invoice bu ortamda yayında değil.';
  }
  if (status === 405) {
    return 'Sunucu bu istek yöntemini kabul etmedi (405).';
  }
  if (status === 413) {
    return 'Dosya boyutu sunucu limitini aştı (413).';
  }
  if (status === 429) {
    return 'Fatura okuma servisi kota limitine ulaştı (429).';
  }
  if (status === 502 || status === 503 || status === 504) {
    return `Fatura okuma servisi şu anda kullanılamıyor (${status}).`;
  }
  return `Sunucu hatası (${status}).`;
}

function shouldTryLocalFallback(status: number | null): boolean {
  return (
    status === null ||
    status === 404 ||
    status === 405 ||
    status === 413 ||
    status === 429 ||
    status >= 500
  );
}

export function ScanInvoiceView({
  existingSubscriptions,
  onOpenManualFallback,
  onConfirmCreate,
  onConfirmUpdate,
  onNotify,
}: ScanInvoiceViewProps) {
  const galleryInputRef = useRef<HTMLInputElement>(null);
  const cameraInputRef = useRef<HTMLInputElement>(null);
  const pdfInputRef = useRef<HTMLInputElement>(null);

  const [scanning, setScanning] = useState<{
    phaseLabel: string;
    previewUrl: string | null;
    previewIsPdf: boolean;
  } | null>(null);
  const [review, setReview] = useState<ReviewFormState | null>(null);
  const [scanError, setScanError] = useState<string | null>(null);
  const [fallbackNotice, setFallbackNotice] = useState<string | null>(null);
  const [previewFailed, setPreviewFailed] = useState(false);
  const [showRawText, setShowRawText] = useState(false);
  const [showPasteModal, setShowPasteModal] = useState(false);
  const [pastedText, setPastedText] = useState('');

  const buildReviewFromDraft = (
    draft: ParsedInvoiceDraft,
    previewUrl: string | null,
    previewIsPdf: boolean
  ) => {
    if (draft.isBlankOcr) {
      onNotify('Okunamadı, manuel girin.');
    }
    const matched = draft.isBlankOcr
      ? null
      : findBestSubscriptionMatch(draft.serviceName.value, existingSubscriptions);
    const today = getTodayIso();

    setReview({
      draft,
      previewUrl,
      previewIsPdf,
      serviceName: draft.isBlankOcr ? '' : draft.serviceName.value ?? '',
      serviceNameLow: draft.serviceName.isLowConfidence,
      category: matched?.subscription.category ?? draft.suggestedCategory,
      amountInput:
        draft.isBlankOcr || draft.amountMinor.value === null
          ? ''
          : minorToInputString(draft.amountMinor.value),
      amountLow: draft.amountMinor.isLowConfidence,
      currency: draft.currency.value ?? 'TRY',
      billingDate: draft.billingDate.value ?? today,
      billingDateLow: draft.billingDate.isLowConfidence,
      billingCycle:
        draft.billingCycle.value ?? matched?.subscription.billingCycle ?? BillingCycle.MONTHLY,
      note: '',
      matched,
      applyAction: matched ? 'UPDATE_EXISTING' : 'CREATE_NEW',
      serviceNameError: null,
      amountError: null,
    });
    setShowRawText(false);
    setScanError(null);
  };

  const runLocalFallback = async (
    file: File,
    isPdf: boolean,
    previewUrl: string | null,
    realApiError: string
  ) => {
    setScanning({
      phaseLabel: isPdf
        ? 'API yanıt vermedi, cihaz içinde PDF metni okunuyor...'
        : 'API yanıt vermedi, cihaz içi OCR hazırlanıyor...',
      previewUrl,
      previewIsPdf: isPdf,
    });

    try {
      const localResult = isPdf
        ? await extractTextLocallyFromPdf(file, (phaseLabel) =>
            setScanning({ phaseLabel, previewUrl, previewIsPdf: isPdf })
          )
        : await extractTextLocallyFromImage(file, previewUrl, (phaseLabel) =>
            setScanning({ phaseLabel, previewUrl, previewIsPdf: isPdf })
          );

      const localDraft = parseInvoiceText(localResult.rawText, localResult.methodLabel);
      setScanning(null);
      setFallbackNotice(`${realApiError} ${localResult.methodLabel} ile devam edildi.`);
      buildReviewFromDraft(localDraft, previewUrl, isPdf);
    } catch (localErr: unknown) {
      setScanning(null);
      const localMsg = localErr instanceof Error ? localErr.message : 'Cihaz içi okuma başarısız.';
      setScanError(`${realApiError} Cihaz içi yedek okuma da başarısız oldu (${localMsg}).`);
    }
  };

  const handleFileSelected = async (file: File | undefined, sourceLabel: string) => {
    if (!file) return;
    if (file.size === 0) {
      setScanError('Seçilen dosya boş görünüyor. Lütfen başka bir dosya seç.');
      return;
    }

    const inferredMime = inferMimeTypeFromFile(file);
    const isPdf = inferredMime === 'application/pdf' || file.name.toLowerCase().endsWith('.pdf');
    setScanError(null);
    setFallbackNotice(null);
    setPreviewFailed(false);

    if (isPdf && file.size > MAX_PDF_BYTES) {
      setScanError('PDF dosyası çok büyük (en fazla 12 MB). Daha küçük bir PDF yükleyebilir veya ekran görüntüsü alabilirsin.');
      return;
    }

    setScanning({
      phaseLabel: isPdf
        ? 'PDF belgesi okunuyor ve alanlar ayrıştırılıyor...'
        : `${sourceLabel} hazırlanıyor...`,
      previewUrl: null,
      previewIsPdf: isPdf,
    });

    let prepared: PreparedUpload | null = null;
    const controller = new AbortController();
    const timeoutId = window.setTimeout(() => controller.abort(), CLIENT_SCAN_TIMEOUT_MS);

    try {
      if (isPdf) {
        const { base64 } = await readFileAsBase64(file);
        prepared = { base64, mimeType: 'application/pdf', previewUrl: null };
      } else {
        prepared = await prepareImageForScan(file);
        setScanning({
          phaseLabel: `${sourceLabel} analiz ediliyor...`,
          previewUrl: prepared.previewUrl,
          previewIsPdf: false,
        });
      }

      const response = await fetch('/api/scan-invoice', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'same-origin',
        cache: 'no-store',
        body: JSON.stringify({
          mimeType: prepared.mimeType,
          fileName: file.name,
          data: prepared.base64,
        }),
        signal: controller.signal,
      });

      const responseText = await response.text();
      let result: ServerScanResponse | null = null;
      if (responseText) {
        try {
          result = JSON.parse(responseText) as ServerScanResponse;
        } catch {
          result = null;
        }
      }

      if (!response.ok || !result) {
        window.clearTimeout(timeoutId);
        const realError = result?.error ?? getHttpErrorFallback(response.status);
        if (shouldTryLocalFallback(response.status)) {
          await runLocalFallback(file, isPdf, prepared.previewUrl, realError);
          return;
        }
        setScanning(null);
        setScanError(realError);
        return;
      }

      const rawText = typeof result.rawText === 'string' ? result.rawText.trim() : '';
      // Merge server vision output with local InvoiceParser for maximum reliability
      const localDraft = parseInvoiceText(rawText, sourceLabel);
      const today = getTodayIso();

      const srvName = typeof result.serviceName === 'string' ? result.serviceName.trim() || null : null;
      const srvAmount =
        typeof result.amountMinor === 'number' && Number.isFinite(result.amountMinor) && result.amountMinor > 0
          ? Math.round(result.amountMinor)
          : null;
      const srvCurrency = typeof result.currency === 'string' ? normalizeCurrencyCode(result.currency) : null;
      const srvDate =
        typeof result.billingDate === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(result.billingDate.trim())
          ? result.billingDate.trim()
          : null;
      const cycleUpper = typeof result.billingCycle === 'string' ? result.billingCycle.trim().toUpperCase() : '';
      const srvCycle =
        cycleUpper === 'YEARLY'
          ? BillingCycle.YEARLY
          : cycleUpper === 'MONTHLY'
            ? BillingCycle.MONTHLY
            : null;
      const srvCategory =
        typeof result.category === 'string' && ALL_CATEGORIES.includes(result.category.trim())
          ? result.category.trim()
          : localDraft.suggestedCategory;

      const sConf =
        typeof result.serviceConfidence === 'number' && Number.isFinite(result.serviceConfidence)
          ? result.serviceConfidence
          : srvName
            ? 0.85
            : localDraft.serviceName.confidence;
      const aConf =
        typeof result.amountConfidence === 'number' && Number.isFinite(result.amountConfidence)
          ? result.amountConfidence
          : srvAmount
            ? 0.85
            : localDraft.amountMinor.confidence;
      const dConf =
        typeof result.dateConfidence === 'number' && Number.isFinite(result.dateConfidence)
          ? result.dateConfidence
          : srvDate
            ? 0.85
            : localDraft.billingDate.confidence;
      const cConf =
        typeof result.currencyConfidence === 'number' && Number.isFinite(result.currencyConfidence)
          ? result.currencyConfidence
          : srvCurrency
            ? 0.85
            : localDraft.currency.confidence;
      const cyConf =
        typeof result.cycleConfidence === 'number' && Number.isFinite(result.cycleConfidence)
          ? result.cycleConfidence
          : srvCycle
            ? 0.8
            : localDraft.billingCycle.confidence;

      const finalName = srvName ?? localDraft.serviceName.value;
      const finalAmount = srvAmount ?? localDraft.amountMinor.value;
      const finalCurrency = srvCurrency ?? localDraft.currency.value ?? 'TRY';
      const finalDate = srvDate ?? localDraft.billingDate.value ?? today;
      const finalCycle = srvCycle ?? localDraft.billingCycle.value ?? BillingCycle.MONTHLY;

      const isBlank = rawText.length < 4 && !finalName && !finalAmount;
      const overall = isBlank
        ? 0
        : Math.min(1, Math.max(0, sConf * 0.3 + aConf * 0.4 + cConf * 0.1 + dConf * 0.15 + cyConf * 0.05));

      const warnings: string[] = [];
      if (!finalName || sConf < 0.7) warnings.push('Servis adı kesin tespit edilemedi.');
      if (!finalAmount || aConf < 0.7) warnings.push('Tutar düşük güvenle okundu; kontrol et.');
      if (dConf < 0.7) warnings.push('Tarih bulunamadı veya belirsiz.');

      const mergedDraft: ParsedInvoiceDraft = {
        rawText,
        sourceLabel,
        serviceName: { value: finalName, confidence: sConf, isLowConfidence: !finalName || sConf < 0.7 },
        suggestedCategory: srvCategory,
        amountMinor: { value: finalAmount, confidence: aConf, isLowConfidence: !finalAmount || aConf < 0.7 },
        currency: { value: finalCurrency, confidence: cConf, isLowConfidence: cConf < 0.7 },
        billingDate: { value: finalDate, confidence: dConf, isLowConfidence: dConf < 0.7 },
        billingCycle: { value: finalCycle, confidence: cyConf, isLowConfidence: cyConf < 0.7 },
        overallConfidence: overall,
        warnings,
        isBlankOcr: isBlank,
      };

      setScanning(null);
      buildReviewFromDraft(mergedDraft, prepared.previewUrl, isPdf);
    } catch (err: unknown) {
      window.clearTimeout(timeoutId);
      const isTimeout = err instanceof DOMException && err.name === 'AbortError';
      const rawMessage = err instanceof Error ? err.message : '';
      const isNetworkDrop = rawMessage === 'Failed to fetch' || rawMessage === 'Load failed';
      const realError = isTimeout
        ? 'Fatura okuma isteği zaman aşımına uğradı.'
        : isNetworkDrop
          ? `Sunucuya ulaşılamadı (${rawMessage}).`
          : rawMessage
            ? `Sunucu bağlantı hatası: ${rawMessage}`
            : 'Sunucuya ulaşılamadı (ağ hatası).';
      if (prepared && shouldTryLocalFallback(null)) {
        await runLocalFallback(file, isPdf, prepared.previewUrl, realError);
        return;
      }
      setScanning(null);
      setScanError(realError);
    } finally {
      window.clearTimeout(timeoutId);
    }
  };

  const handleAnalyzePastedText = () => {
    const draft = parseInvoiceText(pastedText, 'Yapıştırılan Metin');
    setShowPasteModal(false);
    setPastedText('');
    buildReviewFromDraft(draft, null, false);
  };

  const handleConfirmSave = () => {
    if (!review) return;
    const trimmedName = review.serviceName.trim();
    const amountMinor = parseAmountInputToMinor(review.amountInput);

    let hasErr = false;
    if (review.applyAction === 'CREATE_NEW' && !trimmedName) {
      setReview({ ...review, serviceNameError: 'Servis adı gerekli.' });
      hasErr = true;
    }
    if (amountMinor === null || amountMinor <= 0) {
      setReview((prev) =>
        prev ? { ...prev, amountError: 'Geçerli bir tutar girin (ör. 1.299,90).' } : prev
      );
      hasErr = true;
    }
    if (hasErr || amountMinor === null) return;

    if (review.applyAction === 'UPDATE_EXISTING' && review.matched) {
      onConfirmUpdate({
        existingSubscriptionId: review.matched.subscription.id,
        newAmountMinor: amountMinor,
        currency: review.currency,
        billingCycle: review.billingCycle,
        invoiceDate: review.billingDate,
        note: review.note.trim() || null,
        rawText: review.draft.rawText,
        overallConfidence: review.draft.overallConfidence,
      });
    } else {
      onConfirmCreate({
        name: trimmedName,
        category: review.category,
        amountMinor,
        currency: review.currency,
        billingCycle: review.billingCycle,
        invoiceDate: review.billingDate,
        note: review.note.trim() || null,
        rawText: review.draft.rawText,
        overallConfidence: review.draft.overallConfidence,
      });
    }
    setReview(null);
  };

  const resetAll = () => {
    setReview(null);
    setScanning(null);
    setScanError(null);
    setFallbackNotice(null);
    setPreviewFailed(false);
  };

  return (
    <div className="space-y-5 max-w-3xl">
      {/* Hidden File Inputs for iPhone Safari */}
      <input
        ref={galleryInputRef}
        type="file"
        accept="image/*,.heic,.heif"
        className="hidden"
        onChange={(e) => {
          const selected = e.target.files?.[0];
          e.target.value = '';
          void handleFileSelected(selected, 'Görsel');
        }}
      />
      <input
        ref={cameraInputRef}
        type="file"
        accept="image/*"
        capture="environment"
        className="hidden"
        onChange={(e) => {
          const selected = e.target.files?.[0];
          e.target.value = '';
          void handleFileSelected(selected, 'Kamera fotoğrafı');
        }}
      />
      <input
        ref={pdfInputRef}
        type="file"
        accept="application/pdf,.pdf"
        className="hidden"
        onChange={(e) => {
          const selected = e.target.files?.[0];
          e.target.value = '';
          void handleFileSelected(selected, 'PDF Belgesi');
        }}
      />

      {/* Header */}
      <div className="flex items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight text-[#f4f4f6]">
            Fatura & Dekont Tara
          </h1>
          <p className="mt-1 text-sm text-[#a1a1af]">
            Fotoğraf, PDF veya SMS metninden abonelik bilgilerini otomatik çıkar
          </p>
        </div>
        {review && (
          <button
            type="button"
            onClick={resetAll}
            aria-label="Yeni tarama"
            className="min-h-[44px] px-3.5 rounded-xl bg-[#17171c] border border-[#26262e] text-[#f4f4f6] text-xs font-medium inline-flex items-center gap-1.5 cursor-pointer shrink-0"
          >
            <RotateCcw className="w-4 h-4" />
            <span className="hidden sm:inline">Yeni Tarama</span>
          </button>
        )}
      </div>

      {/* API Fallback Notice (keeps real backend error visible) */}
      {fallbackNotice && (
        <div className="bg-[#291e09] border border-[#f59e0b]/45 rounded-2xl p-4 flex items-start justify-between gap-3">
          <p className="text-xs sm:text-sm text-[#fde68a] leading-relaxed">{fallbackNotice}</p>
          <button
            type="button"
            onClick={() => setFallbackNotice(null)}
            aria-label="Uyarıyı kapat"
            className="text-[#f59e0b] hover:text-[#fde68a] shrink-0 cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      )}

      {/* Error State */}
      {scanError && (
        <div className="bg-[#2e140e] border border-[#ff5a36]/40 rounded-2xl p-4 space-y-3">
          <p className="text-sm text-[#f4f4f6]">{scanError}</p>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => setShowPasteModal(true)}
              className="min-h-[44px] px-4 rounded-xl bg-[#f4f4f6] text-black text-sm font-semibold cursor-pointer"
            >
              Metin Yapıştır
            </button>
            <button
              type="button"
              onClick={onOpenManualFallback}
              className="min-h-[44px] px-4 rounded-xl bg-[#17171c] border border-[#26262e] text-[#f4f4f6] text-sm font-medium cursor-pointer"
            >
              Manuel Gir
            </button>
          </div>
        </div>
      )}

      {/* IDLE: Source Picker */}
      {!scanning && !review && (
        <div className="space-y-4">
          <section className="bg-[#0f0f12] border border-[#26262e] rounded-3xl p-6 sm:p-8 text-center">
            <div className="w-16 h-16 rounded-2xl bg-[#0e2918] text-[#22c55e] flex items-center justify-center mx-auto">
              <ScanLine className="w-8 h-8" />
            </div>
            <h2 className="mt-4 font-display text-xl font-semibold text-[#f4f4f6]">
              Fatura veya Dekont Yükle
            </h2>
            <p className="mt-1.5 text-sm text-[#a1a1af] max-w-md mx-auto leading-relaxed">
              Servis adı, tutar, para birimi ve yenileme tarihini çıkarıp onayına sunalım.
            </p>

            <div className="mt-6 grid grid-cols-1 sm:grid-cols-2 gap-3 max-w-md mx-auto">
              <button
                type="button"
                onClick={() => galleryInputRef.current?.click()}
                className="min-h-[52px] px-4 rounded-2xl bg-[#f4f4f6] hover:bg-white text-black font-semibold text-sm inline-flex items-center justify-center gap-2 transition-colors cursor-pointer"
              >
                <ImageIcon className="w-4 h-4" />
                <span>Galeriden Seç</span>
              </button>
              <button
                type="button"
                onClick={() => cameraInputRef.current?.click()}
                className="min-h-[52px] px-4 rounded-2xl bg-[#17171c] hover:bg-[#202027] border border-[#26262e] text-[#f4f4f6] font-semibold text-sm inline-flex items-center justify-center gap-2 transition-colors cursor-pointer"
              >
                <Camera className="w-4 h-4" />
                <span>Kamera ile Çek</span>
              </button>
              <button
                type="button"
                onClick={() => pdfInputRef.current?.click()}
                className="min-h-[48px] px-4 rounded-2xl bg-[#0f0f12] hover:bg-[#17171c] border border-[#26262e] text-[#f4f4f6] font-medium text-sm inline-flex items-center justify-center gap-2 transition-colors cursor-pointer"
              >
                <FileText className="w-4 h-4 text-[#a1a1af]" />
                <span>PDF Seç</span>
              </button>
              <button
                type="button"
                onClick={() => setShowPasteModal(true)}
                className="min-h-[48px] px-4 rounded-2xl bg-[#0f0f12] hover:bg-[#17171c] border border-[#26262e] text-[#f4f4f6] font-medium text-sm inline-flex items-center justify-center gap-2 transition-colors cursor-pointer"
              >
                <ClipboardPaste className="w-4 h-4 text-[#a1a1af]" />
                <span>Metin Yapıştır</span>
              </button>
            </div>
          </section>

          {/* Sample Download Card */}
          <section className="bg-[#0f0f12] border border-[#26262e] rounded-2xl p-4 sm:p-5 space-y-3">
            <div>
              <h3 className="text-sm font-semibold text-[#f4f4f6]">Test dosyası indir</h3>
              <p className="text-xs text-[#a1a1af] mt-0.5">
                Formu doldurmaz; yalnızca cihazına gerçek örnek PDF veya PNG fatura kaydeder.
              </p>
            </div>
            <div className="grid grid-cols-2 gap-2.5">
              <button
                type="button"
                onClick={() => {
                  downloadSampleInvoicePdf();
                  onNotify("ornek_fatura.pdf indirildi. 'PDF Seç' ile yükleyip deneyebilirsin.");
                }}
                className="min-h-[44px] px-3 rounded-xl bg-[#17171c] hover:bg-[#202027] border border-[#26262e] text-xs font-medium text-[#f4f4f6] inline-flex items-center justify-center gap-1.5 cursor-pointer"
              >
                <Download className="w-3.5 h-3.5 text-[#a1a1af]" />
                <span>Örnek PDF İndir</span>
              </button>
              <button
                type="button"
                onClick={() => {
                  downloadSampleInvoicePng();
                  onNotify("ornek_fatura.png indirildi. 'Galeriden Seç' ile yükleyip deneyebilirsin.");
                }}
                className="min-h-[44px] px-3 rounded-xl bg-[#17171c] hover:bg-[#202027] border border-[#26262e] text-xs font-medium text-[#f4f4f6] inline-flex items-center justify-center gap-1.5 cursor-pointer"
              >
                <Download className="w-3.5 h-3.5 text-[#a1a1af]" />
                <span>Örnek PNG İndir</span>
              </button>
            </div>
          </section>

          {/* Manual Fallback */}
          <button
            type="button"
            onClick={onOpenManualFallback}
            className="w-full text-left bg-[#0f0f12] hover:bg-[#17171c] border border-[#26262e] rounded-2xl p-4 flex items-center gap-3.5 transition-colors cursor-pointer"
          >
            <div className="w-10 h-10 rounded-xl bg-[#17171c] text-[#a1a1af] flex items-center justify-center shrink-0">
              <PenLine className="w-5 h-5" />
            </div>
            <div>
              <div className="text-sm font-semibold text-[#f4f4f6]">Okunaklı bir görselin yok mu?</div>
              <div className="text-xs text-[#a1a1af]">Doğrudan manuel form ile abonelik gir.</div>
            </div>
          </button>
        </div>
      )}

      {/* SCANNING: Loading & Preview */}
      {scanning && (
        <section className="bg-[#0f0f12] border border-[#26262e] rounded-3xl p-6 flex flex-col items-center text-center">
          {scanning.previewUrl && !previewFailed ? (
            <div className="w-full h-56 rounded-2xl bg-black border border-[#26262e] overflow-hidden flex items-center justify-center mb-5">
              <img
                src={scanning.previewUrl}
                alt="Seçilen fatura önizlemesi"
                className="max-h-full max-w-full object-contain"
                onError={() => setPreviewFailed(true)}
              />
            </div>
          ) : (
            <div className="w-16 h-16 rounded-2xl bg-[#17171c] text-[#a1a1af] flex items-center justify-center mb-4">
              {scanning.previewIsPdf ? (
                <FileText className="w-8 h-8" />
              ) : (
                <ImageIcon className="w-8 h-8" />
              )}
            </div>
          )}
          <Loader2 className="w-8 h-8 text-[#22c55e] animate-spin" />
          <h2 className="mt-4 font-display text-lg font-semibold text-[#f4f4f6]">
            Fatura okunuyor...
          </h2>
          <p className="mt-1 text-sm text-[#a1a1af]">{scanning.phaseLabel}</p>
        </section>
      )}

      {/* REVIEW: Confirm Extracted Fields */}
      {review && (
        <div className="space-y-4">
          {review.previewUrl && !previewFailed && (
            <div className="bg-[#0f0f12] border border-[#26262e] rounded-2xl p-2.5 flex items-center justify-center h-48 overflow-hidden">
              <img
                src={review.previewUrl}
                alt="Taranan fatura önizlemesi"
                className="max-h-full max-w-full object-contain rounded-xl"
                onError={() => setPreviewFailed(true)}
              />
            </div>
          )}

          {/* Confidence Summary */}
          <section
            className={`bg-[#0f0f12] border rounded-2xl p-4 ${
              review.draft.isBlankOcr ? 'border-[#f59e0b]/50' : 'border-[#26262e]'
            }`}
          >
            <div className="flex items-center justify-between gap-3">
              <span className="text-sm font-semibold text-[#f4f4f6]">Ayrıştırma Güveni</span>
              <span
                className={`text-sm font-bold tabular-nums ${
                  review.draft.overallConfidence >= 0.75
                    ? 'text-[#22c55e]'
                    : review.draft.overallConfidence >= 0.45
                      ? 'text-[#f59e0b]'
                      : 'text-[#ff5a36]'
                }`}
              >
                %{Math.round(review.draft.overallConfidence * 100)}
              </span>
            </div>
            <div className="mt-2 h-1.5 w-full rounded-full bg-[#17171c] overflow-hidden">
              <div
                className={`h-full rounded-full transition-all ${
                  review.draft.overallConfidence >= 0.75
                    ? 'bg-[#22c55e]'
                    : review.draft.overallConfidence >= 0.45
                      ? 'bg-[#f59e0b]'
                      : 'bg-[#ff5a36]'
                }`}
                style={{ width: `${Math.max(4, Math.round(review.draft.overallConfidence * 100))}%` }}
              />
            </div>
            {review.draft.isBlankOcr ? (
              <p className="mt-2.5 text-xs text-[#f59e0b]">Okunamadı, manuel girin.</p>
            ) : (
              review.draft.warnings.length > 0 && (
                <p className="mt-2.5 text-xs text-[#a1a1af]">
                  {review.draft.warnings.join(' · ')}
                </p>
              )
            )}
          </section>

          {/* Fuzzy Matched Existing Subscription */}
          {review.matched && (
            <section className="bg-[#17171c] border border-[#22c55e]/40 rounded-2xl p-4 space-y-3">
              <div className="flex items-center gap-2 text-sm font-semibold text-[#22c55e]">
                <Link2 className="w-4 h-4 shrink-0" />
                <span className="truncate">
                  Mevcut Abonelik Eşleşti: {review.matched.subscription.name}
                </span>
              </div>
              <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                <span className="text-[#a1a1af] tabular-nums">
                  Mevcut tutar:{' '}
                  {formatMinor(
                    review.matched.subscription.amount,
                    review.matched.subscription.currency,
                    true
                  )}
                </span>
                {(() => {
                  const parsedMinor = parseAmountInputToMinor(review.amountInput);
                  if (
                    parsedMinor !== null &&
                    review.matched.subscription.currency === review.currency
                  ) {
                    const delta = calculatePriceDelta(
                      review.matched.subscription.amount,
                      parsedMinor
                    );
                    if (delta.diffMinor !== 0) {
                      return (
                        <PriceDeltaLabel
                          delta={delta}
                          currency={review.matched.subscription.currency}
                        />
                      );
                    }
                  }
                  return null;
                })()}
              </div>
              <div className="grid grid-cols-2 gap-2">
                <button
                  type="button"
                  onClick={() => setReview({ ...review, applyAction: 'UPDATE_EXISTING' })}
                  className={`min-h-[44px] rounded-xl border text-sm font-semibold cursor-pointer ${
                    review.applyAction === 'UPDATE_EXISTING'
                      ? 'bg-[#0e2918] text-[#22c55e] border-[#22c55e]'
                      : 'bg-[#0f0f12] text-[#a1a1af] border-[#26262e]'
                  }`}
                >
                  Güncelle
                </button>
                <button
                  type="button"
                  onClick={() => setReview({ ...review, applyAction: 'CREATE_NEW' })}
                  className={`min-h-[44px] rounded-xl border text-sm font-semibold cursor-pointer ${
                    review.applyAction === 'CREATE_NEW'
                      ? 'bg-[#f4f4f6] text-black border-[#f4f4f6]'
                      : 'bg-[#0f0f12] text-[#a1a1af] border-[#26262e]'
                  }`}
                >
                  Yeni Ekle
                </button>
              </div>
            </section>
          )}

          {/* Review Editable Form */}
          <section className="bg-[#0f0f12] border border-[#26262e] rounded-3xl p-4 sm:p-5 space-y-4">
            <h2 className="font-display text-base font-semibold text-[#f4f4f6]">
              Okunan Bilgileri Onayla
            </h2>

            <div>
              <label className="block text-xs font-medium text-[#a1a1af] mb-1.5">Servis Adı</label>
              <input
                type="text"
                value={review.serviceName}
                onChange={(e) => {
                  const val = e.target.value;
                  const nextMatch = findBestSubscriptionMatch(val, existingSubscriptions);
                  setReview({
                    ...review,
                    serviceName: val,
                    serviceNameLow: false,
                    serviceNameError: null,
                    matched: nextMatch,
                  });
                }}
                className={`w-full min-h-[48px] bg-[#17171c] border rounded-xl px-3.5 text-[#f4f4f6] focus:outline-none ${
                  review.serviceNameError
                    ? 'border-[#ff5a36]'
                    : review.serviceNameLow
                      ? 'border-[#f59e0b]'
                      : 'border-[#26262e] focus:border-[#f4f4f6]'
                }`}
              />
              {review.serviceNameError ? (
                <p className="mt-1 text-xs text-[#ff5a36]">{review.serviceNameError}</p>
              ) : (
                review.serviceNameLow && (
                  <p className="mt-1 text-xs text-[#f59e0b]">Düşük güven — lütfen kontrol et</p>
                )
              )}
            </div>

            {review.applyAction === 'CREATE_NEW' && (
              <div>
                <label className="block text-xs font-medium text-[#a1a1af] mb-1.5">Kategori</label>
                <select
                  value={review.category}
                  onChange={(e) => setReview({ ...review, category: e.target.value })}
                  className="w-full min-h-[48px] bg-[#17171c] border border-[#26262e] focus:border-[#f4f4f6] rounded-xl px-3.5 text-[#f4f4f6] focus:outline-none"
                >
                  {ALL_CATEGORIES.map((c) => (
                    <option key={c} value={c}>
                      {c}
                    </option>
                  ))}
                </select>
              </div>
            )}

            <div>
              <label className="block text-xs font-medium text-[#a1a1af] mb-1.5">Tutar</label>
              <input
                type="text"
                inputMode="decimal"
                value={review.amountInput}
                onChange={(e) =>
                  setReview({
                    ...review,
                    amountInput: e.target.value,
                    amountLow: false,
                    amountError: null,
                  })
                }
                placeholder="1.299,90"
                className={`w-full min-h-[48px] bg-[#17171c] border rounded-xl px-3.5 text-[#f4f4f6] tabular-nums focus:outline-none ${
                  review.amountError
                    ? 'border-[#ff5a36]'
                    : review.amountLow
                      ? 'border-[#f59e0b]'
                      : 'border-[#26262e] focus:border-[#f4f4f6]'
                }`}
              />
              {review.amountError ? (
                <p className="mt-1 text-xs text-[#ff5a36]">{review.amountError}</p>
              ) : (
                review.amountLow && (
                  <p className="mt-1 text-xs text-[#f59e0b]">Düşük güven — lütfen kontrol et</p>
                )
              )}
            </div>

            <div className="grid grid-cols-4 gap-2">
              {SUPPORTED_CURRENCIES.map((curr) => (
                <button
                  key={curr.code}
                  type="button"
                  onClick={() => setReview({ ...review, currency: curr.code })}
                  className={`min-h-[44px] rounded-xl border text-xs font-semibold cursor-pointer ${
                    review.currency === curr.code
                      ? 'bg-[#f4f4f6] text-black border-[#f4f4f6]'
                      : 'bg-[#17171c] text-[#a1a1af] border-[#26262e]'
                  }`}
                >
                  {curr.symbol} {curr.code}
                </button>
              ))}
            </div>

            <div>
              <label className="block text-xs font-medium text-[#a1a1af] mb-1.5">
                Fatura / Ödeme Tarihi
              </label>
              <input
                type="date"
                value={review.billingDate}
                onChange={(e) => {
                  if (e.target.value) {
                    setReview({ ...review, billingDate: e.target.value, billingDateLow: false });
                  }
                }}
                className={`w-full min-h-[48px] bg-[#17171c] border rounded-xl px-3.5 text-[#f4f4f6] tabular-nums focus:outline-none ${
                  review.billingDateLow ? 'border-[#f59e0b]' : 'border-[#26262e] focus:border-[#f4f4f6]'
                }`}
              />
              {review.billingDateLow && (
                <p className="mt-1 text-xs text-[#f59e0b]">Düşük güven — lütfen kontrol et</p>
              )}
            </div>

            <div className="grid grid-cols-2 gap-2">
              {[BillingCycle.MONTHLY, BillingCycle.YEARLY].map((cycle) => (
                <button
                  key={cycle}
                  type="button"
                  onClick={() => setReview({ ...review, billingCycle: cycle })}
                  className={`min-h-[48px] rounded-xl border text-sm font-semibold cursor-pointer ${
                    review.billingCycle === cycle
                      ? 'bg-[#0e2918] text-[#22c55e] border-[#22c55e]'
                      : 'bg-[#17171c] text-[#a1a1af] border-[#26262e]'
                  }`}
                >
                  {BILLING_CYCLE_LABELS[cycle].label}
                </button>
              ))}
            </div>

            <div>
              <label className="block text-xs font-medium text-[#a1a1af] mb-1.5">
                Not (İsteğe bağlı)
              </label>
              <textarea
                rows={2}
                value={review.note}
                onChange={(e) => setReview({ ...review, note: e.target.value })}
                className="w-full bg-[#17171c] border border-[#26262e] focus:border-[#f4f4f6] rounded-xl px-3.5 py-2.5 text-[#f4f4f6] focus:outline-none"
              />
            </div>
          </section>

          {/* Expandable Raw OCR Text */}
          {review.draft.rawText && (
            <section className="bg-[#0f0f12] border border-[#26262e] rounded-2xl overflow-hidden">
              <button
                type="button"
                onClick={() => setShowRawText((v) => !v)}
                className="w-full min-h-[48px] px-4 py-3 flex items-center justify-between text-sm font-medium text-[#a1a1af] hover:text-[#f4f4f6] cursor-pointer"
              >
                <span>Ham OCR Metnini Göster</span>
                {showRawText ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
              </button>
              {showRawText && (
                <pre className="mx-4 mb-4 p-3 rounded-xl bg-black border border-[#26262e] text-xs font-mono text-[#a1a1af] whitespace-pre-wrap break-words max-h-60 overflow-y-auto">
                  {review.draft.rawText}
                </pre>
              )}
            </section>
          )}

          <button
            type="button"
            onClick={handleConfirmSave}
            className={`w-full min-h-[52px] rounded-2xl font-semibold text-base inline-flex items-center justify-center gap-2 transition-colors cursor-pointer ${
              review.applyAction === 'UPDATE_EXISTING'
                ? 'bg-[#22c55e] hover:bg-[#1fb355] text-black'
                : 'bg-[#f4f4f6] hover:bg-white text-black'
            }`}
          >
            <CheckCircle2 className="w-5 h-5" />
            <span>
              {review.applyAction === 'UPDATE_EXISTING'
                ? 'Mevcut Aboneliği Güncelle'
                : 'Yeni Abonelik Olarak Kaydet'}
            </span>
          </button>
        </div>
      )}

      {/* Paste Receipt Text Modal */}
      {showPasteModal && (
        <div
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-sm flex items-end sm:items-center justify-center p-4 pb-[calc(1rem+env(safe-area-inset-bottom))]"
          onClick={() => setShowPasteModal(false)}
        >
          <div
            className="w-full max-w-md bg-[#0f0f12] border border-[#26262e] rounded-3xl p-5 space-y-4"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="font-display text-lg font-semibold text-[#f4f4f6]">
                Fatura / SMS Metnini Yapıştır
              </h3>
              <button
                type="button"
                onClick={() => setShowPasteModal(false)}
                aria-label="Kapat"
                className="w-10 h-10 -mr-2 rounded-xl flex items-center justify-center text-[#a1a1af] hover:text-[#f4f4f6] cursor-pointer"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <textarea
              rows={6}
              value={pastedText}
              onChange={(e) => setPastedText(e.target.value)}
              placeholder="Örn: Netflix Ödeme Tarihi: 21.12.2026 Toplam: 189,99 TL"
              className="w-full bg-[#17171c] border border-[#26262e] focus:border-[#f4f4f6] rounded-xl px-3.5 py-2.5 text-[#f4f4f6] placeholder:text-[#787886] focus:outline-none"
              autoFocus
            />
            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowPasteModal(false)}
                className="min-h-[44px] px-4 rounded-xl text-sm font-medium text-[#a1a1af] cursor-pointer"
              >
                İptal
              </button>
              <button
                type="button"
                onClick={handleAnalyzePastedText}
                className="min-h-[44px] px-5 rounded-xl bg-[#22c55e] text-black text-sm font-semibold cursor-pointer"
              >
                Ayrıştır
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
