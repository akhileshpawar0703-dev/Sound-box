package com.example.ui.screens

import com.example.ui.components.TodayHeroCard
import com.example.ui.components.QuickActionsRow
import com.example.ui.components.QuickAction
import com.example.ui.components.HomeHeader
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PaymentEntity
import com.example.domain.KhataSummary
import com.example.ui.PayChimeUiState
import com.example.ui.components.AutoListenSetupCard
import com.example.ui.components.PaymentListItem
import com.example.ui.components.PaymentReceiptDialog
import com.example.ui.components.UdharHomeCard
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundboxHomeScreen(
  uiState: PayChimeUiState,
  onToggleMute: () -> Unit,
  onUpdateStoreName: (String) -> Unit,
  onCompleteSetup: (String, String) -> Unit,
  onReplayLast: () -> Unit,
  onReplayPayment: (PaymentEntity) -> Unit,
  onDeletePayment: (Long) -> Unit,
  onAmountChanged: (String) -> Unit,
  onQuickAmountClick: (Int) -> Unit,
  onSelectSimApp: (String) -> Unit,
  onSimulatePayment: () -> Unit,
  onTestVoice: () -> Unit,
  onToggleAutoDemo: (Boolean) -> Unit,
  onToggleRushHour: (Boolean) -> Unit,
  onOpenDashboard: () -> Unit,
  onOpenQrPay: () -> Unit,
  onOpenGuide: () -> Unit,
  onSeeAllHistory: () -> Unit,
  onRefreshReadiness: () -> Unit,
  modifier: Modifier = Modifier,
  onAnnounceTotal: () -> Unit = {},
  onOpenProfile: () -> Unit = {},
  udharSummary: KhataSummary = KhataSummary(),
  onOpenUdhar: () -> Unit = {},
) {
  val keyboardController = LocalSoftwareKeyboardController.current
  var showEditStoreDialog by remember { mutableStateOf(false) }
  var selectedReceipt by remember { mutableStateOf<PaymentEntity?>(null) }

  val quickAmounts = remember { listOf(10, 50, 100, 250, 500, 1000) }
  val simApps = remember {
    listOf(
      "gpay" to "GPay",
      "phonepe" to "PhonePe",
      "paytm" to "Paytm",
      "bhim" to "BHIM",
      "amazon_pay" to "Amazon Pay",
      "cred" to "CRED",
      "random" to "Any UPI",
    )
  }

  val recentPreview = remember(uiState.payments) { uiState.payments.take(5) }
  val setupComplete = uiState.settings.isSetupComplete

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Greeting, store name and the help / mute buttons
      item(key = "header") {
        HomeHeader(
          storeName = uiState.settings.storeName,
          subtitle =
            if (setupComplete) {
              "${uiState.settings.merchantUpiId} • ${uiState.settings.language.displayName}"
            } else {
              uiState.settings.language.displayName
            },
          isMuted = uiState.settings.isMuted,
          onEditStore = { showEditStoreDialog = true },
          onOpenGuide = onOpenGuide,
          onToggleMute = onToggleMute,
          photoVersion = uiState.settings.profilePhotoVersion,
          onOpenProfile = onOpenProfile,
        )
      }

      // Today's collection: the blue hero card
      item(key = "hero_card") {
        TodayHeroCard(
          todayTotal = uiState.todayTotal,
          todayCount = uiState.todayPayments.size,
          yesterdayTotal = uiState.yesterdayTotal,
          lastPayment = uiState.lastPayment,
          isMuted = uiState.settings.isMuted,
          isSpeaking = uiState.isSpeaking,
          isListening =
            uiState.readiness.notificationAccessGranted && uiState.settings.autoListenEnabled,
          goalProgress = uiState.goalProgress,
          dailyGoal = uiState.settings.dailyGoal,
          onReplayClick = onReplayLast,
        )
      }

      // Automatic UPI Notification Access Setup (auto-hides once granted)
      item(key = "auto_listen_setup") {
        AutoListenSetupCard(
          notificationAccessGranted = uiState.readiness.notificationAccessGranted,
          postNotificationsGranted = uiState.readiness.postNotificationsGranted,
          autoBackgroundEnabled = uiState.settings.autoBackgroundEnabled,
          onPermissionsChanged = onRefreshReadiness,
        )
      }

      // Round shortcuts: show QR, reports, replay the last payment, say today's total
      item(key = "quick_actions") {
        val quickActions =
          remember(onOpenQrPay, onOpenDashboard, onReplayLast, onAnnounceTotal) {
            listOf(
              QuickAction(Icons.Rounded.QrCode2, R.string.nav_qr_pay, "quick_qr_button", onOpenQrPay),
              QuickAction(Icons.Rounded.AutoGraph, R.string.quick_reports, "quick_dashboard_button", onOpenDashboard),
              QuickAction(Icons.Rounded.Replay, R.string.quick_replay, "quick_replay_button", onReplayLast),
              QuickAction(Icons.Rounded.RecordVoiceOver, R.string.quick_say_total, "quick_total_button", onAnnounceTotal),
            )
          }
        QuickActionsRow(actions = quickActions)
      }

      item(key = "udhar_card") {
        UdharHomeCard(summary = udharSummary, onOpen = onOpenUdhar)
      }

      // Shop Setup Card (shown only until setup is complete)
      item(key = "setup_card") {
        AnimatedVisibility(visible = !setupComplete) {
          var draftStore by remember(uiState.settings.storeName) {
            mutableStateOf(uiState.settings.storeName)
          }
          var draftUpi by remember(uiState.settings.merchantUpiId) {
            mutableStateOf(
              if (uiState.settings.merchantUpiId == "mystore@okaxis") "" else uiState.settings.merchantUpiId,
            )
          }

          OutlinedCard(
            shape = RoundedCornerShape(20.dp),
            colors =
              CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
              ),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Verified,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = stringResource(R.string.setup_card_title),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Text(
                text = stringResource(R.string.setup_card_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              OutlinedTextField(
                value = draftStore,
                onValueChange = { if (it.length <= 28) draftStore = it },
                singleLine = true,
                label = { Text(stringResource(R.string.store_name_dialog_title)) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("setup_store_input"),
              )
              OutlinedTextField(
                value = draftUpi,
                onValueChange = { if (it.length <= 64) draftUpi = it },
                singleLine = true,
                label = { Text(stringResource(R.string.qr_upi_id_label)) },
                placeholder = { Text(stringResource(R.string.qr_upi_id_hint)) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("setup_upi_input"),
              )
              Button(
                onClick = {
                  keyboardController?.hide()
                  onCompleteSetup(draftStore, draftUpi)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("complete_setup_button"),
              ) {
                Text(stringResource(R.string.setup_finish_cta))
              }
            }
          }
        }
      }

      // Demo & Counter Simulator Card (automatically disabled/hidden once setup is complete)
      item(key = "simulator_card") {
        AnimatedVisibility(visible = !setupComplete) {
          ElevatedCard(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = stringResource(R.string.test_section_title),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = stringResource(R.string.test_section_subtitle),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              OutlinedTextField(
                value = uiState.amountInput,
                onValueChange = onAmountChanged,
                modifier = Modifier.fillMaxWidth().testTag("amount_input"),
                singleLine = true,
                prefix = {
                  Text(
                    text = "₹ ",
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                  )
                },
                placeholder = { Text(stringResource(R.string.amount_hint)) },
                keyboardOptions =
                  KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                  ),
                keyboardActions =
                  KeyboardActions(
                    onDone = {
                      keyboardController?.hide()
                      onSimulatePayment()
                    },
                  ),
                shape = RoundedCornerShape(14.dp),
              )

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                quickAmounts.forEach { preset ->
                  SuggestionChip(
                    onClick = { onQuickAmountClick(preset) },
                    label = { Text("₹$preset", fontFamily = JetBrainsMono) },
                    modifier = Modifier.testTag("preset_amount_$preset"),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                simApps.forEach { (id, label) ->
                  FilterChip(
                    selected = uiState.selectedSimAppId == id,
                    onClick = { onSelectSimApp(id) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("sim_app_$id"),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Button(
                  onClick = {
                    keyboardController?.hide()
                    onSimulatePayment()
                  },
                  shape = RoundedCornerShape(14.dp),
                  modifier =
                    Modifier
                      .weight(1f)
                      .height(50.dp)
                      .testTag("simulate_payment_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.size(6.dp))
                  Text(stringResource(R.string.receive_payment_cta))
                }

                TextButton(
                  onClick = onTestVoice,
                  modifier = Modifier.height(50.dp).testTag("test_voice_button"),
                ) {
                  Text(stringResource(R.string.action_test_voice))
                }
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                  Text(
                    text = stringResource(R.string.auto_demo_title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = stringResource(R.string.auto_demo_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = uiState.autoDemoEnabled,
                  onCheckedChange = onToggleAutoDemo,
                  modifier = Modifier.testTag("auto_demo_switch"),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                  Text(
                    text = stringResource(R.string.rush_hour_title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = stringResource(R.string.rush_hour_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = uiState.settings.demoRushHour,
                  onCheckedChange = onToggleRushHour,
                  modifier = Modifier.testTag("rush_hour_switch"),
                )
              }
            }
          }
        }
      }

      // Recent Payments Preview Card
      item(key = "recent_header") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.recent_payments_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          if (uiState.payments.isNotEmpty()) {
            TextButton(
              onClick = onSeeAllHistory,
              modifier = Modifier.testTag("see_all_history_button"),
            ) {
              Text(stringResource(R.string.see_all))
            }
          }
        }
      }

      if (recentPreview.isEmpty()) {
        item(key = "empty_recent") {
          ElevatedCard(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = stringResource(R.string.empty_payments_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.empty_payments_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        itemsIndexed(recentPreview, key = { _, item -> item.id }) { index, payment ->
          Surface(
            modifier = Modifier.animateItem(),
            color = MaterialTheme.colorScheme.surface,
            shape =
              when {
                recentPreview.size == 1 -> RoundedCornerShape(18.dp)
                index == 0 -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                index == recentPreview.lastIndex ->
                  RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
                else -> RoundedCornerShape(0.dp)
              },
            tonalElevation = 1.dp,
          ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp)) {
              PaymentListItem(
                payment = payment,
                onReplayClick = { onReplayPayment(payment) },
                onItemClick = { selectedReceipt = payment },
              )
              if (index < recentPreview.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
              }
            }
          }
        }
      }

      item(key = "disclaimer") {
        Text(
          text = stringResource(R.string.safety_disclaimer),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )
      }
    }
  }

  selectedReceipt?.let { receipt ->
    PaymentReceiptDialog(
      payment = receipt,
      onDismiss = { selectedReceipt = null },
      onReplay = { onReplayPayment(receipt) },
      onDelete = { onDeletePayment(receipt.id) },
    )
  }

  if (showEditStoreDialog) {
    var draftName by remember(uiState.settings.storeName) {
      mutableStateOf(uiState.settings.storeName)
    }
    AlertDialog(
      onDismissRequest = { showEditStoreDialog = false },
      title = { Text(stringResource(R.string.store_name_dialog_title)) },
      text = {
        OutlinedTextField(
          value = draftName,
          onValueChange = { if (it.length <= 28) draftName = it },
          singleLine = true,
          placeholder = { Text(stringResource(R.string.store_name_hint)) },
          modifier = Modifier.fillMaxWidth().testTag("store_name_dialog_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateStoreName(draftName)
            showEditStoreDialog = false
          },
          modifier = Modifier.testTag("store_name_save_button"),
        ) {
          Text(stringResource(R.string.save))
        }
      },
      dismissButton = {
        TextButton(onClick = { showEditStoreDialog = false }) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }
}
