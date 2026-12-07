package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CurrencyFormatter
import com.example.ui.TopCustomer

/** The shop's best payers over the last seven days, with bars that grow in. */
@Composable
fun TopCustomersCard(customers: List<TopCustomer>, modifier: Modifier = Modifier) {
  val biggest = (customers.maxOfOrNull { it.totalAmount } ?: 0.0).coerceAtLeast(1.0)
  var appeared by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { appeared = true }

  ElevatedCard(
    modifier = modifier.fillMaxWidth().testTag("top_customers_card"),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(R.string.dashboard_top_customers_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = stringResource(R.string.dashboard_top_customers_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      customers.forEachIndexed { index, customer ->
        val fraction by
          animateFloatAsState(
            targetValue = if (appeared) (customer.totalAmount / biggest).toFloat().coerceIn(0.04f, 1f) else 0f,
            animationSpec = tween(durationMillis = 700, delayMillis = index * 90, easing = FastOutSlowInEasing),
            label = "top_customer_bar_$index",
          )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            PayerAvatar(name = customer.name, size = 36.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = customer.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  if (customer.count == 1) {
                    stringResource(R.string.hero_one_payment)
                  } else {
                    stringResource(R.string.hero_many_payments, customer.count)
                  },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = CurrencyFormatter.formatInr(customer.totalAmount),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
          }
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
          ) {
            Box(
              modifier =
                Modifier
                  .fillMaxHeight()
                  .fillMaxWidth(fraction)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primary),
            )
          }
        }
      }
    }
  }
}
