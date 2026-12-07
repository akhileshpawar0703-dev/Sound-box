package com.example.domain

import com.example.model.AnnounceStyle
import com.example.model.SoundboxLanguage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object CurrencyFormatter {

  fun formatInr(amount: Double): String {
    val roundedCents = (amount * 100.0).roundToLong()
    val rupees = roundedCents / 100
    val paise = (roundedCents % 100).toInt()
    val grouped = formatIndianInteger(rupees)
    return if (paise == 0) {
      "₹$grouped"
    } else {
      "₹$grouped.${paise.toString().padStart(2, '0')}"
    }
  }

  private fun formatIndianInteger(value: Long): String {
    val raw = value.toString()
    if (raw.length <= 3) return raw
    val lastThree = raw.takeLast(3)
    val rest = raw.dropLast(3)
    val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
    return "$groupedRest,$lastThree"
  }

  /** Midnight at the start of the month that [nowMillis] falls in. */
  fun startOfMonth(nowMillis: Long): Long =
    Calendar.getInstance().apply {
      timeInMillis = nowMillis
      set(Calendar.DAY_OF_MONTH, 1)
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

  fun formatTime(timestampMillis: Long): String {
    val formatter = SimpleDateFormat("h:mm a", Locale.ENGLISH)
    return formatter.format(Date(timestampMillis))
  }

  fun formatFullDateTime(timestampMillis: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.ENGLISH)
    return formatter.format(Date(timestampMillis))
  }

  fun isToday(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean =
    timestampMillis >= startOfDay(nowMillis) && timestampMillis < startOfDay(nowMillis, daysAgo = -1)

  /** Midnight at the start of the day [daysAgo] days before [nowMillis] (negative = later days). */
  fun startOfDay(nowMillis: Long, daysAgo: Int = 0): Long =
    Calendar.getInstance()
      .apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, -daysAgo)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
      .timeInMillis

  /** Short label for charts: 850, 1.2k, 12k, 1.5L, 2Cr. */
  fun formatCompact(amount: Double): String {
    fun one(value: Double, unit: String) = String.format(Locale.US, "%.1f", value).removeSuffix(".0") + unit
    return when {
      amount >= 10_000_000.0 -> one(amount / 10_000_000.0, "Cr")
      amount >= 100_000.0 -> one(amount / 100_000.0, "L")
      amount >= 1_000.0 -> one(amount / 1_000.0, "k")
      else -> amount.roundToLong().toString()
    }
  }
}

object SpeechPhraseFormatter {

  private val ones =
    arrayOf(
      "",
      "one",
      "two",
      "three",
      "four",
      "five",
      "six",
      "seven",
      "eight",
      "nine",
      "ten",
      "eleven",
      "twelve",
      "thirteen",
      "fourteen",
      "fifteen",
      "sixteen",
      "seventeen",
      "eighteen",
      "nineteen",
    )

  private val tens =
    arrayOf(
      "",
      "",
      "twenty",
      "thirty",
      "forty",
      "fifty",
      "sixty",
      "seventy",
      "eighty",
      "ninety",
    )

  fun numberToIndianWords(n: Long): String {
    if (n <= 0L) return "zero"
    val parts = mutableListOf<String>()
    var rem = n

    val scales =
      listOf(
        10_000_000L to "crore",
        100_000L to "lakh",
        1_000L to "thousand",
        100L to "hundred",
      )

    for ((divisor, label) in scales) {
      if (rem >= divisor) {
        parts.add("${numberToIndianWords(rem / divisor)} $label")
        rem %= divisor
      }
    }
    if (rem > 0) {
      parts.add(twoDigits(rem.toInt()))
    }
    return parts.joinToString(" ")
  }

  private fun twoDigits(n: Int): String =
    if (n < 20) {
      ones[n]
    } else {
      val ten = tens[n / 10]
      val one = ones[n % 10]
      if (one.isEmpty()) ten else "$ten $one"
    }

  private fun splitAmount(amount: Double): Pair<Long, Int> {
    val rounded = (amount * 100.0).roundToLong()
    return (rounded / 100L) to (rounded % 100L).toInt()
  }

  /** "two thousand rupees and fifty paise", or just "fifty paise" below one rupee. */
  private fun englishAmount(rupees: Long, paise: Int): String {
    val paiseWords = numberToIndianWords(paise.toLong())
    if (rupees == 0L && paise > 0) return "$paiseWords paise"
    val rupeeWords = numberToIndianWords(rupees)
    val rupeeUnit = if (rupees == 1L) "rupee" else "rupees"
    return if (paise > 0) "$rupeeWords $rupeeUnit and $paiseWords paise" else "$rupeeWords $rupeeUnit"
  }

