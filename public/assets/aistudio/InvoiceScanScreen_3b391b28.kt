package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.BillingCycle
import com.example.data.model.SubscriptionCategories
import com.example.data.model.SupportedCurrency
import com.example.domain.BillingCalculator
import com.example.domain.CurrencyFormatter
import com.example.domain.ocr.InvoiceOcrProcessor
import com.example.domain.ocr.InvoiceParser
import com.example.ui.components.OledCard
import com.example.ui.components.PriceDeltaBadge
import com.example.ui.components.SectionHeader
import com.example.ui.state.ApplyInvoiceAction
import com.example.ui.state.InvoiceReviewForm
import com.example.ui.state.InvoiceScanUiState
import com.example.ui.theme.HikeCoral
import com.example.ui.theme.HikeCoralContainer
import com.example.ui.theme.OledBlack
import com.example.ui.theme.PausedAmber
import com.example.ui.theme.PausedAmberContainer
import com.example.ui.theme.SavingsGreen
import com.example.ui.theme.SavingsGreenContainer
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2
import com.example.ui.theme.SurfaceLevel3
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

@Composable
fun InvoiceScanScreen(
  uiState: InvoiceScanUiState,
  onScanImage: (Uri, String) -> Unit,
  onScanPdf: (Uri) -> Unit,
  onSaveSamplePdf: (Uri) -> Unit,
  onSaveSamplePng: (Uri) -> Unit,
  onScanRawText: (String) -> Unit,
  onOpenManualFallback: () -> Unit,
  onResetScan: () -> Unit,
  onServiceNameChange: (String) -> Unit,
  onCategoryChange: (String) -> Unit,
  onAmountChange: (String) -> Unit,
  onCurrencyChange: (String) -> Unit,
  onBillingDateChange: (LocalDate) -> Unit,
  onBillingCycleChange: (BillingCycle) -> Unit,
  onNoteChange: (String) -> Unit,
  onApplyActionChange: (ApplyInvoiceAction) -> Unit,
  onConfirmSave: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var showCameraDeniedBanner by remember { mutableStateOf(false) }
  var showPasteDialog by remember { mutableStateOf(false) }

  // 1) Galeri seçici: Zero-permission Android Photo Picker
  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      showCameraDeniedBanner = false
      onScanImage(uri, "Görsel")
    }
  }

  // 2) PDF seçici: Zero-permission SAF
  val pdfPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      showCameraDeniedBanner = false
      onScanPdf(uri)
    }
  }

  // 2b) Test için cihaza gerçek örnek dosya kaydetme (formu doldurmaz)
  val saveSamplePdfLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/pdf"),
  ) { uri ->
    if (uri != null) {
      onSaveSamplePdf(uri)
    }
  }
  val saveSamplePngLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("image/png"),
  ) { uri ->
    if (uri != null) {
      onSaveSamplePng(uri)
    }
  }

  // 3) Kamera çekimi
  val cameraLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture(),
  ) { success ->
    val uri = pendingCameraUri
    if (success && uri != null) {
      onScanImage(uri, "Kamera fotoğrafı")
    }
  }

  // 4) Kamera runtime izni
  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      showCameraDeniedBanner = false
      val uri = InvoiceOcrProcessor.createTempCameraImageUri(context)
      pendingCameraUri = uri
      cameraLauncher.launch(uri)
    } else {
      showCameraDeniedBanner = true
    }
  }

  fun launchCameraSafely() {
    val granted = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED
    if (granted) {
      val uri = InvoiceOcrProcessor.createTempCameraImageUri(context)
      pendingCameraUri = uri
      cameraLauncher.launch(uri)
    } else {
      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .background(OledBlack),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Başlık
    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 640.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.scan_screen_title),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
          )
          Text(
            text = "Cihaz içi OCR • Veriler telefonundan çıkmaz",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
        if (uiState is InvoiceScanUiState.Review) {
          OutlinedButton(
            onClick = onResetScan,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
              .height(48.dp)
              .testTag("scan_reset_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = "Yeni tarama",
              tint = TextPrimary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }

    // Kamera izni reddedildi uyarısı
    if (showCameraDeniedBanner) {
      item {
        OledCard(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .testTag("camera_denied_banner"),
          containerColor = PausedAmberContainer,
          borderColor = PausedAmber.copy(alpha = 0.4f),
        ) {
          Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = PausedAmber)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.scan_camera_denied_title),
                style = MaterialTheme.typography.titleSmall,
                color = PausedAmber,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.scan_camera_denied_body),
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
              )
              Spacer(modifier = Modifier.height(8.dp))
              TextButton(
                onClick = {
                  val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                  }
                  runCatching { context.startActivity(intent) }
                },
                modifier = Modifier.testTag("open_app_settings_camera"),
              ) {
                Text(stringResource(R.string.permission_settings_action), color = PausedAmber)
              }
            }
          }
        }
      }
    }

    when (uiState) {
      is InvoiceScanUiState.Idle -> {
        item {
          ScanSourcePickerSection(
            onPickGallery = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            onOpenCamera = ::launchCameraSafely,
            onPickPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
            onDownloadSamplePdf = { saveSamplePdfLauncher.launch("ornek_fatura.pdf") },
            onDownloadSamplePng = { saveSamplePngLauncher.launch("ornek_fatura.png") },
            onOpenPasteText = { showPasteDialog = true },
            onManualFallback = onOpenManualFallback,
            modifier = Modifier.widthIn(max = 640.dp),
          )
        }
      }

      is InvoiceScanUiState.Scanning -> {
        item {
          OledCard(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 640.dp)
              .testTag("scan_loading_card"),
            contentPadding = PaddingValues(20.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              if (uiState.previewBitmap != null) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(OledBlack),
                  contentAlignment = Alignment.Center,
                ) {
                  Image(
                    bitmap = uiState.previewBitmap.asImageBitmap(),
                    contentDescription = "Seçilen belge önizlemesi",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                      .fillMaxSize()
                      .testTag("scan_preview_image"),
                  )
                }
                Spacer(modifier = Modifier.height(16.dp))
              }
              CircularProgressIndicator(
                color = SavingsGreen,
                strokeWidth = 3.dp,
                modifier = Modifier.size(40.dp),
              )
              Spacer(modifier = Modifier.height(14.dp))
              Text(
                text = stringResource(R.string.scan_loading_title),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = uiState.phaseLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
              )
            }
          }
        }
      }

      is InvoiceScanUiState.Error -> {
        item {
          OledCard(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 640.dp),
            containerColor = HikeCoralContainer,
            borderColor = HikeCoral.copy(alpha = 0.4f),
          ) {
            Text(uiState.message, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(10.dp))
            Button(
              onClick = onOpenManualFallback,
              colors = ButtonDefaults.buttonColors(containerColor = TextPrimary, contentColor = OledBlack),
              modifier = Modifier.height(48.dp),
            ) {
              Text("Manuel Düzenle")
            }
          }
        }
      }

      is InvoiceScanUiState.Review -> {
        item {
          InvoiceReviewSection(
            form = uiState.form,
            onServiceNameChange = onServiceNameChange,
            onCategoryChange = onCategoryChange,
            onAmountChange = onAmountChange,
            onCurrencyChange = onCurrencyChange,
            onBillingDateChange = onBillingDateChange,
            onBillingCycleChange = onBillingCycleChange,
            onNoteChange = onNoteChange,
            onApplyActionChange = onApplyActionChange,
            onConfirmSave = onConfirmSave,
            modifier = Modifier.widthIn(max = 640.dp),
          )
        }
      }
    }
  }

  if (showPasteDialog) {
    PasteReceiptTextDialog(
      onDismiss = { showPasteDialog = false },
      onAnalyze = { text ->
        showPasteDialog = false
        onScanRawText(text)
      },
    )
  }
}

