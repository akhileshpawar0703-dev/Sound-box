package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.ProfileRules
import com.example.domain.UpiIdRules
import com.example.model.AnnounceStyle
import com.example.model.ChimeStyle
import com.example.model.ShopCategory
import com.example.model.SoundboxLanguage
import com.example.model.SpeechSpeed
import com.example.model.VoiceTone
import com.example.model.VolumeLevel
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.payChimeDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "paychime_settings",
)

data class SoundboxSettings(
  val storeName: String = "My Store",
  val merchantUpiId: String = UpiIdRules.PLACEHOLDER,
  val isSetupComplete: Boolean = false,
  val autoListenEnabled: Boolean = true,
  val autoBankSmsEnabled: Boolean = true,
  val autoBackgroundEnabled: Boolean = true,
  val language: SoundboxLanguage = SoundboxLanguage.EN,
  val volumeLevel: VolumeLevel = VolumeLevel.HIGH,
  val speechSpeed: SpeechSpeed = SpeechSpeed.NORMAL,
  val isMuted: Boolean = false,
  val chimeEnabled: Boolean = true,
  val vibrateEnabled: Boolean = true,
  val keepScreenAwake: Boolean = true,
  val demoRushHour: Boolean = false,
  /** Daily collection target in rupees; 0 means no target. */
  val dailyGoal: Long = 0L,
  /** Say each payment twice, for noisy counters. */
  val repeatAnnouncement: Boolean = false,
  /** Name the UPI app that received the money ("Payment received on Google Pay"). */
  val announceApp: Boolean = false,
  /** Said after the amount, for example "Thank you, visit again". Empty means off. */
  val thankYouMessage: String = "",
  /** Payments of at least this many rupees get a "big payment" call-out. 0 means off. */
  val bigPaymentThreshold: Long = 0L,
  /** Ask for fingerprint, face or phone PIN before the app's screens are shown. */
  val appLockEnabled: Boolean = false,
  val ownerName: String = "",
  /** Ten digits, or empty when the merchant has not added one. */
  val ownerPhone: String = "",
  val shopCategory: ShopCategory = ShopCategory.OTHER,
  val shopAddress: String = "",
  /** 0 means no shop photo; otherwise the time the photo was saved, so the picture reloads. */
  val profilePhotoVersion: Long = 0L,
  /** Block screenshots and hide the app's preview in the recent-apps list. */
  val privacyScreen: Boolean = false,
  /** Show amounts as dots on the home screen and payment lists. */
  val hideAmounts: Boolean = false,
  /** The installed voice chosen for the current language; empty means the phone's default. */
  val voiceName: String = "",
  val voiceTone: VoiceTone = VoiceTone.STANDARD,
  val announceStyle: AnnounceStyle = AnnounceStyle.STANDARD,
  val chimeStyle: ChimeStyle = ChimeStyle.BELL,
) {
  fun isBigPayment(amount: Double): Boolean =
    bigPaymentThreshold > 0L && amount >= bigPaymentThreshold.toDouble()
}

class SettingsRepository(private val context: Context) {

  private object Keys {
    val STORE_NAME = stringPreferencesKey("store_name")
    val MERCHANT_UPI_ID = stringPreferencesKey("merchant_upi_id")
    val SETUP_COMPLETE = booleanPreferencesKey("setup_complete")
    val AUTO_LISTEN = booleanPreferencesKey("auto_listen")
    val AUTO_BANK_SMS = booleanPreferencesKey("auto_bank_sms")
    val AUTO_BACKGROUND = booleanPreferencesKey("auto_background")
    val LANGUAGE = stringPreferencesKey("language")
    val VOLUME = stringPreferencesKey("volume")
    val SPEECH_SPEED = stringPreferencesKey("speech_speed")
    val MUTED = booleanPreferencesKey("muted")
    val CHIME = booleanPreferencesKey("chime")
    val VIBRATE = booleanPreferencesKey("vibrate")
    val KEEP_AWAKE = booleanPreferencesKey("keep_awake")
    val DEMO_RUSH_HOUR = booleanPreferencesKey("demo_rush_hour")
    val DAILY_GOAL = longPreferencesKey("daily_goal")
    val REPEAT_ANNOUNCEMENT = booleanPreferencesKey("repeat_announcement")
    val ANNOUNCE_APP = booleanPreferencesKey("announce_app")
    val THANK_YOU = stringPreferencesKey("thank_you_message")
    val BIG_PAYMENT = longPreferencesKey("big_payment_threshold")
    val APP_LOCK = booleanPreferencesKey("app_lock")
    val OWNER_NAME = stringPreferencesKey("owner_name")
    val OWNER_PHONE = stringPreferencesKey("owner_phone")
    val SHOP_CATEGORY = stringPreferencesKey("shop_category")
    val SHOP_ADDRESS = stringPreferencesKey("shop_address")
    val PHOTO_VERSION = longPreferencesKey("profile_photo_version")
    val PRIVACY_SCREEN = booleanPreferencesKey("privacy_screen")
    val HIDE_AMOUNTS = booleanPreferencesKey("hide_amounts")
    val VOICE_TONE = stringPreferencesKey("voice_tone")
    val ANNOUNCE_STYLE = stringPreferencesKey("announce_style")
    val CHIME_STYLE = stringPreferencesKey("chime_style")

