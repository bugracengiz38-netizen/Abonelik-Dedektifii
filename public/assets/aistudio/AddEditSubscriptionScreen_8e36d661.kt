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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BillingCycle
import com.example.data.model.SubscriptionCategories
import com.example.data.model.SubscriptionStatus
import com.example.data.model.SubscriptionTemplate
import com.example.data.model.SubscriptionTemplates
import com.example.data.model.SupportedCurrency
import com.example.domain.BillingCalculator
import com.example.domain.CurrencyFormatter
import com.example.ui.components.OledCard
import com.example.ui.components.SectionHeader
import com.example.ui.state.SubscriptionFormState
import com.example.ui.theme.HikeCoral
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditSubscriptionScreen(
  formState: SubscriptionFormState,
  onApplyTemplate: (SubscriptionTemplate) -> Unit,
  onNameChange: (String) -> Unit,
  onCategoryChange: (String) -> Unit,
  onAmountChange: (String) -> Unit,
  onCurrencyChange: (String) -> Unit,
  onCycleChange: (BillingCycle) -> Unit,
  onStartDateChange: (LocalDate) -> Unit,
  onStatusChange: (SubscriptionStatus) -> Unit,
  onNoteChange: (String) -> Unit,
  onReminderDaysChange: (Int?) -> Unit,
  onSave: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var categoryExpanded by remember { mutableStateOf(false) }
  var showDatePicker by remember { mutableStateOf(false) }

  val nextBillingPreview = remember(formState.startDate, formState.billingCycle) {
    BillingCalculator.computeNextBillingDate(
      startDate = formState.startDate,
      billingCycle = formState.billingCycle,
    )
  }
  val isMonthEndDate = formState.startDate.dayOfMonth >= 29

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = OledBlack,
    topBar = {
      CenterAlignedTopAppBar(
        title = {
          Text(
            text = if (formState.isEditing) "Aboneliği Düzenle" else "Yeni Abonelik",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("form_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
              tint = TextPrimary,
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Hızlı Şablonlar (yalnızca yeni eklemede)
        if (!formState.isEditing) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              SectionHeader(title = "Hızlı Şablonlar")
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SubscriptionTemplates.defaults, key = { it.id }) { template ->
                  val selected = formState.name.equals(template.name, ignoreCase = true)
                  Surface(
                    onClick = { onApplyTemplate(template) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) SavingsGreenContainer else SurfaceLevel1,
                    border = BorderStroke(
                      1.dp,
                      if (selected) SavingsGreen.copy(alpha = 0.6f) else SubtleBorder,
                    ),
                    modifier = Modifier.testTag("form_template_${template.id}"),
                  ) {
                    Column(
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                      Text(
                        text = template.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) SavingsGreen else TextPrimary,
                      )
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
          }
        }

        // Ad & Kategori
        item {
          OledCard(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
              value = formState.name,
              onValueChange = onNameChange,
              label = { Text("Abonelik Adı") },
              placeholder = { Text("Örn: Netflix, Spotify, iCloud+") },
              isError = formState.nameError != null,
              supportingText = formState.nameError?.let { msg -> { Text(msg, color = HikeCoral) } },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              colors = darkFieldColors(),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("form_name_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            ExposedDropdownMenuBox(
              expanded = categoryExpanded,
              onExpandedChange = { categoryExpanded = it },
            ) {
              OutlinedTextField(
                value = formState.category,
                onValueChange = {},
                readOnly = true,
                label = { Text("Kategori") },
                trailingIcon = {
                  ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded)
                },
                shape = RoundedCornerShape(12.dp),
                colors = darkFieldColors(),
                modifier = Modifier
                  .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                  .fillMaxWidth()
                  .testTag("form_category_dropdown"),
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
          }
        }

        // Tutar, Para Birimi ve Döngü
        item {
          OledCard(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
              value = formState.amountInput,
              onValueChange = onAmountChange,
              label = { Text("Tutar") },
              placeholder = { Text("189,99") },
              isError = formState.amountError != null,
              supportingText = formState.amountError?.let { msg -> { Text(msg, color = HikeCoral) } },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              colors = darkFieldColors(),
              trailingIcon = {
                Text(
                  text = SupportedCurrency.fromCode(formState.currency).symbol,
                  style = MaterialTheme.typography.titleMedium,
                  color = TextSecondary,
                  modifier = Modifier.padding(end = 12.dp),
                )
              },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("form_amount_input"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
              text = "Para Birimi",
              style = MaterialTheme.typography.labelMedium,
              color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              SupportedCurrency.entries.forEach { curr ->
                val selected = formState.currency.equals(curr.code, ignoreCase = true)
                FilterChip(
                  selected = selected,
                  onClick = { onCurrencyChange(curr.code) },
                  label = { Text("${curr.symbol} ${curr.code}") },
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
                  modifier = Modifier
                    .weight(1f)
                    .testTag("form_currency_${curr.code.lowercase()}"),
                )
              }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
              text = "Fatura Döngüsü",
              style = MaterialTheme.typography.labelMedium,
              color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              BillingCycle.entries.forEach { cycle ->
                val selected = formState.billingCycle == cycle
                Surface(
                  onClick = { onCycleChange(cycle) },
                  shape = RoundedCornerShape(12.dp),
                  color = if (selected) SavingsGreenContainer else SurfaceLevel2,
                  border = BorderStroke(
                    1.dp,
                    if (selected) SavingsGreen else SubtleBorder,
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("form_cycle_${cycle.name.lowercase()}"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = cycle.label,
                      style = MaterialTheme.typography.titleSmall,
                      color = if (selected) SavingsGreen else TextSecondary,
                    )
                  }
                }
              }
            }
          }
        }

        // Başlangıç Tarihi ve Otomatik Yenileme Önizlemesi
        item {
          OledCard(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = "Başlangıç / İlk Ödeme Tarihi",
              style = MaterialTheme.typography.labelMedium,
              color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
              onClick = { showDatePicker = true },
              shape = RoundedCornerShape(12.dp),
              color = SurfaceLevel2,
              border = BorderStroke(1.dp, SubtleBorder),
              modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("form_start_date_button"),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = CurrencyFormatter.formatFullDate(formState.startDate),
                  style = MaterialTheme.typography.bodyLarge,
                  color = TextPrimary,
                )
                Icon(
                  imageVector = Icons.Rounded.CalendarMonth,
                  contentDescription = "Tarih seç",
                  tint = TextSecondary,
                )
              }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Otomatik hesaplanan yenileme tarihi önizlemesi
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceLevel2)
                .padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.EventRepeat,
                contentDescription = null,
                tint = SavingsGreen,
                modifier = Modifier.size(20.dp),
              )
              Column {
                Text(
                  text = "Sonraki Yenileme: ${CurrencyFormatter.formatFullDate(nextBillingPreview)}",
                  style = MaterialTheme.typography.labelLarge,
                  color = TextPrimary,
                )
                if (isMonthEndDate) {
                  Text(
                    text = "Kısa aylarda (ör. Şubat) son güne otomatik uyarlanır, sonraki ay ${formState.startDate.dayOfMonth}. güne döner.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                  )
                }
              }
            }
          }
        }

        // Durum (düzenleme modunda) + Özel Hatırlatma + Not
        item {
          OledCard(modifier = Modifier.fillMaxWidth()) {
            if (formState.isEditing) {
              Text(
                text = "Durum",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
              )
              Spacer(modifier = Modifier.height(6.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                SubscriptionStatus.entries.forEach { status ->
                  val selected = formState.status == status
                  FilterChip(
                    selected = selected,
                    onClick = { onStatusChange(status) },
                    label = { Text(status.label, style = MaterialTheme.typography.labelSmall) },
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
              Spacer(modifier = Modifier.height(12.dp))
            }

            Text(
              text = "Bildirim Zamanı (Bu Abonelik İçin)",
              style = MaterialTheme.typography.labelMedium,
              color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              val options: List<Pair<Int?, String>> = listOf(
                null to "Genel",
                1 to "1 gün",
                2 to "2 gün",
                3 to "3 gün",
              )
              options.forEach { (value, label) ->
                val selected = formState.reminderDaysBefore == value
                FilterChip(
                  selected = selected,
                  onClick = { onReminderDaysChange(value) },
                  label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SurfaceLevel3,
                    selectedLabelColor = TextPrimary,
                    containerColor = SurfaceLevel2,
                    labelColor = TextSecondary,
                  ),
                  border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = SubtleBorder,
                    selectedBorderColor = TextSecondary,
                  ),
                  modifier = Modifier.weight(1f),
                )
              }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
              value = formState.note,
              onValueChange = onNoteChange,
              label = { Text("Not (İsteğe bağlı)") },
              placeholder = { Text("İptal bağlantısı, aile planı detayı vb.") },
              minLines = 2,
              maxLines = 4,
              shape = RoundedCornerShape(12.dp),
              colors = darkFieldColors(),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("form_note_input"),
            )
          }
        }

        // Kaydet Düğmesi
        item {
          Button(
            onClick = onSave,
            enabled = !formState.isSaving,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = TextPrimary,
              contentColor = OledBlack,
              disabledContainerColor = SurfaceLevel3,
              disabledContentColor = TextTertiary,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("form_save_button"),
          ) {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = if (formState.isEditing) {
                stringResource(R.string.action_update)
              } else {
                stringResource(R.string.action_save)
              },
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }

  if (showDatePicker) {
    val initialMillis = remember(formState.startDate) {
      formState.startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      colors = DatePickerDefaults.colors(containerColor = SurfaceLevel1),
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
              val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
              onStartDateChange(picked)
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
private fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
  focusedContainerColor = SurfaceLevel2,
  unfocusedContainerColor = SurfaceLevel2,
  focusedBorderColor = TextPrimary,
  unfocusedBorderColor = SubtleBorder,
  focusedLabelColor = TextPrimary,
  unfocusedLabelColor = TextSecondary,
  focusedTextColor = TextPrimary,
  unfocusedTextColor = TextPrimary,
  cursorColor = TextPrimary,
  errorBorderColor = HikeCoral,
  errorLabelColor = HikeCoral,
)
