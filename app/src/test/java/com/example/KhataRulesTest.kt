package com.example

import com.example.data.KhataCustomerEntity
import com.example.data.KhataEntryEntity
import com.example.domain.KhataRules
import com.example.domain.ReminderLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KhataRulesTest {
  private val day = 24L * 60L * 60L * 1000L
  private val now = 100L * day
  private val ramesh = KhataCustomerEntity(id = 1, name = "Ramesh", phone = "9876543210", createdAtMillis = 0L)

  private fun credit(id: Long, paise: Long, daysAgo: Long, due: Long = 0L) =
    KhataEntryEntity(id = id, customerId = 1, isCredit = true, amountPaise = paise, timestampMillis = now - daysAgo * day, dueMillis = due)

  private fun payment(id: Long, paise: Long, daysAgo: Long) =
    KhataEntryEntity(id = id, customerId = 1, isCredit = false, amountPaise = paise, timestampMillis = now - daysAgo * day)

  @Test
  fun `parses rupee amounts into whole paise`() {
    assertEquals(50000L, KhataRules.parseRupeesToPaise("500"))
    assertEquals(125050L, KhataRules.parseRupeesToPaise("1,250.50"))
    assertEquals(120L, KhataRules.parseRupeesToPaise("₹ 1.2"))
    assertEquals(5L, KhataRules.parseRupeesToPaise("0.05"))
    assertNull(KhataRules.parseRupeesToPaise("0"))
    assertNull(KhataRules.parseRupeesToPaise(""))
    assertNull(KhataRules.parseRupeesToPaise("abc"))
    assertNull(KhataRules.parseRupeesToPaise("12.345"))
    assertNull(KhataRules.parseRupeesToPaise("-50"))
    assertNull(KhataRules.parseRupeesToPaise("99999999999"))
  }

  @Test
  fun `balance is credit minus payments`() {
    val b = KhataRules.balanceOf(ramesh, listOf(credit(1, 50000, 10), credit(2, 30000, 5), payment(3, 20000, 2)), now)
    assertEquals(60000L, b.balancePaise)
    assertEquals(now - 2 * day, b.lastActivityMillis)
  }

  @Test
  fun `payments clear the oldest udhar first`() {
    val b = KhataRules.balanceOf(ramesh, listOf(credit(1, 50000, 40), credit(2, 30000, 5), payment(3, 50000, 3)), now)
    assertEquals(30000L, b.balancePaise)
    assertEquals(now - 5 * day, b.oldestUnpaidMillis)
    assertFalse(b.isOverdue)
  }

  @Test
  fun `old unpaid udhar without a date is overdue after thirty days`() {
    val b = KhataRules.balanceOf(ramesh, listOf(credit(1, 10000, 31)), now)
    assertTrue(b.isOverdue)
    val fresh = KhataRules.balanceOf(ramesh, listOf(credit(1, 10000, 29)), now)
    assertFalse(fresh.isOverdue)
  }

  @Test
  fun `a promised date decides overdue`() {
    val missed = KhataRules.balanceOf(ramesh, listOf(credit(1, 10000, 10, due = now - day)), now)
    assertTrue(missed.isOverdue)
    val future = KhataRules.balanceOf(ramesh, listOf(credit(1, 10000, 40, due = now + 3 * day)), now)
    assertFalse(future.isOverdue)
  }

  @Test
  fun `overpaying leaves an advance and later udhar uses it`() {
    val overpaid = KhataRules.balanceOf(ramesh, listOf(credit(1, 10000, 10), payment(2, 15000, 5)), now)
    assertEquals(-5000L, overpaid.balancePaise)
    assertFalse(overpaid.isOverdue)
    val used = KhataRules.balanceOf(ramesh, listOf(credit(1, 10000, 10), payment(2, 15000, 5), credit(3, 8000, 1)), now)
    assertEquals(3000L, used.balancePaise)
  }

  @Test
  fun `settled customer has zero balance and no overdue flag`() {
    val b = KhataRules.balanceOf(ramesh, listOf(credit(1, 10000, 60), payment(2, 10000, 1)), now)
    assertEquals(0L, b.balancePaise)
    assertFalse(b.isOverdue)
    assertEquals(0L, b.oldestUnpaidMillis)
  }

  @Test
  fun `summary lists biggest dues first and counts overdue`() {
    val sita = KhataCustomerEntity(id = 2, name = "Sita", createdAtMillis = 0L)
    val gita = KhataCustomerEntity(id = 3, name = "Gita", createdAtMillis = 0L)
    val entries =
      listOf(
        credit(1, 20000, 45),
        KhataEntryEntity(id = 2, customerId = 2, isCredit = true, amountPaise = 90000, timestampMillis = now - day),
        KhataEntryEntity(id = 3, customerId = 3, isCredit = true, amountPaise = 5000, timestampMillis = now - 2 * day),
        KhataEntryEntity(id = 4, customerId = 3, isCredit = false, amountPaise = 5000, timestampMillis = now - day),
      )
    val balances = KhataRules.balances(listOf(ramesh, sita, gita), entries, now)
    assertEquals(listOf("Sita", "Ramesh", "Gita"), balances.map { it.customer.name })
    val summary = KhataRules.summarize(balances)
    assertEquals(110000L, summary.totalOwedPaise)
    assertEquals(2, summary.customersOwing)
    assertEquals(1, summary.overdueCount)
    assertEquals(20000L, summary.overduePaise)
  }

  @Test
  fun `reminder messages name the shop and amount`() {
    val en = KhataRules.reminderMessage(ReminderLanguage.ENGLISH, "Sharma Store", "Ramesh", 125050L, "sharma@okaxis")
    assertTrue(en.contains("Ramesh"))
    assertTrue(en.contains("Sharma Store"))
    assertTrue(en.contains("₹1,250.50"))
    assertTrue(en.contains("sharma@okaxis"))
    val hi = KhataRules.reminderMessage(ReminderLanguage.HINDI, "", "Ramesh", 50000L, null)
    assertTrue(hi.contains("₹500"))
    assertTrue(hi.contains("हमारी दुकान"))
    assertFalse(hi.contains("UPI"))
  }

  @Test
  fun `whatsapp number needs a valid mobile`() {
    assertEquals("919876543210", KhataRules.whatsAppNumber("98765 43210"))
    assertEquals("919876543210", KhataRules.whatsAppNumber("+91 9876543210"))
    assertNull(KhataRules.whatsAppNumber("12345"))
    assertNull(KhataRules.whatsAppNumber(""))
  }

  @Test
  fun `csv keeps a running balance and blocks formulas`() {
    val evil = KhataCustomerEntity(id = 9, name = "=HYPERLINK(\"x\")", createdAtMillis = 0L)
    val csv =
      KhataRules.buildCsv(
        listOf(ramesh, evil),
        listOf(
          credit(1, 50000, 3),
          payment(2, 20000, 2),
          KhataEntryEntity(id = 3, customerId = 9, isCredit = true, amountPaise = 100, timestampMillis = now),
        ),
      )
    val lines = csv.trimEnd().split("\r\n")
    assertEquals(4, lines.size)
    assertTrue(lines[1].contains("Udhar given"))
    assertTrue(lines[1].contains("500.00,500.00"))
    assertTrue(lines[2].contains("Payment received"))
    assertTrue(lines[2].contains("200.00,300.00"))
    assertTrue(lines[3].contains("'=HYPERLINK"))
  }

  @Test
  fun `days between never goes negative`() {
    assertEquals(0, KhataRules.daysBetween(100L, 50L))
    assertEquals(3, KhataRules.daysBetween(now - 3 * day - 1000, now))
    assertEquals(0L, KhataRules.dueAfterDays(0, now))
    assertEquals(now + 7 * day, KhataRules.dueAfterDays(7, now))
  }
}

