package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.SubscriptionEntity
import com.example.domain.CurrencyFormatter

object NotificationHelper {
  const val CHANNEL_ID = "abonelik_renewals_channel"
  private const val SUMMARY_ID = 9001

  fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val name = context.getString(R.string.notification_channel_name)
      val desc = context.getString(R.string.notification_channel_desc)
      val channel = NotificationChannel(
        CHANNEL_ID,
        name,
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = desc
        enableLights(false)
        enableVibration(true)
      }
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      manager.createNotificationChannel(channel)
    }
  }

  /**
   * Android 13+ (API 33) POST_NOTIFICATIONS iznini güvenli biçimde kontrol eder.
   */
  fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
  }

  /**
   * Yaklaşan abonelik yenilemesi için bildirim gönderir.
   * İzin yoksa çökmez, sessizce false döndürür.
   */
  fun showRenewalNotification(
    context: Context,
    subscription: SubscriptionEntity,
    daysRemaining: Long,
  ): Boolean {
    if (!hasNotificationPermission(context)) return false

    val launchIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
      context,
      subscription.id.toInt(),
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val dayText = when (daysRemaining) {
      0L -> "bugün yenileniyor"
      1L -> "yarın yenileniyor"
      else -> "$daysRemaining gün sonra yenileniyor"
    }
    val amountText = CurrencyFormatter.formatMinor(subscription.amount, subscription.currency)

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_launcher_foreground)
      .setContentTitle("${subscription.name} $dayText")
      .setContentText("Tahmini tutar: $amountText • ${CurrencyFormatter.formatShortDate(subscription.nextBillingDate)}")
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    return try {
      NotificationManagerCompat.from(context).notify(
        (SUMMARY_ID + subscription.id).toInt(),
        notification,
      )
      true
    } catch (_: SecurityException) {
      false
    }
  }
}
