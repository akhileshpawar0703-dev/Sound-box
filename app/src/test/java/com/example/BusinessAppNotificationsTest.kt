package com.example

import com.example.domain.UpiNotificationParser
import com.example.model.SupportedUpiApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Alerts from the merchant apps shopkeepers actually use. */
class BusinessAppNotificationsTest {

  private val gpayBusiness = "com.google.android.apps.nbu.paisa.merchant"
  private val phonepeBusiness = "com.phonepe.app.business"
  private val paytmBusiness = "com.paytm.business"

  @Test
  fun `google pay for business payments are recognised as google pay`() {
    assertEquals("gpay", SupportedUpiApps.findByPackage(gpayBusiness)?.id)
    val parsed =
      UpiNotificationParser.parse(gpayBusiness, "Payment received", "₹250 received from Rahul Sharma")
    assertNotNull(parsed)
    assertEquals(250.0, parsed!!.amount, 0.001)
    assertEquals("gpay", parsed.appId)
    assertEquals("Rahul Sharma", parsed.payerName)
  }

  @Test
  fun `bank settlements are not customer payments`() {
    assertNull(UpiNotificationParser.parse(paytmBusiness, "Settlement", "Settlement of ₹12,345 credited to your bank account"))
    assertNull(UpiNotificationParser.parse(phonepeBusiness, "Settled", "₹5,000 has been settled to your bank account"))
    assertNull(UpiNotificationParser.parse(gpayBusiness, "Payout", "Payout of ₹3,200 received in your bank account"))
  }

  @Test
  fun `daily summaries are not customer payments`() {
    assertNull(UpiNotificationParser.parse(phonepeBusiness, "Daily summary", "You received ₹8,400 today from 31 payments"))
    assertNull(UpiNotificationParser.parse(paytmBusiness, "Today's collection", "Total received ₹8,400"))
    assertNull(UpiNotificationParser.parse(gpayBusiness, "Statement ready", "Your statement shows ₹8,400 received"))
  }

  @Test
  fun `ordinary business app payments still announce`() {
    val phonepe =
      UpiNotificationParser.parse(phonepeBusiness, "Payment received", "Received ₹120 from Priya Patel")
    assertNotNull(phonepe)
    assertEquals(120.0, phonepe!!.amount, 0.001)

    val paytm = UpiNotificationParser.parse(paytmBusiness, "Payment Received", "Amit Verma paid you ₹45")
    assertNotNull(paytm)
    assertEquals(45.0, paytm!!.amount, 0.001)
  }
}
