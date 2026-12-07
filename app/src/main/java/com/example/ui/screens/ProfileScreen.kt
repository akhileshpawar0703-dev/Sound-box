package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.domain.ProfileRules
import com.example.domain.UpiIdRules
import com.example.model.ShopCategory
import com.example.security.PrivacyAudit
import com.example.ui.PayChimeUiState
import com.example.ui.components.AnimatedAmount
import com.example.ui.components.LocalHideAmounts
import com.example.ui.components.ShopAvatar
import com.example.ui.theme.PayChimeColors

private const val PROTECTION_COUNT = 5

/**
 * The shop's profile: photo, who runs it, how to reach them and get paid, and everything about
 * privacy and the data kept on this phone. Nothing here is ever sent online.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
  uiState: PayChimeUiState,
  onBack: () -> Unit,
  onSaveProfile: (String, String, String, ShopCategory, String) -> Unit,
  onSaveUpiId: (String) -> Unit,
  onPhotoPicked: (Uri) -> Unit,
  onRemovePhoto: () -> Unit,
  onOpenQr: () -> Unit,
  onAppLockToggle: (Boolean) -> Unit,
  onPrivacyScreenToggle: (Boolean) -> Unit,
  onHideAmountsToggle: (Boolean) -> Unit,
  onEraseAllData: () -> Unit,
  modifier: Modifier = Modifier,
  onOpenAbout: () -> Unit = {},
) {
  val context = LocalContext.current
  val settings = uiState.settings
  val audit = remember { PrivacyAudit.inspect(context) }
  var showEraseDialog by remember { mutableStateOf(false) }

  val photoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onPhotoPicked(uri)
    }
  val pickPhoto: () -> Unit = {
    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
  }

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
            modifier = Modifier.minimumInteractiveComponentSize().testTag("profile_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
          Text(
            text = stringResource(R.string.profile_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
      }

      // Photo, shop name and quick facts
      item(key = "profile_hero") {
        ProfileHero(
          storeName = settings.storeName,
          ownerName = settings.ownerName,
          category = settings.shopCategory,
          upiId = settings.merchantUpiId.takeUnless { UpiIdRules.isPlaceholder(it) },
          photoVersion = settings.profilePhotoVersion,
          onChangePhoto = pickPhoto,
          onRemovePhoto = onRemovePhoto,
        )
      }

      item(key = "profile_stats") {
        CompositionLocalProvider(LocalHideAmounts provides settings.hideAmounts) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StatCard(
              label = stringResource(R.string.profile_stat_today),
              modifier = Modifier.weight(1f),
            ) {
              AnimatedAmount(
                amount = uiState.todayTotal,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            StatCard(
              label = stringResource(R.string.profile_stat_total),
              modifier = Modifier.weight(1f),
            ) {
              AnimatedAmount(
                amount = uiState.allTimeTotal,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            StatCard(
              label = stringResource(R.string.profile_stat_payments),
              modifier = Modifier.weight(1f),
            ) {
              val count by
                animateIntAsState(
                  targetValue = uiState.allTimeCount,
                  animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
                  label = "profile_payment_count",
                )
              Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }

      // Shop details form
      item(key = "profile_details") {
        var shopName by remember(settings.storeName) { mutableStateOf(settings.storeName) }
        var ownerName by remember(settings.ownerName) { mutableStateOf(settings.ownerName) }
        var phone by remember(settings.ownerPhone) { mutableStateOf(settings.ownerPhone) }
        var category by remember(settings.shopCategory) { mutableStateOf(settings.shopCategory) }
        var address by remember(settings.shopAddress) { mutableStateOf(settings.shopAddress) }

        val phoneNormalized = ProfileRules.normalizePhone(phone)
        val phoneOk = ProfileRules.isValidPhone(phoneNormalized)
        val changed =
          shopName.trim() != settings.storeName ||
            ownerName.trim() != settings.ownerName ||
            phoneNormalized != settings.ownerPhone ||
            category != settings.shopCategory ||
            address.trim() != settings.shopAddress

        SectionCard(title = stringResource(R.string.profile_details_title)) {
          OutlinedTextField(
            value = shopName,
            onValueChange = { if (it.length <= ProfileRules.MAX_SHOP_NAME) shopName = it },
            label = { Text(stringResource(R.string.profile_shop_name)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("profile_shop_name_input"),
          )
          OutlinedTextField(
            value = ownerName,
            onValueChange = { if (it.length <= ProfileRules.MAX_OWNER_NAME) ownerName = it },
            label = { Text(stringResource(R.string.profile_owner_name)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("profile_owner_name_input"),
          )
          OutlinedTextField(
            value = phone,
            onValueChange = { phone = it.filter { c -> c.isDigit() || c == '+' || c == ' ' }.take(16) },
            label = { Text(stringResource(R.string.profile_phone)) },
            prefix = { Text("+91 ") },
            singleLine = true,
            isError = !phoneOk,
            supportingText = { if (!phoneOk) Text(stringResource(R.string.profile_phone_error)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("profile_phone_input"),
          )

          Text(
            text = stringResource(R.string.profile_business_type),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ShopCategory.entries.forEach { option ->
              FilterChip(
                selected = category == option,
                onClick = { category = option },
                label = { Text(option.label) },
                modifier = Modifier.testTag("category_chip_${option.code}"),
              )
            }
          }

          OutlinedTextField(
            value = address,
            onValueChange = { if (it.length <= ProfileRules.MAX_ADDRESS) address = it },
            label = { Text(stringResource(R.string.profile_address)) },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("profile_address_input"),
          )

          Button(
            onClick = { onSaveProfile(shopName, ownerName, phone, category, address) },
            enabled = changed && phoneOk && shopName.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_save_button"),
          ) {
            Text(stringResource(R.string.profile_save))
          }
        }
      }

      // Where the money goes
      item(key = "profile_payment") {
        var upi by
          remember(settings.merchantUpiId) {
            mutableStateOf(if (UpiIdRules.isPlaceholder(settings.merchantUpiId)) "" else settings.merchantUpiId)
          }
        val upiValid = UpiIdRules.isUsable(upi.trim())

        SectionCard(title = stringResource(R.string.profile_payment_title)) {
          OutlinedTextField(
            value = upi,
            onValueChange = { if (it.length <= 64) upi = it.trim() },
            label = { Text(stringResource(R.string.qr_upi_id_label)) },
            placeholder = { Text(stringResource(R.string.qr_upi_id_hint)) },
            singleLine = true,
            isError = upi.isNotBlank() && !upiValid,
            supportingText = {
              if (upi.isNotBlank() && !upiValid) Text(stringResource(R.string.profile_upi_error))
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("profile_upi_input"),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = { onSaveUpiId(upi) },
              enabled = upiValid && upi.trim() != settings.merchantUpiId,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("profile_upi_save_button"),
            ) {
              Text(stringResource(R.string.profile_upi_save))
            }
            OutlinedButton(
              onClick = onOpenQr,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("profile_show_qr_button"),
            ) {
              Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
              Text(
                text = stringResource(R.string.profile_show_qr),
                modifier = Modifier.padding(start = 6.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // Privacy and security
      item(key = "profile_privacy") {
        val protections =
          listOf(
            !audit.canSendOnline,
            !audit.cloudBackupOn,
            settings.appLockEnabled,
            settings.privacyScreen,
            settings.hideAmounts,
          ).count { it }
        val progress by
          animateFloatAsState(
            targetValue = protections / PROTECTION_COUNT.toFloat(),
            animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
            label = "protection_progress",
          )

        SectionCard(title = stringResource(R.string.profile_privacy_title)) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = stringResource(R.string.profile_privacy_score, protections, PROTECTION_COUNT),
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Box(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .height(8.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
              Box(
                modifier =
                  Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress)
                    .clip(CircleShape)
                    .background(PayChimeColors.current.received),
              )
            }
          }

          StatusRow(
            title = stringResource(R.string.profile_offline_title),
            subtitle =
              stringResource(
                if (audit.canSendOnline) R.string.profile_offline_bad else R.string.profile_offline_ok,
              ),
            good = !audit.canSendOnline,
            testTag = "privacy_offline_row",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
          StatusRow(
            title = stringResource(R.string.profile_backup_title),
            subtitle =
              stringResource(if (audit.cloudBackupOn) R.string.profile_backup_bad else R.string.profile_backup_ok),
            good = !audit.cloudBackupOn,
            testTag = "privacy_backup_row",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
          ToggleRow(
            title = stringResource(R.string.settings_lock_title),
            subtitle = stringResource(R.string.settings_lock_subtitle),
            checked = settings.appLockEnabled,
            onCheckedChange = onAppLockToggle,
            testTag = "app_lock_switch",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
          ToggleRow(
            title = stringResource(R.string.profile_privacy_screen_title),
            subtitle = stringResource(R.string.profile_privacy_screen_subtitle),
            checked = settings.privacyScreen,
            onCheckedChange = onPrivacyScreenToggle,
            testTag = "privacy_screen_switch",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
          ToggleRow(
            title = stringResource(R.string.profile_hide_amounts_title),
            subtitle = stringResource(R.string.profile_hide_amounts_subtitle),
            checked = settings.hideAmounts,
            onCheckedChange = onHideAmountsToggle,
            testTag = "hide_amounts_switch",
          )
        }
      }

      // What is kept, and the erase button
      item(key = "profile_data") {
        SectionCard(title = stringResource(R.string.profile_data_title)) {
          Text(
            text = stringResource(R.string.profile_data_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = { showEraseDialog = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("erase_all_button"),
          ) {
            Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
              text = stringResource(R.string.profile_erase),
              modifier = Modifier.padding(start = 8.dp),
            )
          }
        }
      }

      item(key = "profile_version") {
        TextButton(
          onClick = onOpenAbout,
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("profile_about_button"),
        ) {
          Text(
            text = stringResource(R.string.profile_version, BuildConfig.VERSION_NAME) + "  ·  App details",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }

  if (showEraseDialog) {
    AlertDialog(
      onDismissRequest = { showEraseDialog = false },
      title = { Text(stringResource(R.string.profile_erase_title)) },
      text = { Text(stringResource(R.string.profile_erase_body)) },
      confirmButton = {
        Button(
          onClick = {
            showEraseDialog = false
            onEraseAllData()
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("erase_all_confirm"),
        ) {
          Text(stringResource(R.string.profile_erase_confirm))
        }
      },
      dismissButton = {
        TextButton(onClick = { showEraseDialog = false }) { Text(stringResource(R.string.cancel)) }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHero(
  storeName: String,
  ownerName: String,
  category: ShopCategory,
  upiId: String?,
  photoVersion: Long,
  onChangePhoto: () -> Unit,
  onRemovePhoto: () -> Unit,
) {
  val extras = PayChimeColors.current
  val pop = remember { Animatable(0.7f) }
  LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 320f)) }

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
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier.graphicsLayer {
            scaleX = pop.value
            scaleY = pop.value
          },
        contentAlignment = Alignment.BottomEnd,
      ) {
        ShopAvatar(
          storeName = storeName,
          photoVersion = photoVersion,
          size = 104.dp,
          initialStyle = MaterialTheme.typography.headlineLarge,
          modifier = Modifier.border(3.dp, Color.White.copy(alpha = 0.9f), CircleShape),
        )
        Surface(
          onClick = onChangePhoto,
          shape = CircleShape,
          color = Color.White,
          shadowElevation = 4.dp,
          modifier = Modifier.size(36.dp).testTag("profile_change_photo_button"),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              imageVector = Icons.Rounded.CameraAlt,
              contentDescription = stringResource(R.string.profile_change_photo),
              tint = extras.heroEnd,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      Text(
        text = storeName,
        style = MaterialTheme.typography.titleLarge,
        color = Color.White,
        textAlign = TextAlign.Center,
        maxLines = 2,
      )
      if (ownerName.isNotBlank()) {
        Text(
          text = ownerName,
          style = MaterialTheme.typography.bodyLarge,
          color = Color.White.copy(alpha = 0.85f),
        )
      }
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        HeroPill(category.label)
        if (upiId != null) HeroPill(upiId)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onChangePhoto) {
          Text(
            text = stringResource(R.string.profile_change_photo),
            color = Color.White,
          )
        }
        if (photoVersion != 0L) {
          TextButton(onClick = onRemovePhoto, modifier = Modifier.testTag("profile_remove_photo_button")) {
            Text(
              text = stringResource(R.string.profile_remove_photo),
              color = Color.White.copy(alpha = 0.85f),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HeroPill(text: String) {
  Surface(
    color = Color.White.copy(alpha = 0.16f),
    contentColor = Color.White,
    shape = RoundedCornerShape(99.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}

@Composable
private fun StatCard(
  label: String,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  ElevatedCard(
    modifier = modifier,
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      content()
    }
  }
}

@Composable
private fun SectionCard(
  title: String,
  content: @Composable () -> Unit,
) {
  ElevatedCard(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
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

/** A line that reports something true about the app, with a green tick or an amber warning. */
@Composable
private fun StatusRow(title: String, subtitle: String, good: Boolean, testTag: String) {
  Row(
    modifier = Modifier.fillMaxWidth().testTag(testTag),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(
      imageVector = if (good) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
      contentDescription = null,
      tint = if (good) PayChimeColors.current.received else MaterialTheme.colorScheme.tertiary,
      modifier = Modifier.size(24.dp),
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun ToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}
