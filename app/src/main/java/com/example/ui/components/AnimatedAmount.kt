package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.example.domain.CurrencyFormatter

/**
 * A rupee amount that counts up (or down) to its new value whenever it changes, starting from
 * whatever is on screen at that moment so quick successive payments flow into each other.
 */
@Composable
fun AnimatedAmount(
  amount: Double,
  modifier: Modifier = Modifier,
  style: TextStyle = LocalTextStyle.current,
  color: Color = Color.Unspecified,
  durationMillis: Int = 800,
  prefix: String = "",
) {
  var from by remember { mutableDoubleStateOf(0.0) }
  var to by remember { mutableDoubleStateOf(0.0) }
  val progress = remember { Animatable(1f) }

  LaunchedEffect(amount) {
    from += (to - from) * progress.value
    to = amount
    progress.snapTo(0f)
    progress.animateTo(1f, tween(durationMillis, easing = FastOutSlowInEasing))
  }

  val shown = from + (to - from) * progress.value
  val hidden = LocalHideAmounts.current
  Text(
    text = prefix + if (hidden) MASKED_AMOUNT else CurrencyFormatter.formatInr(shown),
    modifier = modifier,
    style = style,
    color = color,
    maxLines = 1,
  )
}
