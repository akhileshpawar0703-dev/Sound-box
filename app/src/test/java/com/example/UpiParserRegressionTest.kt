package com.example

import com.example.domain.UpiNotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiParserRegressionTest {

  private val gpay = "com.google.android.apps.nbu.paisa.user"
  private val phonepe = "com.phonepe.app"
  private val paytm = "net.one97.paytm"
  private val sms = "com.google.android.apps.messaging"

  private fun amountOf(pkg: String, title: String, body: String): Double? =
    UpiNotificationParser.parse(pkg, title, body)?.amount

  @Test
  fun `amounts of a thousand or more without commas are not cut short`() {
    assertEquals(1500.0, amountOf(gpay, "Google Pay", "Rahul Sharma paid you ₹1500")!!, 0.001)
    assertEquals(
      2000.0,
      amountOf(phonepe, "Money Received", "Received Rs.2000.00 from Priya Patel via UPI")!!,
      0.001,
    )
    assertEquals(12000.0, amountOf(paytm, "Payment Received", "Amit Verma paid you ₹12000")!!, 0.001)
    assertEquals(99999.5, amountOf(gpay, "Google Pay", "Rahul Sharma paid you ₹99999.50")!!, 0.001)
  }

  @Test
  fun `comma grouped amounts still parse in both Indian and western style`() {
    assertEquals(1500.0, amountOf(gpay, "Google Pay", "Rahul Sharma paid you ₹1,500")!!, 0.001)
    assertEquals(125000.0, amountOf(gpay, "Google Pay", "Rahul Sharma paid you ₹1,25,000")!!, 0.001)
    assertEquals(1250.5, amountOf(phonepe, "Money Received", "Received Rs. 1,250.50 from Priya Patel via UPI")!!, 0.001)
  }

  @Test
  fun `a word ending in rs is not mistaken for a rupee prefix`() {
    // "Customers 2000" must not become Rs 2000; the real amount is the rupee sign one.
    assertEquals(300.0, amountOf(gpay, "Money received", "Customers 2000 paid you ₹300")!!, 0.001)
  }

  @Test
  fun `account balance is never read as the payment amount`() {
    val balanceAfter =
      UpiNotificationParser.parse(
        sms,
        "HDFC Bank",
        "Rs 500.00 credited to A/c XX1234 by UPI Ref 12345. Avl Bal Rs 45,000.00",
      )
    assertEquals(500.0, balanceAfter!!.amount, 0.001)

    val balanceBefore =
      UpiNotificationParser.parse(
        sms,
        "HDFC Bank",
        "Avl Bal: Rs.45,000.00. Rs 750.00 credited to A/c XX1234 via UPI",
      )
    assertEquals(750.0, balanceBefore!!.amount, 0.001)
  }

  @Test
  fun `payer names in capitals are read as ordinary names`() {
    val parsed = UpiNotificationParser.parse(gpay, "Google Pay", "RAHUL SHARMA paid you ₹250")
    assertEquals("Rahul Sharma", parsed!!.payerName)
  }

  @Test
  fun `payer UPI id is captured only when the alert really contains one`() {
    val withVpa =
      UpiNotificationParser.parse(
        sms,
        "HDFC Bank",
        "Rs 750.00 credited to a/c XX1234 on 06-12-26 by a/c linked to VPA rahul.s@oksbi (UPI Ref No 123456)",
      )
    assertEquals("rahul.s@oksbi", withVpa!!.payerVpa)
    assertTrue(withVpa.isBankOrSms)

    val without = UpiNotificationParser.parse(gpay, "Google Pay", "Rahul Sharma paid you ₹250")
    assertEquals("", without!!.payerVpa)
    assertFalse(without.isBankOrSms)
  }

  @Test
  fun `sent to you is a credit but sent to someone is a debit`() {
    val credit = UpiNotificationParser.parse(phonepe, "PhonePe", "₹250 sent to you by Priya Patel via UPI")
    assertNotNull(credit)
    assertEquals(250.0, credit!!.amount, 0.001)
    assertEquals("Priya Patel", credit.payerName)

    assertNull(UpiNotificationParser.parse(phonepe, "PhonePe", "₹250 sent to Amit Verma via UPI"))
  }

  @Test
  fun `keywords only match whole words so shop names are not rejected`() {
    val parsed = UpiNotificationParser.parse(gpay, "Google Pay", "Hotpot Cafe paid you ₹120")
    assertNotNull(parsed)
    assertEquals("Hotpot Cafe", parsed!!.payerName)
    assertEquals(120.0, parsed.amount, 0.001)

    // A real OTP message is still rejected.
    assertNull(UpiNotificationParser.parse(sms, "HDFC Bank", "Your OTP is 123456 for UPI payment of Rs 500"))
  }

  @Test
  fun `non UPI bank credits such as salary and refunds are ignored`() {
    assertNull(
      UpiNotificationParser.parse(
        sms,
        "HDFC Bank",
        "Rs 50,000.00 credited to A/c XX1234 on 01-12-26. Salary credit",
      ),
    )
    assertNull(
      UpiNotificationParser.parse(
        "in.amazon.mShop.android.shopping",
        "Refund processed",
        "₹1,299 refund credited to your Amazon Pay balance",
      ),
    )
  }

  @Test
  fun `chat messages from payment capable apps are ignored unless they talk about UPI`() {
    assertNull(
      UpiNotificationParser.parse("com.whatsapp", "Rahul", "Dinner was ₹500, I received it yesterday"),
    )
    val waPay = UpiNotificationParser.parse("com.whatsapp", "WhatsApp", "Priya Patel sent you ₹500 via UPI")
    assertNotNull(waPay)
    assertEquals(500.0, waPay!!.amount, 0.001)
  }

  @Test
  fun `debits requests and promos are still rejected`() {
    assertNull(amountOf(gpay, "Paid to Amit", "You paid ₹1500 to Amit Verma"))
    assertNull(amountOf(phonepe, "Payment Request", "Amit Verma has requested ₹3000 from you"))
    assertNull(amountOf(paytm, "Paytm Offer", "Win up to ₹100 cashback received on next scan!"))
  }
}
