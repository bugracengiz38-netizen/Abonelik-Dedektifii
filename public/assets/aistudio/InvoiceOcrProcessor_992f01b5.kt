package com.example.domain.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Cihaz içi ML Kit Text Recognition (Latin / Türkçe karakter uyumlu) yöneticisi.
 * Yalnızca kullanıcının seçtiği/çektiği gerçek dosya URI'lerini işler.
 */
object InvoiceOcrProcessor {

  /**
   * Kamera çekimi için FileProvider tabanlı geçici JPEG URI'si üretir.
   */
  fun createTempCameraImageUri(context: Context): Uri {
    val dir = File(context.cacheDir, "invoice_scans").apply { mkdirs() }
    val imageFile = File(dir, "invoice_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      imageFile,
    )
  }

  /**
   * Seçilen görsel URI'sinden bellek dostu, doğru yönlendirilmiş bir önizleme/OCR Bitmap'i üretir.
   */
  suspend fun decodeImagePreviewBitmap(
    context: Context,
    uri: Uri,
    maxDimension: Int = 1600,
  ): Result<Bitmap> = withContext(Dispatchers.IO) {
    try {
      val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
          decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
          val w = info.size.width
          val h = info.size.height
          val largest = max(w, h)
          if (largest > maxDimension) {
            val scale = maxDimension.toFloat() / largest.toFloat()
            decoder.setTargetSize(
              (w * scale).toInt().coerceAtLeast(1),
              (h * scale).toInt().coerceAtLeast(1),
            )
          }
        }
      } else {
        decodeLegacySampledBitmap(context, uri, maxDimension)
          ?: return@withContext Result.failure(Exception("Görsel dosyası okunamadı."))
      }
      Result.success(bitmap)
    } catch (e: IOException) {
      Result.failure(Exception("Görsel dosyası açılamadı.", e))
    } catch (e: Exception) {
      Result.failure(Exception("Görsel çözümlenemedi.", e))
    }
  }

  private fun decodeLegacySampledBitmap(
    context: Context,
    uri: Uri,
    maxDimension: Int,
  ): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, bounds)
    }
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
      sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return context.contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, opts)
    }
  }

  /**
   * Seçilen PDF dosyasının ilk sayfasını PdfRenderer ile Bitmap'e dönüştürür.
   */
  suspend fun renderPdfFirstPageBitmap(
    context: Context,
    uri: Uri,
  ): Result<Bitmap> = withContext(Dispatchers.IO) {
    try {
      val pfd = context.contentResolver.openFileDescriptor(uri, "r")
        ?: return@withContext Result.failure(Exception("PDF dosyası açılamadı."))

      pfd.use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
          if (renderer.pageCount == 0) {
            return@withContext Result.failure(Exception("PDF dosyası boş."))
          }
          renderer.openPage(0).use { page ->
            val scale = 2
            val width = (page.width * scale).coerceIn(600, 2200)
            val height = (page.height * scale).coerceIn(800, 3000)
            val rendered = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            rendered.eraseColor(Color.WHITE)
            page.render(rendered, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            Result.success(rendered)
          }
        }
      }
    } catch (e: Exception) {
      Result.failure(Exception("PDF okunurken bir sorun oluştu.", e))
    }
  }

  /**
   * Verilen Bitmap üzerinde cihaz içi ML Kit Text Recognition çalıştırır.
   */
  suspend fun recognizeBitmap(bitmap: Bitmap): Result<String> = withContext(Dispatchers.IO) {
    try {
      val image = InputImage.fromBitmap(bitmap, 0)
      val text = recognizeInputImage(image)
      Result.success(text)
    } catch (e: Exception) {
      Result.failure(Exception("OCR taraması başarısız oldu.", e))
    }
  }

  private suspend fun recognizeInputImage(image: InputImage): String =
    suspendCancellableCoroutine { continuation ->
      val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
      recognizer.process(image)
        .addOnSuccessListener { visionText ->
          recognizer.close()
          if (continuation.isActive) {
            continuation.resume(visionText.text.orEmpty())
          }
        }
        .addOnFailureListener {
          recognizer.close()
          if (continuation.isActive) {
            continuation.resume("")
          }
        }
      continuation.invokeOnCancellation {
        runCatching { recognizer.close() }
      }
    }

  /**
   * Kullanıcının seçtiği hedef URI'ye gerçek, okunabilir bir test faturası PDF'i kaydeder.
   * Formu doldurmaz; yalnızca dosya indirir.
   */
  suspend fun writeSampleInvoicePdfToUri(
    context: Context,
    targetUri: Uri,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    val pdfDocument = PdfDocument()
    try {
      val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
      val page = pdfDocument.startPage(pageInfo)
      drawSampleInvoiceContent(page.canvas)
      pdfDocument.finishPage(page)

      val out = context.contentResolver.openOutputStream(targetUri)
        ?: return@withContext Result.failure(Exception("Hedef dosya oluşturulamadı."))
      out.use { stream ->
        pdfDocument.writeTo(stream)
      }
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(Exception("Örnek PDF kaydedilemedi.", e))
    } finally {
      pdfDocument.close()
    }
  }

  /**
   * Kullanıcının seçtiği hedef URI'ye gerçek, okunabilir bir test faturası PNG görseli kaydeder.
   * Formu doldurmaz; yalnızca dosya indirir.
   */
  suspend fun writeSampleInvoicePngToUri(
    context: Context,
    targetUri: Uri,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    val bitmap = Bitmap.createBitmap(892, 1263, Bitmap.Config.ARGB_8888)
    try {
      val canvas = Canvas(bitmap)
      canvas.scale(892f / 595f, 1263f / 842f)
      drawSampleInvoiceContent(canvas)

      val out = context.contentResolver.openOutputStream(targetUri)
        ?: return@withContext Result.failure(Exception("Hedef dosya oluşturulamadı."))
      out.use { stream ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
      }
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(Exception("Örnek PNG kaydedilemedi.", e))
    } finally {
      bitmap.recycle()
    }
  }

  private fun drawSampleInvoiceContent(canvas: Canvas) {
    canvas.drawColor(Color.WHITE)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.BLACK
      textSize = 26f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(30, 30, 30)
      textSize = 20f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    val totalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.BLACK
      textSize = 24f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val linePaint = Paint().apply {
      color = Color.LTGRAY
      strokeWidth = 2f
    }

    var y = 96f
    canvas.drawText("NETFLIX INTERNATIONAL B.V.", 48f, y, titlePaint)
    y += 42f
    canvas.drawText("Abonelik Faturasi (Ornek)", 48f, y, bodyPaint)
    y += 28f
    canvas.drawLine(48f, y, 547f, y, linePaint)

    y += 56f
    canvas.drawText("Fatura Tarihi: 15.12.2026", 48f, y, bodyPaint)
    y += 42f
    canvas.drawText("Plan: Standart Aylik Plan", 48f, y, bodyPaint)
    y += 42f
    canvas.drawText("Fatura No: NF-2026-1215", 48f, y, bodyPaint)

    y += 48f
    canvas.drawLine(48f, y, 547f, y, linePaint)

    y += 54f
    canvas.drawText("Ara Toplam: 249,92 TL", 48f, y, bodyPaint)
    y += 40f
    canvas.drawText("KDV %20: 49,98 TL", 48f, y, bodyPaint)
    y += 32f
    canvas.drawLine(48f, y, 547f, y, linePaint)

    y += 52f
    canvas.drawText("Genel Toplam: 299,90 TL", 48f, y, totalPaint)
  }
}
