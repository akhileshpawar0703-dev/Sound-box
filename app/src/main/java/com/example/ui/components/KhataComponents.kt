package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.example.domain.CustomerBalance
import com.example.domain.ReminderLanguage
import com.example.service.SystemStatusHelper
import com.example.domain.KhataRules
import com.example.domain.KhataSummary
import com.example.domain.ProfileRules

/** A rupee amount from the ledger that shows dots when the merchant chose to hide amounts. */
@Composable
fun MoneyText(
  paise: Long,
  modifier: Modifier = Modifier,
  style: TextStyle = LocalTextStyle.current,
  color: Color = Color.Unspecified,
  fontWeight: FontWeight? = null,
) {
  val hidden = LocalHideAmounts.current
  Text(
    text = if (hidden) MASKED_AMOUNT else KhataRules.formatPaise(paise),
    modifier = modifier,
    style = style,
    color = color,
    fontWeight = fontWeight,
    maxLines = 1,
  )
}

/** A round badge with the customer's first letter. */
@Composable
fun KhataAvatar(name: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
  val initial = name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
  Box(
    modifier =
      modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = initial,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSecondaryContainer,
    )
  }
}

/** The small card on Home that shows what customers owe and opens the udhar khata. */
@Composable
fun UdharHomeCard(summary: KhataSummary, onOpen: () -> Unit, modifier: Modifier = Modifier) {
  OutlinedCard(
    modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(onClick = onOpen).testTag("udhar_home_card"),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.AccountBalanceWallet,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onTertiaryContainer,
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Udhar baaki",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (summary.customersOwing == 0) {
          Text(
            text = "Note who owes you and send reminders. Works without internet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        } else {
          MoneyText(
            paise = summary.totalOwedPaise,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              "${summary.customersOwing} customer${if (summary.customersOwing == 1) "" else "s"}" +
                if (summary.overdueCount > 0) " · ${summary.overdueCount} overdue" else "",
            style = MaterialTheme.typography.bodyMedium,
            color =
              if (summary.overdueCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Icon(
        imageVector = Icons.Rounded.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** Adds a new customer, or edits an existing one when [initialName] is filled in. */
@Composable
fun CustomerDialog(
  title: String,
  confirmLabel: String,
  initialName: String,
  initialPhone: String,
  onDismiss: () -> Unit,
  onConfirm: (name: String, phone: String) -> Unit,
) {
  var name by rememberSaveable { mutableStateOf(initialName) }
  var phone by rememberSaveable { mutableStateOf(initialPhone) }
  val phoneOk = ProfileRules.isValidPhone(ProfileRules.normalizePhone(phone))
  val canSave = name.isNotBlank() && phoneOk

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { if (it.length <= KhataRules.MAX_NAME) name = it },
          singleLine = true,
          label = { Text("Customer name") },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("khata_name_input"),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { if (it.length <= 16) phone = it },
          singleLine = true,
          label = { Text("Mobile number (optional)") },
          supportingText = {
            Text(if (phoneOk) "Needed only to send reminders." else "Enter a valid 10 digit mobile number.")
          },
          isError = !phoneOk,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("khata_phone_input"),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onConfirm(name, phone) },
        enabled = canSave,
        modifier = Modifier.testTag("khata_customer_save"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

/**
 * Notes udhar given ([isCredit] true) or money received (false). The optional promised date only
 * applies to udhar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryDialog(
  isCredit: Boolean,
  customerName: String,
  onDismiss: () -> Unit,
  onConfirm: (amountText: String, note: String, dueDays: Int) -> Unit,
) {
  var amount by rememberSaveable { mutableStateOf("") }
  var note by rememberSaveable { mutableStateOf("") }
  var dueDays by rememberSaveable { mutableStateOf(0) }
  val parsed = remember(amount) { KhataRules.parseRupeesToPaise(amount) }
  val showError = amount.isNotEmpty() && parsed == null

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (isCredit) "Udhar given to $customerName" else "Money received from $customerName") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = amount,
          onValueChange = { if (it.length <= 12) amount = it },
          singleLine = true,
          label = { Text("Amount (₹)") },
          isError = showError,
          supportingText = { if (showError) Text("Enter an amount like 250 or 99.50") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("khata_amount_input"),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { if (it.length <= KhataRules.MAX_NOTE) note = it },
          singleLine = true,
          label = { Text("Note (optional)") },
          placeholder = { Text(if (isCredit) "Rice, oil, sugar" else "Cash / UPI") },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("khata_note_input"),
        )
        if (isCredit) {
          Text(
            text = "Will pay within",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            listOf(0 to "No date", 7 to "7 days", 15 to "15 days", 30 to "30 days").forEach { (days, label) ->
              FilterChip(
                selected = dueDays == days,
                onClick = { dueDays = days },
                label = { Text(label) },
                modifier = Modifier.testTag("khata_due_$days"),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onConfirm(amount, note, dueDays) },
        enabled = parsed != null,
        modifier = Modifier.testTag("khata_entry_save"),
      ) {
        Text(if (isCredit) "Save udhar" else "Save payment")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

/** A yes / no question before something is deleted. */
@Composable
fun ConfirmDialog(
  title: String,
  body: String,
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(body) },
    confirmButton = {
      TextButton(onClick = onConfirm, modifier = Modifier.testTag("khata_confirm_button")) {
        Text(confirmLabel, color = MaterialTheme.colorScheme.error)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

/**
 * The one dialog for "Udhar diya" and "Paisa mila". Pick a customer with one tap (or type a new
 * name), enter the amount, save. A new name creates the customer on the spot.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickEntryDialog(
  isCredit: Boolean,
  balances: List<CustomerBalance>,
  onDismiss: () -> Unit,
  onConfirm: (existingId: Long?, name: String, phone: String, amountText: String, note: String, dueDays: Int) -> Unit,
) {
  var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
  var name by rememberSaveable { mutableStateOf("") }
  var phone by rememberSaveable { mutableStateOf("") }
  var amount by rememberSaveable { mutableStateOf("") }
  var note by rememberSaveable { mutableStateOf("") }
  var dueDays by rememberSaveable { mutableStateOf(0) }
  val hideAmounts = LocalHideAmounts.current

  val typed = name.trim()
  val exact = balances.firstOrNull { it.customer.name.equals(typed, ignoreCase = true) }
  val effectiveId = selectedId ?: exact?.customer?.id
  val chosen = balances.firstOrNull { it.customer.id == effectiveId }
  val suggestions =
    remember(balances, typed, isCredit) {
      val pool = if (isCredit) balances.sortedByDescending { it.lastActivityMillis } else balances.filter { it.balancePaise > 0L }
      val matches = if (typed.isEmpty()) pool else pool.filter { it.customer.name.contains(typed, ignoreCase = true) }
      matches.take(6)
    }
  val parsed = remember(amount) { KhataRules.parseRupeesToPaise(amount) }
  val phoneOk = ProfileRules.isValidPhone(ProfileRules.normalizePhone(phone))
  val isNew = effectiveId == null && typed.isNotEmpty()
  val canSave = parsed != null && (effectiveId != null || (isCredit && isNew && phoneOk))
  val amountError = amount.isNotEmpty() && parsed == null

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (isCredit) "Udhar diya" else "Paisa mila") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = if (isCredit) "You gave goods on credit" else "A customer paid you back",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = name,
          onValueChange = {
            if (it.length <= KhataRules.MAX_NAME) {
              name = it
              selectedId = null
            }
          },
          singleLine = true,
          label = { Text(if (isCredit) "Customer name" else "Who paid?") },
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("quick_name_input"),
        )
        if (suggestions.isNotEmpty()) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            suggestions.forEach { balance ->
              val owes = balance.balancePaise > 0L
              FilterChip(
                selected = effectiveId == balance.customer.id,
                onClick = {
                  selectedId = balance.customer.id
                  name = balance.customer.name
                },
                label = {
                  Text(
                    balance.customer.name +
                      if (owes) " · " + (if (hideAmounts) MASKED_AMOUNT else KhataRules.formatPaise(balance.balancePaise)) else "",
                  )
                },
                modifier = Modifier.testTag("quick_pick_${balance.customer.id}"),
              )
            }
          }
        } else if (!isCredit && balances.none { it.balancePaise > 0L }) {
          Text(
            text = "Nobody owes you right now.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (isNew && isCredit) {
          Text(
            text = "New customer. They will be added to your khata.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          OutlinedTextField(
            value = phone,
            onValueChange = { if (it.length <= 16) phone = it },
            singleLine = true,
            label = { Text("Mobile number (optional)") },
            isError = !phoneOk,
            supportingText = { if (!phoneOk) Text("Enter a valid 10 digit mobile number.") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("quick_phone_input"),
          )
        } else if (isNew && !isCredit) {
          Text(
            text = "Pick a customer from the list above.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
          )
        }
        OutlinedTextField(
          value = amount,
          onValueChange = { if (it.length <= 12) amount = it },
          singleLine = true,
          label = { Text("Amount (₹)") },
          isError = amountError,
          supportingText = { if (amountError) Text("Enter an amount like 250 or 99.50") },
          textStyle = MaterialTheme.typography.headlineSmall,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("quick_amount_input"),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { if (it.length <= KhataRules.MAX_NOTE) note = it },
          singleLine = true,
          label = { Text("Note (optional)") },
          placeholder = { Text(if (isCredit) "Rice, oil, sugar" else "Cash / UPI") },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("quick_note_input"),
        )
        if (isCredit) {
          Text(
            text = "Will pay within",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            listOf(0 to "No date", 7 to "7 days", 15 to "15 days", 30 to "30 days").forEach { (days, label) ->
              FilterChip(
                selected = dueDays == days,
                onClick = { dueDays = days },
                label = { Text(label) },
                modifier = Modifier.testTag("quick_due_$days"),
              )
            }
          }
        }
        if (chosen != null && chosen.balancePaise > 0L && !hideAmounts) {
          Text(
            text = "${chosen.customer.name} owes ${KhataRules.formatPaise(chosen.balancePaise)} now.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onConfirm(effectiveId, typed, phone, amount, note, dueDays) },
        enabled = canSave,
        modifier = Modifier.testTag("quick_save_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

/**
 * Sends the customer a polite reminder. One tap on WhatsApp, SMS or call; PayChime only opens
 * those apps with the message ready and never sends anything itself.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderDialog(
  balance: CustomerBalance,
  shopName: String,
  upiId: String,
  onDismiss: () -> Unit,
  onAddNumber: () -> Unit,
  onNotify: (String) -> Unit,
) {
  val context = LocalContext.current
  val hideAmounts = LocalHideAmounts.current
  var language by rememberSaveable { mutableStateOf(ReminderLanguage.ENGLISH) }
  val customer = balance.customer
  val message =
    remember(language, shopName, customer.name, balance.balancePaise, upiId) {
      KhataRules.reminderMessage(
        language = language,
        shopName = shopName,
        customerName = customer.name,
        balancePaise = balance.balancePaise,
        upiId = upiId.ifBlank { null },
      )
    }
  val whatsAppNumber = remember(customer.phone) { KhataRules.whatsAppNumber(customer.phone) }
  val hasPhone = customer.phone.isNotBlank()

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Remind ${customer.name}") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ReminderLanguage.entries.forEach { option ->
            FilterChip(
              selected = language == option,
              onClick = { language = option },
              label = { Text(option.label) },
              modifier = Modifier.testTag("reminder_lang_${option.name.lowercase()}"),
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
        Button(
          onClick = {
            if (SystemStatusHelper.openWhatsApp(context, whatsAppNumber.orEmpty(), message)) onDismiss()
            else onNotify("WhatsApp is not installed on this phone.")
          },
          enabled = whatsAppNumber != null,
          modifier = Modifier.fillMaxWidth().testTag("reminder_whatsapp_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
          Text("WhatsApp", modifier = Modifier.padding(start = 8.dp))
        }
        Button(
          onClick = {
            if (SystemStatusHelper.openSmsComposer(context, customer.phone, message)) onDismiss()
            else onNotify("No SMS app found on this phone.")
          },
          enabled = hasPhone,
          modifier = Modifier.fillMaxWidth().testTag("reminder_sms_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
          Text("SMS", modifier = Modifier.padding(start = 8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = {
              if (SystemStatusHelper.openDialer(context, customer.phone)) onDismiss()
              else onNotify("No phone app found on this phone.")
            },
            enabled = hasPhone,
            modifier = Modifier.weight(1f).testTag("reminder_call_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Call", modifier = Modifier.padding(start = 6.dp))
          }
          OutlinedButton(
            onClick = {
              if (SystemStatusHelper.shareText(context, message)) onDismiss()
              else onNotify("Could not open the share sheet.")
            },
            modifier = Modifier.weight(1f).testTag("reminder_share_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Other app", modifier = Modifier.padding(start = 6.dp))
          }
        }
        if (!hasPhone) {
          TextButton(onClick = { onDismiss(); onAddNumber() }, modifier = Modifier.testTag("reminder_add_number")) {
            Text("Add a mobile number to use WhatsApp or SMS")
          }
        } else {
          Text(
            text = "PayChime only opens your own apps. SMS and calls work without internet; WhatsApp needs internet to deliver.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
  )
}