@Composable
private fun ScanSourcePickerSection(
  onPickGallery: () -> Unit,
  onOpenCamera: () -> Unit,
  onPickPdf: () -> Unit,
  onDownloadSamplePdf: () -> Unit,
  onDownloadSamplePng: () -> Unit,
  onOpenPasteText: () -> Unit,
  onManualFallback: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    OledCard(
      modifier = Modifier.fillMaxWidth(),
      contentPadding = PaddingValues(22.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(SavingsGreenContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.DocumentScanner,
            contentDescription = null,
            tint = SavingsGreen,
            modifier = Modifier.size(32.dp),
          )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = "Fatura veya Dekont Yükle",
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Servis adı, tutar, para birimi ve yenileme tarihini otomatik çıkarıp onayına sunalım.",
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = onPickGallery,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = TextPrimary,
              contentColor = OledBlack,
            ),
            modifier = Modifier
              .weight(1f)
              .height(52.dp)
              .testTag("scan_pick_gallery_button"),
          ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.scan_pick_gallery), fontWeight = FontWeight.SemiBold)
          }

          OutlinedButton(
            onClick = onOpenCamera,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
              .weight(1f)
              .height(52.dp)
              .testTag("scan_open_camera_button"),
          ) {
            Icon(
              Icons.Rounded.CameraAlt,
              contentDescription = null,
              tint = TextPrimary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.scan_open_camera), color = TextPrimary)
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onPickPdf,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("scan_pick_pdf_button"),
          ) {
            Icon(
              Icons.Rounded.PictureAsPdf,
              contentDescription = null,
              tint = TextSecondary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.scan_pick_pdf), color = TextPrimary)
          }

          OutlinedButton(
            onClick = onOpenPasteText,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("scan_paste_text_button"),
          ) {
            Icon(
              Icons.Rounded.ContentPaste,
              contentDescription = null,
              tint = TextSecondary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.scan_paste_text), color = TextPrimary)
          }
        }
      }
    }

    // Sadece test kolaylığı: gerçek dosya indirir, formu doldurmaz
    OledCard(
      modifier = Modifier.fillMaxWidth(),
      contentPadding = PaddingValues(14.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Test dosyası indir",
          style = MaterialTheme.typography.titleSmall,
          color = TextPrimary,
        )
        Text(
          text = "Formu doldurmaz; yalnızca cihaza gerçek örnek PDF/PNG dosyası kaydeder.",
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onDownloadSamplePdf,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("download_sample_pdf_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Download,
              contentDescription = null,
              tint = TextSecondary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.scan_download_sample_pdf),
              style = MaterialTheme.typography.labelMedium,
              color = TextPrimary,
            )
          }
          OutlinedButton(
            onClick = onDownloadSamplePng,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("download_sample_png_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Download,
              contentDescription = null,
              tint = TextSecondary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.scan_download_sample_png),
              style = MaterialTheme.typography.labelMedium,
              color = TextPrimary,
            )
          }
        }
      }
    }

    OledCard(
      onClick = onManualFallback,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("scan_manual_fallback_card"),
      contentPadding = PaddingValues(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(Icons.Rounded.EditNote, contentDescription = null, tint = TextSecondary)
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Okunaklı bir görselin yok mu?",
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
          )
          Text(
            text = "Doğrudan manuel form ile abonelik gir.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InvoiceReviewSection(
  form: InvoiceReviewForm,
  onServiceNameChange: (String) -> Unit,
  onCategoryChange: (String) -> Unit,
  onAmountChange: (String) -> Unit,
  onCurrencyChange: (String) -> Unit,
  onBillingDateChange: (LocalDate) -> Unit,
  onBillingCycleChange: (BillingCycle) -> Unit,
  onNoteChange: (String) -> Unit,
  onApplyActionChange: (ApplyInvoiceAction) -> Unit,
  onConfirmSave: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var categoryExpanded by remember { mutableStateOf(false) }
  var showRawText by remember { mutableStateOf(false) }
  var showDatePicker by remember { mutableStateOf(false) }

  val confidencePct = (form.draft.overallConfidence * 100f).roundToInt()
  val (confBg, confFg) = when {
    confidencePct >= 75 -> SavingsGreenContainer to SavingsGreen
    confidencePct >= 45 -> PausedAmberContainer to PausedAmber
    else -> HikeCoralContainer to HikeCoral
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Seçilen gerçek belgenin önizlemesi
    if (form.previewBitmap != null) {
      OledCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(10.dp),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(OledBlack),
          contentAlignment = Alignment.Center,
        ) {
          Image(
            bitmap = form.previewBitmap.asImageBitmap(),
            contentDescription = "Taranan fatura önizlemesi",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxSize()
              .testTag("review_preview_image"),
          )
        }
      }
    }

    // Güven Skoru & Uyarı Kartı
    OledCard(
      modifier = Modifier.fillMaxWidth(),
      containerColor = SurfaceLevel1,
      borderColor = if (form.draft.isBlankOcr) PausedAmber.copy(alpha = 0.45f) else SubtleBorder,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Ayrıştırma Güveni",
          style = MaterialTheme.typography.titleSmall,
          color = TextPrimary,
        )
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(confBg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
          Text(
            text = "%$confidencePct",
            style = MaterialTheme.typography.labelLarge,
            color = confFg,
          )
        }
      }

      if (form.draft.isBlankOcr) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = stringResource(R.string.scan_empty_ocr_warning),
          style = MaterialTheme.typography.bodySmall,
          color = PausedAmber,
        )
      } else if (form.draft.warnings.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = form.draft.warnings.joinToString(" • "),
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
        )
      }
    }

    // Eşleşen Mevcut Abonelik Karar Kartı
    val match = form.matchedSubscription
    if (match != null) {
      val existing = match.subscription
      val parsedMinor = InvoiceParser.parseNormalizedAmountMinor(form.amountInput)
      val delta = if (parsedMinor != null && existing.currency.equals(form.currency, ignoreCase = true)) {
        BillingCalculator.calculatePriceDelta(existing.amount, parsedMinor)
      } else {
        null
      }

      OledCard(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("invoice_match_card"),
        containerColor = SurfaceLevel2,
        borderColor = SavingsGreen.copy(alpha = 0.4f),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Rounded.Link, contentDescription = null, tint = SavingsGreen, modifier = Modifier.size(18.dp))
          Text(
            text = "Mevcut Abonelik Eşleşti: ${existing.name}",
            style = MaterialTheme.typography.titleSmall,
            color = SavingsGreen,
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Mevcut tutar: ${CurrencyFormatter.formatMinor(existing.amount, existing.currency, true)}",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
          if (delta != null && delta.diffMinor != 0L) {
            PriceDeltaBadge(delta = delta, currencyCode = existing.currency)
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val updateSelected = form.applyAction == ApplyInvoiceAction.UPDATE_EXISTING
          Surface(
            onClick = { onApplyActionChange(ApplyInvoiceAction.UPDATE_EXISTING) },
            shape = RoundedCornerShape(12.dp),
            color = if (updateSelected) SavingsGreenContainer else SurfaceLevel1,
            border = BorderStroke(1.dp, if (updateSelected) SavingsGreen else SubtleBorder),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("action_update_existing"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = "Güncelle",
                style = MaterialTheme.typography.labelLarge,
                color = if (updateSelected) SavingsGreen else TextSecondary,
              )
            }
          }
          Surface(
            onClick = { onApplyActionChange(ApplyInvoiceAction.CREATE_NEW) },
            shape = RoundedCornerShape(12.dp),
            color = if (!updateSelected) TextPrimary else SurfaceLevel1,
            border = BorderStroke(1.dp, if (!updateSelected) TextPrimary else SubtleBorder),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("action_create_new"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = "Yeni Ekle",
                style = MaterialTheme.typography.labelLarge,
                color = if (!updateSelected) OledBlack else TextSecondary,
              )
            }
          }
        }
      }
    }

    // Düzenlenebilir Onay Formu (düşük güvenli alanlar sarı vurgulu)
    OledCard(modifier = Modifier.fillMaxWidth()) {
      SectionHeader(title = "Okunan Bilgileri Onayla")
      Spacer(modifier = Modifier.height(12.dp))

      OutlinedTextField(
        value = form.serviceName,
        onValueChange = onServiceNameChange,
        label = { Text("Servis Adı") },
        isError = form.serviceNameError != null,
        supportingText = {
          when {
            form.serviceNameError != null -> Text(form.serviceNameError, color = HikeCoral)
            form.serviceNameLowConfidence -> Text(stringResource(R.string.scan_low_confidence_hint), color = PausedAmber)
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = reviewFieldColors(isLowConfidence = form.serviceNameLowConfidence),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("review_service_name_input"),
      )

      Spacer(modifier = Modifier.height(10.dp))

      if (form.applyAction == ApplyInvoiceAction.CREATE_NEW) {
        ExposedDropdownMenuBox(
          expanded = categoryExpanded,
          onExpandedChange = { categoryExpanded = it },
        ) {
          OutlinedTextField(
            value = form.category,
            onValueChange = {},
            readOnly = true,
            label = { Text("Kategori") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
            shape = RoundedCornerShape(12.dp),
            colors = reviewFieldColors(isLowConfidence = false),
            modifier = Modifier
              .menuAnchor(MenuAnchorType.PrimaryNotEditable)
              .fillMaxWidth(),
          )
          ExposedDropdownMenu(
            expanded = categoryExpanded,
            onDismissRequest = { categoryExpanded = false },
            containerColor = SurfaceLevel2,
          ) {
            SubscriptionCategories.all.forEach { cat ->
              DropdownMenuItem(
                text = { Text(cat, color = TextPrimary) },
                onClick = {
                  onCategoryChange(cat)
                  categoryExpanded = false
                },
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
      }

      OutlinedTextField(
        value = form.amountInput,
        onValueChange = onAmountChange,
        label = { Text("Tutar") },
        placeholder = { Text("1.299,90") },
        isError = form.amountError != null,
        supportingText = {
          when {
            form.amountError != null -> Text(form.amountError, color = HikeCoral)
            form.amountLowConfidence -> Text(stringResource(R.string.scan_low_confidence_hint), color = PausedAmber)
          }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = reviewFieldColors(isLowConfidence = form.amountLowConfidence),
        trailingIcon = {
          Text(
            text = SupportedCurrency.fromCode(form.currency).symbol,
            color = TextSecondary,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(end = 12.dp),
          )
        },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("review_amount_input"),
      )

      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SupportedCurrency.entries.forEach { curr ->
          val selected = form.currency.equals(curr.code, ignoreCase = true)
          FilterChip(
            selected = selected,
            onClick = { onCurrencyChange(curr.code) },
            label = { Text("${curr.symbol} ${curr.code}", style = MaterialTheme.typography.labelSmall) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = TextPrimary,
              selectedLabelColor = OledBlack,
              containerColor = SurfaceLevel2,
              labelColor = TextSecondary,
            ),
            border = FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = selected,
              borderColor = SubtleBorder,
              selectedBorderColor = TextPrimary,
            ),
            modifier = Modifier.weight(1f),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Fatura Tarihi Seçici
      Surface(
        onClick = { showDatePicker = true },
        shape = RoundedCornerShape(12.dp),
        color = SurfaceLevel2,
        border = BorderStroke(
          1.dp,
          if (form.billingDateLowConfidence) PausedAmber else SubtleBorder,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("review_date_button"),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "Fatura / Ödeme Tarihi",
              style = MaterialTheme.typography.labelSmall,
              color = if (form.billingDateLowConfidence) PausedAmber else TextSecondary,
            )
            Text(
              text = CurrencyFormatter.formatFullDate(form.billingDate),
              style = MaterialTheme.typography.bodyLarge,
              color = TextPrimary,
            )
          }
          Icon(
            imageVector = Icons.Rounded.Description,
            contentDescription = "Tarih değiştir",
            tint = if (form.billingDateLowConfidence) PausedAmber else TextSecondary,
          )
        }
      }
      if (form.billingDateLowConfidence) {
        Text(
          text = stringResource(R.string.scan_low_confidence_hint),
          style = MaterialTheme.typography.labelSmall,
          color = PausedAmber,
          modifier = Modifier.padding(start = 4.dp, top = 4.dp),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        BillingCycle.entries.forEach { cycle ->
          val selected = form.billingCycle == cycle
          Surface(
            onClick = { onBillingCycleChange(cycle) },
            shape = RoundedCornerShape(12.dp),
            color = if (selected) SavingsGreenContainer else SurfaceLevel2,
            border = BorderStroke(1.dp, if (selected) SavingsGreen else SubtleBorder),
            modifier = Modifier
              .weight(1f)
              .height(48.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = cycle.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) SavingsGreen else TextSecondary,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = form.note,
        onValueChange = onNoteChange,
        label = { Text("Not (İsteğe bağlı)") },
        minLines = 2,
        maxLines = 3,
        shape = RoundedCornerShape(12.dp),
        colors = reviewFieldColors(isLowConfidence = false),
        modifier = Modifier.fillMaxWidth(),
      )
    }

    // Açılır Ham OCR Metni Önizleme Alanı
    if (form.draft.rawText.isNotBlank()) {
      OledCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(0.dp),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { showRawText = !showRawText }
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("toggle_raw_ocr_button"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.scan_raw_text_title),
            style = MaterialTheme.typography.titleSmall,
            color = TextSecondary,
          )
          Icon(
            imageVector = if (showRawText) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = TextSecondary,
          )
        }
        AnimatedVisibility(visible = showRawText) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(OledBlack)
              .padding(12.dp),
          ) {
            Text(
              text = form.draft.rawText,
              style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
              color = TextSecondary,
            )
          }
        }
      }
    }

    // Ana Onay Butonu
    Button(
      onClick = onConfirmSave,
      enabled = !form.isSaving,
      shape = RoundedCornerShape(16.dp),
      colors = ButtonDefaults.buttonColors(
        containerColor = if (form.applyAction == ApplyInvoiceAction.UPDATE_EXISTING) SavingsGreen else TextPrimary,
        contentColor = OledBlack,
      ),
      modifier = Modifier
        .fillMaxWidth()
        .height(54.dp)
        .testTag("confirm_invoice_save_button"),
    ) {
      Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = if (form.applyAction == ApplyInvoiceAction.UPDATE_EXISTING) {
          stringResource(R.string.scan_action_confirm_update)
        } else {
          stringResource(R.string.scan_action_confirm_create)
        },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }
  }

  if (showDatePicker) {
    val initialMillis = remember(form.billingDate) {
      form.billingDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val datePickerState = androidx.compose.material3.rememberDatePickerState(
      initialSelectedDateMillis = initialMillis
    )
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      colors = DatePickerDefaults.colors(containerColor = SurfaceLevel1),
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
              onBillingDateChange(
                Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
              )
            }
            showDatePicker = false
          },
        ) {
          Text("Tamam", color = SavingsGreen)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) {
          Text(stringResource(R.string.action_cancel), color = TextSecondary)
        }
      },
    ) {
      DatePicker(
        state = datePickerState,
        colors = DatePickerDefaults.colors(
          containerColor = SurfaceLevel1,
          titleContentColor = TextPrimary,
          headlineContentColor = TextPrimary,
          weekdayContentColor = TextSecondary,
          dayContentColor = TextPrimary,
          selectedDayContainerColor = TextPrimary,
          selectedDayContentColor = OledBlack,
          todayDateBorderColor = SavingsGreen,
          todayContentColor = SavingsGreen,
        ),
      )
    }
  }
}

