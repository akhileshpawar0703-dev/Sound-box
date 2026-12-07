package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import java.util.Calendar

@StringRes
private fun greetingRes(hourOfDay: Int): Int =
  when {
    hourOfDay < 12 -> R.string.greeting_morning
    hourOfDay < 17 -> R.string.greeting_afternoon
    else -> R.string.greeting_evening
  }

/** Store avatar, greeting and store name on the left; help and mute buttons on the right. */
@Composable
fun HomeHeader(
  storeName: String,
  subtitle: String,
  isMuted: Boolean,
  onEditStore: () -> Unit,
  onOpenGuide: () -> Unit,
  onToggleMute: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val greeting = remember { greetingRes(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
  val initial = storeName.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "P"

  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = initial,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onPrimary,
      )
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = stringResource(greeting),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
          Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onEditStore)
            .padding(vertical = 1.dp)
            .testTag("edit_store_name_button"),
      ) {
        Text(
          text = storeName,
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        Icon(
          imageVector = Icons.Rounded.Edit,
          contentDescription = stringResource(R.string.action_edit_store),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(15.dp),
        )
      }
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    RoundIconButton(
      onClick = onOpenGuide,
      modifier = Modifier.testTag("open_guide_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
        contentDescription = stringResource(R.string.action_open_guide),
        tint = MaterialTheme.colorScheme.onSurface,
      )
    }

    RoundIconButton(
      onClick = onToggleMute,
      highlighted = isMuted,
      modifier = Modifier.testTag("mute_toggle_button"),
    ) {
      Crossfade(targetState = isMuted, label = "mute_icon") { muted ->
        Icon(
          imageVector =
            if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
          contentDescription =
            stringResource(if (muted) R.string.action_unmute else R.string.action_mute),
          tint =
            if (muted) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
private fun RoundIconButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  highlighted: Boolean = false,
  content: @Composable () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color =
      if (highlighted) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.minimumInteractiveComponentSize(),
  ) {
    Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) { content() }
  }
}

data class QuickAction(
  val icon: ImageVector,
  @StringRes val label: Int,
  val testTag: String,
  val onClick: () -> Unit,
)

/** GPay-style row of round shortcut buttons with a label underneath. */
@Composable
fun QuickActionsRow(actions: List<QuickAction>, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceEvenly,
  ) {
    actions.forEach { action -> QuickActionButton(action = action, modifier = Modifier.weight(1f)) }
  }
}

@Composable
private fun QuickActionButton(action: QuickAction, modifier: Modifier = Modifier) {
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (pressed) 0.9f else 1f,
      animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
      label = "quick_action_scale",
    )

  Column(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(RoundedCornerShape(16.dp))
        .clickable(
          interactionSource = interaction,
          indication = null,
          role = Role.Button,
          onClick = action.onClick,
        )
        .padding(vertical = 6.dp)
        .testTag(action.testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = action.icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(26.dp),
      )
    }
    Text(
      text = stringResource(action.label),
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
