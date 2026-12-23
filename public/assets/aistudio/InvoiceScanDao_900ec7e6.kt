package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface InvoiceScanDao {
  @Query("SELECT * FROM invoice_scans ORDER BY scannedAtEpochMillis DESC")
  fun observeAll(): Flow<List<InvoiceScanEntity>>

  @Query(
    """
    SELECT * FROM invoice_scans
    WHERE linkedSubscriptionId = :subscriptionId
    ORDER BY scannedAtEpochMillis DESC
    """
  )
  fun observeForSubscription(subscriptionId: Long): Flow<List<InvoiceScanEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(scan: InvoiceScanEntity): Long
}
