package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.PayChimeColors

/** Shown instead of the app's screens while the app lock is on and has not been opened yet. */
@Composable
fun LockScreen(
  storeName: String,
  onUnlockClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extras = PayChimeColors.current
  val ring by
    rememberInfiniteTransition(label = "lock_ring")
      .animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "lock_ring_progress",
      )

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Brush.verticalGradient(listOf(extras.heroStart, extras.heroEnd))),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.padding(32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(modifier = Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          drawCircle(
            color = Color.White.copy(alpha = (1f - ring) * 0.35f),
            radius = size.minDimension / 2f * (0.62f + 0.38f * ring),
          )
        }
        Box(
          modifier = Modifier.size(86.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(40.dp),
          )
        }
      }

      Text(
        text = stringResource(R.string.lock_title),
        style = MaterialTheme.typography.headlineMedium,
        color = Color.White,
      )
      Text(
        text = stringResource(R.string.lock_subtitle, storeName),
        style = MaterialTheme.typography.bodyLarge,
        color = Color.White.copy(alpha = 0.86f),
        textAlign = TextAlign.Center,
      )
      Button(
        onClick = onUnlockClick,
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = extras.heroEnd),
        modifier = Modifier.padding(top = 10.dp).height(52.dp).widthIn(min = 220.dp).testTag("unlock_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Fingerprint,
          contentDescription = null,
          modifier = Modifier.size(22.dp),
        )
        Text(
          text = stringResource(R.string.lock_unlock),
          modifier = Modifier.padding(start = 8.dp),
        )
      }
    }
  }
}
