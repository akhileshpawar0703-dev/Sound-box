package com.example

import com.example.domain.SpeechPhraseFormatter
import com.example.model.AnnounceStyle
import com.example.model.ChimeStyle
import com.example.model.SoundboxLanguage
import com.example.model.VoiceTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceStyleTest {

  @Test
  fun `short style says only the amount`() {
    val line =
      SpeechPhraseFormatter.formatAnnouncement(
        250.0, SoundboxLanguage.EN, appName = "Google Pay", style = AnnounceStyle.SHORT, payerName = "Rahul Sharma",
      )
    assertTrue(line.contains("received"))
    assertFalse(line.contains("Payment received"))
    assertFalse(line.contains("Google Pay"))
    assertFalse(line.contains("Rahul"))
  }

  @Test
  fun `standard style never reads the payer name`() {
    val line =
      SpeechPhraseFormatter.formatAnnouncement(
        250.0, SoundboxLanguage.EN, appName = "Google Pay", style = AnnounceStyle.STANDARD, payerName = "Rahul Sharma",
      )
    assertTrue(line.startsWith("Payment received"))
    assertFalse(line.contains("Rahul"))
  }

  @Test
  fun `detailed style says who paid and the app`() {
    val en =
      SpeechPhraseFormatter.formatAnnouncement(
        250.0, SoundboxLanguage.EN, appName = "Google Pay", style = AnnounceStyle.DETAILED, payerName = "Rahul Sharma",
      )
    assertTrue(en.contains("Rahul Sharma"))
    assertTrue(en.contains("Google Pay"))
    val hi =
      SpeechPhraseFormatter.formatAnnouncement(
        250.0, SoundboxLanguage.HI, appName = "Google Pay", style = AnnounceStyle.DETAILED, payerName = "Rahul Sharma",
      )
    assertTrue(hi.contains("Rahul Sharma"))
  }

  @Test
  fun `numbers and UPI handles are never read out as names`() {
    assertNull(SpeechPhraseFormatter.cleanPayerName("9876543210"))
    assertNull(SpeechPhraseFormatter.cleanPayerName("rahul@okaxis"))
    assertNull(SpeechPhraseFormatter.cleanPayerName(null))
    assertNull(SpeechPhraseFormatter.cleanPayerName("A"))
    assertEquals("Rahul Sharma", SpeechPhraseFormatter.cleanPayerName("  Rahul   Sharma "))
    val line =
      SpeechPhraseFormatter.formatAnnouncement(
        100.0, SoundboxLanguage.EN, style = AnnounceStyle.DETAILED, payerName = "9876543210",
      )
    assertFalse(line.contains("9876543210"))
  }

  @Test
  fun `every chime is audible and has a usable length`() {
    ChimeStyle.entries.forEach { style ->
      assertTrue(style.label, style.totalMillis in 100..1000)
      assertTrue(style.label, style.notes.any { it.frequencyHz > 0.0 })
      style.notes.forEach { note ->
        assertTrue(note.frequencyHz == 0.0 || note.frequencyHz in 200.0..4000.0)
        assertTrue(note.millis > 0)
      }
    }
    assertEquals(ChimeStyle.entries.size, ChimeStyle.entries.map { it.code }.toSet().size)
  }

  @Test
  fun `saved codes round trip and unknown codes fall back safely`() {
    ChimeStyle.entries.forEach { assertEquals(it, ChimeStyle.fromCode(it.code)) }
    AnnounceStyle.entries.forEach { assertEquals(it, AnnounceStyle.fromCode(it.code)) }
    VoiceTone.entries.forEach { assertEquals(it, VoiceTone.fromCode(it.code)) }
    assertEquals(ChimeStyle.BELL, ChimeStyle.fromCode("gone"))
    assertEquals(AnnounceStyle.STANDARD, AnnounceStyle.fromCode(null))
    assertEquals(VoiceTone.STANDARD, VoiceTone.fromCode("x"))
  }

  @Test
  fun `voice tones stay inside what the speech engine accepts`() {
    VoiceTone.entries.forEach { assertTrue(it.pitch in 0.5f..2.0f) }
    assertTrue(VoiceTone.STANDARD.pitch == 1.0f)
  }
}
