package com.example.domain

/**
 * Decides whether Android is likely to block "Notification access" for this install.
 *
 * From Android 13, apps installed outside an app store are marked "restricted": the notification
 * access switch stays greyed out until the user allows it once in App info. Apps installed by a
 * store that uses Android's session-based installer are not restricted.
 *
 * This only decides what help to show. Android itself enforces the rule, and an app cannot turn
 * it off.
 */
object RestrictedSettingsRules {
  private const val FIRST_RESTRICTED_SDK = 33

  private val storePackages =
    setOf(
      "com.android.vending",
      "com.sec.android.app.samsungapps",
      "com.xiaomi.mipicks",
      "com.heytap.market",
      "com.oppo.market",
      "com.vivo.appstore",
      "com.huawei.appmarket",
      "com.amazon.venezia",
      "org.fdroid.fdroid",
    )

  fun isLikelyRestricted(sdkInt: Int, installerPackage: String?): Boolean =
    sdkInt >= FIRST_RESTRICTED_SDK && (installerPackage == null || installerPackage !in storePackages)
}
