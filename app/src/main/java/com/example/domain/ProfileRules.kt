package com.example.domain

/** Cleaning and checking of the shop profile fields the merchant types in. */
object ProfileRules {
  const val MAX_SHOP_NAME = 28
  const val MAX_OWNER_NAME = 40
  const val MAX_ADDRESS = 80

  private val indianMobile = Regex("[6-9][0-9]{9}")
  private val whitespace = Regex("\\s+")

  /** Removes control characters and doubled spaces, then cuts to [maxLength]. */
  fun cleanText(raw: String, maxLength: Int): String =
    raw.filter { !it.isISOControl() }.replace(whitespace, " ").trim().take(maxLength).trim()

  /**
   * Keeps only the ten digits of an Indian mobile number, so "+91 98765 43210" and
   * "098765 43210" both become "9876543210".
   */
  fun normalizePhone(raw: String): String {
    var digits = raw.filter { it.isDigit() }
    if (digits.length >= 12 && digits.startsWith("91")) digits = digits.drop(2)
    if (digits.length == 11 && digits.startsWith("0")) digits = digits.drop(1)
    return digits.take(10)
  }

  /** The phone number is optional, so empty is fine; otherwise it must be a valid mobile number. */
  fun isValidPhone(normalized: String): Boolean = normalized.isEmpty() || indianMobile.matches(normalized)
}
