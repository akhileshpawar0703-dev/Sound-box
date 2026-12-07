package com.example.service

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.domain.RestrictedSettingsRules
import com.example.model.SupportedUpiApps
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class InstalledUpiApp(
  val packageName: String,
  val label: String,
  val appId: String,
  val brandColorHex: Long,
)

data class UpiIntentResponse(
  val status: UpiTxnStatus,
  val txnId: String?,
  val approvalRefNo: String?,
  val txnRef: String?,
  val rawResponse: String,
)

enum class UpiTxnStatus {
  SUCCESS,
  SUBMITTED,
  FAILURE,
  CANCELLED,
}

data class SystemReadinessStatus(
  val mediaVolumePercent: Int,
  val installedUpiApps: List<InstalledUpiApp>,
  val notificationAccessGranted: Boolean = false,
  val listenerConnected: Boolean = false,
  val postNotificationsGranted: Boolean = true,
)

object SystemStatusHelper {

  private val listenerConnectedFlag = AtomicBoolean(false)

  fun setListenerConnected(connected: Boolean) {
    listenerConnectedFlag.set(connected)
  }

  fun checkReadiness(context: Context): SystemReadinessStatus {
    val notifGranted = isNotificationAccessGranted(context)
    if (notifGranted && !listenerConnectedFlag.get()) {
      requestListenerRebind(context)
    }
    return SystemReadinessStatus(
      mediaVolumePercent = getMediaVolumePercent(context),
      installedUpiApps = discoverInstalledUpiApps(context),
      notificationAccessGranted = notifGranted,
      listenerConnected = listenerConnectedFlag.get(),
      postNotificationsGranted = isPostNotificationsGranted(context),
    )
  }

  fun isNotificationAccessGranted(context: Context): Boolean {
    val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
    if (context.packageName in enabledPackages) return true
    val flat =
      runCatching {
        Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
      }.getOrNull().orEmpty()
    return flat.contains(context.packageName)
  }

  fun isPostNotificationsGranted(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }

