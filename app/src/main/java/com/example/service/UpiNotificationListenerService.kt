package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.PayChimeApplication
import com.example.domain.CatchUpRules
import com.example.domain.DetectionEntry
import com.example.domain.DetectionOutcome
import com.example.domain.UpiNotificationParser
import kotlin.math.roundToLong
import kotlinx.coroutines.launch

class UpiNotificationListenerService : NotificationListenerService() {

  override fun onListenerConnected() {
    super.onListenerConnected()
    instance = this
    SystemStatusHelper.setListenerConnected(true)
    val app = applicationContext as? PayChimeApplication ?: return
    app.syncBackgroundServiceState()
    // Alerts that arrived while the listener was asleep are still in the notification shade.
    app.applicationScope.launch { runCatching { scanActiveNotifications() } }
  }

  override fun onListenerDisconnected() {
    super.onListenerDisconnected()
    if (instance === this) instance = null
    SystemStatusHelper.setListenerConnected(false)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      runCatching {
        requestRebind(ComponentName(this, UpiNotificationListenerService::class.java))
      }
    }
  }

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    if (sbn != null) handle(sbn, lateScan = false)
  }

  /**
   * Looks through the alerts currently in the notification shade for payments that were never
   * heard. Returns how many recent alerts were examined, or -1 when the shade cannot be read.
   */
  fun scanActiveNotifications(): Int {
    val app = applicationContext as? PayChimeApplication ?: return -1
    val active = runCatching { activeNotifications }.getOrNull() ?: return -1
    val now = System.currentTimeMillis()
    val floor = app.runtimeStore.catchUpFloorMillis
    // Oldest first, so the duplicate check compares each alert with the ones before it.
    val recent = active.filter { CatchUpRules.shouldConsider(it.postTime, now, floor) }.sortedBy { it.postTime }
    recent.forEach { handle(it, lateScan = true) }
    return recent.size
  }

  private fun handle(sbn: StatusBarNotification, lateScan: Boolean) {
    val notification = sbn.notification ?: return
    val pkg = sbn.packageName ?: return
    if (pkg == packageName) return

    val flags = notification.flags
    if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
    if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return

    val extras = notification.extras ?: return
    val title =
      (extras.getCharSequence(Notification.EXTRA_TITLE) ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG))
        ?.toString()
    val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
    val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()

    var parts = listOfNotNull(bigText, text, subText).map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty()) {
      // Some apps put the message in an inbox list or the ticker line instead of the usual text.
      val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.map { it.toString() }.orEmpty()
      parts = (lines + listOfNotNull(notification.tickerText?.toString())).map { it.trim() }.filter { it.isNotEmpty() }
    }
    val body = parts.distinct().joinToString(" ")

    val app = applicationContext as? PayChimeApplication ?: return
    val outcome =
      UpiNotificationParser.evaluate(
        packageName = pkg,
        title = title,
        body = body,
        allowBankSms = app.currentAllowBankSms(),
      )

    val loggable = UpiNotificationParser.isWorthLogging(pkg, title, body)
    val source = UpiNotificationParser.sourceLabel(pkg)
    val snippet = CatchUpRules.snippet(listOfNotNull(title, body).filter { it.isNotBlank() }.joinToString(" - "))
    fun log(result: DetectionOutcome, detail: String) {
      if (loggable) app.recordDetection(DetectionEntry(sbn.postTime, source, snippet, result, detail))
    }

    val parsed = outcome.parsed
    if (parsed == null) {
      log(DetectionOutcome.SKIPPED, outcome.reason)
      return
    }

    val fingerprint = "${sbn.key}|${parsed.rawSummary}"
    val amountCents = (parsed.amount * 100.0).roundToLong()
    // The deduplicator lives in the Application so it survives the listener being rebound.
    // A late scan passes the time the alert was posted, so old alerts are compared fairly.
    val seenAt = if (lateScan) sbn.postTime else System.currentTimeMillis()
    if (app.paymentDeduplicator.isDuplicate(fingerprint, amountCents, pkg, parsed.isBankOrSms, seenAt)) {
      log(DetectionOutcome.DUPLICATE, "Same payment as one already counted")
      return
    }

    app.applicationScope.launch {
      val result =
        app.handleDetectedPayment(
          parsed = parsed,
          timestampMillis = if (lateScan) sbn.postTime else System.currentTimeMillis(),
          lateScan = lateScan,
        )
      when (result) {
        PayChimeApplication.DetectedResult.RECORDED ->
          log(
            if (lateScan) DetectionOutcome.CAUGHT_UP else DetectionOutcome.COUNTED,
            "₹${trimAmount(parsed.amount)} from ${parsed.payerName}",
          )
        PayChimeApplication.DetectedResult.ALREADY_RECORDED ->
          log(DetectionOutcome.DUPLICATE, "Already saved earlier")
        PayChimeApplication.DetectedResult.LISTENING_OFF ->
          log(DetectionOutcome.SKIPPED, "\"Listen to payment alerts\" is switched off in Settings")
      }
    }
  }

  private fun trimAmount(amount: Double): String =
    if (amount % 1.0 == 0.0) amount.toLong().toString() else String.format(java.util.Locale.US, "%.2f", amount)

  companion object {
    @Volatile private var instance: UpiNotificationListenerService? = null

    /** Scans the notification shade now; -1 when the listener is not connected. */
    fun scanNow(): Int = instance?.scanActiveNotifications() ?: -1
  }
}