    /** The chosen voice is remembered separately for each language. */
    fun voiceName(language: SoundboxLanguage) = stringPreferencesKey("voice_name_${language.code}")
  }

  val settings: Flow<SoundboxSettings> =
    context.payChimeDataStore.data
      // A damaged settings file should not crash the app; fall back to the defaults instead.
      .catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
      }
      .map { prefs ->
      val language = SoundboxLanguage.fromCode(prefs[Keys.LANGUAGE])
      SoundboxSettings(
        storeName = prefs[Keys.STORE_NAME]?.takeIf { it.isNotBlank() } ?: "My Store",
        merchantUpiId = prefs[Keys.MERCHANT_UPI_ID]?.takeIf { it.isNotBlank() } ?: UpiIdRules.PLACEHOLDER,
        isSetupComplete = prefs[Keys.SETUP_COMPLETE] ?: false,
        autoListenEnabled = prefs[Keys.AUTO_LISTEN] ?: true,
        autoBankSmsEnabled = prefs[Keys.AUTO_BANK_SMS] ?: true,
        autoBackgroundEnabled = prefs[Keys.AUTO_BACKGROUND] ?: true,
        language = language,
        volumeLevel = VolumeLevel.fromCode(prefs[Keys.VOLUME]),
        speechSpeed = SpeechSpeed.fromCode(prefs[Keys.SPEECH_SPEED]),
        isMuted = prefs[Keys.MUTED] ?: false,
        chimeEnabled = prefs[Keys.CHIME] ?: true,
        vibrateEnabled = prefs[Keys.VIBRATE] ?: true,
        keepScreenAwake = prefs[Keys.KEEP_AWAKE] ?: true,
        demoRushHour = prefs[Keys.DEMO_RUSH_HOUR] ?: false,
        dailyGoal = (prefs[Keys.DAILY_GOAL] ?: 0L).coerceAtLeast(0L),
        repeatAnnouncement = prefs[Keys.REPEAT_ANNOUNCEMENT] ?: false,
        announceApp = prefs[Keys.ANNOUNCE_APP] ?: false,
        thankYouMessage = prefs[Keys.THANK_YOU].orEmpty(),
        bigPaymentThreshold = (prefs[Keys.BIG_PAYMENT] ?: 0L).coerceAtLeast(0L),
        appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
        ownerName = prefs[Keys.OWNER_NAME].orEmpty(),
        ownerPhone = prefs[Keys.OWNER_PHONE].orEmpty(),
        shopCategory = ShopCategory.fromCode(prefs[Keys.SHOP_CATEGORY]),
        shopAddress = prefs[Keys.SHOP_ADDRESS].orEmpty(),
        profilePhotoVersion = (prefs[Keys.PHOTO_VERSION] ?: 0L).coerceAtLeast(0L),
        privacyScreen = prefs[Keys.PRIVACY_SCREEN] ?: false,
        hideAmounts = prefs[Keys.HIDE_AMOUNTS] ?: false,
        voiceName = prefs[Keys.voiceName(language)].orEmpty(),
        voiceTone = VoiceTone.fromCode(prefs[Keys.VOICE_TONE]),
        announceStyle = AnnounceStyle.fromCode(prefs[Keys.ANNOUNCE_STYLE]),
        chimeStyle = ChimeStyle.fromCode(prefs[Keys.CHIME_STYLE]),
      )
    }

  suspend fun updateStoreName(name: String) {
    context.payChimeDataStore.edit {
      it[Keys.STORE_NAME] = name.trim().take(28).ifBlank { "My Store" }
    }
  }

  suspend fun updateMerchantUpiId(upiId: String) {
    val cleaned = upiId.trim().take(64).ifBlank { UpiIdRules.PLACEHOLDER }
    context.payChimeDataStore.edit {
      it[Keys.MERCHANT_UPI_ID] = cleaned
      if (!UpiIdRules.isPlaceholder(cleaned)) {
        it[Keys.SETUP_COMPLETE] = true
      }
    }
  }

  suspend fun setSetupComplete(completed: Boolean) {
    context.payChimeDataStore.edit { it[Keys.SETUP_COMPLETE] = completed }
  }

  suspend fun setAutoListenEnabled(enabled: Boolean) {
    context.payChimeDataStore.edit { it[Keys.AUTO_LISTEN] = enabled }
  }

  suspend fun setAutoBankSmsEnabled(enabled: Boolean) {
    context.payChimeDataStore.edit { it[Keys.AUTO_BANK_SMS] = enabled }
  }

  suspend fun setAutoBackgroundEnabled(enabled: Boolean) {
    context.payChimeDataStore.edit { it[Keys.AUTO_BACKGROUND] = enabled }
  }

  suspend fun setLanguage(language: SoundboxLanguage) {
    context.payChimeDataStore.edit { it[Keys.LANGUAGE] = language.code }
  }

  suspend fun setVolumeLevel(level: VolumeLevel) {
    context.payChimeDataStore.edit { it[Keys.VOLUME] = level.code }
  }

  suspend fun setSpeechSpeed(speed: SpeechSpeed) {
    context.payChimeDataStore.edit { it[Keys.SPEECH_SPEED] = speed.code }
  }

  suspend fun setMuted(muted: Boolean) {
    context.payChimeDataStore.edit { it[Keys.MUTED] = muted }
  }

  suspend fun setChimeEnabled(enabled: Boolean) {
    context.payChimeDataStore.edit { it[Keys.CHIME] = enabled }
  }

  suspend fun setVibrateEnabled(enabled: Boolean) {
    context.payChimeDataStore.edit { it[Keys.VIBRATE] = enabled }
  }

  suspend fun setKeepScreenAwake(enabled: Boolean) {
    context.payChimeDataStore.edit { it[Keys.KEEP_AWAKE] = enabled }
  }

  suspend fun setDemoRushHour(enabled: Boolean) {
    context.payChimeDataStore.edit { it[Keys.DEMO_RUSH_HOUR] = enabled }
  }

  suspend fun setDailyGoal(rupees: Long) {
    context.payChimeDataStore.edit { it[Keys.DAILY_GOAL] = rupees.coerceIn(0L, 100_000_000L) }
  }

  suspend fun setRepeatAnnouncement(enabled: Boolean) {
    context.payChimeDataStore.edit { it[Keys.REPEAT_ANNOUNCEMENT] = enabled }
  }

  suspend fun setAnnounceApp(enabled: Boolean) {
    context.payChimeDataStore.edit { it[Keys.ANNOUNCE_APP] = enabled }
  }

  suspend fun setThankYouMessage(message: String) {
    context.payChimeDataStore.edit { it[Keys.THANK_YOU] = message.trim().take(80) }
  }

  suspend fun setBigPaymentThreshold(rupees: Long) {
    context.payChimeDataStore.edit { it[Keys.BIG_PAYMENT] = rupees.coerceIn(0L, 100_000_000L) }
  }

  suspend fun setAppLockEnabled(enabled: Boolean) {
    context.payChimeDataStore.edit { it[Keys.APP_LOCK] = enabled }
  }

  suspend fun updateProfile(
    storeName: String,
    ownerName: String,
    phone: String,
    category: ShopCategory,
    address: String,
  ) {
    context.payChimeDataStore.edit {
      it[Keys.STORE_NAME] = ProfileRules.cleanText(storeName, ProfileRules.MAX_SHOP_NAME).ifBlank { "My Store" }
      it[Keys.OWNER_NAME] = ProfileRules.cleanText(ownerName, ProfileRules.MAX_OWNER_NAME)
      it[Keys.OWNER_PHONE] = ProfileRules.normalizePhone(phone)
      it[Keys.SHOP_CATEGORY] = category.code
      it[Keys.SHOP_ADDRESS] = ProfileRules.cleanText(address, ProfileRules.MAX_ADDRESS)
    }
  }

  suspend fun setProfilePhotoVersion(version: Long) {
    context.payChimeDataStore.edit { it[Keys.PHOTO_VERSION] = version.coerceAtLeast(0L) }
  }

  suspend fun setPrivacyScreen(enabled: Boolean) {
    context.payChimeDataStore.edit { it[Keys.PRIVACY_SCREEN] = enabled }
  }

  suspend fun setVoiceName(language: SoundboxLanguage, voiceName: String) {
    context.payChimeDataStore.edit { it[Keys.voiceName(language)] = voiceName }
  }

  suspend fun setVoiceTone(tone: VoiceTone) {
    context.payChimeDataStore.edit { it[Keys.VOICE_TONE] = tone.code }
  }

  suspend fun setAnnounceStyle(style: AnnounceStyle) {
    context.payChimeDataStore.edit { it[Keys.ANNOUNCE_STYLE] = style.code }
  }

  suspend fun setChimeStyle(style: ChimeStyle) {
    context.payChimeDataStore.edit { it[Keys.CHIME_STYLE] = style.code }
  }

  suspend fun setHideAmounts(enabled: Boolean) {
    context.payChimeDataStore.edit { it[Keys.HIDE_AMOUNTS] = enabled }
  }

  /** Forgets every saved setting and the profile, returning the app to how it was when installed. */
  suspend fun clearAll() {
    context.payChimeDataStore.edit { it.clear() }
  }
}
