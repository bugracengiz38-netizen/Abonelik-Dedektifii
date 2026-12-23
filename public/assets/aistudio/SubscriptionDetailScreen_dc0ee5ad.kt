package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PriceHistoryEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.model.SubscriptionStatus
import com.example.domain.BillingCalculator
import com.example.domain.CurrencyFormatter
import com.example.ui.components.CategoryBadge
import com.example.ui.components.DaysLeftBadge
import com.example.ui.components.OledCard
import com.example.ui.components.PriceDeltaBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.HikeCoral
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
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionDetailScreen(
  subscription: SubscriptionEntity,
  priceHistory: List<PriceHistoryEntity>,
  today: LocalDate,
  onBack: () -> Unit,
  onEdit: (SubscriptionEntity) -> Unit,
  onStatusChange: (SubscriptionStatus) -> Unit,
  onToggleSavingsFlag: (Boolean) -> Unit,
  onDeleteConfirm: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showDeleteDialog by remember { mutableStateOf(false) }
  val daysRemaining = BillingCalculator.daysUntilRenewal(subscription.nextBillingDate, today)
  val monthlyEq = BillingCalculator.monthlyEquivalentMinor(subscription.amount, subscription.billingCycle)
  val yearlyEq = BillingCalculator.yearlyEquivalentMinor(subscription.amount, subscription.billingCycle)

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = OledBlack,
    topBar = {
      CenterAlignedTopAppBar(
        title = {
          Text(
            text = subscription.name,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("detail_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
              tint = TextPrimary,
            )
          }
        },
        actions = {
          IconButton(
            onClick = { onEdit(subscription) },
            modifier = Modifier.testTag("detail_edit_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Edit,
              contentDescription = stringResource(R.string.action_edit),
              tint = TextPrimary,
            )
          }
          IconButton(
            onClick = { showDeleteDialog = true },
            modifier = Modifier.testTag("detail_delete_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = stringResource(R.string.action_delete),
              tint = HikeCoral,
            )
          }
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = OledBlack),
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Ana Özet Kartı
        item {
          OledCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CategoryBadge(category = subscription.category, size = 50.dp)
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                if (subscription.sourceType == com.example.data.model.SubscriptionSourceType.INVOICE_OCR) {
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SurfaceLevel2,
                    border = BorderStroke(1.dp, SubtleBorder),
                  ) {
                    Text(
                      text = "OCR",
                      style = MaterialTheme.typography.labelSmall,
                      color = TextSecondary,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }
                }
                StatusPill(status = subscription.status)
              }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
              text = subscription.category,
              style = MaterialTheme.typography.labelMedium,
              color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
              verticalAlignment = Alignment.Bottom,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = CurrencyFormatter.formatMinor(subscription.amount, subscription.currency),
                style = MaterialTheme.typography.displayMedium,
                color = TextPrimary,
              )
              Text(
                text = subscription.billingCycle.shortLabel,
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 5.dp),
              )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text("Aylık eşdeğer", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                Text(
                  CurrencyFormatter.formatMinor(monthlyEq, subscription.currency, true),
                  style = MaterialTheme.typography.titleSmall,
                  color = TextPrimary,
                )
              }
              Column {
                Text("Yıllık eşdeğer", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                Text(
                  CurrencyFormatter.formatMinor(yearlyEq, subscription.currency, true),
                  style = MaterialTheme.typography.titleSmall,
                  color = TextPrimary,
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text("Sonraki ödeme", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                Spacer(modifier = Modifier.height(2.dp))
                DaysLeftBadge(daysRemaining = daysRemaining)
              }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(SubtleBorder),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Başlangıç: ${CurrencyFormatter.formatFullDate(subscription.startDate)}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
              Text(
                text = "Her ayın ${subscription.anchorDay}. günü",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
            }
          }
        }

        // Durum Değiştirme (Aktif / Dondur / İptal)
        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(title = "Abonelik Durumu")
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              SubscriptionStatus.entries.forEach { status ->
                val selected = subscription.status == status
                val (activeBg, activeFg) = when (status) {
                  SubscriptionStatus.ACTIVE -> SavingsGreenContainer to SavingsGreen
                  SubscriptionStatus.PAUSED -> PausedAmberContainer to PausedAmber
                  SubscriptionStatus.CANCELED -> SurfaceLevel2 to TextPrimary
                }
                Surface(
                  onClick = { onStatusChange(status) },
                  shape = RoundedCornerShape(12.dp),
                  color = if (selected) activeBg else SurfaceLevel1,
                  border = BorderStroke(
                    1.dp,
                    if (selected) activeFg.copy(alpha = 0.5f) else SubtleBorder,
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("detail_status_${status.name.lowercase()}"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = status.label,
                      style = MaterialTheme.typography.labelLarge,
                      color = if (selected) activeFg else TextSecondary,
                    )
                  }
                }
              }
            }
            Text(
              text = "Dondurulan veya iptal edilen abonelikler aylık/yıllık toplam yükten anında düşülür.",
              style = MaterialTheme.typography.bodySmall,
              color = TextTertiary,
            )
          }
        }

        // Tasarruf Adayı İşareti
        item {
          OledCard(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Savings,
                  contentDescription = null,
                  tint = SavingsGreen,
                  modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                  Text(
                    text = "Tasarruf Adayı Olarak İşaretle",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                  )
                  Text(
                    text = "Kullanılmıyorsa potansiyel tasarrufa dahil et",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                  )
                }
              }
              Switch(
                checked = subscription.isFlaggedForSavings,
                onCheckedChange = onToggleSavingsFlag,
                colors = SwitchDefaults.colors(
                  checkedThumbColor = OledBlack,
                  checkedTrackColor = SavingsGreen,
                  uncheckedThumbColor = TextSecondary,
                  uncheckedTrackColor = SurfaceLevel2,
                ),
                modifier = Modifier.testTag("detail_savings_switch"),
              )
            }
          }
        }

        // İptal / Dondurma Notu
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(title = "Not / İptal Hatırlatması")
            OledCard(modifier = Modifier.fillMaxWidth()) {
              Text(
                text = subscription.note ?: "Henüz not eklenmedi. Düzenle simgesine dokunarak iptal bağlantısı veya plan notu ekleyebilirsin.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (subscription.note != null) TextPrimary else TextTertiary,
              )
            }
          }
        }

        // Fiyat Değişim Geçmişi
        item {
          SectionHeader(
            title = "Fiyat Değişim Geçmişi",
            trailingText = "${priceHistory.size} kayıt",
          )
        }

        if (priceHistory.isEmpty()) {
          item {
            OledCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = TextTertiary)
                Text(
                  text = "Fiyat güncellendiğinde eski ve yeni tutar farkları otomatik olarak burada listelenir.",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                )
              }
            }
          }
        } else {
          items(priceHistory, key = { it.id }) { entry ->
            val delta = BillingCalculator.calculatePriceDelta(entry.oldAmount, entry.newAmount)
            OledCard(
              modifier = Modifier.fillMaxWidth(),
              contentPadding = PaddingValues(14.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(
                    text = "${CurrencyFormatter.formatMinor(entry.oldAmount, entry.currency, true)} → ${CurrencyFormatter.formatMinor(entry.newAmount, entry.currency, true)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = CurrencyFormatter.formatFullDate(entry.changedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                  )
                }
                PriceDeltaBadge(delta = delta, currencyCode = entry.currency)
              }
            }
          }
        }
      }
    }
  }

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      containerColor = SurfaceLevel1,
      title = { Text("Abonelik Silinsin mi?", color = TextPrimary) },
      text = {
        Text(
          "${subscription.name} ve fiyat geçmişi kalıcı olarak silinecek.",
          color = TextSecondary,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteDialog = false
            onDeleteConfirm()
          },
          colors = ButtonDefaults.textButtonColors(contentColor = HikeCoral),
          modifier = Modifier.testTag("confirm_delete_button"),
        ) {
          Text(stringResource(R.string.action_delete))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showDeleteDialog = false },
          colors = ButtonDefaults.textButtonColors(contentColor = TextSecondary),
        ) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}
