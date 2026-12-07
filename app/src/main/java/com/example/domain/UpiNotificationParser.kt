package com.example.domain

import com.example.model.SupportedUpiApps
import java.util.Locale
import kotlin.math.roundToLong

data class ParsedUpiNotification(
  val amount: Double,
  val payerName: String,
  val appId: String,
  val appName: String,
  val rawSummary: String,
  /** The payer's real UPI ID when the alert contains one, otherwise empty. */
  val payerVpa: String = "",
  /** True when the alert came from an SMS app or a bank app instead of a UPI app. */
  val isBankOrSms: Boolean = false,
)

object UpiNotificationParser {

  private val smsAndBankPackages =
    mapOf(
      "com.google.android.apps.messaging" to ("bank_sms" to "Bank SMS"),
      "com.samsung.android.messaging" to ("bank_sms" to "Bank SMS"),
      "com.android.mms" to ("bank_sms" to "Bank SMS"),
      "com.oneplus.mms" to ("bank_sms" to "Bank SMS"),
      "com.miui.mms" to ("bank_sms" to "Bank SMS"),
      "com.truecaller" to ("bank_sms" to "Bank SMS"),
      "com.sbi.lotusintouch" to ("sbi_yono" to "SBI YONO"),
      "com.sbi.SBIFreedomPlus" to ("sbi_yono" to "SBI YONO"),
      "com.csam.icici.bank.imobile" to ("icici" to "iMobile Pay"),
      "com.snapwork.hdfc" to ("hdfc" to "HDFC Bank"),
      "com.axis.mobile" to ("axis" to "Axis Mobile"),
      "com.msf.kbank.mobile" to ("kotak" to "Kotak Bank"),
      "com.bob.bobworld" to ("bob" to "bob World"),
      "com.freecharge.android" to ("freecharge" to "Freecharge"),
      "com.myairtelapp" to ("airtel" to "Airtel Thanks"),
    )

  private val negativeKeywords =
    listOf(
      "paid to ",
      "sent to ",
      "you paid",
      "you sent",
      "debited",
      "withdrawn",
      "spent",
      "transferred to",
      "payment to ",
      "autopay",
      "auto-pay",
      "mandate",
      "emi ",
      "bill due",
      "due on",
      "requested",
      "requesting",
      "collect request",
      "approve",
      "declined",
      "decline",
      "failed",
      "unsuccessful",
      "expired",
      "pending",
      "cashback",
      "scratch card",
      "reward",
      "win up to",
      "upto ₹",
      "upto rs",
      "up to ₹",
      "up to rs",
      "win ₹",
      "get ₹",
      "flat ₹",
      "offer",
      "loan",
      "otp",
      "verification code",
      // Business apps also announce money moving to the bank and daily summaries. Those are not
      // new customer payments and must not be spoken or added to today's total.
      "settlement",
      "settled to",
      "settled in",
      "has been settled",
      "will be settled",
      "payout",
      "total collection",
      "today's collection",
      "todays collection",
      "daily summary",
      "weekly summary",
      "monthly summary",
      "total received",
      "total payments",
      "statement",
    )

  private val positiveKeywords =
    listOf(
      "paid you",
      "sent you",
      "has paid",
      "received",
      "credited",
      "deposited",
      "money received",
      "payment received",
      "credit alert",
      "added to your",
      "settled",
    )

  // 1500, 1,500, 12,34,567.89. The plain digit run must come first: if the grouped form were
  // tried first it would stop after three digits and turn 1500 into 150.
  private const val AMOUNT_PATTERN = """([0-9]+(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?)"""

  // A UPI ID such as rahul.s@oksbi. The lookahead keeps the start of an email address
  // (x@gmail.com) from being mistaken for one.
  private const val VPA_PATTERN = """[a-z0-9][a-z0-9._\-]{1,48}@[a-z][a-z0-9]{1,24}(?![a-z0-9]|\.[a-z0-9])"""

  private val currencyAmountRegex =
    Regex(
      """(?:₹|(?<![a-z])(?:rs\.?|inr))\s*$AMOUNT_PATTERN""",
      RegexOption.IGNORE_CASE,
    )

  private val suffixAmountRegex =
    Regex(
      """\b$AMOUNT_PATTERN\s*(?:rupees|rs\.?|inr)\b""",
      RegexOption.IGNORE_CASE,
    )

  // "Avl Bal Rs 45,000" must never be read as the payment amount.
  private val balanceSegmentRegex =
    Regex(
      """\b(?:(?:avl|avail|available|total|ledger|clear|closing|current)\.?\s+)?bal(?:ance)?\b[\s.:=\-]*(?:is|of)?[\s.:=\-]*(?:₹|rs\.?|inr)?\s*[0-9][0-9,]*(?:\.[0-9]{1,2})?""",
      RegexOption.IGNORE_CASE,
    )

