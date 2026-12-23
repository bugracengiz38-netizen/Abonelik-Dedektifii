package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    SubscriptionEntity::class,
    PriceHistoryEntity::class,
    InvoiceScanEntity::class,
  ],
  version = 2,
  exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
  abstract fun subscriptionDao(): SubscriptionDao
  abstract fun priceHistoryDao(): PriceHistoryDao
  abstract fun invoiceScanDao(): InvoiceScanDao

  companion object {
    private const val DB_NAME = "abonelik_dedektifi.db"

    /**
     * v1 -> v2 geçişi: subscriptions tablosuna sourceType ekler ve invoice_scans tablosunu oluşturur.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          "ALTER TABLE subscriptions ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'MANUAL'"
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS invoice_scans (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            linkedSubscriptionId INTEGER,
            rawText TEXT NOT NULL,
            imageUri TEXT,
            parsedServiceName TEXT,
            parsedAmountMinor INTEGER,
            parsedCurrency TEXT,
            parsedBillingDate TEXT,
            overallConfidence REAL NOT NULL,
            appliedAction TEXT NOT NULL,
            scannedAt TEXT NOT NULL,
            scannedAtEpochMillis INTEGER NOT NULL,
            FOREIGN KEY(linkedSubscriptionId) REFERENCES subscriptions(id) ON UPDATE NO ACTION ON DELETE SET NULL
          )
          """.trimIndent()
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS index_invoice_scans_linkedSubscriptionId ON invoice_scans(linkedSubscriptionId)"
        )
      }
    }

    @Volatile
    private var INSTANCE: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          AppDatabase::class.java,
          DB_NAME,
        )
          .addMigrations(MIGRATION_1_2)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
