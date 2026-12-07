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