  private val vpaRegex = Regex(VPA_PATTERN, RegexOption.IGNORE_CASE)

  private val payerVpaRegex =
    Regex(
      """\b(?:from|by|linked to|sender)\s+(?:vpa\s+|upi\s+id\s+|id\s+)?($VPA_PATTERN)""",
      RegexOption.IGNORE_CASE,
    )

  // "sent to you" is a credit, so it must not trip the "sent to" debit rule.
  private val toYouRegex = Regex("""\b(sent|paid|transferred)\s+to\s+you\b""")

  private val creditMarkerRegex = Regex("""\bcr\.?\b""", RegexOption.IGNORE_CASE)

  // Whole-word matching stops a keyword firing inside another word ("otp" in "Hotpot Cafe").
  // Entries with a trailing space in the list above are whole words.
  private val negativePatterns: List<Regex> =
    negativeKeywords.map { phrase ->
      val trimmed = phrase.trim()
      val leading = if (trimmed.first().isLetterOrDigit()) """\b""" else ""
      val trailing = if (phrase.endsWith(" ")) """\b""" else ""
      Regex(leading + Regex.escape(trimmed) + trailing, RegexOption.IGNORE_CASE)
    }

  private val paidYouPayerRegex =
    Regex(
      """^([A-Za-z][A-Za-z .]{1,34}?)\s+(?:paid you|sent you|has paid)\b""",
      RegexOption.IGNORE_CASE,
    )

  private val fromPayerRegex =
    Regex(
      """\b(?:from|by)\s+([A-Za-z][A-Za-z .]{1,34}?)(?:\s+(?:on|via|through|using|upi|ref|utr|at|for|to)\b|[.,!]|$)""",
      RegexOption.IGNORE_CASE,
    )

  private val genericTitles =
    setOf(
      "payment received",
      "money received",
      "upi payment",
      "transaction alert",
      "credit alert",
      "google pay",
      "phonepe",
      "phonepe business",
      "paytm",
      "paytm for business",
      "bhim",
      "amazon pay",
      "cred",
      "whatsapp",
      "messages",
    )

  /** The result of reading one alert: the payment, or the reason it was not counted. */
  data class ParseOutcome(val parsed: ParsedUpiNotification?, val reason: String)

  fun parse(
    packageName: String,
    title: String?,
    body: String?,
    allowBankSms: Boolean = true,
  ): ParsedUpiNotification? = evaluate(packageName, title, body, allowBankSms).parsed

  /** True for alerts from a UPI app, a bank app or an SMS app: the only ones PayChime reads. */
  fun isPaymentSource(packageName: String): Boolean =
    SupportedUpiApps.findByPackage(packageName) != null || smsAndBankPackages.containsKey(packageName)

  /** A readable name for where an alert came from. */
  fun sourceLabel(packageName: String): String =
    SupportedUpiApps.findByPackage(packageName)?.displayName
      ?: smsAndBankPackages[packageName]?.second
      ?: packageName

  /**
   * Whether an alert is worth showing in the "why was my payment not heard" list. Chat, shopping
   * and SMS apps carry private messages, so only alerts that talk about money and UPI are kept,
   * and anything that looks like a one-time code is never kept.
   */
  fun isWorthLogging(packageName: String, title: String?, body: String?): Boolean {
    if (!isPaymentSource(packageName)) return false
    val text = (title.orEmpty() + " " + body.orEmpty()).lowercase(Locale.ROOT)
    if (text.contains("otp") || text.contains("verification code") || text.contains("password")) return false
    val knownApp = SupportedUpiApps.findByPackage(packageName)
    if (knownApp != null && !knownApp.requiresUpiContext) return true
    // Chat, shopping and SMS apps are only kept when the text itself talks about UPI.
    return text.contains("upi") || text.contains("paid you")
  }

