package com.example

import com.example.domain.CurrencyFormatter
import com.example.domain.PaymentDeduplicator
import com.example.domain.SpeechPhraseFormatter
import com.example.domain.UpiIdRules
import com.example.model.SoundboxLanguage
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnouncementLogicTest {

  @Test
  fun `announcement names the receiving app when asked`() {
    assertEquals(
      "Payment received on Google Pay. two thousand five hundred rupees.",
      SpeechPhraseFormatter.formatAnnouncement(2500.0, SoundboxLanguage.EN, "Google Pay"),
    )
    assertEquals(
      "Google Pay पर 250 रुपये प्राप्त हुए",
      SpeechPhraseFormatter.formatAnnouncement(250.0, SoundboxLanguage.HI, "Google Pay"),
    )
    // Odd characters are stripped before the name reaches the voice.
    assertEquals(
      "Payment received on Paytm. ten rupees.",
      SpeechPhraseFormatter.formatAnnouncement(10.0, SoundboxLanguage.EN, "Paytm!!"),
    )
  }

  @Test
  fun `announcement wording for one rupee and paise only amounts`() {
    assertEquals("Payment received. one rupee.", SpeechPhraseFormatter.formatAnnouncement(1.0, SoundboxLanguage.EN))
    assertEquals("Payment received. fifty paise.", SpeechPhraseFormatter.formatAnnouncement(0.5, SoundboxLanguage.EN))
  }

  @Test
  fun `todays total is spoken in words with a payment count`() {
    assertEquals(
      "Today's collection is two thousand five hundred rupees and fifty paise, from twelve payments.",
      SpeechPhraseFormatter.formatDailyTotal(2500.5, 12, SoundboxLanguage.EN),
    )
    assertEquals(
      "Today's collection is one hundred rupees, from one payment.",
      SpeechPhraseFormatter.formatDailyTotal(100.0, 1, SoundboxLanguage.EN),
    )
    assertEquals("No payments yet today.", SpeechPhraseFormatter.formatDailyTotal(0.0, 0, SoundboxLanguage.EN))
    assertEquals(
      "आज कुल 1500 रुपये, 12 भुगतान",
      SpeechPhraseFormatter.formatDailyTotal(1500.0, 12, SoundboxLanguage.HI),
    )
  }

  @Test
  fun `compact amounts for chart labels`() {
    assertEquals("850", CurrencyFormatter.formatCompact(850.0))
    assertEquals("1.2k", CurrencyFormatter.formatCompact(1200.0))
    assertEquals("12k", CurrencyFormatter.formatCompact(12000.0))
    assertEquals("1.5L", CurrencyFormatter.formatCompact(150000.0))
    assertEquals("2Cr", CurrencyFormatter.formatCompact(20_000_000.0))
  }

  private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
    Calendar.getInstance()
      .apply {
        clear()
        set(year, month - 1, day, hour, minute, 0)
      }
      .timeInMillis

  @Test
  fun `today is decided by calendar day and rolls over at midnight`() {
    val now = millis(2026, 12, 6, 15, 30)
    assertEquals(millis(2026, 12, 6, 0, 0), CurrencyFormatter.startOfDay(now))
    assertEquals(millis(2026, 11, 30, 0, 0), CurrencyFormatter.startOfDay(now, daysAgo = 6))
    assertTrue(CurrencyFormatter.isToday(millis(2026, 12, 6, 0, 0), now))
    assertTrue(CurrencyFormatter.isToday(millis(2026, 12, 6, 23, 59), now))
    assertFalse(CurrencyFormatter.isToday(millis(2026, 12, 5, 23, 59), now))
    assertFalse(CurrencyFormatter.isToday(millis(2026, 12, 7, 0, 0), now))
  }

  @Test
  fun `the same notification is announced once`() {
    val d = PaymentDeduplicator()
    assertFalse(d.isDuplicate("k1", 25000, "gpay", false, 0))
    assertTrue(d.isDuplicate("k1", 25000, "gpay", false, 20_000))
    assertFalse(d.isDuplicate("k1", 25000, "gpay", false, 61_000))
  }

  @Test
  fun `bank sms that follows the app alert is not announced again`() {
    val d = PaymentDeduplicator()
    assertFalse(d.isDuplicate("app", 50000, "gpay", false, 0))
    assertTrue(d.isDuplicate("sms", 50000, "sms", true, 40_000))
    // Long after the window, the same amount is a new payment.
    assertFalse(d.isDuplicate("sms2", 50000, "sms", true, 200_000))
  }

  @Test
  fun `two customers paying the same amount are both announced`() {
    val d = PaymentDeduplicator()
    // Same app, different notifications: two customers.
    assertFalse(d.isDuplicate("a", 2000, "gpay", false, 0))
    assertFalse(d.isDuplicate("b", 2000, "gpay", false, 10_000))
    // Two different UPI apps ten seconds apart are two payments; three seconds apart is one.
    val e = PaymentDeduplicator()
    assertFalse(e.isDuplicate("a", 9900, "gpay", false, 0))
    assertFalse(e.isDuplicate("b", 9900, "phonepe", false, 10_000))
    val f = PaymentDeduplicator()
    assertFalse(f.isDuplicate("a", 9900, "gpay", false, 0))
    assertTrue(f.isDuplicate("b", 9900, "phonepe", false, 3_000))
  }

  @Test
  fun `different amounts are never duplicates`() {
    val d = PaymentDeduplicator()
    assertFalse(d.isDuplicate("a", 10000, "gpay", false, 0))
    assertFalse(d.isDuplicate("b", 10100, "sms", true, 1_000))
  }

  @Test
  fun `merchant UPI id must be real before a QR is made`() {
    assertTrue(UpiIdRules.isUsable("shop@okaxis"))
    assertTrue(UpiIdRules.isUsable("my.shop-1@ybl"))
    assertTrue(UpiIdRules.isUsable("9876543210@paytm"))
    assertFalse(UpiIdRules.isUsable(UpiIdRules.PLACEHOLDER))
    assertFalse(UpiIdRules.isUsable("shop"))
    assertFalse(UpiIdRules.isUsable("@ybl"))
    assertFalse(UpiIdRules.isUsable("shop@"))
    assertFalse(UpiIdRules.isUsable("shop@ok axis"))
    assertFalse(UpiIdRules.isUsable("shop@gmail.com"))
  }

  @Test
  fun `big payments are called out before the amount`() {
    assertEquals(
      "Big payment. Payment received. two thousand rupees.",
      SpeechPhraseFormatter.formatAnnouncement(2000.0, SoundboxLanguage.EN, bigPayment = true),
    )
    assertEquals(
      "बड़ा भुगतान. 2000 रुपये प्राप्त हुए",
      SpeechPhraseFormatter.formatAnnouncement(2000.0, SoundboxLanguage.HI, bigPayment = true),
    )
  }

  @Test
  fun `thank you line follows the amount and ends with a stop`() {
    assertEquals(
      "Payment received. ten rupees. Thank you, visit again.",
      SpeechPhraseFormatter.formatAnnouncement(10.0, SoundboxLanguage.EN, thankYou = "Thank you, visit again"),
    )
    assertEquals(
      "250 रुपये प्राप्त हुए. धन्यवाद!",
      SpeechPhraseFormatter.formatAnnouncement(250.0, SoundboxLanguage.HI, thankYou = "धन्यवाद!"),
    )
  }

  @Test
  fun `thank you line is cleaned and limited`() {
    assertNull(SpeechPhraseFormatter.cleanThankYou(null))
    assertNull(SpeechPhraseFormatter.cleanThankYou("   "))
    assertEquals("Thanks a lot.", SpeechPhraseFormatter.cleanThankYou("  Thanks \n a\t lot  "))
    assertEquals(81, SpeechPhraseFormatter.cleanThankYou("a".repeat(200))!!.length)
  }

  @Test
  fun `big payment limit of zero means off`() {
    assertFalse(com.example.data.SoundboxSettings(bigPaymentThreshold = 0L).isBigPayment(1_000_000.0))
    assertTrue(com.example.data.SoundboxSettings(bigPaymentThreshold = 2000L).isBigPayment(2000.0))
    assertFalse(com.example.data.SoundboxSettings(bigPaymentThreshold = 2000L).isBigPayment(1999.99))
  }
}
