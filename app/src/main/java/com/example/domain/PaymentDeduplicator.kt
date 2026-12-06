package com.example.domain

/**
 * Decides whether a detected payment has already been announced.
 *
 * One payment can reach the phone several times: the UPI app may update its notification, and the
 * bank SMS usually follows the app alert by 10 to 60 seconds. Two different customers paying the
 * same amount through the same app must still both be announced, so the windows differ:
 *
 *  - the same notification again: [sameNotificationWindowMs]
 *  - the same amount from two different UPI apps: [crossAppWindowMs]
 *  - the same amount from a UPI app and an SMS or bank app (or two SMS apps): [appVsBankWindowMs]
 */
class PaymentDeduplicator(
  private val sameNotificationWindowMs: Long = 30_000L,
  private val crossAppWindowMs: Long = 5_000L,
  private val appVsBankWindowMs: Long = 90_000L,
) {

  private class Seen(
    val key: String,
    val amountCents: Long,
    val sourcePackage: String,
    val isBankOrSms: Boolean,
    val atMillis: Long,
  )

  private val recent = ArrayDeque<Seen>()

  @Synchronized
  fun isDuplicate(
    key: String,
    amountCents: Long,
    sourcePackage: String,
    isBankOrSms: Boolean,
    nowMillis: Long,
  ): Boolean {
    val keepFor = maxOf(sameNotificationWindowMs, crossAppWindowMs, appVsBankWindowMs)
    while (recent.isNotEmpty() && nowMillis - recent.first().atMillis > keepFor) {
      recent.removeFirst()
    }

    val sameNotification =
      recent.any { it.key == key && nowMillis - it.atMillis < sameNotificationWindowMs }
    val sameMoneyElsewhere =
      recent.any {
        it.amountCents == amountCents &&
          it.sourcePackage != sourcePackage &&
          nowMillis - it.atMillis < (if (it.isBankOrSms || isBankOrSms) appVsBankWindowMs else crossAppWindowMs)
      }
    if (sameNotification || sameMoneyElsewhere) return true

    recent.addLast(Seen(key, amountCents, sourcePackage, isBankOrSms, nowMillis))
    return false
  }
}
