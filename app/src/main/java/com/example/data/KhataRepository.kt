package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class KhataRepository(private val database: KhataDatabase) {
  private val dao = database.khataDao()

  val customers: Flow<List<KhataCustomerEntity>> = dao.observeCustomers()
  val entries: Flow<List<KhataEntryEntity>> = dao.observeEntries()

  suspend fun addCustomer(customer: KhataCustomerEntity): Long = dao.insertCustomer(customer)

  suspend fun updateCustomer(customer: KhataCustomerEntity) = dao.updateCustomer(customer)

  suspend fun addEntry(entry: KhataEntryEntity): Long = dao.insertEntry(entry)

  suspend fun deleteEntry(id: Long) = dao.deleteEntry(id)

  /** Removes the customer together with every line of their ledger. */
  suspend fun deleteCustomer(id: Long) =
    database.withTransaction {
      dao.deleteEntriesOf(id)
      dao.deleteCustomerRow(id)
    }

  suspend fun clearAll() =
    database.withTransaction {
      dao.clearEntries()
      dao.clearCustomers()
    }
}
