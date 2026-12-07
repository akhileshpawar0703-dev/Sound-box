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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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

private val BigPaymentChoices = listOf(0L, 500L, 1_000L, 2_000L, 5_000L, 10_000L)
private val ThankYouSuggestions =
  listOf("Thank you, visit again!", "धन्यवाद, फिर आइए!", "Have a nice day!")

/** Settings that help a small shop: a spoken thank-you, a big-payment call-out and an app lock. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShopToolsCard(
  thankYouMessage: String,
  bigPaymentThreshold: Long,
  appLockEnabled: Boolean,
  onThankYouChanged: (String) -> Unit,
  onBigPaymentSelected: (Long) -> Unit,
  onAppLockToggle: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showThankYouDialog by remember { mutableStateOf(false) }

  ElevatedCard(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Storefront,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(R.string.shop_tools_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { showThankYouDialog = true }
            .padding(vertical = 4.dp)
            .testTag("thank_you_row"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
            text = stringResource(R.string.settings_thank_you_title),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              thankYouMessage.ifBlank { stringResource(R.string.settings_thank_you_off) },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

      Text(
        text = stringResource(R.string.settings_big_payment_title),
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = stringResource(R.string.settings_big_payment_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        BigPaymentChoices.forEach { limit ->
          FilterChip(
            selected = bigPaymentThreshold == limit,
            onClick = { onBigPaymentSelected(limit) },
            label = {
              Text(
                if (limit == 0L) {
                  stringResource(R.string.settings_goal_off)
                } else {
                  CurrencyFormatter.formatInr(limit.toDouble())
                },
              )
            },
            modifier = Modifier.testTag("big_payment_chip_$limit"),
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
            text = stringResource(R.string.settings_lock_title),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(R.string.settings_lock_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = appLockEnabled,
          onCheckedChange = onAppLockToggle,
          modifier = Modifier.testTag("app_lock_switch"),
        )
      }
    }
  }

  if (showThankYouDialog) {
    var draft by remember(thankYouMessage) { mutableStateOf(thankYouMessage) }
    AlertDialog(
      onDismissRequest = { showThankYouDialog = false },
      title = { Text(stringResource(R.string.settings_thank_you_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = stringResource(R.string.settings_thank_you_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = draft,
            onValueChange = { if (it.length <= 80) draft = it },
            maxLines = 2,
            supportingText = { Text("${draft.length}/80") },
            modifier = Modifier.fillMaxWidth().testTag("thank_you_input"),
          )
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThankYouSuggestions.forEach { suggestion ->
              FilterChip(
                selected = draft == suggestion,
                onClick = { draft = suggestion },
                label = { Text(suggestion) },
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onThankYouChanged(draft)
            showThankYouDialog = false
          },
          modifier = Modifier.testTag("thank_you_save"),
        ) {
          Text(stringResource(R.string.save))
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            onThankYouChanged("")
            showThankYouDialog = false
          },
        ) {
          Text(stringResource(R.string.settings_thank_you_turn_off))
        }
      },
    )
  }
}
