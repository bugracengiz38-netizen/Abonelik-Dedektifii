package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.preferences.ReminderPreferences
import com.example.data.repository.SubscriptionRepository
import com.example.domain.BillingCalculator
import java.time.LocalDate

/**
 * Günlük arka plan kontrolü.
 * Vadesi geçmiş abonelikleri ileri sarar ve hatırlatma penceresine (1–3 gün)
 * giren aktif abonelikler için bildirim üretir.
 */
class RenewalCheckWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val db = AppDatabase.getInstance(applicationContext)
    val repository = SubscriptionRepository(db.subscriptionDao(), db.priceHistoryDao())
    val prefs = ReminderPreferences(applicationContext)
    val settings = prefs.getSettingsOnce()

    val today = LocalDate.now()
    // Ay sonu (29/30/31) koruyarak vadesi geçenleri güncelle
    repository.rollForwardOverdueSubscriptions(today)
    prefs.recordLastCheck(System.currentTimeMillis())

    if (!settings.enabled || !NotificationHelper.hasNotificationPermission(applicationContext)) {
      return Result.success()
    }

    val actives = repository.getActiveSubscriptionsOnce()
    actives.forEach { sub ->
      val daysBefore = (sub.reminderDaysBefore ?: settings.daysBefore).coerceIn(1, 3)
      val daysRemaining = BillingCalculator.daysUntilRenewal(sub.nextBillingDate, today)
      if (daysRemaining in 0L..daysBefore.toLong()) {
        NotificationHelper.showRenewalNotification(
          context = applicationContext,
          subscription = sub,
          daysRemaining = daysRemaining,
        )
      }
    }

    return Result.success()
  }
}
