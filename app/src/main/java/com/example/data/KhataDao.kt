package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KhataDao {
  @Query("SELECT * FROM khata_customers ORDER BY name COLLATE NOCASE ASC")
  fun observeCustomers(): Flow<List<KhataCustomerEntity>>

  @Query("SELECT * FROM khata_entries ORDER BY timestampMillis DESC, id DESC")
  fun observeEntries(): Flow<List<KhataEntryEntity>>

  @Insert suspend fun insertCustomer(customer: KhataCustomerEntity): Long

  @Update suspend fun updateCustomer(customer: KhataCustomerEntity)

  @Insert suspend fun insertEntry(entry: KhataEntryEntity): Long

  @Query("DELETE FROM khata_entries WHERE id = :id") suspend fun deleteEntry(id: Long)

  @Query("DELETE FROM khata_entries WHERE customerId = :customerId")
  suspend fun deleteEntriesOf(customerId: Long)

  @Query("DELETE FROM khata_customers WHERE id = :id") suspend fun deleteCustomerRow(id: Long)

  @Query("DELETE FROM khata_entries") suspend fun clearEntries()

  @Query("DELETE FROM khata_customers") suspend fun clearCustomers()
}
