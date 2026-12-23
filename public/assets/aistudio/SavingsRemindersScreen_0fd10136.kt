package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.SubscriptionStatus
import com.example.domain.BillingCalculator
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.OledCard
import com.example.ui.components.SectionHeader
import com.example.ui.state.MainUiState
import com.example.ui.theme.OledBlack
import com.example.ui.theme.PausedAmber
import com.example.ui.theme.PausedAmberContainer
import com.example.ui.theme.SavingsGreen
import com.example.ui.theme.SavingsGreenContainer
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.worker.NotificationHelper
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SavingsRemindersScreen(
  state: MainUiState.Success,
  onToggleReminders: (Boolean) -> Unit,
  onSelectDaysBefore: (Int) -> Unit,
  onRunCheckNow: () -> Unit,
  onToggleSavingsFlag: (Long, Boolean) -> Unit,
  onSubscriptionClick: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var hasPermission by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
  var permissionDeniedOnce by remember { mutableStateOf(false) }

  // Kullanıcı Ayarlar'dan döndüğünde izin durumunu yenile
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        hasPermission = NotificationHelper.hasNotificationPermission(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasPermission = granted
    if (!granted) {
      permissionDeniedOnce = true
    }
  }

  val activeSubs = remember(state.allSubscriptions) {
    state.allSubscriptions.filter { it.status == SubscriptionStatus.ACTIVE }
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .background(OledBlack),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 640.dp),
      ) {
        Text(
          text = "Hatırlatıcı & Tasarruf",
          style = MaterialTheme.typography.headlineMedium,
          color = TextPrimary,
        )
        Text(
          text = "Yenileme bildirimlerini ve gereksiz harcama adaylarını yönet.",
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
        )
      }
    }

    // Tahmini Tasarruf Kartı
    item {
      OledCard(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 640.dp),
        containerColor = if (state.savingsByCurrency.isNotEmpty()) SavingsGreenContainer else SurfaceLevel1,
        borderColor = if (state.savingsByCurrency.isNotEmpty()) SavingsGreen.copy(alpha = 0.35f) else SubtleBorder,
        contentPadding = PaddingValues(20.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Savings,
            contentDescription = null,
            tint = SavingsGreen,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = "Tahmini Tasarruf Potansiyeli",
            style = MaterialTheme.typography.labelLarge,
            color = SavingsGreen,
          )
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (state.savingsByCurrency.isEmpty()) {
          Text(
            text = "0,00 ₺",
            style = MaterialTheme.typography.displayMedium,
            color = TextPrimary,
            modifier = Modifier.testTag("savings_total_amount"),
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Aşağıdaki listeden kullanmadığın veya çakışan abonelikleri işaretle.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        } else {
          state.savingsByCurrency.forEachIndexed { index, saving ->
            if (index > 0) Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Bottom,
            ) {
              Column {
                Text(
                  text = CurrencyFormatter.formatMinor(saving.monthlyTotalMinor, saving.currency, true),
                  style = MaterialTheme.typography.displayMedium,
                  color = TextPrimary,
                )
                Text(
                  text = "Aylık (${saving.activeCount} abonelik)",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = CurrencyFormatter.formatMinor(saving.yearlyTotalMinor, saving.currency, true),
                  style = MaterialTheme.typography.titleLarge,
                  color = SavingsGreen,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "Yıllık tasarruf",
                  style = MaterialTheme.typography.labelSmall,
                  color = SavingsGreen,
                )
              }
            }
          }
        }
      }
    }

    // Android 13+ Bildirim İzni Uyarısı (çökmeden sade uyarı)
    if (!hasPermission) {
      item {
        OledCard(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .testTag("notification_permission_banner"),
          containerColor = PausedAmberContainer,
          borderColor = PausedAmber.copy(alpha = 0.4f),
        ) {
          Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.NotificationsOff,
              contentDescription = null,
              tint = PausedAmber,
              modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.permission_warning_title),
                style = MaterialTheme.typography.titleSmall,
                color = PausedAmber,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.permission_warning_body),
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
              )
              Spacer(modifier = Modifier.height(10.dp))
              Button(
                onClick = {
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionDeniedOnce) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  } else {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                      putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                      data = Uri.fromParts("package", context.packageName, null)
                    }
                    runCatching { context.startActivity(intent) }
                  }
                },
                colors = ButtonDefaults.buttonColors(
                  containerColor = PausedAmber,
                  contentColor = OledBlack,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .height(48.dp)
                  .testTag("request_notification_permission_button"),
              ) {
                Text(
                  text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionDeniedOnce) {
                    stringResource(R.string.permission_grant_action)
                  } else {
                    stringResource(R.string.permission_settings_action)
                  },
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }
      }
    }

    // Hatırlatıcı Ayarları Kartı (WorkManager)
    item {
      OledCard(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 640.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Rounded.NotificationsActive,
              contentDescription = null,
              tint = if (state.reminderSettings.enabled) SavingsGreen else TextTertiary,
            )
            Column {
              Text(
                text = "Günlük Yenileme Bildirimi",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
              )
              Text(
                text = "Arka planda günde 1 kez kontrol edilir",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
            }
          }
          Switch(
            checked = state.reminderSettings.enabled,
            onCheckedChange = onToggleReminders,
            colors = SwitchDefaults.colors(
              checkedThumbColor = OledBlack,
              checkedTrackColor = SavingsGreen,
              uncheckedThumbColor = TextSecondary,
              uncheckedTrackColor = SurfaceLevel2,
            ),
            modifier = Modifier.testTag("reminders_enabled_switch"),
          )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = "Kaç gün önce hatırlatılsın?",
          style = MaterialTheme.typography.labelMedium,
          color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(1, 2, 3).forEach { days ->
            val selected = state.reminderSettings.daysBefore == days
            Surface(
              onClick = { onSelectDaysBefore(days) },
              shape = RoundedCornerShape(12.dp),
              color = if (selected) TextPrimary else SurfaceLevel2,
              border = BorderStroke(1.dp, if (selected) TextPrimary else SubtleBorder),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("reminder_days_$days"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = "$days gün önce",
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) OledBlack else TextSecondary,
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val lastCheckText = remember(state.reminderSettings.lastCheckEpochMillis) {
            if (state.reminderSettings.lastCheckEpochMillis <= 0L) {
              "Son kontrol: Bekleniyor"
            } else {
              val fmt = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.forLanguageTag("tr-TR"))
              val dt = Instant.ofEpochMilli(state.reminderSettings.lastCheckEpochMillis)
                .atZone(ZoneId.systemDefault())
              "Son kontrol: ${dt.format(fmt)}"
            }
          }
          Text(
            text = lastCheckText,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
          )
          OutlinedButton(
            onClick = onRunCheckNow,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, SubtleBorder),
            modifier = Modifier
              .height(48.dp)
              .testTag("run_check_now_button"),
          ) {
            Text("Şimdi Kontrol Et", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    // Çakışan Kategoriler Uyarısı
    if (state.overlappingCategories.isNotEmpty()) {
      item {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SectionHeader(title = "Çakışan Kategoriler")
          state.overlappingCategories.forEach { (category, list) ->
            OledCard(
              modifier = Modifier.fillMaxWidth(),
              containerColor = SurfaceLevel1,
              borderColor = PausedAmber.copy(alpha = 0.35f),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Layers,
                  contentDescription = null,
                  tint = PausedAmber,
                  modifier = Modifier.size(20.dp),
                )
                Column {
                  Text(
                    text = "$category (${list.size} aktif abonelik)",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                  )
                  Text(
                    text = list.joinToString(", ") { it.name },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Kullanılmayan / Tasarruf Adayı Seçim Listesi
    item {
      SectionHeader(
        title = "Kullanılmayanları İşaretle",
        trailingText = "${activeSubs.count { it.isFlaggedForSavings }} seçili",
        modifier = Modifier.widthIn(max = 640.dp),
      )
    }

    if (activeSubs.isEmpty()) {
      item {
        EmptyStatePanel(
          icon = Icons.Rounded.Savings,
          title = "Aktif abonelik yok",
          subtitle = "Aktif abonelik eklediğinde kullanmadıklarını işaretleyerek yıllık tasarruf hesabını görebilirsin.",
          modifier = Modifier.widthIn(max = 640.dp),
        )
      }
    } else {
      items(activeSubs, key = { it.id }) { sub ->
        val monthlyEq = BillingCalculator.monthlyEquivalentMinor(sub.amount, sub.billingCycle)
        val isOverlapping = state.overlappingCategories.containsKey(sub.category)
        OledCard(
          onClick = { onSubscriptionClick(sub.id) },
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .testTag("savings_item_${sub.id}"),
          containerColor = if (sub.isFlaggedForSavings) SavingsGreenContainer.copy(alpha = 0.6f) else SurfaceLevel1,
          borderColor = if (sub.isFlaggedForSavings) SavingsGreen.copy(alpha = 0.45f) else SubtleBorder,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(
              checked = sub.isFlaggedForSavings,
              onCheckedChange = { checked -> onToggleSavingsFlag(sub.id, checked) },
              colors = CheckboxDefaults.colors(
                checkedColor = SavingsGreen,
                checkmarkColor = OledBlack,
                uncheckedColor = TextSecondary,
              ),
              modifier = Modifier.testTag("savings_checkbox_${sub.id}"),
            )
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = sub.name,
                  style = MaterialTheme.typography.titleMedium,
                  color = TextPrimary,
                )
                if (isOverlapping) {
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(6.dp))
                      .background(PausedAmberContainer)
                      .padding(horizontal = 6.dp, vertical = 2.dp),
                  ) {
                    Text("Çakışma", style = MaterialTheme.typography.labelSmall, color = PausedAmber)
                  }
                }
              }
              Text(
                text = sub.category,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
            }
            Column(
              horizontalAlignment = Alignment.End,
              modifier = Modifier.padding(end = 8.dp),
            ) {
              Text(
                text = CurrencyFormatter.formatMinor(monthlyEq, sub.currency, true),
                style = MaterialTheme.typography.titleSmall,
                color = if (sub.isFlaggedForSavings) SavingsGreen else TextPrimary,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "/ay",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
              )
            }
          }
        }
      }
    }
  }
}
