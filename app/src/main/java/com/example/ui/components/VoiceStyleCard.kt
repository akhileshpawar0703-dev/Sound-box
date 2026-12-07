package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.SoundboxSettings
import com.example.domain.SpeechPhraseFormatter
import com.example.model.AnnounceStyle
import com.example.model.ChimeStyle
import com.example.model.VoiceOption
import com.example.model.VoiceTone

/**
 * Chooses how the soundbox sounds: which installed voice, how high or low, how much it says and
 * which payment sound plays first. Voices are the ones installed on the phone, so all of it works
 * without internet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceStyleCard(
  settings: SoundboxSettings,
  voiceOptions: List<VoiceOption>,
  onVoiceSelected: (String) -> Unit,
  onPreviewVoice: (String) -> Unit,
  onToneSelected: (VoiceTone) -> Unit,
  onStyleSelected: (AnnounceStyle) -> Unit,
  onChimeSelected: (ChimeStyle) -> Unit,
  onPreviewChime: (ChimeStyle) -> Unit,
  onMoreVoices: () -> Unit,
  modifier: Modifier = Modifier,
) {
  ElevatedCard(
    modifier = modifier,
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.GraphicEq,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "Voice and sound style",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Text(
        text = "These voices are installed on your phone, so they work without internet.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      // Voice
      SectionLabel("Voice")
      VoiceRow(
        label = "Phone default",
        selected = settings.voiceName.isBlank(),
        onSelect = { onVoiceSelected("") },
        onPlay = { onPreviewVoice("") },
        testTag = "voice_option_default",
      )
      voiceOptions.take(8).forEachIndexed { index, option ->
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
        VoiceRow(
          label = option.label,
          selected = settings.voiceName == option.name,
          onSelect = { onVoiceSelected(option.name) },
          onPlay = { onPreviewVoice(option.name) },
          testTag = "voice_option_$index",
        )
      }
      if (voiceOptions.isEmpty()) {
        Text(
          text =
            "No other offline ${settings.language.displayName} voices found. You can download more in your phone's voice settings (this needs internet once). They then work offline.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      OutlinedButton(
        onClick = onMoreVoices,
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("more_voices_button"),
      ) {
        Text("Get more voices")
      }

      // Tone
      SectionLabel("Voice tone")
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        VoiceTone.entries.forEach { tone ->
          FilterChip(
            selected = settings.voiceTone == tone,
            onClick = {
              onToneSelected(tone)
            },
            label = { Text(tone.label) },
            modifier = Modifier.testTag("tone_chip_${tone.code}"),
          )
        }
      }

      // What it says
      SectionLabel("What it says")
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        AnnounceStyle.entries.forEach { style ->
          FilterChip(
            selected = settings.announceStyle == style,
            onClick = { onStyleSelected(style) },
            label = { Text(style.label) },
            modifier = Modifier.testTag("style_chip_${style.code}"),
          )
        }
      }
      Text(
        text = settings.announceStyle.description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
      ) {
        Text(
          text =
            "Example: " +
              SpeechPhraseFormatter.formatAnnouncement(
                amount = 250.0,
                language = settings.language,
                appName = "Google Pay",
                style = settings.announceStyle,
                payerName = "Rahul Sharma",
              ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(12.dp),
        )
      }
      if (settings.announceStyle == AnnounceStyle.DETAILED) {
        Text(
          text = "Customers standing nearby will hear who paid.",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.tertiary,
        )
      }

      // Payment sound
      SectionLabel("Payment sound")
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        ChimeStyle.entries.forEach { style ->
          FilterChip(
            selected = settings.chimeStyle == style,
            onClick = {
              onChimeSelected(style)
              onPreviewChime(style)
            },
            label = { Text(style.label) },
            modifier = Modifier.testTag("chime_chip_${style.code}"),
          )
        }
      }
      Text(
        text = "Tap a sound to hear it. Switch the sound on or off in the settings above.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      OutlinedButton(
        onClick = { onPreviewVoice(settings.voiceName) },
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("hear_sample_button"),
      ) {
        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
        Text("Hear a sample", modifier = Modifier.padding(start = 8.dp))
      }
    }
  }
}

@Composable
private fun SectionLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

@Composable
private fun VoiceRow(
  label: String,
  selected: Boolean,
  onSelect: () -> Unit,
  onPlay: () -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect).testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected, onClick = onSelect)
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
    TextButton(onClick = onPlay) { Text("Play") }
  }
}
