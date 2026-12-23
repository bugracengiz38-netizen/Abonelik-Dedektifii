package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PriceHistoryDao {
  @Query(
    """
    SELECT * FROM price_history
    WHERE subscriptionId = :subscriptionId
    ORDER BY changedAtEpochMillis DESC
    """
  )
  fun observeForSubscription(subscriptionId: Long): Flow<List<PriceHistoryEntity>>

  @Query("SELECT * FROM price_history ORDER BY changedAtEpochMillis DESC")
  fun observeAll(): Flow<List<PriceHistoryEntity>>

  @Query("SELECT * FROM price_history ORDER BY changedAtEpochMillis DESC LIMIT 1")
  fun observeLatest(): Flow<PriceHistoryEntity?>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entry: PriceHistoryEntity): Long
}
