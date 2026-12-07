package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDao {
  @Query("SELECT * FROM payments ORDER BY timestampMillis DESC LIMIT 500")
  fun observeRecentPayments(): Flow<List<PaymentEntity>>

  @Query("SELECT * FROM payments WHERE timestampMillis >= :sinceMillis ORDER BY timestampMillis DESC")
  fun observePaymentsSince(sinceMillis: Long): Flow<List<PaymentEntity>>

  // Totals come from the database, not from the recent-payments list, so they stay correct
  // however many payments there are.
  @Query("SELECT COALESCE(SUM(amount), 0.0) FROM payments")
  fun observeAllTotal(): Flow<Double>

  @Query("SELECT COUNT(*) FROM payments")
  fun observeAllCount(): Flow<Int>

  @Query("SELECT COALESCE(SUM(amount), 0.0) FROM payments WHERE isSimulated = 0")
  fun observeLiveTotal(): Flow<Double>

  @Query("SELECT COUNT(*) FROM payments WHERE isSimulated = 0")
  fun observeLiveCount(): Flow<Int>

  @Query("DELETE FROM payments WHERE isSimulated = 1")
  suspend fun deleteSimulated()

  @Query(
    "SELECT * FROM payments WHERE timestampMillis >= :fromMillis AND timestampMillis < :toMillis " +
      "ORDER BY timestampMillis DESC",
  )
  suspend fun getBetween(fromMillis: Long, toMillis: Long): List<PaymentEntity>

  @Query(
    "SELECT COUNT(*) FROM payments WHERE isSimulated = 0 AND ABS(amount - :amount) < 0.005 " +
      "AND timestampMillis >= :fromMillis AND timestampMillis <= :toMillis",
  )
  suspend fun countLiveNear(amount: Double, fromMillis: Long, toMillis: Long): Int

  @Query(
    "SELECT * FROM payments WHERE isSimulated = 0 OR :includeDemo = 1 " +
      "ORDER BY timestampMillis DESC LIMIT 1",
  )
  suspend fun getLatest(includeDemo: Boolean): PaymentEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPayment(payment: PaymentEntity): Long

  @Query("DELETE FROM payments WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM payments")
  suspend fun clearAll()
}
