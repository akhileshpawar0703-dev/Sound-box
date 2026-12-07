package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The udhar ledger lives in its own database file so the payments database that is already on
 * merchants' phones does not need to change. Nothing here ever leaves the phone.
 */
@Database(
  entities = [KhataCustomerEntity::class, KhataEntryEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class KhataDatabase : RoomDatabase() {
  abstract fun khataDao(): KhataDao

  companion object {
    @Volatile private var INSTANCE: KhataDatabase? = null

    fun getInstance(context: Context): KhataDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                KhataDatabase::class.java,
                "paychime_khata_db",
              )
              .build()
              .also { INSTANCE = it }
        }
  }
}
