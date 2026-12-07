package com.example

import com.example.data.PaymentEntity
import com.example.domain.CsvExporter
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {
  private val utc = TimeZone.getTimeZone("UTC")

  private fun payment(
    amount: Double,
    payer: String,
    handle: String = "",
    app: String = "Google Pay",
    demo: Boolean = false,
    at: Long = 1_700_000_000_000L,
  ) =
    PaymentEntity(
      amount = amount,
      payerName = payer,
      upiHandle = handle,
      appId = "gpay",
      appName = app,
      isSimulated = demo,
      timestampMillis = at,
    )

  @Test
  fun `rows are written oldest first with date time and two decimals`() {
    val csv =
      CsvExporter.build(
        listOf(
          payment(250.0, "Priya Patel", "priya@okaxis", at = 1_700_000_100_000L),
          payment(1500.5, "Rahul Sharma", at = 1_700_000_000_000L),
        ),
        utc,
      )
    val lines = csv.removePrefix("﻿").trimEnd().split("\r\n")
    assertEquals(CsvExporter.HEADER, lines[0])
    assertEquals("2023-11-14,22:13:20,1500.50,Rahul Sharma,,Google Pay,Live", lines[1])
    assertEquals("2023-11-14,22:15:00,250.00,Priya Patel,priya@okaxis,Google Pay,Live", lines[2])
  }

  @Test
  fun `commas and quotes are escaped`() {
    assertEquals("\"Shah, Amit\"", CsvExporter.escape("Shah, Amit"))
    assertEquals("\"He said \"\"hi\"\"\"", CsvExporter.escape("He said \"hi\""))
  }

  @Test
  fun `payer names cannot run as spreadsheet formulas`() {
    assertEquals("'=HYPERLINK(\"x\")".let { "\"" + it.replace("\"", "\"\"") + "\"" }, CsvExporter.escape("=HYPERLINK(\"x\")"))
    assertEquals("'+919876543210", CsvExporter.escape("+919876543210"))
    assertEquals("'@SUM(A1)", CsvExporter.escape("@SUM(A1)"))
    assertEquals("'-5", CsvExporter.escape("-5"))
    assertEquals("Normal Name", CsvExporter.escape("Normal Name"))
  }

  @Test
  fun `line breaks inside a name cannot split a row`() {
    val csv = CsvExporter.build(listOf(payment(10.0, "Line\nBreak")), utc)
    assertEquals(2, csv.removePrefix("﻿").trimEnd().split("\r\n").size)
  }

  @Test
  fun `demo payments are labelled`() {
    val csv = CsvExporter.build(listOf(payment(10.0, "Sample", demo = true)), utc)
    assertTrue(csv.contains(",Demo\r\n"))
  }
}
