package com.example

import com.example.domain.PrivacyRules
import com.example.domain.ProfileRules
import com.example.model.ShopCategory
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileAndPrivacyTest {

  @Test
  fun `mobile numbers are reduced to ten digits`() {
    assertEquals("9876543210", ProfileRules.normalizePhone("+91 98765 43210"))
    assertEquals("9876543210", ProfileRules.normalizePhone("098765 43210"))
    assertEquals("9876543210", ProfileRules.normalizePhone("98765-43210"))
    assertEquals("", ProfileRules.normalizePhone("abc"))
    assertEquals(10, ProfileRules.normalizePhone("98765432101234").length)
  }

  @Test
  fun `phone number is optional but must be a real mobile number when given`() {
    assertTrue(ProfileRules.isValidPhone(""))
    assertTrue(ProfileRules.isValidPhone("9876543210"))
    assertTrue(ProfileRules.isValidPhone("6000000000"))
    assertFalse(ProfileRules.isValidPhone("5876543210"))
    assertFalse(ProfileRules.isValidPhone("98765"))
  }

  @Test
  fun `text fields are cleaned and limited`() {
    assertEquals("Sharma General Store", ProfileRules.cleanText("  Sharma   General\n Store  ", 40))
    assertEquals("Shar", ProfileRules.cleanText("Sharma", 4))
    assertEquals("AB", ProfileRules.cleanText("A\u0000B", 10))
  }

  @Test
  fun `shop category falls back to other`() {
    assertEquals(ShopCategory.GROCERY, ShopCategory.fromCode("grocery"))
    assertEquals(ShopCategory.OTHER, ShopCategory.fromCode("nonsense"))
    assertEquals(ShopCategory.OTHER, ShopCategory.fromCode(null))
  }

  @Test
  fun `only the internet permission lets an app send data online`() {
    assertTrue(PrivacyRules.canSendOnline(listOf("android.permission.VIBRATE", "android.permission.INTERNET")))
    assertFalse(PrivacyRules.canSendOnline(listOf("android.permission.VIBRATE", "android.permission.POST_NOTIFICATIONS")))
    assertFalse(PrivacyRules.canSendOnline(emptyList()))
  }

  /** The source manifest must never ask for internet access or allow backups. */
  @Test
  fun `source manifest has no internet permission and no backups`() {
    val manifest = File("src/main/AndroidManifest.xml")
    assertTrue("manifest not found at ${manifest.absolutePath}", manifest.exists())
    val text = manifest.readText()
    assertFalse(text.contains("android.permission.INTERNET"))
    assertTrue(text.contains("android:allowBackup=\"false\""))
  }
}
