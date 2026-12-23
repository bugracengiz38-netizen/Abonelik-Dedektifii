package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.reminderDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "reminder_preferences"
)

data class ReminderSettings(
  val enabled: Boolean = true,
  val daysBefore: Int = 2, // 1, 2 veya 3 gün
  val primaryCurrency: String = "TRY",
  val lastCheckEpochMillis: Long = 0L,
)

class ReminderPreferences(private val context: Context) {
  private object Keys {
    val ENABLED = booleanPreferencesKey("reminders_enabled")
    val DAYS_BEFORE = intPreferencesKey("reminder_days_before")
    val PRIMARY_CURRENCY = stringPreferencesKey("primary_currency")
    val LAST_CHECK_MILLIS = longPreferencesKey("last_check_epoch_millis")
  }

  val settingsFlow: Flow<ReminderSettings> = context.reminderDataStore.data.map { prefs ->
    ReminderSettings(
      enabled = prefs[Keys.ENABLED] ?: true,
      daysBefore = (prefs[Keys.DAYS_BEFORE] ?: 2).coerceIn(1, 3),
      primaryCurrency = prefs[Keys.PRIMARY_CURRENCY] ?: "TRY",
      lastCheckEpochMillis = prefs[Keys.LAST_CHECK_MILLIS] ?: 0L,
    )
  }

  suspend fun getSettingsOnce(): ReminderSettings = settingsFlow.first()

  suspend fun setEnabled(enabled: Boolean) {
    context.reminderDataStore.edit { it[Keys.ENABLED] = enabled }
  }

  suspend fun setDaysBefore(days: Int) {
    context.reminderDataStore.edit { it[Keys.DAYS_BEFORE] = days.coerceIn(1, 3) }
  }

  suspend fun setPrimaryCurrency(currency: String) {
    context.reminderDataStore.edit { it[Keys.PRIMARY_CURRENCY] = currency.uppercase() }
  }

  suspend fun recordLastCheck(epochMillis: Long = System.currentTimeMillis()) {
    context.reminderDataStore.edit { it[Keys.LAST_CHECK_MILLIS] = epochMillis }
  }
}
