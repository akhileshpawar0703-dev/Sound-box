package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.SpeakerPhone
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CurrencyFormatter
import com.example.domain.PermissionDescriptions
import com.example.security.AppDetails
import com.example.service.SystemStatusHelper
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PayChimeColors

/** Version, build, phone and privacy facts about this copy of PayChime. */
@Composable
fun AboutScreen(
  paymentCount: Int,
  customerCount: Int,
  onBack: () -> Unit,
  onCopied: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val details = remember { AppDetails.load(context) }
  val extras = PayChimeColors.current

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item(key = "top_bar") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("about_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
          Text(
            text = "App details",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
      }

      item(key = "about_hero") {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(28.dp))
              .background(Brush.linearGradient(listOf(extras.heroStart, extras.heroEnd)))
              .padding(horizontal = 20.dp, vertical = 24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.SpeakerPhone,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(34.dp),
              )
            }
            Text(
              text = details.appName,
              style = MaterialTheme.typography.headlineMedium,
              color = Color.White,
            )
            Text(
              text = "Version ${details.versionName} · Build ${details.buildNumber}",
              style = MaterialTheme.typography.bodyLarge,
              color = Color.White.copy(alpha = 0.9f),
            )
            Text(
              text = "UPI soundbox and udhar khata that works without internet",
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.8f),
              textAlign = TextAlign.Center,
            )
          }
        }
      }

      item(key = "about_version") {
        InfoCard(title = "This version") {
          InfoRow("Version", details.versionName)
          InfoRow("Build number", "#${details.buildNumber}")
          InfoRow("Version code", details.versionCode.toString())
          InfoRow("Made from code", details.commit)
          InfoRow("Built on", details.buildDate)
          InfoRow("Build type", details.buildTypeLabel)
          InfoRow("Package", details.packageName, mono = true)
        }
      }

      item(key = "about_phone") {
        InfoCard(title = "This phone") {
          InfoRow("Android", "${details.androidRelease} (API ${details.apiLevel})")
          InfoRow("Device", details.deviceName)
          if (details.firstInstallMillis > 0L) {
            InfoRow("First installed", CurrencyFormatter.formatFullDateTime(details.firstInstallMillis))
          }
          if (details.lastUpdateMillis > 0L) {
            InfoRow("Last updated", CurrencyFormatter.formatFullDateTime(details.lastUpdateMillis))
          }
          InfoRow("Payments saved", paymentCount.toString())
          InfoRow("Udhar customers", customerCount.toString())
        }
      }

      item(key = "about_privacy") {
        InfoCard(title = "Offline and private") {
          CheckLine(
            good = !details.canSendOnline,
            goodText = "No internet access. PayChime cannot send anything out of this phone.",
            badText = "Warning: this copy of PayChime is able to use the internet.",
          )
          CheckLine(
            good = !details.cloudBackupOn,
            goodText = "Cloud backup is off. Nothing is copied to Google Drive.",
            badText = "Warning: cloud backup is on for this copy of PayChime.",
          )
          Text(
            text = "Everything you enter stays on this phone until you delete your account.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      item(key = "about_permissions") {
        InfoCard(title = "What PayChime is allowed to do") {
          if (details.permissions.isEmpty()) {
            Text(
              text = "No special permissions.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          details.permissions.forEachIndexed { index, permission ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Text(
              text = PermissionDescriptions.describe(permission),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Text(
            text = "Notification access, which lets PayChime hear payment alerts, is switched on separately in your phone's settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      item(key = "about_updates") {
        InfoCard(title = "Updates") {
          Text(
            text = "PayChime never checks the internet for updates. To update, install the newer APK over this one. Your payments and udhar khata are kept.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = {
              clipboard.setText(AnnotatedString(details.asText()))
              onCopied()
            },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("copy_details_button"),
          ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Copy app details", modifier = Modifier.padding(start = 8.dp))
          }
          OutlinedButton(
            onClick = { SystemStatusHelper.openAppDetailsSettings(context) },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("open_app_settings_button"),
          ) {
            Text("Open PayChime in phone settings")
          }
        }
      }

      item(key = "about_libraries") {
        InfoCard(title = "Built with") {
          listOf(
            "Jetpack Compose, Room and DataStore (Apache 2.0)",
            "ZXing QR code library (Apache 2.0)",
            "Plus Jakarta Sans and JetBrains Mono fonts (SIL Open Font License)",
          ).forEach { line ->
            Text(
              text = line,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
  ElevatedCard(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      content()
    }
  }
}

@Composable
private fun InfoRow(label: String, value: String, mono: Boolean = false) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.42f),
    )
    Text(
      text = value,
      style = if (mono) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
      fontFamily = if (mono) JetBrainsMono else null,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.End,
      modifier = Modifier.weight(0.58f),
    )
  }
}

@Composable
private fun CheckLine(good: Boolean, goodText: String, badText: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Icon(
      imageVector = if (good) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
      contentDescription = null,
      tint = if (good) PayChimeColors.current.received else MaterialTheme.colorScheme.tertiary,
      modifier = Modifier.size(22.dp),
    )
    Text(
      text = if (good) goodText else badText,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
  }
}
