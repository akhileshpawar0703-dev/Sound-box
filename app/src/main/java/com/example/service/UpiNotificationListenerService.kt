package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.PayChimeApplication
import kotlin.math.roundToLong

class UpiNotificationListenerService : NotificationListenerService() {

  override fun onListenerConnected() {
    super.onListenerConnected()
    SystemStatusHelper.setListenerConnected(true)
    (applicationContext as? PayChimeApplication)?.syncBackgroundServiceState()
  }

  override fun onListenerDisconnected() {
    super.onListenerDisconnected()
    SystemStatusHelper.setListenerConnected(false)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      runCatching {
        requestRebind(ComponentName(this, UpiNotificationListenerService::class.java))
      }
    }
  }

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    val notification = sbn?.notification ?: return
    val pkg = sbn.packageName ?: return
    if (pkg == packageName) return

    val flags = notification.flags
    if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
    if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return

    val extras = notification.extras ?: return
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
    val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
    val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()

    val body =
      listOfNotNull(bigText, text, subText)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(" ")

    val app = applicationContext as? PayChimeApplication ?: return
    val allowBankSms = app.currentAllowBankSms()

    val parsed =
      com.example.domain.UpiNotificationParser.parse(
        packageName = pkg,
        title = title,
        body = body,
        allowBankSms = allowBankSms,
      ) ?: return

    val fingerprint = "${sbn.key}|${parsed.rawSummary}"
    val amountCents = (parsed.amount * 100.0).roundToLong()
    // The deduplicator lives in the Application so it survives the listener being rebound.
    if (app.paymentDeduplicator.isDuplicate(fingerprint, amountCents, pkg, parsed.isBankOrSms, System.currentTimeMillis())) {
      return
    }

    app.onAutomaticUpiPaymentDetected(parsed)
  }
}
