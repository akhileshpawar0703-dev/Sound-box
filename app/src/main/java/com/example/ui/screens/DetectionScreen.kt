package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.DetectionEntry
import com.example.domain.DetectionOutcome
import com.example.service.SystemReadinessStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The "payment not heard?" page. It shows whether PayChime can receive alerts at all, lets the
 * merchant reconnect and look for missed payments, and lists the latest alerts from payment apps
 * with the reason each one was or was not counted.
 */
@Composable
fun DetectionScreen(
  entries: List<DetectionEntry>,
  readiness: SystemReadinessStatus,
  onBack: () -> Unit,
  onReconnect: () -> Unit,
  onScan: () -> Unit,
  onOpenAccessSettings: () -> Unit,
  onOpenBatterySettings: () -> Unit,
  onClear: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val timeFormat = remember { SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(key = "det_header") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("detection_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
          Column {
            Text(
              text = "Payment not heard?",
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "See what PayChime received and why.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item(key = "det_status") {
        ElevatedCard(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StatusRow("Notification access", readiness.notificationAccessGranted, "On", "Off: turn it on")
            StatusRow("Listening for alerts", readiness.listenerConnected, "Connected", "Not connected: tap Reconnect")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = onReconnect,
                modifier = Modifier.weight(1f).testTag("detection_reconnect_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Text("Reconnect")
              }
              OutlinedButton(
                onClick = onScan,
                modifier = Modifier.weight(1f).testTag("detection_scan_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Text("Find missed")
              }
            }
            Text(
              text = "\"Find missed\" looks at alerts still waiting in your notification shade and counts any payment that was never heard. Do not clear the alert until the payment shows here.",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item(key = "det_list_title") {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = if (entries.isEmpty()) "No alerts seen yet" else "Latest alerts from payment apps",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
          )
          if (entries.isNotEmpty()) {
            TextButton(onClick = onClear, modifier = Modifier.testTag("detection_clear_button")) { Text("Clear") }
          }
        }
      }

      if (entries.isEmpty()) {
        item(key = "det_empty") {
          Text(
            text =
              "Make a small test payment. If it does not appear here within a few seconds, your phone never gave the alert to PayChime. Fix that with the tips below.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      items(entries, key = { "${it.timeMillis}|${it.source}|${it.snippet}" }) { entry ->
        EntryCard(entry = entry, whenText = timeFormat.format(Date(entry.timeMillis)))
      }

      item(key = "det_tips") {
        OutlinedCard(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "If your payment is not in the list",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                "PayChime never received the alert. On OnePlus and similar phones:\n" +
                  "1. Turn Notification access on, after choosing \"Allow restricted settings\" in App info.\n" +
                  "2. Set battery to \"Don't optimize\" and turn Auto launch on.\n" +
                  "3. Open Recent apps, then lock PayChime (pull the card down or tap its menu, then Lock). Swiping it away can stop alerts.\n" +
                  "4. Keep notifications turned on in your UPI app (Google Pay, PhonePe, Paytm).",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = onOpenAccessSettings,
                modifier = Modifier.weight(1f).testTag("detection_access_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Text("Notification access")
              }
              OutlinedButton(
                onClick = onOpenBatterySettings,
                modifier = Modifier.weight(1f).testTag("detection_battery_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Text("Battery")
              }
            }
            Text(
              text = "This list stays in memory only. It is never saved and disappears when the app closes.",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StatusRow(label: String, ok: Boolean, okText: String, badText: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Icon(
      imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
      contentDescription = null,
      tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
      modifier = Modifier.size(22.dp),
    )
    Column {
      Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
      Text(
        text = if (ok) okText else badText,
        style = MaterialTheme.typography.bodyMedium,
        color = if (ok) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
      )
    }
  }
}

@Composable
private fun EntryCard(entry: DetectionEntry, whenText: String) {
  val (container, content) =
    when (entry.outcome) {
      DetectionOutcome.COUNTED,
      DetectionOutcome.CAUGHT_UP -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
      DetectionOutcome.DUPLICATE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
      DetectionOutcome.SKIPPED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
  OutlinedCard(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = "${entry.source} · $whenText",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
        )
        Surface(color = container, shape = RoundedCornerShape(99.dp)) {
          Text(
            text = entry.outcome.label,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
          )
        }
      }
      Text(text = entry.snippet, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
      Text(text = entry.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}
