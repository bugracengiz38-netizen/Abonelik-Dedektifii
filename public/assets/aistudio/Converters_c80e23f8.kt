package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.BillingCycle
import com.example.data.model.SubscriptionSourceType
import com.example.data.model.SubscriptionStatus
import java.time.LocalDate

/**
 * Room için tip dönüştürücüler.
 * LocalDate değerleri ISO-8601 (yyyy-MM-dd) olarak saklanır;
 * böylece saat dilimi ve yaz saati kayması yaşanmaz.
 */
class Converters {
  @TypeConverter
  fun fromLocalDate(value: LocalDate?): String? = value?.toString()

  @TypeConverter
  fun toLocalDate(value: String?): LocalDate? = value?.let { LocalDate.parse(it) }

  @TypeConverter
  fun fromBillingCycle(value: BillingCycle?): String? = value?.name

  @TypeConverter
  fun toBillingCycle(value: String?): BillingCycle? = value?.let { BillingCycle.valueOf(it) }

  @TypeConverter
  fun fromSubscriptionStatus(value: SubscriptionStatus?): String? = value?.name

  @TypeConverter
  fun toSubscriptionStatus(value: String?): SubscriptionStatus? =
    value?.let { SubscriptionStatus.valueOf(it) }

  @TypeConverter
  fun fromSourceType(value: SubscriptionSourceType?): String? = value?.name

  @TypeConverter
  fun toSourceType(value: String?): SubscriptionSourceType? =
    value?.let { SubscriptionSourceType.valueOf(it) }
}
