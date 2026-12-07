package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.IconButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PaymentEntity
import com.example.domain.CurrencyFormatter
import com.example.ui.theme.PayChimeColors
import kotlin.math.roundToInt

/**
 * The big blue card at the top of the home screen: today's collection counting up, how it compares
 * with yesterday, progress towards the daily goal and the last payment (tap it to hear it again).
 */
@Composable
fun TodayHeroCard(
  todayTotal: Double,
  todayCount: Int,
  yesterdayTotal: Double,
  lastPayment: PaymentEntity?,
  isMuted: Boolean,
  isSpeaking: Boolean,
  isListening: Boolean,
  goalProgress: Float?,
  dailyGoal: Long,
  onReplayClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extras = PayChimeColors.current
  val shape = RoundedCornerShape(28.dp)
  val soft = Color.White.copy(alpha = 0.82f)

  // With "hide amounts" on, the eye button shows them for five seconds.
  val hideSetting = LocalHideAmounts.current
  var peeking by remember { mutableStateOf(false) }
  LaunchedEffect(peeking) {
    if (peeking) {
      delay(5_000L)
      peeking = false
    }
  }

  CompositionLocalProvider(LocalHideAmounts provides (hideSetting && !peeking)) {
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(shape)
        .background(Brush.linearGradient(listOf(extras.heroStart, extras.heroEnd)))
        .drawBehind {
          drawCircle(
            color = Color.White.copy(alpha = 0.07f),
            radius = size.width * 0.42f,
            center = Offset(size.width * 0.96f, size.height * 0.04f),
          )
          drawCircle(
            color = Color.White.copy(alpha = 0.05f),
            radius = size.width * 0.3f,
            center = Offset(size.width * 0.04f, size.height * 1.02f),
          )
        }
        .padding(20.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.hero_today_collection),
          style = MaterialTheme.typography.labelLarge,
          color = soft,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (hideSetting) {
            IconButton(
              onClick = { peeking = !peeking },
              modifier = Modifier.size(32.dp).testTag("hero_peek_button"),
            ) {
              Icon(
                imageVector = if (peeking) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = stringResource(R.string.hero_peek_amounts),
                tint = Color.White,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          ListeningPill(isMuted = isMuted, isSpeaking = isSpeaking, isListening = isListening)
        }
      }

      AnimatedAmount(
        amount = todayTotal,
        style = MaterialTheme.typography.displayLarge,
        color = Color.White,
        modifier = Modifier.testTag("today_total_text"),
      )

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        HeroChip(
          text =
            if (todayCount == 1) {
              stringResource(R.string.hero_one_payment)
            } else {
              stringResource(R.string.hero_many_payments, todayCount)
            },
        )
        if (yesterdayTotal > 0.0) {
          val percent = ((todayTotal - yesterdayTotal) / yesterdayTotal * 100.0).roundToInt()
          HeroChip(
            text =
              if (percent >= 0) {
                stringResource(R.string.hero_vs_yesterday_up, percent)
              } else {
                stringResource(R.string.hero_vs_yesterday_down, -percent)
              },
          )
        }
      }

      if (goalProgress != null) {
        val animatedGoal by
          animateFloatAsState(
            targetValue = goalProgress.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            label = "goal_progress",
          )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.hero_goal_label, CurrencyFormatter.formatInr(dailyGoal.toDouble())),
              style = MaterialTheme.typography.labelSmall,
              color = soft,
            )
            Text(
              text = "${(goalProgress * 100).toInt()}%",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = Color.White,
            )
          }
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f)),
          ) {
            Box(
              modifier =
                Modifier
                  .fillMaxHeight()
                  .fillMaxWidth(animatedGoal)
                  .clip(CircleShape)
                  .background(Color.White),
            )
          }
        }
      }

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.13f))
            .clickable(enabled = lastPayment != null, onClick = onReplayClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("hero_last_payment"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (lastPayment != null) {
          PayerAvatar(name = lastPayment.payerName, size = 38.dp, onDark = true)
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = lastPayment.payerName,
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                stringResource(
                  R.string.hero_last_payment_meta,
                  lastPayment.appName,
                  CurrencyFormatter.formatTime(lastPayment.timestampMillis),
                ),
              style = MaterialTheme.typography.labelSmall,
              color = soft,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Text(
            text =
              if (LocalHideAmounts.current) "+$MASKED_AMOUNT" else "+${CurrencyFormatter.formatInr(lastPayment.amount)}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
          )
          Icon(
            imageVector = Icons.Rounded.VolumeUp,
            contentDescription = stringResource(R.string.action_replay),
            tint = soft,
            modifier = Modifier.size(20.dp),
          )
        } else {
          Text(
            text = stringResource(R.string.hero_waiting),
            style = MaterialTheme.typography.bodyMedium,
            color = soft,
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
          )
        }
      }
    }
  }
  }
}

@Composable
private fun HeroChip(text: String) {
  Surface(
    color = Color.White.copy(alpha = 0.16f),
    contentColor = Color.White,
    shape = RoundedCornerShape(99.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}

/** "Listening", "Muted" or "Announcing" with a softly pulsing dot while the soundbox is live. */
@Composable
private fun ListeningPill(isMuted: Boolean, isSpeaking: Boolean, isListening: Boolean) {
  val live = isSpeaking || (isListening && !isMuted)
  val label =
    when {
      isSpeaking -> stringResource(R.string.status_announcing)
      isMuted -> stringResource(R.string.status_muted)
      isListening -> stringResource(R.string.status_auto_listen_active)
      else -> stringResource(R.string.status_auto_listen_needed)
    }
  val dotColor = if (live) Color(0xFF81C995) else Color(0xFFFDD663)

  val transition = rememberInfiniteTransition(label = "listening_pulse")
  val pulse by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = if (isSpeaking) 700 else 1600, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "pulse_progress",
    )

  Surface(
    color = Color.White.copy(alpha = 0.16f),
    contentColor = Color.White,
    shape = RoundedCornerShape(99.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      Box(modifier = Modifier.size(12.dp), contentAlignment = Alignment.Center) {
        if (live) {
          Box(
            modifier =
              Modifier
                .size(12.dp)
                .scale(0.5f + pulse * 0.9f)
                .background(dotColor.copy(alpha = (1f - pulse) * 0.55f), CircleShape),
          )
        }
        Box(modifier = Modifier.size(8.dp).background(dotColor, CircleShape))
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
      )
    }
  }
}
