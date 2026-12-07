package com.example.domain

import com.example.data.PaymentEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Turns payments into a CSV file that opens in Excel, Google Sheets or any accounting tool. */
object CsvExporter {
  const val HEADER = "Date,Time,Amount (INR),Payer,UPI ID,App,Type"

  fun build(payments: List<PaymentEntity>, timeZone: TimeZone = TimeZone.getDefault()): String {
    val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
    val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US).apply { this.timeZone = timeZone }

    // The leading byte-order mark lets Excel read Hindi and other non-English payer names.
    val out = StringBuilder("﻿").append(HEADER).append("\r\n")
    payments.sortedBy { it.timestampMillis }.forEach { payment ->
      val moment = Date(payment.timestampMillis)
      val cells =
        listOf(
          dateFormat.format(moment),
          timeFormat.format(moment),
          String.format(Locale.US, "%.2f", payment.amount),
          payment.payerName,
          payment.upiHandle,
          payment.appName,
          if (payment.isSimulated) "Demo" else "Live",
        )
      out.append(cells.joinToString(",") { escape(it) }).append("\r\n")
    }
    return out.toString()
  }

  /**
   * Payer names come from notifications that anyone can send, so a name such as "=HYPERLINK(...)"
   * must never run as a spreadsheet formula. Cells that start with a formula character get a
   * leading apostrophe, which makes spreadsheets treat them as plain text.
   */
  fun escape(raw: String): String {
    var value = raw.replace("\r", " ").replace("\n", " ")
    if (value.isNotEmpty() && value[0] in "=+-@\t") value = "'$value"
    return if (value.any { it == ',' || it == '"' }) {
      "\"" + value.replace("\"", "\"\"") + "\""
    } else {
      value
    }
  }
}
