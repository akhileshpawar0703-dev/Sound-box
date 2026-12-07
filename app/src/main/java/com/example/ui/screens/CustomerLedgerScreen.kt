package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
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
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.KhataEntryEntity
import com.example.domain.CustomerBalance
import com.example.domain.KhataRules
import com.example.domain.ReminderLanguage
import com.example.service.SystemStatusHelper
import com.example.ui.UdharUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.CustomerDialog
import com.example.ui.components.EntryDialog
import com.example.ui.components.KhataAvatar
import com.example.ui.components.LocalHideAmounts
import com.example.ui.components.MoneyText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One customer's page: what they owe, add udhar or a payment, send a reminder, see every entry. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerLedgerScreen(
  customerId: Long,
  state: UdharUiState,
  onBack: () -> Unit,
  onAddEntry: (customerId: Long, isCredit: Boolean, amountText: String, note: String, dueDays: Int) -> Unit,
  onDeleteEntry: (Long) -> Unit,
  onEditCustomer: (balance: CustomerBalance, name: String, phone: String) -> Unit,
  onDeleteCustomer: (Long, onDeleted: () -> Unit) -> Unit,
  onNotify: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val balance = state.balances.firstOrNull { it.customer.id == customerId }

  // The customer vanished (deleted) once the list has loaded: leave rather than show an empty page.
  LaunchedEffect(balance == null, state.loaded) {
    if (balance == null && state.loaded) onBack()
  }
  if (balance == null) {
    Box(modifier = modifier.fillMaxSize())
    return
  }

  val context = LocalContext.current
  val customer = balance.customer
  val entries = state.entries[customerId].orEmpty()
  val hideAmounts = LocalHideAmounts.current
  val dateFormat = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
  val nowMillis = remember(balance) { System.currentTimeMillis() }

  var entryDialog by rememberSaveable { mutableStateOf<Boolean?>(null) }
  var showEdit by rememberSaveable { mutableStateOf(false) }
  var showDeleteCustomer by rememberSaveable { mutableStateOf(false) }
  var entryToDelete by remember { mutableStateOf<KhataEntryEntity?>(null) }
  var language by rememberSaveable { mutableStateOf(ReminderLanguage.ENGLISH) }

  val owes = balance.balancePaise > 0L
  val message =
    remember(language, state.shopName, customer.name, balance.balancePaise, state.upiId) {
      KhataRules.reminderMessage(
        language = language,
        shopName = state.shopName,
        customerName = customer.name,
        balancePaise = balance.balancePaise,
        upiId = state.upiId.ifBlank { null },
      )
    }
  val phoneValid = customer.phone.isNotBlank()
  val whatsAppNumber = remember(customer.phone) { KhataRules.whatsAppNumber(customer.phone) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(key = "ledger_header") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("ledger_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
          KhataAvatar(name = customer.name, size = 40.dp)
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = customer.name,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (customer.phone.isNotBlank()) {
              Text(
                text = customer.phone,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(onClick = { showEdit = true }, modifier = Modifier.testTag("ledger_edit_button")) {
            Icon(Icons.Rounded.Edit, contentDescription = "Edit customer")
          }
          IconButton(onClick = { showDeleteCustomer = true }, modifier = Modifier.testTag("ledger_delete_button")) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete customer")
          }
        }
      }

      item(key = "ledger_balance") {
        ElevatedCard(
          shape = RoundedCornerShape(24.dp),
          colors =
            CardDefaults.elevatedCardColors(
              containerColor =
                if (balance.isOverdue) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
            ),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = if (balance.balancePaise < 0L) "Paid in advance" else "Udhar baaki",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            MoneyText(
              paise = balance.balancePaise,
              style = MaterialTheme.typography.displaySmall,
              color = MaterialTheme.colorScheme.onSurface,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.testTag("ledger_balance_amount"),
            )
            val detail =
              when {
                balance.isOverdue && balance.dueMillis > 0L ->
                  "Overdue by ${KhataRules.daysBetween(balance.dueMillis, nowMillis)} days"
                owes && balance.dueMillis > 0L -> "Promised by ${dateFormat.format(Date(balance.dueMillis))}"
                owes -> ""
                balance.balancePaise < 0L -> "Will be used on the next udhar."
                else -> "All settled."
              }
            if (detail.isNotEmpty()) {
              Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = if (balance.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }

      item(key = "ledger_actions") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedButton(
            onClick = { entryDialog = true },
            modifier = Modifier.weight(1f).testTag("ledger_give_udhar_button"),
            shape = RoundedCornerShape(16.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Udhar diya", modifier = Modifier.padding(start = 6.dp))
          }
          Button(
            onClick = { entryDialog = false },
            modifier = Modifier.weight(1f).testTag("ledger_got_payment_button"),
            shape = RoundedCornerShape(16.dp),
          ) {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Paisa mila", modifier = Modifier.padding(start = 6.dp))
          }
        }
      }

      if (owes) {
        item(key = "ledger_reminder") {
          OutlinedCard(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "Send a polite reminder",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReminderLanguage.entries.forEach { option ->
                  FilterChip(
                    selected = language == option,
                    onClick = { language = option },
                    label = { Text(option.label) },
                    modifier = Modifier.testTag("reminder_lang_${option.name.lowercase(Locale.ROOT)}"),
                  )
                }
              }
              Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
                Text(
                  text = if (hideAmounts) "Message hidden while amounts are hidden. It is still sent in full." else message,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(12.dp).testTag("reminder_preview"),
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReminderButton(
                  label = "WhatsApp",
                  icon = { Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp)) },
                  enabled = whatsAppNumber != null,
                  tag = "reminder_whatsapp_button",
                  modifier = Modifier.weight(1f),
                ) {
                  if (!SystemStatusHelper.openWhatsApp(context, whatsAppNumber.orEmpty(), message)) {
                    onNotify("WhatsApp is not installed on this phone.")
                  }
                }
                ReminderButton(
                  label = "SMS",
                  icon = { Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp)) },
                  enabled = phoneValid,
                  tag = "reminder_sms_button",
                  modifier = Modifier.weight(1f),
                ) {
                  if (!SystemStatusHelper.openSmsComposer(context, customer.phone, message)) {
                    onNotify("No SMS app found on this phone.")
                  }
                }
                ReminderButton(
                  label = "Call",
                  icon = { Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp)) },
                  enabled = phoneValid,
                  tag = "reminder_call_button",
                  modifier = Modifier.weight(1f),
                ) {
                  if (!SystemStatusHelper.openDialer(context, customer.phone)) {
                    onNotify("No phone app found on this phone.")
                  }
                }
              }
              OutlinedButton(
                onClick = {
                  if (!SystemStatusHelper.shareText(context, message)) onNotify("Could not open the share sheet.")
                },
                modifier = Modifier.fillMaxWidth().testTag("reminder_share_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Send with another app", modifier = Modifier.padding(start = 8.dp))
              }
              Text(
                text =
                  if (phoneValid) {
                    "PayChime only opens your own apps. SMS and calls work without internet; WhatsApp needs internet to deliver."
                  } else {
                    "Add a mobile number with the pencil icon to send by WhatsApp, SMS or call."
                  },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item(key = "ledger_history_title") {
        Text(
          text = if (entries.isEmpty()) "No entries yet" else "History",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }

      items(entries, key = { it.id }) { entry ->
        EntryRow(
          entry = entry,
          dateText = dateFormat.format(Date(entry.timestampMillis)),
          onDelete = { entryToDelete = entry },
        )
      }
    }
  }

  entryDialog?.let { isCredit ->
    EntryDialog(
      isCredit = isCredit,
      customerName = customer.name,
      onDismiss = { entryDialog = null },
      onConfirm = { amountText, note, dueDays ->
        onAddEntry(customerId, isCredit, amountText, note, dueDays)
        entryDialog = null
      },
    )
  }

  if (showEdit) {
    CustomerDialog(
      title = "Edit customer",
      confirmLabel = "Save",
      initialName = customer.name,
      initialPhone = customer.phone,
      onDismiss = { showEdit = false },
      onConfirm = { name, phone ->
        onEditCustomer(balance, name, phone)
        showEdit = false
      },
    )
  }

  if (showDeleteCustomer) {
    ConfirmDialog(
      title = "Delete ${customer.name}?",
      body = "This removes ${customer.name} and all ${entries.size} entries from your khata. It cannot be undone.",
      confirmLabel = "Delete",
      onDismiss = { showDeleteCustomer = false },
      onConfirm = {
        showDeleteCustomer = false
        onDeleteCustomer(customerId) { onBack() }
      },
    )
  }

  entryToDelete?.let { entry ->
    ConfirmDialog(
      title = "Delete this entry?",
      body = "The balance will be worked out again without it.",
      confirmLabel = "Delete",
      onDismiss = { entryToDelete = null },
      onConfirm = {
        onDeleteEntry(entry.id)
        entryToDelete = null
      },
    )
  }
}

@Composable
private fun ReminderButton(
  label: String,
  icon: @Composable () -> Unit,
  enabled: Boolean,
  tag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.testTag(tag),
    shape = RoundedCornerShape(14.dp),
    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
    colors = ButtonDefaults.filledTonalButtonColors(),
  ) {
    icon()
    Text(label, modifier = Modifier.padding(start = 4.dp), maxLines = 1)
  }
}

@Composable
private fun EntryRow(entry: KhataEntryEntity, dateText: String, onDelete: () -> Unit) {
  Column {
    Row(
      modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (entry.isCredit) "Udhar given" else "Payment received",
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = if (entry.note.isBlank()) dateText else "$dateText · ${entry.note}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = if (entry.isCredit) "+" else "−",
          style = MaterialTheme.typography.titleMedium,
          color = if (entry.isCredit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
        MoneyText(
          paise = entry.amountPaise,
          style = MaterialTheme.typography.titleMedium,
          color = if (entry.isCredit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
      }
      IconButton(onClick = onDelete, modifier = Modifier.testTag("entry_delete_${entry.id}")) {
        Icon(
          imageVector = Icons.Rounded.Delete,
          contentDescription = "Delete entry",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
  }
}