  fun evaluate(
    packageName: String,
    title: String?,
    body: String?,
    allowBankSms: Boolean = true,
  ): ParseOutcome {
    fun skip(reason: String) = ParseOutcome(null, reason)

    val cleanTitle = title?.trim().orEmpty()
    val cleanBody = body?.trim().orEmpty()
    val combined = listOf(cleanTitle, cleanBody).filter { it.isNotBlank() }.joinToString(" ")
    if (combined.isBlank()) return skip("The alert had no text")

    val lower = toYouRegex.replace(combined.lowercase(Locale.ROOT), "$1 you")

    val knownUpiApp = SupportedUpiApps.findByPackage(packageName)
    val bankOrSmsApp = smsAndBankPackages[packageName]
    val isSmsPackage = bankOrSmsApp?.first == "bank_sms"
    if (isSmsPackage && !allowBankSms) return skip("Bank SMS alerts are switched off in Settings")

    val strongUpiContext = lower.contains("upi") || lower.contains("vpa") || vpaRegex.containsMatchIn(lower)
    val paidPhrase =
      lower.contains("paid you") || lower.contains("money received") || lower.contains("payment received")
    val mentionsUpi = strongUpiContext || paidPhrase

    val appPair: Pair<String, String> =
      when {
        knownUpiApp != null -> {
          // Chat, shopping and rewards apps also use these package names.
          if (knownUpiApp.requiresUpiContext && !mentionsUpi && !lower.contains("sent you")) {
            return skip("A message from a chat or shopping app, with no payment wording")
          }
          knownUpiApp.id to knownUpiApp.displayName
        }
        bankOrSmsApp != null -> {
          // Salary, interest and refund credits are not customer payments: insist on UPI wording.
          if (!strongUpiContext) return skip("A bank message without \"UPI\" in it (salary, interest and refunds are skipped on purpose)")
          bankOrSmsApp
        }
        mentionsUpi -> SupportedUpiApps.OTHER_UPI_ID to "UPI App"
        else -> return skip("Not from a payment app")
      }

    // Reject debits, requests, OTPs, and promotional notifications
    val blockedBy = negativePatterns.indexOfFirst { it.containsMatchIn(lower) }
    if (blockedBy >= 0) {
      return skip("Looks like a debit, request, offer or summary (it contains \"${negativeKeywords[blockedBy].trim()}\")")
    }

    // Require an incoming/credit signal
    val hasPositiveSignal =
      positiveKeywords.any { lower.contains(it) } || creditMarkerRegex.containsMatchIn(lower)
    if (!hasPositiveSignal) {
      return skip("No \"received\", \"paid you\" or \"credited\" wording")
    }

    val amount = extractAmount(combined) ?: return skip("No rupee amount found in the text")
    if (amount < 1.0 || amount > 500_000.0) return skip("The amount is outside ₹1 to ₹5,00,000")

    val payerName = extractPayerName(cleanTitle, cleanBody, isSmsOrBank = bankOrSmsApp != null)

    return ParseOutcome(
      ParsedUpiNotification(
        amount = amount,
        payerName = payerName,
        appId = appPair.first,
        appName = appPair.second,
        rawSummary = combined.take(160),
        payerVpa = payerVpaRegex.find(combined)?.groupValues?.getOrNull(1)?.lowercase(Locale.ROOT).orEmpty(),
        isBankOrSms = bankOrSmsApp != null,
      ),
      "Counted",
    )
  }

  private fun extractAmount(text: String): Double? {
    val cleaned = balanceSegmentRegex.replace(text, " ")
    val match = currencyAmountRegex.find(cleaned) ?: suffixAmountRegex.find(cleaned) ?: return null
    val numeric = match.groupValues.getOrNull(1)?.replace(",", "") ?: return null
    val parsed = numeric.toDoubleOrNull() ?: return null
    return (parsed * 100.0).roundToLong() / 100.0
  }

  private fun extractPayerName(
    title: String,
    body: String,
    isSmsOrBank: Boolean,
  ): String {
    for (segment in listOf(body, title)) {
      if (segment.isBlank()) continue
      paidYouPayerRegex.find(segment)?.groupValues?.getOrNull(1)?.trim()?.let { candidate ->
        if (isValidPayerCandidate(candidate)) return formatName(candidate)
      }
      fromPayerRegex.find(segment)?.groupValues?.getOrNull(1)?.trim()?.let { candidate ->
        if (isValidPayerCandidate(candidate)) return formatName(candidate)
      }
    }

    if (
      !isSmsOrBank &&
        title.length in 3..34 &&
        !title.any { it.isDigit() } &&
        title.lowercase(Locale.ROOT) !in genericTitles
    ) {
      return formatName(title)
    }

    return if (isSmsOrBank) "Bank UPI Credit" else "UPI Customer"
  }

  private fun isValidPayerCandidate(candidate: String): Boolean {
    val lower = candidate.lowercase(Locale.ROOT).trim()
    if (lower.length < 2) return false
    if (lower in genericTitles) return false
    if (lower.startsWith("your ") || lower == "upi" || lower == "bank") return false
    return true
  }

  private fun formatName(raw: String): String =
    raw
      .trim()
      .split(Regex("\\s+"))
      .filter { it.isNotEmpty() }
      .take(3)
      .joinToString(" ") { word ->
        // Banks often send names in capitals (RAHUL SHARMA); read them as ordinary names.
        val shouted = word.length > 1 && word.all { it.isLetter() } && word.none { it.isLowerCase() }
        val base = if (shouted) word.lowercase(Locale.ROOT) else word
        base.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
      }
}
