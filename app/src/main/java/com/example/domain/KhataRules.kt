package com.example.domain

import com.example.data.KhataCustomerEntity
import com.example.data.KhataEntryEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.min

/** What one customer owes right now, worked out from their ledger. */
data class CustomerBalance(
  val customer: KhataCustomerEntity,
  /** Above zero the customer owes the shop; below zero they have paid in advance. */
  val balancePaise: Long,
  val lastActivityMillis: Long,
  /** When the oldest still unpaid udhar was given; 0 when nothing is owed. */
  val oldestUnpaidMillis: Long,
  /** The earliest date by which an unpaid udhar was due; 0 when nothing is owed. */
  val dueMillis: Long,
  val isOverdue: Boolean,
  /** True when [dueMillis] is a date the customer promised, not the default 30 days. */
  val hasPromisedDate: Boolean = false,
)

data class KhataSummary(
  val totalOwedPaise: Long = 0L,
  val customersOwing: Int = 0,
  val overdueCount: Int = 0,
  val overduePaise: Long = 0L,
)

enum class ReminderLanguage(val label: String) {
  ENGLISH("English"),
  HINDI("हिन्दी"),
}

/**
 * The arithmetic and wording of the udhar ledger. Kept free of Android code so that it can be
 * tested on its own; every rupee amount is whole paise.
 */
object KhataRules {
  const val MAX_NAME = 40
  const val MAX_NOTE = 60

  /** Largest single entry accepted: one crore rupees. */
  const val MAX_PAISE = 1_000_000_000L

  /** An udhar with no promised date counts as overdue after this many days. */
  const val DEFAULT_CREDIT_DAYS = 30

  private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
  private val amountPattern = Regex("""^[0-9]{1,9}(\.[0-9]{1,2})?$""")

  /** "1,250.50" or "₹ 500" become whole paise; anything else, including zero, becomes null. */
  fun parseRupeesToPaise(raw: String): Long? {
    val cleaned = raw.filter { !it.isWhitespace() && it != ',' && it != '₹' }
    if (!amountPattern.matches(cleaned)) return null
    val parts = cleaned.split('.')
    val rupees = parts[0].toLongOrNull() ?: return null
    val paise =
      when {
        parts.size < 2 -> 0L
        parts[1].length == 1 -> (parts[1].toLongOrNull() ?: return null) * 10L
        else -> parts[1].toLongOrNull() ?: return null
      }
    val total = rupees * 100L + paise
    return if (total in 1..MAX_PAISE) total else null
  }

  fun formatPaise(paise: Long): String = CurrencyFormatter.formatInr(abs(paise) / 100.0)

  /** Cleans a name or note typed by the merchant. */
  fun cleanText(raw: String, maxLength: Int): String = ProfileRules.cleanText(raw, maxLength)

  /**
   * Works out the balance of one customer. Payments are applied to the oldest udhar first, which
   * is how a shopkeeper thinks about it, so the "oldest unpaid" date and the overdue flag stay
   * honest after part payments.
   */
  fun balanceOf(
    customer: KhataCustomerEntity,
    entries: List<KhataEntryEntity>,
    nowMillis: Long,
  ): CustomerBalance {
    val ordered = entries.sortedWith(compareBy<KhataEntryEntity>({ it.timestampMillis }, { it.id }))
    val open = ArrayDeque<OpenCredit>()
    var advance = 0L

    for (entry in ordered) {
      if (entry.isCredit) {
        var amount = entry.amountPaise
        if (advance > 0L) {
          val used = min(advance, amount)
          advance -= used
          amount -= used
        }
        if (amount > 0L) open.addLast(OpenCredit(amount, entry.timestampMillis, entry.dueMillis))
      } else {
        var payment = entry.amountPaise
        while (payment > 0L && open.isNotEmpty()) {
          val head = open.first()
          val used = min(head.remaining, payment)
          head.remaining -= used
          payment -= used
          if (head.remaining == 0L) open.removeFirst()
        }
        if (payment > 0L) advance += payment
      }
    }

    val owed = open.sumOf { it.remaining }
    val earliest =
      open
        .map { if (it.dueMillis > 0L) it.dueMillis to true else (it.givenMillis + DEFAULT_CREDIT_DAYS * DAY_MILLIS) to false }
        .minByOrNull { it.first }
    val earliestDue = earliest?.first ?: 0L
    return CustomerBalance(
      customer = customer,
      balancePaise = owed - advance,
      lastActivityMillis = ordered.maxOfOrNull { it.timestampMillis } ?: customer.createdAtMillis,
      oldestUnpaidMillis = open.firstOrNull()?.givenMillis ?: 0L,
      dueMillis = earliestDue,
      isOverdue = owed > 0L && earliestDue in 1 until nowMillis,
      hasPromisedDate = earliest?.second ?: false,
    )
  }

  private fun dayWord(days: Int): String = if (days == 1) "1 day" else "$days days"

  /** One plain line that says where this customer stands, for lists and the ledger header. */
  fun statusText(balance: CustomerBalance, nowMillis: Long): String =
    when {
      balance.balancePaise < 0L -> "Paid in advance"
      balance.balancePaise == 0L -> "All clear"
      balance.isOverdue && balance.hasPromisedDate ->
        "Overdue by " + dayWord(maxOf(1, daysBetween(balance.dueMillis, nowMillis)))
      balance.hasPromisedDate -> {
        val daysLeft = ((balance.dueMillis - nowMillis + DAY_MILLIS - 1) / DAY_MILLIS).toInt()
        if (daysLeft <= 1) "Due soon" else "Due in $daysLeft days"
      }
      else -> {
        val days = daysBetween(balance.oldestUnpaidMillis, nowMillis)
        when (days) {
          0 -> "Udhar today"
          1 -> "Udhar since yesterday"
          else -> "Udhar for $days days"
        }
      }
    }