@Composable
private fun PasteReceiptTextDialog(
  onDismiss: () -> Unit,
  onAnalyze: (String) -> Unit,
) {
  var pasted by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceLevel1,
    title = { Text("Fatura / SMS Metnini Yapıştır", color = TextPrimary) },
    text = {
      OutlinedTextField(
        value = pasted,
        onValueChange = { pasted = it },
        placeholder = { Text("Örn: Netflix Ödeme Tarihi: 21.12.2026 Toplam: 189,99 TL") },
        minLines = 4,
        maxLines = 8,
        shape = RoundedCornerShape(12.dp),
        colors = reviewFieldColors(isLowConfidence = false),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("paste_receipt_text_field"),
      )
    },
    confirmButton = {
      TextButton(
        onClick = { onAnalyze(pasted) },
        modifier = Modifier.testTag("analyze_pasted_text_button"),
      ) {
        Text("Ayrıştır", color = SavingsGreen)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = TextSecondary)
      }
    },
  )
}

@Composable
private fun reviewFieldColors(isLowConfidence: Boolean) = OutlinedTextFieldDefaults.colors(
  focusedContainerColor = SurfaceLevel2,
  unfocusedContainerColor = SurfaceLevel2,
  focusedBorderColor = if (isLowConfidence) PausedAmber else TextPrimary,
  unfocusedBorderColor = if (isLowConfidence) PausedAmber.copy(alpha = 0.7f) else SubtleBorder,
  focusedLabelColor = if (isLowConfidence) PausedAmber else TextPrimary,
  unfocusedLabelColor = if (isLowConfidence) PausedAmber else TextSecondary,
  focusedTextColor = TextPrimary,
  unfocusedTextColor = TextPrimary,
  cursorColor = TextPrimary,
  errorBorderColor = HikeCoral,
  errorLabelColor = HikeCoral,
)
