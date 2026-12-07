package com.example.model

import android.content.Context
import android.content.pm.PackageManager

data class UpiAppInfo(
  val id: String,
  val displayName: String,
  val shortCode: String,
  val packages: List<String>,
  val brandColorHex: Long,
  // True for apps that also post chats, shopping or offer notifications. Their alerts are only
  // treated as payments when the text clearly talks about UPI or a payment.
  val requiresUpiContext: Boolean = false,
)

object SupportedUpiApps {
  const val OTHER_UPI_ID = "other_upi"

  /** Source id for payments the merchant confirmed by hand (for example from the QR screen). */
  const val MANUAL_ID = "manual"
  const val MANUAL_NAME = "Counter QR"

  val knownApps: List<UpiAppInfo> =
    listOf(
      UpiAppInfo(
        id = "gpay",
        displayName = "Google Pay",
        shortCode = "GP",
        // The second one is "Google Pay for Business", the app most shopkeepers receive money in.
        packages = listOf("com.google.android.apps.nbu.paisa.user", "com.google.android.apps.nbu.paisa.merchant"),
        brandColorHex = 0xFF1A73E8,
      ),
      UpiAppInfo(
        id = "phonepe",
        displayName = "PhonePe",
        shortCode = "PP",
        packages = listOf("com.phonepe.app", "com.phonepe.app.business"),
        brandColorHex = 0xFF5F259F,
      ),
      UpiAppInfo(
        id = "paytm",
        displayName = "Paytm",
        shortCode = "PT",
        packages = listOf("net.one97.paytm", "com.paytm.business"),
        brandColorHex = 0xFF00BAF2,
      ),
      UpiAppInfo(
        id = "bhim",
        displayName = "BHIM UPI",
        shortCode = "BH",
        packages = listOf("in.org.npci.upiapp"),
        brandColorHex = 0xFFEF6C00,
      ),
      UpiAppInfo(
        id = "amazon_pay",
        displayName = "Amazon Pay",
        shortCode = "AZ",
        packages = listOf("in.amazon.mShop.android.shopping"),
        brandColorHex = 0xFFFF9900,
        requiresUpiContext = true,
      ),
      UpiAppInfo(
        id = "cred",
        displayName = "CRED",
        shortCode = "CR",
        packages = listOf("com.dreamplug.androidapp"),
        brandColorHex = 0xFF212121,
        requiresUpiContext = true,
      ),
      UpiAppInfo(
        id = "whatsapp",
        displayName = "WhatsApp Pay",
        shortCode = "WA",
        packages = listOf("com.whatsapp", "com.whatsapp.w4b"),
        brandColorHex = 0xFF25D366,
        requiresUpiContext = true,
      ),
      UpiAppInfo(
        id = "bharatpe",
        displayName = "BharatPe",
        shortCode = "BP",
        packages = listOf("com.bharatpe.app"),
        brandColorHex = 0xFF00B9F5,
      ),
      UpiAppInfo(
        id = "mobikwik",
        displayName = "MobiKwik",
        shortCode = "MK",
        packages = listOf("com.mobikwik_new"),
        brandColorHex = 0xFF0070BA,
      ),
      UpiAppInfo(
        id = "navi",
        displayName = "Navi",
        shortCode = "NV",
        packages = listOf("com.naviapp"),
        brandColorHex = 0xFF6A1B9A,
      ),
      UpiAppInfo(
        id = "fampay",
        displayName = "FamPay",
        shortCode = "FP",
        packages = listOf("com.fampay.in"),
        brandColorHex = 0xFFF59E0B,
      ),
      UpiAppInfo(
        id = "jupiter",
        displayName = "Jupiter",
        shortCode = "JP",
        packages = listOf("money.jupiter"),
        brandColorHex = 0xFFE11D48,
      ),
      UpiAppInfo(
        id = "supermoney",
        displayName = "super.money",
        shortCode = "SM",
        packages = listOf("money.super.payments"),
        brandColorHex = 0xFF16A34A,
      ),
      UpiAppInfo(
        id = "slice",
        displayName = "slice",
        shortCode = "SL",
        packages = listOf("indwin.c3.shareapp"),
        brandColorHex = 0xFF7C3AED,
      ),
    )

  private val packageToApp: Map<String, UpiAppInfo> =
    knownApps.flatMap { app -> app.packages.map { pkg -> pkg to app } }.toMap()

  fun findByPackage(packageName: String): UpiAppInfo? = packageToApp[packageName]

  fun findById(id: String): UpiAppInfo? = knownApps.firstOrNull { it.id == id }

  fun isInstalled(context: Context, app: UpiAppInfo): Boolean {
    val pm = context.packageManager
    // PackageInfoFlags only exists on Android 13 and newer, but the app supports Android 7.
    return app.packages.any { pkg ->
      try {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(pkg, 0)
        true
      } catch (_: Throwable) {
        false
      }
    }
  }
}
