package com.example

import com.example.domain.CatchUpRules
import com.example.domain.DetectionEntry
import com.example.domain.DetectionOutcome
import com.example.domain.UpiNotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectionAndCatchUpTest {
  private val gpay = "com.google.android.apps.nbu.paisa.user"
  private val phonepe = "com.phonepe.app"
  private val paytm = "net.one97.paytm"
  private val sms = "com.google.android.apps.messaging"

  @Test
  fun `a one rupee payment is counted in every common alert style`() {
    val cases =
      listOf(
        Triple(gpay, "Rahul Sharma paid you ₹1", "Tap to view"),
        Triple(gpay, "Rahul Sharma", "Paid you ₹1.00"),
        Triple(phonepe, "Payment received", "Received ₹1 from Rahul Sharma"),
        Triple(phonepe, "₹1 received", "from Rahul Sharma"),
        Triple(paytm, "Paytm", "₹1 received from Rahul Sharma in your Paytm account"),
        Triple(sms, "SBIUPI", "Rs.1.00 credited to A/c XX1234 on 07-12-26 by UPI Ref No 123456789. -SBI"),
        Triple(sms, "HDFCBK", "Rs 1.00 credited to a/c **1234 on 07-12-26 by UPI/Rahul/123456 Avl Bal Rs 45,000"),
      )
    cases.forEach { (pkg, title, body) ->
      val parsed = UpiNotificationParser.parse(pkg, title, body)
      assertTrue("$pkg | $title | $body", parsed != null && parsed.amount == 1.0)
    }
  }

  @Test
  fun `skipped alerts say why`() {
    fun reason(pkg: String, title: String, body: String) = UpiNotificationParser.evaluate(pkg, title, body).reason

    assertTrue(reason(gpay, "Debit", "You paid ₹50 to Ravi").contains("debit"))
    assertTrue(reason(gpay, "Offer", "Get cashback on your next payment ₹10").contains("cashback"))
    assertTrue(reason(gpay, "Hello", "Say hi to a friend").contains("received"))
    assertTrue(reason(gpay, "Rahul paid you", "Thanks!").contains("amount"))
    assertEquals("Not from a payment app", reason("com.example.game", "Win", "₹5 received"))
    assertTrue(reason("com.whatsapp", "Rahul", "Lunch? ₹200").contains("chat or shopping"))
    assertTrue(reason(sms, "AXISBK", "Salary of Rs 40000 credited to your account").contains("UPI"))
    assertEquals("Counted", UpiNotificationParser.evaluate(gpay, "Rahul paid you ₹250", "").reason)
  }

  @Test
  fun `bank sms can be turned off and says so`() {
    val outcome = UpiNotificationParser.evaluate(sms, "SBIUPI", "Rs.1.00 credited by UPI Ref 1", allowBankSms = false)
    assertNull(outcome.parsed)
    assertTrue(outcome.reason.contains("SMS"))
  }

  @Test
  fun `only safe alerts are kept for the not heard list`() {
    assertTrue(UpiNotificationParser.isWorthLogging(gpay, "Rahul", "anything at all"))
    assertTrue(UpiNotificationParser.isWorthLogging(sms, "SBIUPI", "Rs.1.00 credited by UPI"))
    assertFalse(UpiNotificationParser.isWorthLogging(sms, "Mom", "Dinner at 8?"))
    assertFalse(UpiNotificationParser.isWorthLogging(sms, "AXISBK", "OTP 123456 for UPI payment of Rs 500"))
    assertFalse(UpiNotificationParser.isWorthLogging("com.whatsapp", "Rahul", "Lunch? ₹200"))
    assertFalse(UpiNotificationParser.isWorthLogging("com.example.game", "UPI", "₹5"))
  }

  private val now = 1_000_000_000_000L
  private val minute = 60_000L

  @Test
  fun `late scan only considers recent alerts after the last erase`() {
    assertTrue(CatchUpRules.shouldConsider(now - 5 * minute, now, floorMillis = 0L))
    assertFalse(CatchUpRules.shouldConsider(now - 7 * 60 * minute, now, floorMillis = 0L))
    assertFalse(CatchUpRules.shouldConsider(now - 5 * minute, now, floorMillis = now - minute))
    assertTrue(CatchUpRules.shouldConsider(now - 30_000L, now, floorMillis = now - minute))
    assertFalse(CatchUpRules.shouldConsider(now + 10 * minute, now, floorMillis = 0L))
  }

  @Test
  fun `only fresh late alerts are spoken`() {
    assertTrue(CatchUpRules.shouldAnnounce(now - 2 * minute, now))
    assertFalse(CatchUpRules.shouldAnnounce(now - 30 * minute, now))
  }

  @Test
  fun `a saved payment close in time counts as already recorded`() {
    val window = CatchUpRules.recordWindow(now)
    assertTrue((now + 2_000L) in window)
    assertTrue((now - 60_000L) in window)
    assertFalse((now - 5 * minute) in window)
    assertFalse((now + 10 * minute) in window)
  }

  @Test
  fun `deleted payments are remembered and bounded`() {
    var stored: String? = null
    stored = CatchUpRules.addDeleted(stored, now)
    assertTrue(CatchUpRules.wasDeleted(stored, now - 1_000L))
    assertFalse(CatchUpRules.wasDeleted(stored, now - 20 * minute))
    for (i in 1..50) stored = CatchUpRules.addDeleted(stored, now + i * 10 * minute)
    assertEquals(30, CatchUpRules.parseDeleted(stored).size)
    assertEquals(emptyList<Long>(), CatchUpRules.parseDeleted(null))
    assertEquals(emptyList<Long>(), CatchUpRules.parseDeleted("x,,"))
  }

  @Test
  fun `the not heard list keeps the first outcome and the newest entries`() {
    fun entry(time: Long, outcome: DetectionOutcome) = DetectionEntry(time, "Google Pay", "Rahul paid you ₹1", outcome, "d")
    var log = emptyList<DetectionEntry>()
    log = CatchUpRules.append(log, entry(1, DetectionOutcome.COUNTED))
    log = CatchUpRules.append(log, entry(1, DetectionOutcome.DUPLICATE))
    assertEquals(1, log.size)
    assertEquals(DetectionOutcome.COUNTED, log[0].outcome)
    for (i in 2..60) log = CatchUpRules.append(log, entry(i.toLong(), DetectionOutcome.SKIPPED))
    assertEquals(CatchUpRules.MAX_LOG, log.size)
    assertEquals(60L, log.first().timeMillis)
  }

  @Test
  fun `snippets are one short line`() {
    assertEquals("a b c", CatchUpRules.snippet("a\n  b\tc "))
    val long = CatchUpRules.snippet("x".repeat(300))
    assertTrue(long.length <= CatchUpRules.MAX_SNIPPET)
    assertTrue(long.endsWith("…"))
  }
}
