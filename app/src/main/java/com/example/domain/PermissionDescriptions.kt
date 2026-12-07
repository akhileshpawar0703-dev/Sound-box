package com.example.domain

/** Plain-language reasons for each Android permission the app asks for. */
object PermissionDescriptions {
  const val INTERNET = "android.permission.INTERNET"

  fun describe(permission: String): String =
    when (permission.substringAfterLast('.')) {
      "VIBRATE" -> "Vibrate when a payment arrives"
      "POST_NOTIFICATIONS" -> "Show the \"PayChime is listening\" notice"
      "FOREGROUND_SERVICE" -> "Keep listening when the screen is off"
      "FOREGROUND_SERVICE_MEDIA_PLAYBACK" -> "Speak payment alerts while running in the background"
      "USE_BIOMETRIC" -> "Fingerprint or face unlock for App lock"
      "USE_FINGERPRINT" -> "Fingerprint unlock for App lock on older phones"
      "INTERNET" -> "Use the internet"
      "READ_SMS", "RECEIVE_SMS" -> "Read text messages"
      else -> permission.substringAfterLast('.').lowercase().replace('_', ' ')
    }

  /** Permissions that belong to the app itself (added by libraries) are not worth showing. */
  fun isWorthListing(permission: String, packageName: String): Boolean =
    !permission.startsWith("$packageName.")
}
