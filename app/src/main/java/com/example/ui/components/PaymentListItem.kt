package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PaymentEntity
import com.example.domain.CurrencyFormatter
import com.example.ui.theme.PayChimeColors
import kotlin.math.abs

/** A round contact-style avatar: the payer's initial on a soft colour picked from their name. */
@Composable
fun PayerAvatar(
  name: String,
  modifier: Modifier = Modifier,
  size: Dp = 44.dp,
  onDark: Boolean = false,
) {
  val dark = isSystemInDarkTheme()
  val hue = (abs(name.lowercase().hashCode()) % 360).toFloat()
  val background =
    if (onDark) Color.White.copy(alpha = 0.2f) else Color.hsv(hue, 0.5f, if (dark) 0.8f else 0.92f).copy(alpha = 0.3f)
  val ink =
    when {
      onDark -> Color.White
      dark -> Color.hsv(hue, 0.35f, 0.95f)
      else -> Color.hsv(hue, 0.7f, 0.5f)
    }
  val initial =
    name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "₹"

  Box(
    modifier = modifier.size(size).clip(CircleShape).background(background),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = initial,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      color = ink,
    )
  }
}

@Composable
fun PaymentListItem(
  payment: PaymentEntity,
  onReplayClick: () -> Unit,
  modifier: Modifier = Modifier,
  onItemClick: (() -> Unit)? = null,
) {
  val rowModifier =
    if (onItemClick != null) {
      modifier.fillMaxWidth().clickable(onClick = onItemClick).padding(vertical = 10.dp)
    } else {
      modifier.fillMaxWidth().padding(vertical = 10.dp)
    }

  Row(
    modifier = rowModifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    PayerAvatar(name = payment.payerName)

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = payment.payerName,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (payment.isSimulated) {
          Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            shape = RoundedCornerShape(99.dp),
          ) {
            Text(
              text = "Demo",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            )
          }
        }
      }
      Text(
        text = "${payment.appName} • ${CurrencyFormatter.formatTime(payment.timestampMillis)}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Text(
      text = if (LocalHideAmounts.current) "+$MASKED_AMOUNT" else "+${CurrencyFormatter.formatInr(payment.amount)}",
      fontWeight = FontWeight.Bold,
      style = MaterialTheme.typography.titleMedium,
      color = PayChimeColors.current.received,
      maxLines = 1,
    )

    IconButton(
      onClick = onReplayClick,
      modifier =
        Modifier
          .minimumInteractiveComponentSize()
          .testTag("replay_payment_${payment.id}"),
    ) {
      Icon(
        imageVector = Icons.Rounded.VolumeUp,
        contentDescription = stringResource(R.string.action_replay),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