  fun requestListenerRebind(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      runCatching {
        NotificationListenerService.requestRebind(
          ComponentName(context, UpiNotificationListenerService::class.java),
        )
      }
    }
  }

  fun openNotificationListenerSettings(context: Context) {
    // Android 11+ can open PayChime's own switch directly instead of a long list of apps.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val component = ComponentName(context, UpiNotificationListenerService::class.java)
      val detail =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
          putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      if (runCatching { context.startActivity(detail) }.isSuccess) return
    }
    val intent =
      Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    val launched = runCatching { context.startActivity(intent) }.isSuccess
    if (!launched) {
      openAppDetailsSettings(context)
    }
  }

  /** True when Android will probably grey out Notification access until "Allow restricted settings". */
  fun isLikelyRestrictedInstall(context: Context): Boolean {
    val installer: String? =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching {
          context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        }.getOrNull()
      } else {
        @Suppress("DEPRECATION")
        runCatching { context.packageManager.getInstallerPackageName(context.packageName) }.getOrNull()
      }
    return RestrictedSettingsRules.isLikelyRestricted(Build.VERSION.SDK_INT, installer)
  }

  fun openAppDetailsSettings(context: Context) {
    val intent =
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    runCatching { context.startActivity(intent) }
  }

  fun openBatterySettings(context: Context) {
    val intent =
      Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    val launched = runCatching { context.startActivity(intent) }.isSuccess
    if (!launched) {
      openAppDetailsSettings(context)
    }
  }

  fun getMediaVolumePercent(context: Context): Int {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 100
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    return ((current * 100f) / max).toInt().coerceIn(0, 100)
  }

  fun discoverInstalledUpiApps(context: Context): List<InstalledUpiApp> {
    val pm = context.packageManager
    val probeIntent = Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay"))
    val resolved =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(probeIntent, PackageManager.ResolveInfoFlags.of(0))
      } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(probeIntent, 0)
      }

    return resolved
      .distinctBy { it.activityInfo.packageName }
      .map { info ->
        val pkg = info.activityInfo.packageName
        val known = SupportedUpiApps.findByPackage(pkg)
        val label = known?.displayName ?: info.loadLabel(pm).toString().trim().ifBlank { pkg }
        InstalledUpiApp(
          packageName = pkg,
          label = label,
          appId = known?.id ?: SupportedUpiApps.OTHER_UPI_ID,
          brandColorHex = known?.brandColorHex ?: 0xFF1A73E8,
        )
      }
      .sortedBy { it.label }
  }

  fun buildUpiPaymentUri(
    upiId: String,
    merchantName: String,
    amount: Double? = null,
    note: String = "Payment to $merchantName",
    // A printed or shared QR code is scanned many times, so it must not carry one fixed
    // transaction reference: UPI apps and banks can treat a repeated one as a duplicate.
    txnRef: String? = "PC${System.currentTimeMillis()}",
  ): Uri {
    val builder =
      Uri.Builder()
        .scheme("upi")
        .authority("pay")
        .appendQueryParameter("pa", upiId.trim())
        .appendQueryParameter("pn", merchantName.trim())
        .appendQueryParameter("tn", note.trim())
        .appendQueryParameter("cu", "INR")
    if (!txnRef.isNullOrBlank()) builder.appendQueryParameter("tr", txnRef)
    if (amount != null && amount > 0.0) {
      builder.appendQueryParameter("am", String.format(Locale.US, "%.2f", amount))
    }
    return builder.build()
  }

  fun createUpiLaunchIntent(
    uri: Uri,
    targetPackage: String? = null,
  ): Intent =
    Intent(Intent.ACTION_VIEW, uri).apply {
      if (!targetPackage.isNullOrBlank()) {
        setPackage(targetPackage)
      }
    }

  fun parseUpiResponse(rawResponse: String?): UpiIntentResponse {
    if (rawResponse.isNullOrBlank()) {
      return UpiIntentResponse(
        status = UpiTxnStatus.CANCELLED,
        txnId = null,
        approvalRefNo = null,
        txnRef = null,
        rawResponse = "",
      )
    }

    val params =
      rawResponse
        .split("&")
        .mapNotNull { pair ->
          val idx = pair.indexOf('=')
          if (idx <= 0) null
          else pair.substring(0, idx).lowercase(Locale.ROOT) to pair.substring(idx + 1)
        }
        .toMap()

    val statusRaw = params["status"].orEmpty().uppercase(Locale.ROOT)
    val status =
      when {
        statusRaw == "SUCCESS" -> UpiTxnStatus.SUCCESS
        statusRaw == "SUBMITTED" || statusRaw == "PENDING" -> UpiTxnStatus.SUBMITTED
        statusRaw == "FAILURE" || statusRaw == "FAILED" -> UpiTxnStatus.FAILURE
        else -> UpiTxnStatus.CANCELLED
      }

    return UpiIntentResponse(
      status = status,
      txnId = params["txnid"],
      approvalRefNo = params["approvalrefno"],
      txnRef = params["txnref"],
      rawResponse = rawResponse,
    )
  }

  fun openTtsSettings(context: Context) {
    val intent =
      Intent("com.android.settings.TTS_SETTINGS").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    val launched = runCatching { context.startActivity(intent) }.isSuccess
    if (!launched) {
      val fallback =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      runCatching { context.startActivity(fallback) }
    }
  }

  // ---- Udhar reminders. They only hand the message to the phone's own SMS, WhatsApp and phone
  // apps, so PayChime itself never needs the internet (WhatsApp needs it to deliver, SMS does not).

  /** Opens the SMS app with [message] ready to send to [phone]. */
  fun openSmsComposer(context: Context, phone: String, message: String): Boolean {
    val intent =
      Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(phone))).apply {
        putExtra("sms_body", message)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching { context.startActivity(intent) }.isSuccess
  }

  /**
   * Opens a WhatsApp chat with [whatsAppNumber] (country code and number, digits only) and the
   * message filled in. Returns false when neither WhatsApp nor WhatsApp Business is installed.
   */
  fun openWhatsApp(context: Context, whatsAppNumber: String, message: String): Boolean {
    val uri = Uri.parse("https://wa.me/$whatsAppNumber?text=" + Uri.encode(message))
    return listOf("com.whatsapp", "com.whatsapp.w4b").any { pkg ->
      val intent =
        Intent(Intent.ACTION_VIEW, uri).apply {
          setPackage(pkg)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      runCatching { context.startActivity(intent) }.isSuccess
    }
  }

  /** Opens the dialler with [phone] typed in; the merchant still presses call. */
  fun openDialer(context: Context, phone: String): Boolean {
    val intent =
      Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone))).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching { context.startActivity(intent) }.isSuccess
  }

  /** Lets the merchant pick any app to send [message] with. */
  fun shareText(context: Context, message: String): Boolean {
    val send =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
      }
    val chooser = Intent.createChooser(send, "Send reminder").apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    return runCatching { context.startActivity(chooser) }.isSuccess
  }
}
