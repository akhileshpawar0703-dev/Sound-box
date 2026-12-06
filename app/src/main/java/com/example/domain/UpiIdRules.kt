package com.example.domain

/** Rules for the merchant's own UPI ID (the one printed on the QR code). */
object UpiIdRules {
  /** The sample value shown before the merchant enters a real UPI ID. */
  const val PLACEHOLDER = "mystore@okaxis"

  private val pattern = Regex("""^[a-zA-Z0-9][a-zA-Z0-9._\-]{1,48}@[a-zA-Z][a-zA-Z0-9]{1,24}$""")

  fun isValid(upiId: String): Boolean = pattern.matches(upiId.trim())

  fun isPlaceholder(upiId: String): Boolean = upiId.trim().equals(PLACEHOLDER, ignoreCase = true)

  /** True only for a well formed UPI ID that is not the sample value. */
  fun isUsable(upiId: String): Boolean = isValid(upiId) && !isPlaceholder(upiId)
}
