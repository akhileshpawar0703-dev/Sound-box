package com.example.data

import android.content.Context
import com.example.domain.CatchUpRules

/**
 * Two small facts the late-payment scan needs and the settings cannot hold, because "Delete
 * account" wipes the settings: when the account was last erased, and which payments the merchant
 * deleted. Without them, an alert still sitting in the notification shade would bring a deleted or
 * erased payment back. Nothing else is stored here.
 */
class RuntimeStore(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences("paychime_runtime", Context.MODE_PRIVATE)

  /** Alerts posted before this moment are never counted by the late-payment scan. */
  val catchUpFloorMillis: Long
    get() = prefs.getLong(KEY_FLOOR, 0L)

  fun rememberDeleted(paymentTimeMillis: Long) {
    prefs.edit().putString(KEY_DELETED, CatchUpRules.addDeleted(prefs.getString(KEY_DELETED, null), paymentTimeMillis)).apply()
  }

  fun wasDeleted(alertPostTimeMillis: Long): Boolean =
    CatchUpRules.wasDeleted(prefs.getString(KEY_DELETED, null), alertPostTimeMillis)

  fun resetAfterErase(nowMillis: Long) {
    prefs.edit().clear().putLong(KEY_FLOOR, nowMillis).apply()
  }

  private companion object {
    const val KEY_FLOOR = "catch_up_floor"
    const val KEY_DELETED = "deleted_payment_times"
  }
}
