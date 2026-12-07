package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PaymentEntity
import com.example.domain.CurrencyFormatter
import com.example.ui.theme.PayChimeColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** A payment to celebrate, and whether it reached the merchant's big-payment limit. */
data class Celebration(val payment: PaymentEntity, val isBig: Boolean)

/**
 * Full-screen "payment received" moment: a green tick that draws itself, the amount counting up
 * and, for big payments, a burst of confetti. Tap anywhere to close it; it also closes by itself.
 */
@Composable
fun PaymentSuccessOverlay(
  visible: Boolean,
  celebration: Celebration?,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible && celebration != null,
    enter = fadeIn(tween(180)),
    exit = fadeOut(tween(260)),
    modifier = modifier,
  ) {
    if (celebration != null) {
      // Keyed on the payment so a second payment arriving mid-celebration restarts the animation.
      key(celebration.payment.id) {
        val extras = PayChimeColors.current
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .background(Color.Black.copy(alpha = 0.55f))
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onDismiss,
              ),
          contentAlignment = Alignment.Center,
        ) {
          if (celebration.isBig) {
            Confetti(
              seed = celebration.payment.id,
              colors = listOf(extras.gold, extras.received, Color(0xFF1A73E8), Color(0xFFEA4335), Color.White),
              modifier = Modifier.fillMaxSize(),
            )
          }
          SuccessCard(celebration = celebration)
        }
      }
    }
  }
}

@Composable
private fun SuccessCard(celebration: Celebration) {
  val payment = celebration.payment
  val extras = PayChimeColors.current
  val accent = if (celebration.isBig) extras.gold else extras.received
  val pop = remember { Animatable(0.82f) }
  LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 380f)) }

  Surface(
    shape = RoundedCornerShape(28.dp),
    color = MaterialTheme.colorScheme.surface,
    shadowElevation = 16.dp,
    modifier =
      Modifier
        .padding(32.dp)
        .widthIn(max = 340.dp)
        .fillMaxWidth()
        .graphicsLayer {
          scaleX = pop.value
          scaleY = pop.value
        },
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      AnimatedTick(color = accent, modifier = Modifier.size(104.dp))
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text =
          stringResource(
            if (celebration.isBig) R.string.success_big_payment else R.string.success_payment_received,
          ),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      AnimatedAmount(
        amount = payment.amount,
        style = MaterialTheme.typography.displayLarge,
        color = MaterialTheme.colorScheme.onSurface,
        durationMillis = 900,
      )
      Text(
        text = payment.payerName,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 2,
      )
      Text(
        text =
          stringResource(
            R.string.hero_last_payment_meta,
            payment.appName,
            CurrencyFormatter.formatTime(payment.timestampMillis),
          ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** A coloured disc that pops in, then a white tick that draws itself, with a ring rippling out. */
@Composable
private fun AnimatedTick(color: Color, modifier: Modifier = Modifier) {
  val disc = remember { Animatable(0f) }
  val tick = remember { Animatable(0f) }
  val ripple =
    rememberInfiniteTransition(label = "tick_ripple")
      .animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "ripple_progress",
      )

  LaunchedEffect(Unit) {
    disc.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 300f))
    tick.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
  }

  Canvas(modifier = modifier) {
    val r = size.minDimension / 2f
    val c = center
    val rippleValue = ripple.value
    drawCircle(
      color = color.copy(alpha = (1f - rippleValue) * 0.35f),
      radius = r * (0.78f + 0.22f * rippleValue),
      center = c,
    )
    drawCircle(color = color, radius = r * 0.78f * disc.value, center = c)

    val path =
      Path().apply {
        moveTo(c.x - r * 0.30f, c.y + r * 0.02f)
        lineTo(c.x - r * 0.09f, c.y + r * 0.23f)
        lineTo(c.x + r * 0.32f, c.y - r * 0.20f)
      }
    val measure = PathMeasure().apply { setPath(path, false) }
    val drawn = Path()
    measure.getSegment(0f, measure.length * tick.value, drawn, true)
    drawPath(
      path = drawn,
      color = Color.White,
      style = Stroke(width = r * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

private class Particle(
  val angle: Float,
  val speed: Float,
  val size: Float,
  val color: Color,
  val spin: Float,
)

/** Pieces of confetti thrown up from behind the card that spin, fall and fade. */
@Composable
private fun Confetti(seed: Long, colors: List<Color>, modifier: Modifier = Modifier) {
  val progress = remember { Animatable(0f) }
  val particles =
    remember(seed) {
      val random = Random(seed)
      List(40) {
        Particle(
          angle = random.nextFloat() * 2f * PI.toFloat(),
          speed = 0.35f + random.nextFloat() * 0.65f,
          size = 7f + random.nextFloat() * 9f,
          color = colors[random.nextInt(colors.size)],
          spin = random.nextFloat() * 360f,
        )
      }
    }
  LaunchedEffect(seed) {
    progress.snapTo(0f)
    progress.animateTo(1f, tween(2000, easing = LinearOutSlowInEasing))
  }

  Canvas(modifier = modifier) {
    val p = progress.value
    val origin = Offset(size.width / 2f, size.height * 0.45f)
    particles.forEach { piece ->
      val distance = size.minDimension * 0.6f * piece.speed * p
      val x = origin.x + cos(piece.angle) * distance
      val y = origin.y + sin(piece.angle) * distance + size.height * 0.22f * p * p
      withTransform({ rotate(piece.spin + 360f * p, Offset(x, y)) }) {
        drawRoundRect(
          color = piece.color.copy(alpha = (1f - p).coerceIn(0f, 1f)),
          topLeft = Offset(x - piece.size / 2f, y - piece.size / 4f),
          size = Size(piece.size, piece.size / 2f),
          cornerRadius = CornerRadius(2f, 2f),
        )
      }
    }
  }
}
