package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.SubscriptionEntity
import com.example.data.model.SubscriptionCategories
import com.example.data.model.SubscriptionStatus
import com.example.domain.BillingCalculator
import com.example.domain.CurrencyFormatter
import com.example.domain.PriceDelta
import com.example.ui.theme.HikeCoral
import com.example.ui.theme.HikeCoralContainer
import com.example.ui.theme.InfoSlate
import com.example.ui.theme.InfoSlateContainer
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
import java.time.LocalDate

/**
 * İnce kenarlıklı minimalist OLED kartı.
 */
@Composable
fun OledCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  containerColor: Color = SurfaceLevel1,
  borderColor: Color = SubtleBorder,
  contentPadding: PaddingValues = PaddingValues(16.dp),
  content: @Composable ColumnScope.() -> Unit,
) {
  if (onClick != null) {
    Surface(
      onClick = onClick,
      modifier = modifier,
      shape = MaterialTheme.shapes.large,
      color = containerColor,
      border = BorderStroke(1.dp, borderColor),
    ) {
      Column(modifier = Modifier.padding(contentPadding), content = content)
    }
  } else {
    Surface(
      modifier = modifier,
      shape = MaterialTheme.shapes.large,
      color = containerColor,
      border = BorderStroke(1.dp, borderColor),
    ) {
      Column(modifier = Modifier.padding(contentPadding), content = content)
    }
  }
}

fun categoryIcon(category: String): ImageVector = when (category) {
  SubscriptionCategories.STREAMING -> Icons.Rounded.LiveTv
  SubscriptionCategories.MUSIC -> Icons.Rounded.MusicNote
  SubscriptionCategories.CLOUD -> Icons.Rounded.CloudQueue
  SubscriptionCategories.AI -> Icons.Rounded.AutoAwesome
  SubscriptionCategories.GAMING -> Icons.Rounded.SportsEsports
  SubscriptionCategories.FITNESS -> Icons.Rounded.FitnessCenter
  SubscriptionCategories.PRODUCTIVITY -> Icons.Rounded.WorkOutline
  SubscriptionCategories.SHOPPING -> Icons.Rounded.ShoppingBag
  SubscriptionCategories.NEWS -> Icons.Rounded.Newspaper
  else -> Icons.Rounded.Subscriptions
}

@Composable
fun CategoryBadge(
  category: String,
  modifier: Modifier = Modifier,
  size: Dp = 42.dp,
  highlighted: Boolean = false,
) {
  val bg = if (highlighted) SavingsGreenContainer else SurfaceLevel2
  val tint = if (highlighted) SavingsGreen else TextPrimary
  Box(
    modifier = modifier
      .size(size)
      .clip(RoundedCornerShape(12.dp))
      .background(bg),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = categoryIcon(category),
      contentDescription = category,
      tint = tint,
      modifier = Modifier.size(size * 0.5f),
    )
  }
}

@Composable
fun StatusPill(
  status: SubscriptionStatus,
  modifier: Modifier = Modifier,
) {
  val (bg, fg) = when (status) {
    SubscriptionStatus.ACTIVE -> SavingsGreenContainer to SavingsGreen
    SubscriptionStatus.PAUSED -> PausedAmberContainer to PausedAmber
    SubscriptionStatus.CANCELED -> SurfaceLevel3 to TextSecondary
  }
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(999.dp))
      .background(bg)
      .padding(horizontal = 10.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier = Modifier
        .size(6.dp)
        .clip(CircleShape)
        .background(fg),
    )
    Text(
      text = status.label,
      style = MaterialTheme.typography.labelSmall,
      color = fg,
    )
  }
}

@Composable
fun PriceDeltaBadge(
  delta: PriceDelta,
  currencyCode: String,
  modifier: Modifier = Modifier,
) {
  val (bg, fg) = when {
    delta.isIncrease -> HikeCoralContainer to HikeCoral
    delta.isDecrease -> SavingsGreenContainer to SavingsGreen
    else -> SurfaceLevel3 to TextSecondary
  }
  val text = "${CurrencyFormatter.formatSignedDelta(delta.diffMinor, currencyCode)} (${CurrencyFormatter.formatPercent(delta.percentChange)})"
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .background(bg)
      .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

@Composable
fun DaysLeftBadge(
  daysRemaining: Long,
  modifier: Modifier = Modifier,
) {
  val (bg, fg) = when {
    daysRemaining <= 2L -> HikeCoralContainer to HikeCoral
    daysRemaining <= 7L -> PausedAmberContainer to PausedAmber
    else -> InfoSlateContainer to InfoSlate
  }
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .background(bg)
      .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    Text(
      text = CurrencyFormatter.formatDaysRemaining(daysRemaining),
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      maxLines = 1,
    )
  }
}

/**
 * Kompakt ve net abonelik satırı (Panel & Liste ekranları).
 */
@Composable
fun SubscriptionRowCard(
  subscription: SubscriptionEntity,
  today: LocalDate,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  showStatusBadge: Boolean = false,
) {
  val days = BillingCalculator.daysUntilRenewal(subscription.nextBillingDate, today)
  OledCard(
    onClick = onClick,
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      CategoryBadge(
        category = subscription.category,
        highlighted = subscription.isFlaggedForSavings && subscription.status == SubscriptionStatus.ACTIVE,
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = subscription.name,
            style = MaterialTheme.typography.titleMedium,
            color = if (subscription.status == SubscriptionStatus.ACTIVE) TextPrimary else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (subscription.isFlaggedForSavings && subscription.status == SubscriptionStatus.ACTIVE) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(SavingsGreenContainer)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
              Text(
                text = "Tasarruf adayı",
                style = MaterialTheme.typography.labelSmall,
                color = SavingsGreen,
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "${subscription.category} • ${CurrencyFormatter.formatShortDate(subscription.nextBillingDate)}",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (showStatusBadge && subscription.status != SubscriptionStatus.ACTIVE) {
          Spacer(modifier = Modifier.height(6.dp))
          StatusPill(status = subscription.status)
        }
      }
      Spacer(modifier = Modifier.width(10.dp))
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = CurrencyFormatter.formatMinor(subscription.amount, subscription.currency, hideZeroDecimals = true),
          style = MaterialTheme.typography.titleMedium,
          color = if (subscription.status == SubscriptionStatus.ACTIVE) TextPrimary else TextTertiary,
          fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(3.dp))
        if (subscription.status == SubscriptionStatus.ACTIVE) {
          DaysLeftBadge(daysRemaining = days)
        } else {
          Text(
            text = subscription.billingCycle.shortLabel,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
          )
        }
      }
    }
  }
}

@Composable
fun SectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  trailingText: String? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      color = TextPrimary,
    )
    if (trailingText != null) {
      Text(
        text = trailingText,
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
      )
    }
  }
}

@Composable
fun EmptyStatePanel(
  icon: ImageVector,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  actionContent: (@Composable () -> Unit)? = null,
) {
  OledCard(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(24.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(
        modifier = Modifier
          .size(56.dp)
          .clip(CircleShape)
          .background(SurfaceLevel2),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = TextSecondary,
          modifier = Modifier.size(28.dp),
        )
      }
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )
      if (actionContent != null) {
        Spacer(modifier = Modifier.height(18.dp))
        actionContent()
      }
    }
  }
}
