package com.example

import com.example.domain.WidgetRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetRulesTest {

  private fun build(
    total: Double = 12450.0,
    count: Int = 18,
    owed: Long = 420000L,
    customers: Int = 3,
    muted: Boolean = false,
    hide: Boolean = false,
    lock: Boolean = false,
    name: String = "Sharma Store",
  ) = WidgetRules.build(name, total, count, owed, customers, muted, hide, lock)

  @Test
  fun `shows amounts in rupees with the udhar line`() {
    val model = build()
    assertEquals("Sharma Store", model.shopName)
    assertEquals("₹12,450", model.totalText)
    assertEquals("18 payments today", model.countText)
    assertEquals("Udhar baaki ₹4,200 · 3 customers", model.udharText)
    assertFalse(model.hidden)
    assertFalse(model.muted)
  }

  @Test
  fun `amounts are hidden when the merchant hides them or uses app lock`() {
    listOf(build(hide = true), build(lock = true)).forEach { model ->
      assertTrue(model.hidden)
      assertEquals(WidgetRules.MASK, model.totalText)
      assertTrue(model.udharText.contains(WidgetRules.MASK))
      assertFalse(model.udharText.contains("4,200"))
    }
    assertTrue(WidgetRules.shouldHideAmounts(hideAmounts = true, appLockEnabled = false))
    assertTrue(WidgetRules.shouldHideAmounts(hideAmounts = false, appLockEnabled = true))
    assertFalse(WidgetRules.shouldHideAmounts(hideAmounts = false, appLockEnabled = false))
  }

  @Test
  fun `udhar line is empty when nobody owes anything`() {
    assertEquals("", build(owed = 0L, customers = 0).udharText)
    assertEquals("", build(owed = 5000L, customers = 0).udharText)
    assertEquals("Udhar baaki ₹50 · 1 customer", build(owed = 5000L, customers = 1).udharText)
  }

  @Test
  fun `count wording and blank shop name`() {
    assertEquals("No payments yet today", WidgetRules.countText(0))
    assertEquals("1 payment today", WidgetRules.countText(1))
    assertEquals("2 payments today", WidgetRules.countText(2))
    assertEquals("PayChime", build(name = "   ").shopName)
    assertTrue(build(muted = true).muted)
  }
}
