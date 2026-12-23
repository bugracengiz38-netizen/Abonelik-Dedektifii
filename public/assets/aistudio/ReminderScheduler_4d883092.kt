package com.example.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object ReminderScheduler {
  private const val UNIQUE_DAILY_WORK = "abonelik_daily_renewal_check"

  /**
   * Günde bir kez çalışacak benzersiz WorkManager görevini planlar.
   */
  fun scheduleDailyCheck(context: Context) {
    val request = PeriodicWorkRequestBuilder<RenewalCheckWorker>(
      repeatInterval = 1L,
      repeatIntervalTimeUnit = TimeUnit.DAYS,
    )
      .setInitialDelay(15L, TimeUnit.MINUTES)
      .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
      UNIQUE_DAILY_WORK,
      ExistingPeriodicWorkPolicy.KEEP,
      request,
    )
  }

  /**
   * Kullanıcı "Şimdi Kontrol Et" dediğinde tek seferlik kontrol başlatır.
   */
  fun runImmediateCheck(context: Context) {
    val request = OneTimeWorkRequestBuilder<RenewalCheckWorker>().build()
    WorkManager.getInstance(context).enqueue(request)
  }

  fun cancelDailyCheck(context: Context) {
    WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_DAILY_WORK)
  }
}
