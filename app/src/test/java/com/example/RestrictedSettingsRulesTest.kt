package com.example

import com.example.domain.RestrictedSettingsRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestrictedSettingsRulesTest {

  @Test
  fun `apps installed from a file or browser on Android 13 or newer are restricted`() {
    assertTrue(RestrictedSettingsRules.isLikelyRestricted(33, "com.google.android.packageinstaller"))
    assertTrue(RestrictedSettingsRules.isLikelyRestricted(35, "com.android.chrome"))
    assertTrue(RestrictedSettingsRules.isLikelyRestricted(34, null))
  }

  @Test
  fun `apps installed by an app store are not restricted`() {
    assertFalse(RestrictedSettingsRules.isLikelyRestricted(34, "com.android.vending"))
    assertFalse(RestrictedSettingsRules.isLikelyRestricted(35, "org.fdroid.fdroid"))
    assertFalse(RestrictedSettingsRules.isLikelyRestricted(33, "com.sec.android.app.samsungapps"))
  }

  @Test
  fun `older Android versions have no restricted settings rule`() {
    assertFalse(RestrictedSettingsRules.isLikelyRestricted(32, "com.google.android.packageinstaller"))
    assertFalse(RestrictedSettingsRules.isLikelyRestricted(28, null))
  }
}