  private fun localAmount(rupees: Long, paise: Int, language: SoundboxLanguage): String {
    if (rupees == 0L && paise > 0) return "$paise ${language.paiseUnit}"
    val paisePart = if (paise > 0) " $paise ${language.paiseUnit}" else ""
    return "$rupees ${language.rupeeUnit}$paisePart"
  }

  private fun cleanAppName(appName: String?): String? =
    appName
      ?.filter { it.isLetterOrDigit() || it == ' ' || it == '.' || it == '-' }
      ?.trim()
      ?.take(24)
      ?.takeIf { it.isNotEmpty() }

  /**
   * The closing line the merchant wants customers to hear, for example "Thank you, visit again".
   * Control characters are dropped, it is cut to 80 characters and it always ends with a stop so the
   * voice pauses properly.
   */
  fun cleanThankYou(raw: String?): String? {
    val text =
      raw
        ?.filter { !it.isISOControl() }
        ?.replace(Regex("\\s+"), " ")
        ?.trim()
        ?.take(80)
        ?.trim()
        .orEmpty()
    if (text.isEmpty()) return null
    return if (text.last() in ".!?।") text else "$text."
  }

  /** Names the notification parser uses when it could not read who paid. */
  private val genericPayers = setOf("upi customer", "bank upi credit", "counter qr customer", "customer")

  /**
   * A payer name that is safe and pleasant to say aloud: letters, spaces, dots and hyphens only,
   * at most 24 characters. Returns null for placeholders such as "UPI Customer" or for text
   * that is not a name (a handle with numbers, for example).
   */
  fun cleanPayerName(raw: String?): String? {
    // A UPI handle or anything with digits is not a name worth reading out.
    if (raw == null || raw.any { it.isDigit() || it == '@' }) return null
    val text =
      raw
        .filter { it.isLetter() || it == ' ' || it == '.' || it == '-' }
        ?.replace(Regex("\\s+"), " ")
        ?.trim()
        ?.take(24)
        ?.trim()
        .orEmpty()
    if (text.length < 2) return null
    if (text.lowercase() in genericPayers || text.lowercase().startsWith("upi collect")) return null
    return text
  }

  fun formatAnnouncement(
    amount: Double,
    language: SoundboxLanguage,
    appName: String? = null,
    bigPayment: Boolean = false,
    thankYou: String? = null,
    style: AnnounceStyle = AnnounceStyle.STANDARD,
    payerName: String? = null,
  ): String {
    val (rupees, paise) = splitAmount(amount)
    val payer = if (style == AnnounceStyle.DETAILED) cleanPayerName(payerName) else null
    val app = if (style == AnnounceStyle.SHORT) null else cleanAppName(appName)

    val core =
      if (language == SoundboxLanguage.EN) {
        val where = if (app != null) " ${language.onApp(app)}" else ""
        val who = if (payer != null) " ${language.fromPayer(payer)}" else ""
        when (style) {
          AnnounceStyle.SHORT -> "${englishAmount(rupees, paise)} received."
          else -> "Payment received$who$where. ${englishAmount(rupees, paise)}."
        }
      } else {
        val where = if (app != null) "${language.onApp(app)} " else ""
        val who = if (payer != null) "${language.fromPayer(payer)} " else ""
        "$who$where${localAmount(rupees, paise, language)} ${language.receivedSuffix}"
      }

    val closing = cleanThankYou(thankYou)
    return buildString {
      if (bigPayment) append(language.bigPayment.trimEnd('.', '।')).append(". ")
      append(core)
      if (closing != null) {
        if (!core.endsWith(".")) append('.')
        append(' ').append(closing)
      }
    }
  }

  /** The line spoken when the merchant asks for today's total. */
  fun formatDailyTotal(total: Double, count: Int, language: SoundboxLanguage): String {
    if (count <= 0) return language.noPaymentsToday
    val (rupees, paise) = splitAmount(total)
    return if (language == SoundboxLanguage.EN) {
      val countWords = numberToIndianWords(count.toLong())
      val noun = if (count == 1) "payment" else "payments"
      "${language.todayPrefix} ${englishAmount(rupees, paise)}, from $countWords $noun."
    } else {
      "${language.todayPrefix} ${localAmount(rupees, paise, language)}, $count ${language.paymentsWord}"
    }
  }
}
