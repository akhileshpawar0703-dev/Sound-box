package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A person who buys on udhar (credit) from the shop. */
@Entity(tableName = "khata_customers")
data class KhataCustomerEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  /** Ten digit mobile number, or empty when the merchant did not note one. */
  val phone: String = "",
  val createdAtMillis: Long = System.currentTimeMillis(),
)

/**
 * One line in a customer's ledger. [isCredit] is true when the shop gave goods on udhar (the
 * customer now owes more) and false when the customer paid something back. Money is kept as whole
 * paise so that adding up never drifts the way decimal numbers do.
 */
@Entity(
  tableName = "khata_entries",
  indices = [Index("customerId")],
)
data class KhataEntryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val customerId: Long,
  val isCredit: Boolean,
  val amountPaise: Long,
  val note: String = "",
  val timestampMillis: Long = System.currentTimeMillis(),
  /** The date the customer promised to pay by; 0 when none was set. Only used for credit lines. */
  val dueMillis: Long = 0L,
)
