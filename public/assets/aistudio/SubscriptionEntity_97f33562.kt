package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.BillingCycle
import com.example.data.model.SubscriptionSourceType
import com.example.data.model.SubscriptionStatus
import java.time.LocalDate

/**
 * Abonelik tablosu.
 * Kuruş/cent hassasiyetini korumak için tutar Long (minor unit) olarak tutulur.
 * Örn: 189,99 TL -> amount = 18999L
 *
 * anchorDay (1..31): Ayın 29/30/31'ine denk gelen aboneliklerin Şubat sonrası
 * özgün ödeme gününe geri dönebilmesi için saklanır.
 */
@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0L,
  val name: String,
  val category: String,
  val amount: Long,
  val currency: String = "TRY",
  val billingCycle: BillingCycle = BillingCycle.MONTHLY,
  val startDate: LocalDate = LocalDate.now(),
  val nextBillingDate: LocalDate = LocalDate.now(),
  val anchorDay: Int = startDate.dayOfMonth,
  val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
  val sourceType: SubscriptionSourceType = SubscriptionSourceType.MANUAL,
  val note: String? = null,
  val reminderDaysBefore: Int? = null, // null = genel ayarı kullan
  val isFlaggedForSavings: Boolean = false, // Kullanılmayan veya çakışan abonelik işareti
  val updatedAtEpochMillis: Long = System.currentTimeMillis(),
)
