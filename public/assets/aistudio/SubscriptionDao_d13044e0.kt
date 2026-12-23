package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.SubscriptionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
  @Query("SELECT * FROM subscriptions ORDER BY nextBillingDate ASC, name COLLATE NOCASE ASC")
  fun observeAll(): Flow<List<SubscriptionEntity>>

  @Query("SELECT * FROM subscriptions ORDER BY nextBillingDate ASC")
  suspend fun getAllOnce(): List<SubscriptionEntity>

  @Query("SELECT * FROM subscriptions WHERE id = :id LIMIT 1")
  fun observeById(id: Long): Flow<SubscriptionEntity?>

  @Query("SELECT * FROM subscriptions WHERE id = :id LIMIT 1")
  suspend fun getByIdOnce(id: Long): SubscriptionEntity?

  @Query("SELECT * FROM subscriptions WHERE status = :status ORDER BY nextBillingDate ASC")
  suspend fun getByStatusOnce(status: SubscriptionStatus): List<SubscriptionEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(subscription: SubscriptionEntity): Long

  @Update
  suspend fun update(subscription: SubscriptionEntity)

  @Delete
  suspend fun delete(subscription: SubscriptionEntity)

  @Query("DELETE FROM subscriptions WHERE id = :id")
  suspend fun deleteById(id: Long)
}
