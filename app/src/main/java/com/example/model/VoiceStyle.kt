package com.example.model

/** How high or low the voice sounds. The phone's voice engine applies it as pitch. */
enum class VoiceTone(val code: String, val label: String, val pitch: Float) {
  STANDARD("standard", "Standard", 1.0f),
  DEEP("deep", "Deep", 0.8f),
  WARM("warm", "Warm", 0.9f),
  BRIGHT("bright", "Bright", 1.2f);

  companion object {
    fun fromCode(code: String?): VoiceTone = entries.firstOrNull { it.code == code } ?: STANDARD
  }
}

/** How much the soundbox says for each payment. */
enum class AnnounceStyle(val code: String, val label: String, val description: String) {
  SHORT("short", "Short", "Only the amount"),
  STANDARD("standard", "Standard", "\"Payment received\" and the amount"),
  DETAILED("detailed", "Detailed", "Also says who paid, and the app");

  companion object {
    fun fromCode(code: String?): AnnounceStyle = entries.firstOrNull { it.code == code } ?: STANDARD
  }
}

/** One short tone: [frequencyHz] of 0 is a pause. */
data class ChimeNote(val frequencyHz: Double, val millis: Int, val decay: Double)

/** The sound played before the voice. All of them are made on the phone, no sound files. */
enum class ChimeStyle(val code: String, val label: String, val notes: List<ChimeNote>) {
  BELL(
    "bell",
    "Bell",
    listOf(ChimeNote(659.25, 150, 12.0), ChimeNote(880.0, 150, 12.0)),
  ),
  SOFT(
    "soft",
    "Soft ding",
    listOf(ChimeNote(1046.5, 420, 5.5)),
  ),
  COIN(
    "coin",
    "Coin",
    listOf(ChimeNote(987.8, 70, 18.0), ChimeNote(1318.5, 260, 8.0)),
  ),
  DIGITAL(
    "digital",
    "Digital",
    listOf(ChimeNote(1000.0, 90, 3.0), ChimeNote(0.0, 60, 0.0), ChimeNote(1000.0, 90, 3.0)),
  );

  /** How long the whole sound lasts. */
  val totalMillis: Int
    get() = notes.sumOf { it.millis }

  companion object {
    fun fromCode(code: String?): ChimeStyle = entries.firstOrNull { it.code == code } ?: BELL
  }
}

/** An offline voice installed on the phone that the merchant can choose. */
data class VoiceOption(val name: String, val label: String)
