package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Fiyat değişim geçmişi tablosu.
 * Abonelik silindiğinde ilişkili geçmiş kayıtları da otomatik temizlenir (CASCADE).
 */
@Entity(
  tableName = "price_history",
  foreignKeys = [
    ForeignKey(
      entity = SubscriptionEntity::class,
      parentColumns = ["id"],
      childColumns = ["subscriptionId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["subscriptionId"])],
)
data class PriceHistoryEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0L,
  val subscriptionId: Long,
  val oldAmount: Long,
  val newAmount: Long,
  val currency: String,
  val changedAt: LocalDate = LocalDate.now(),
  val changedAtEpochMillis: Long = System.currentTimeMillis(),
)
