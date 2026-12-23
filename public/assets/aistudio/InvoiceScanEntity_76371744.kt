package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Fatura / dekont OCR tarama kaydı.
 * Ham metin, kaynak görsel/PDF URI'si ve ayrıştırılan taslak bilgilerini saklar.
 * İlişkili abonelik silinse bile tarama geçmişi korunur (SET_NULL).
 */
@Entity(
  tableName = "invoice_scans",
  foreignKeys = [
    ForeignKey(
      entity = SubscriptionEntity::class,
      parentColumns = ["id"],
      childColumns = ["linkedSubscriptionId"],
      onDelete = ForeignKey.SET_NULL,
    )
  ],
  indices = [Index(value = ["linkedSubscriptionId"])],
)
data class InvoiceScanEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0L,
  val linkedSubscriptionId: Long? = null,
  val rawText: String,
  val imageUri: String? = null,
  val parsedServiceName: String? = null,
  val parsedAmountMinor: Long? = null,
  val parsedCurrency: String? = null,
  val parsedBillingDate: LocalDate? = null,
  val overallConfidence: Float = 0f,
  val appliedAction: String, // "CREATED_NEW" veya "UPDATED_EXISTING"
  val scannedAt: LocalDate = LocalDate.now(),
  val scannedAtEpochMillis: Long = System.currentTimeMillis(),
)
