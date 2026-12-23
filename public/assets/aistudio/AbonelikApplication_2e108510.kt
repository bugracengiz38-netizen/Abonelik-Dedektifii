package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.preferences.ReminderPreferences
import com.example.data.repository.SubscriptionRepository
import com.example.worker.NotificationHelper
import com.example.worker.ReminderScheduler

/**
 * Basit manuel bağımlılık konteyneri (Constructor Injection).
 */
class AppContainer(application: Application) {
  val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
  val repository: SubscriptionRepository by lazy {
    SubscriptionRepository(
      subscriptionDao = database.subscriptionDao(),
      priceHistoryDao = database.priceHistoryDao(),
      invoiceScanDao = database.invoiceScanDao(),
    )
  }
  val reminderPreferences: ReminderPreferences by lazy {
    ReminderPreferences(application)
  }
}

class AbonelikApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    NotificationHelper.createNotificationChannel(this)
    ReminderScheduler.scheduleDailyCheck(this)
  }
}