class KhataStatusTextTest {
  private val day = 24L * 60L * 60L * 1000L
  private val now = 100L * day
  private val person = KhataCustomerEntity(id = 1, name = "Ramesh", createdAtMillis = 0L)

  private fun credit(id: Long, paise: Long, daysAgo: Long, due: Long = 0L) =
    KhataEntryEntity(id = id, customerId = 1, isCredit = true, amountPaise = paise, timestampMillis = now - daysAgo * day, dueMillis = due)

  private fun status(vararg entries: KhataEntryEntity) =
    KhataRules.statusText(KhataRules.balanceOf(person, entries.toList(), now), now)

  @Test
  fun `says all clear, advance and plain udhar age`() {
    assertEquals("All clear", status())
    assertEquals(
      "Paid in advance",
      status(credit(1, 1000, 5), KhataEntryEntity(id = 2, customerId = 1, isCredit = false, amountPaise = 5000, timestampMillis = now - day)),
    )
    assertEquals("Udhar today", status(credit(1, 1000, 0)))
    assertEquals("Udhar since yesterday", status(credit(1, 1000, 1)))
    assertEquals("Udhar for 12 days", status(credit(1, 1000, 12)))
    assertEquals("Udhar for 45 days", status(credit(1, 1000, 45)))
  }

  @Test
  fun `says when a promised date is near or missed`() {
    assertEquals("Due in 6 days", status(credit(1, 1000, 1, due = now + 6 * day)))
    assertEquals("Due soon", status(credit(1, 1000, 6, due = now + day / 2)))
    assertEquals("Overdue by 3 days", status(credit(1, 1000, 20, due = now - 3 * day - 1000)))
    assertEquals("Overdue by 1 day", status(credit(1, 1000, 20, due = now - 1000)))
  }

  @Test
  fun `tells apart a promised date from the default thirty days`() {
    val promised = KhataRules.balanceOf(person, listOf(credit(1, 1000, 2, due = now + 5 * day)), now)
    val plain = KhataRules.balanceOf(person, listOf(credit(1, 1000, 2)), now)
    assertTrue(promised.hasPromisedDate)
    assertFalse(plain.hasPromisedDate)
  }
}
