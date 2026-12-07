package com.example.model

import java.util.Locale

enum class SoundboxLanguage(
  val code: String,
  val displayName: String,
  val localeTag: String,
  val rupeeUnit: String,
  val paiseUnit: String,
  val receivedSuffix: String,
  /** Pattern that says which app got the money; "%s" is replaced by the app name. */
  val appFormat: String,
  /** Opening words of the "today's total" announcement. */
  val todayPrefix: String,
  /** Word for "payments" that follows the count in the "today's total" announcement. */
  val paymentsWord: String,
  val noPaymentsToday: String,
  /** Spoken before the amount when a payment reaches the merchant's big-payment limit. */
  val bigPayment: String,
) {
  EN(
    code = "en",
    displayName = "English",
    localeTag = "en-IN",
    rupeeUnit = "rupees",
    paiseUnit = "paise",
    receivedSuffix = "",
    appFormat = "on %s",
    todayPrefix = "Today's collection is",
    paymentsWord = "payments",
    noPaymentsToday = "No payments yet today.",
    bigPayment = "Big payment.",
  ),
  HI(
    code = "hi",
    displayName = "हिन्दी",
    localeTag = "hi-IN",
    rupeeUnit = "रुपये",
    paiseUnit = "पैसे",
    receivedSuffix = "प्राप्त हुए",
    appFormat = "%s पर",
    todayPrefix = "आज कुल",
    paymentsWord = "भुगतान",
    noPaymentsToday = "आज अभी तक कोई भुगतान नहीं",
    bigPayment = "बड़ा भुगतान",
  ),
  MR(
    code = "mr",
    displayName = "मराठी",
    localeTag = "mr-IN",
    rupeeUnit = "रुपये",
    paiseUnit = "पैसे",
    receivedSuffix = "मिळाले",
    appFormat = "%s वर",
    todayPrefix = "आज एकूण",
    paymentsWord = "पेमेंट",
    noPaymentsToday = "आज अद्याप कोणतेही पेमेंट नाही",
    bigPayment = "मोठे पेमेंट",
  ),
  TA(
    code = "ta",
    displayName = "தமிழ்",
    localeTag = "ta-IN",
    rupeeUnit = "ரூபாய்",
    paiseUnit = "பைசா",
    receivedSuffix = "பெறப்பட்டது",
    appFormat = "%s மூலம்",
    todayPrefix = "இன்று மொத்தம்",
    paymentsWord = "பரிவர்த்தனைகள்",
    noPaymentsToday = "இன்று இதுவரை பரிவர்த்தனைகள் இல்லை",
    bigPayment = "பெரிய பரிவர்த்தனை",
  ),
  TE(
    code = "te",
    displayName = "తెలుగు",
    localeTag = "te-IN",
    rupeeUnit = "రూపాయలు",
    paiseUnit = "పైసలు",
    receivedSuffix = "అందాయి",
    appFormat = "%s ద్వారా",
    todayPrefix = "ఈరోజు మొత్తం",
    paymentsWord = "చెల్లింపులు",
    noPaymentsToday = "ఈరోజు ఇంకా చెల్లింపులు లేవు",
    bigPayment = "పెద్ద చెల్లింపు",
  ),
  BN(
    code = "bn",
    displayName = "বাংলা",
    localeTag = "bn-IN",
    rupeeUnit = "টাকা",
    paiseUnit = "পয়সা",
    receivedSuffix = "পাওয়া গেছে",
    appFormat = "%s এর মাধ্যমে",
    todayPrefix = "আজ মোট",
    paymentsWord = "টি পেমেন্ট",
    noPaymentsToday = "আজ এখনও কোনো পেমেন্ট নেই",
    bigPayment = "বড় পেমেন্ট",
  );

  fun toLocale(): Locale = Locale.forLanguageTag(localeTag)

  fun onApp(appName: String): String = appFormat.replace("%s", appName)

  companion object {
    fun fromCode(code: String?): SoundboxLanguage =
      entries.firstOrNull { it.code == code } ?: EN
  }
}

enum class VolumeLevel(val code: String, val label: String, val gain: Float) {
  LOW("low", "Low", 0.45f),
  MEDIUM("medium", "Medium", 0.75f),
  HIGH("high", "High", 1.0f);

  companion object {
    fun fromCode(code: String?): VolumeLevel =
      entries.firstOrNull { it.code == code } ?: HIGH
  }
}

enum class SpeechSpeed(val code: String, val label: String, val rate: Float) {
  SLOW("slow", "Relaxed", 0.80f),
  NORMAL("normal", "Standard", 0.92f),
  FAST("fast", "Brisk", 1.08f);

  companion object {
    fun fromCode(code: String?): SpeechSpeed =
      entries.firstOrNull { it.code == code } ?: NORMAL
  }
}
