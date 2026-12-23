package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SubscriptionCategories
import com.example.data.model.SubscriptionStatus
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SubscriptionRowCard
import com.example.ui.state.MainUiState
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel3
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun SubscriptionListScreen(
  state: MainUiState.Success,
  onSearchQueryChange: (String) -> Unit,
  onCategoryFilterChange: (String?) -> Unit,
  onStatusFilterChange: (SubscriptionStatus?) -> Unit,
  onSubscriptionClick: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxSize()
      .background(OledBlack),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 640.dp)
        .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
      Text(
        text = stringResource(R.string.nav_subscriptions),
        style = MaterialTheme.typography.headlineMedium,
        color = TextPrimary,
      )
      Spacer(modifier = Modifier.height(12.dp))

      // Arama alanı
      OutlinedTextField(
        value = state.searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = {
          Text(
            stringResource(R.string.search_placeholder),
            color = TextTertiary,
          )
        },
        leadingIcon = {
          Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary)
        },
        trailingIcon = {
          if (state.searchQuery.isNotEmpty()) {
            IconButton(
              onClick = { onSearchQueryChange("") },
              modifier = Modifier.testTag("clear_search_button"),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = "Aramayı temizle", tint = TextSecondary)
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = SurfaceLevel1,
          unfocusedContainerColor = SurfaceLevel1,
          focusedBorderColor = TextSecondary,
          unfocusedBorderColor = SubtleBorder,
          focusedTextColor = TextPrimary,
          unfocusedTextColor = TextPrimary,
          cursorColor = TextPrimary,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("subscription_search_input"),
      )

      Spacer(modifier = Modifier.height(10.dp))

      // Durum filtreleri
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        item {
          StatusFilterChip(
            label = "${stringResource(R.string.filter_all)} (${state.allSubscriptions.size})",
            selected = state.selectedStatusFilter == null,
            onClick = { onStatusFilterChange(null) },
            tag = "status_filter_all",
          )
        }
        item {
          StatusFilterChip(
            label = "${stringResource(R.string.status_active)} (${state.activeCount})",
            selected = state.selectedStatusFilter == SubscriptionStatus.ACTIVE,
            onClick = { onStatusFilterChange(SubscriptionStatus.ACTIVE) },
            tag = "status_filter_active",
          )
        }
        item {
          StatusFilterChip(
            label = "${stringResource(R.string.status_paused)} (${state.pausedCount})",
            selected = state.selectedStatusFilter == SubscriptionStatus.PAUSED,
            onClick = { onStatusFilterChange(SubscriptionStatus.PAUSED) },
            tag = "status_filter_paused",
          )
        }
        item {
          StatusFilterChip(
            label = "${stringResource(R.string.status_canceled)} (${state.canceledCount})",
            selected = state.selectedStatusFilter == SubscriptionStatus.CANCELED,
            onClick = { onStatusFilterChange(SubscriptionStatus.CANCELED) },
            tag = "status_filter_canceled",
          )
        }
      }

      // Kategori filtreleri
      val categoriesInUse = state.allSubscriptions.map { it.category }.distinct().ifEmpty {
        SubscriptionCategories.all.take(5)
      }
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 6.dp),
      ) {
        item {
          FilterChip(
            selected = state.selectedCategoryFilter == null,
            onClick = { onCategoryFilterChange(null) },
            label = { Text("Tüm Kategoriler", style = MaterialTheme.typography.labelSmall) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = SurfaceLevel3,
              selectedLabelColor = TextPrimary,
              containerColor = SurfaceLevel1,
              labelColor = TextSecondary,
            ),
            border = FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = state.selectedCategoryFilter == null,
              borderColor = SubtleBorder,
              selectedBorderColor = TextSecondary,
            ),
            modifier = Modifier.testTag("category_filter_all"),
          )
        }
        items(categoriesInUse, key = { it }) { category ->
          val selected = state.selectedCategoryFilter == category
          FilterChip(
            selected = selected,
            onClick = { onCategoryFilterChange(if (selected) null else category) },
            label = { Text(category, style = MaterialTheme.typography.labelSmall) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = SurfaceLevel3,
              selectedLabelColor = TextPrimary,
              containerColor = SurfaceLevel1,
              labelColor = TextSecondary,
            ),
            border = FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = selected,
              borderColor = SubtleBorder,
              selectedBorderColor = TextSecondary,
            ),
            modifier = Modifier.testTag("category_filter_$category"),
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 640.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (state.filteredSubscriptions.isEmpty()) {
        item {
          EmptyStatePanel(
            icon = Icons.Rounded.FilterList,
            title = if (state.allSubscriptions.isEmpty()) {
              "Liste henüz boş"
            } else {
              "Eşleşen abonelik bulunamadı"
            },
            subtitle = if (state.allSubscriptions.isEmpty()) {
              "Sağ alttaki + düğmesiyle yeni bir abonelik ekle."
            } else {
              "Farklı bir kategori, durum veya arama terimi dene."
            },
          )
        }
      } else {
        items(state.filteredSubscriptions, key = { it.id }) { sub ->
          SubscriptionRowCard(
            subscription = sub,
            today = state.today,
            showStatusBadge = true,
            onClick = { onSubscriptionClick(sub.id) },
            modifier = Modifier.testTag("subscription_item_${sub.id}"),
          )
        }
      }
    }
  }
}

@Composable
private fun StatusFilterChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  tag: String,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
    colors = FilterChipDefaults.filterChipColors(
      selectedContainerColor = TextPrimary,
      selectedLabelColor = OledBlack,
      containerColor = SurfaceLevel1,
      labelColor = TextSecondary,
    ),
    border = FilterChipDefaults.filterChipBorder(
      enabled = true,
      selected = selected,
      borderColor = SubtleBorder,
      selectedBorderColor = TextPrimary,
    ),
    modifier = Modifier.testTag(tag),
  )
}
