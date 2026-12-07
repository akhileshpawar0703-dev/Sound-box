package com.example.domain

/** What the home-screen widget shows, already turned into text. */
data class WidgetModel(
  val shopName: String,
  val totalText: String,
  val countText: String,
  /** Empty when nobody owes anything, so the widget hides the line. */
  val udharText: String,
  val muted: Boolean,
  val hidden: Boolean,
)

/** The wording and privacy choices for the widget, free of Android code so they can be tested. */
object WidgetRules {
  const val MASK = "₹ ••••"

  /**
   * A widget sits on the home screen where anyone can glance at it, so amounts are hidden whenever
   * the merchant chose to hide amounts or protects the app with a lock.
   */
  fun shouldHideAmounts(hideAmounts: Boolean, appLockEnabled: Boolean): Boolean = hideAmounts || appLockEnabled

  fun countText(count: Int): String =
    when {
      count <= 0 -> "No payments yet today"
      count == 1 -> "1 payment today"
      else -> "$count payments today"
    }

  fun build(
    shopName: String,
    todayTotal: Double,
    todayCount: Int,
    udharOwedPaise: Long,
    udharCustomers: Int,
    muted: Boolean,
    hideAmounts: Boolean,
    appLockEnabled: Boolean,
  ): WidgetModel {
    val hidden = shouldHideAmounts(hideAmounts, appLockEnabled)
    val name = shopName.trim().ifEmpty { "PayChime" }
    val udhar =
      if (udharCustomers <= 0 || udharOwedPaise <= 0L) {
        ""
      } else {
        "Udhar baaki " + (if (hidden) MASK else KhataRules.formatPaise(udharOwedPaise)) +
          " · $udharCustomers customer" + (if (udharCustomers == 1) "" else "s")
      }
    return WidgetModel(
      shopName = name,
      totalText = if (hidden) MASK else CurrencyFormatter.formatInr(todayTotal),
      countText = countText(todayCount),
      udharText = udhar,
      muted = muted,
      hidden = hidden,
    )
  }
}
