package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SubscriptionTemplate
import com.example.data.model.SubscriptionTemplates
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.OledCard
import com.example.ui.components.PriceDeltaBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.SubscriptionRowCard
import com.example.ui.state.MainUiState
import com.example.ui.theme.HikeCoral
import com.example.ui.theme.HikeCoralContainer
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SavingsGreen
import com.example.ui.theme.SavingsGreenContainer
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2
import com.example.ui.theme.SurfaceLevel3
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun DashboardScreen(
  state: MainUiState.Success,
  onSelectCurrency: (String) -> Unit,
  onAddClick: (SubscriptionTemplate?) -> Unit,
  onSubscriptionClick: (Long) -> Unit,
  onViewAllClick: () -> Unit,
  onOpenSavingsClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val primaryLoad = state.activeDisplayLoad

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .background(OledBlack),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Başlık Satırı
    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 640.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
          )
          Text(
            text = CurrencyFormatter.formatFullDate(state.today),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
        Surface(
          shape = CircleShape,
          color = SurfaceLevel1,
          border = BorderStroke(1.dp, SubtleBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (state.activeCount > 0) SavingsGreen else TextTertiary),
            )
            Text(
              text = "${state.activeCount} ${stringResource(R.string.dashboard_active_count)}",
              style = MaterialTheme.typography.labelMedium,
              color = TextPrimary,
            )
          }
        }
      }
    }

    // Ana Yük Kartı (Aylık + Yıllık Projeksiyon)
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 640.dp)
          .clip(MaterialTheme.shapes.extraLarge)
          .background(
            Brush.verticalGradient(
              colors = listOf(SurfaceLevel2, SurfaceLevel1)
            )
          )
          .padding(1.dp),
      ) {
        OledCard(
          modifier = Modifier.fillMaxWidth(),
          containerColor = SurfaceLevel1,
          borderColor = SubtleBorder,
          contentPadding = PaddingValues(20.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.dashboard_monthly_load),
              style = MaterialTheme.typography.labelLarge,
              color = TextSecondary,
            )
            if (state.totalsByCurrency.size > 1) {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.totalsByCurrency.forEach { load ->
                  val selected = load.currency == primaryLoad.currency
                  Surface(
                    onClick = { onSelectCurrency(load.currency) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) TextPrimary else SurfaceLevel2,
                    modifier = Modifier.testTag("currency_pill_${load.currency.lowercase()}"),
                  ) {
                    Text(
                      text = load.currency,
                      style = MaterialTheme.typography.labelSmall,
                      color = if (selected) OledBlack else TextSecondary,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                  }
                }
              }
            } else {
              Text(
                text = primaryLoad.currency,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          Text(
            text = CurrencyFormatter.formatMinor(
              primaryLoad.monthlyTotalMinor,
              primaryLoad.currency,
            ),
            style = MaterialTheme.typography.displayLarge,
            color = TextPrimary,
            modifier = Modifier.testTag("dashboard_monthly_total"),
          )

          Spacer(modifier = Modifier.height(14.dp))

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(1.dp)
              .background(SubtleBorder),
          )

          Spacer(modifier = Modifier.height(14.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = stringResource(R.string.dashboard_yearly_load),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = CurrencyFormatter.formatMinor(
                  primaryLoad.yearlyTotalMinor,
                  primaryLoad.currency,
                  hideZeroDecimals = true,
                ),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                modifier = Modifier.testTag("dashboard_yearly_total"),
              )
            }

            if (state.pausedCount > 0 || state.canceledCount > 0) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = SurfaceLevel2,
              ) {
                Text(
                  text = "${state.pausedCount} dondurulan • ${state.canceledCount} iptal",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
              }
            }
          }

          // Birden fazla para birimi varsa ayrı tutar özetini göster (asla yanlış toplanmaz)
          val otherCurrencies = state.totalsByCurrency.filter { it.currency != primaryLoad.currency }
          if (otherCurrencies.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              otherCurrencies.forEach { other ->
                Surface(
                  onClick = { onSelectCurrency(other.currency) },
                  shape = RoundedCornerShape(10.dp),
                  color = SurfaceLevel2,
                  border = BorderStroke(1.dp, SubtleBorder),
                ) {
                  Text(
                    text = "+ ${CurrencyFormatter.formatMinor(other.monthlyTotalMinor, other.currency, true)}/ay",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  )
                }
              }
            }
          }
        }
      }
    }

    // Potansiyel Tasarruf Özeti (işaretli abonelik varsa)
    val primarySavings = state.savingsByCurrency.firstOrNull()
    if (primarySavings != null) {
      item {
        OledCard(
          onClick = onOpenSavingsClick,
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .testTag("dashboard_savings_banner"),
          containerColor = SavingsGreenContainer,
          borderColor = SavingsGreen.copy(alpha = 0.25f),
          contentPadding = PaddingValues(16.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Tahmini Tasarruf Fırsatı",
                style = MaterialTheme.typography.labelMedium,
                color = SavingsGreen,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = "Yılda ${CurrencyFormatter.formatMinor(primarySavings.yearlyTotalMinor, primarySavings.currency, true)} tasarruf edebilirsin",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
              )
            }
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
              contentDescription = "Tasarruf sekmesini aç",
              tint = SavingsGreen,
            )
          }
        }
      }
    }

    // İlk Kullanım Boş Durumu + Hızlı Şablonlar
    if (state.allSubscriptions.isEmpty()) {
      item {
        EmptyStatePanel(
          icon = Icons.Rounded.Search,
          title = stringResource(R.string.dashboard_empty_title),
          subtitle = stringResource(R.string.dashboard_empty_subtitle),
          modifier = Modifier.widthIn(max = 640.dp),
        ) {
          Button(
            onClick = { onAddClick(null) },
            colors = ButtonDefaults.buttonColors(
              containerColor = TextPrimary,
              contentColor = OledBlack,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .height(48.dp)
              .testTag("empty_add_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_add_subscription), fontWeight = FontWeight.SemiBold)
          }
        }
      }

      item {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          SectionHeader(title = stringResource(R.string.dashboard_quick_start))
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(SubscriptionTemplates.defaults.take(6), key = { it.id }) { template ->
              OledCard(
                onClick = { onAddClick(template) },
                containerColor = SurfaceLevel1,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier.testTag("quick_template_${template.id}"),
              ) {
                Text(
                  text = template.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = CurrencyFormatter.formatMinor(
                    template.suggestedAmountMinor,
                    template.currency,
                    hideZeroDecimals = true,
                  ),
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
              }
            }
          }
        }
      }
    } else {
      // Hızlı Özet Kartları (Aktif + Son Fiyat Değişimi)
      item {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          SectionHeader(title = stringResource(R.string.dashboard_latest_price_change))
          val latest = state.latestPriceChange
          if (latest != null) {
            OledCard(
              onClick = { onSubscriptionClick(latest.subscriptionId) },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("latest_price_change_card"),
              containerColor = if (latest.delta.isIncrease) HikeCoralContainer.copy(alpha = 0.5f) else SurfaceLevel1,
              borderColor = if (latest.delta.isIncrease) HikeCoral.copy(alpha = 0.35f) else SubtleBorder,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Box(
                    modifier = Modifier
                      .size(40.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(if (latest.delta.isIncrease) HikeCoralContainer else SavingsGreenContainer),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.TrendingUp,
                      contentDescription = "Fiyat değişimi",
                      tint = if (latest.delta.isIncrease) HikeCoral else SavingsGreen,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                  Column {
                    Text(
                      text = latest.subscriptionName,
                      style = MaterialTheme.typography.titleMedium,
                      color = TextPrimary,
                    )
                    Text(
                      text = "${CurrencyFormatter.formatMinor(latest.entry.oldAmount, latest.entry.currency, true)} → ${CurrencyFormatter.formatMinor(latest.entry.newAmount, latest.entry.currency, true)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = TextSecondary,
                    )
                  }
                }
                PriceDeltaBadge(
                  delta = latest.delta,
                  currencyCode = latest.entry.currency,
                )
              }
            }
          } else {
            OledCard(
              modifier = Modifier.fillMaxWidth(),
              contentPadding = PaddingValues(14.dp),
            ) {
              Text(
                text = stringResource(R.string.dashboard_no_price_change),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
            }
          }
        }
      }

      // Yaklaşan 7 Gün
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.dashboard_upcoming_7_days),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
          Text(
            text = "Tümünü Gör",
            style = MaterialTheme.typography.labelLarge,
            color = SavingsGreen,
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onViewAllClick)
              .padding(horizontal = 8.dp, vertical = 12.dp)
              .testTag("dashboard_view_all_link"),
          )
        }
      }

      if (state.upcoming7Days.isEmpty()) {
        item {
          OledCard(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = stringResource(R.string.dashboard_no_upcoming),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
              )
            }
          }
        }
      } else {
        items(state.upcoming7Days, key = { it.id }) { sub ->
          SubscriptionRowCard(
            subscription = sub,
            today = state.today,
            onClick = { onSubscriptionClick(sub.id) },
            modifier = Modifier
              .widthIn(max = 640.dp)
              .testTag("upcoming_card_${sub.id}"),
          )
        }
      }
    }
  }
}