  /** Everybody's balance, the biggest dues first and settled customers last. */
  fun balances(
    customers: List<KhataCustomerEntity>,
    entries: List<KhataEntryEntity>,
    nowMillis: Long,
  ): List<CustomerBalance> {
    val byCustomer = entries.groupBy { it.customerId }
    return customers
      .map { balanceOf(it, byCustomer[it.id].orEmpty(), nowMillis) }
      .sortedWith(
        compareByDescending<CustomerBalance> { it.balancePaise }
          .thenBy { it.customer.name.lowercase(Locale.ROOT) },
      )
  }

  fun summarize(balances: List<CustomerBalance>): KhataSummary {
    val owing = balances.filter { it.balancePaise > 0L }
    val overdue = owing.filter { it.isOverdue }
    return KhataSummary(
      totalOwedPaise = owing.sumOf { it.balancePaise },
      customersOwing = owing.size,
      overdueCount = overdue.size,
      overduePaise = overdue.sumOf { it.balancePaise },
    )
  }

  /** Whole days between two moments, never negative. */
  fun daysBetween(fromMillis: Long, toMillis: Long): Int =
    if (toMillis <= fromMillis) 0 else ((toMillis - fromMillis) / DAY_MILLIS).toInt()

  /** The promised date for "pay within [days] days"; 0 means no date. */
  fun dueAfterDays(days: Int, nowMillis: Long): Long =
    if (days <= 0) 0L else nowMillis + days * DAY_MILLIS

  /**
   * The text sent to a customer. It names the shop and the amount and, when the merchant has a
   * real UPI ID, tells the customer where to pay. The tone is polite on purpose.
   */
  fun reminderMessage(
    language: ReminderLanguage,
    shopName: String,
    customerName: String,
    balancePaise: Long,
    upiId: String?,
  ): String {
    val amount = formatPaise(balancePaise)
    val shop = shopName.trim()
    val customer = customerName.trim()
    val upiLine = upiId?.trim()?.takeIf { it.isNotEmpty() }
    return when (language) {
      ReminderLanguage.ENGLISH ->
        buildString {
          append("Hello ").append(customer).append(", ")
          append("this is a gentle reminder from ").append(if (shop.isEmpty()) "our shop" else shop)
          append(". Your pending udhar balance is ").append(amount).append(". ")
          append("Please pay when you can.")
          if (upiLine != null) append(" UPI: ").append(upiLine).append('.')
          append(" Thank you!")
        }
      ReminderLanguage.HINDI ->
        buildString {
          append("नमस्ते ").append(customer).append(" जी, ")
          append(if (shop.isEmpty()) "हमारी दुकान" else shop).append(" की ओर से याद दिलाना है कि ")
          append("आपका ").append(amount).append(" उधार बाकी है। ")
          append("कृपया सुविधा से भुगतान कर दें।")
          if (upiLine != null) append(" UPI: ").append(upiLine).append('।')
          append(" धन्यवाद!")
        }
    }
  }

  /** The number WhatsApp needs: country code and ten digits, or null when there is no valid number. */
  fun whatsAppNumber(phone: String): String? {
    val normalized = ProfileRules.normalizePhone(phone)
    return if (normalized.length == 10 && ProfileRules.isValidPhone(normalized)) "91$normalized" else null
  }

  /** A CSV of every ledger line, with the running balance, for the merchant's own records or accountant. */
  fun buildCsv(
    customers: List<KhataCustomerEntity>,
    entries: List<KhataEntryEntity>,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): String {
    val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
    val names = customers.associateBy { it.id }
    val out = StringBuilder("﻿").append(CSV_HEADER).append("\r\n")
    val running = HashMap<Long, Long>()
    entries
      .sortedWith(compareBy<KhataEntryEntity>({ it.timestampMillis }, { it.id }))
      .forEach { entry ->
        val customer = names[entry.customerId] ?: return@forEach
        val signed = if (entry.isCredit) entry.amountPaise else -entry.amountPaise
        val balance = (running[entry.customerId] ?: 0L) + signed
        running[entry.customerId] = balance
        val cells =
          listOf(
            dateFormat.format(Date(entry.timestampMillis)),
            customer.name,
            customer.phone,
            if (entry.isCredit) "Udhar given" else "Payment received",
            paiseToPlain(entry.amountPaise),
            paiseToPlain(balance),
            if (entry.dueMillis > 0L) dateFormat.format(Date(entry.dueMillis)) else "",
            entry.note,
          )
        out.append(cells.joinToString(",") { CsvExporter.escape(it) }).append("\r\n")
      }
    return out.toString()
  }

  const val CSV_HEADER = "Date,Customer,Phone,Type,Amount (INR),Balance after (INR),Due date,Note"

  private fun paiseToPlain(paise: Long): String {
    val sign = if (paise < 0) "-" else ""
    val value = abs(paise)
    return String.format(Locale.US, "%s%d.%02d", sign, value / 100, value % 100)
  }

  private class OpenCredit(var remaining: Long, val givenMillis: Long, val dueMillis: Long)
}
