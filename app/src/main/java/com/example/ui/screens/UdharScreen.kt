package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.South
import androidx.compose.material.icons.rounded.North
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CustomerBalance
import com.example.domain.KhataRules
import com.example.ui.UdharUiState
import com.example.ui.components.QuickEntryDialog
import com.example.ui.components.ReminderDialog
import com.example.ui.components.KhataAvatar
import com.example.ui.components.MoneyText
import java.util.Locale

private enum class UdharFilter(val label: String) {
  ALL("All"),
  OVERDUE("Overdue"),
}

/**
 * The udhar khata. Two big buttons do almost everything: "Udhar diya" when a customer takes goods
 * on credit, "Paisa mila" when they pay back. Everything else is a tap away on the customer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UdharScreen(
  state: UdharUiState,
  onQuickEntry:
    (
      existingId: Long?,
      name: String,
      phone: String,
      isCredit: Boolean,
      amountText: String,
      note: String,
      dueDays: Int,
      onDone: (Long) -> Unit,
    ) -> Unit,
  onOpenCustomer: (Long) -> Unit,
  onNotify: (String) -> Unit,
  onExport: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  // 0 = closed, 1 = "Udhar diya", 2 = "Paisa mila"
  var entryMode by rememberSaveable { mutableStateOf(0) }
  var reminderId by rememberSaveable { mutableStateOf<Long?>(null) }
  var query by rememberSaveable { mutableStateOf("") }
  var filter by rememberSaveable { mutableStateOf(UdharFilter.ALL) }

  val hasOverdue = state.summary.overdueCount > 0
  val showSearch = state.balances.size > 6
  // A leftover "Overdue" filter must not hide everyone once nothing is overdue any more.
  val activeFilter = if (hasOverdue) filter else UdharFilter.ALL
  val visible =
    remember(state.balances, query, activeFilter, showSearch) {
      val needle = if (showSearch) query.trim().lowercase(Locale.ROOT) else ""
      state.balances.filter { balance ->
        val matchesText =
          needle.isEmpty() ||
            balance.customer.name.lowercase(Locale.ROOT).contains(needle) ||
            balance.customer.phone.contains(needle)
        val matchesFilter = activeFilter == UdharFilter.ALL || balance.isOverdue
        matchesText && matchesFilter
      }
    }
  val now = remember(state.balances) { System.currentTimeMillis() }
  val reminderBalance = state.balances.firstOrNull { it.customer.id == reminderId }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(key = "udhar_header") {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("udhar_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Udhar khata",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Kept only on this phone. No internet needed.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onExport, modifier = Modifier.testTag("udhar_export_button")) {
            Icon(Icons.Rounded.FileDownload, contentDescription = "Export udhar as CSV")
          }
        }
      }

      item(key = "udhar_summary") {
        ElevatedCard(
          shape = RoundedCornerShape(24.dp),
          colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "Total udhar baaki",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            MoneyText(
              paise = state.summary.totalOwedPaise,
              style = MaterialTheme.typography.displaySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.testTag("udhar_total_amount"),
            )
            Text(
              text =
                if (state.summary.customersOwing == 0) {
                  "Nobody owes you right now."
                } else {
                  "${state.summary.customersOwing} customer${if (state.summary.customersOwing == 1) "" else "s"} owe you"
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (state.summary.overdueCount > 0) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = "${state.summary.overdueCount} overdue · ",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.error,
                )
                MoneyText(
                  paise = state.summary.overduePaise,
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }

      item(key = "udhar_actions") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = { entryMode = 1 },
            modifier = Modifier.weight(1f).height(56.dp).testTag("udhar_give_button"),
            shape = RoundedCornerShape(16.dp),
          ) {
            Icon(Icons.Rounded.North, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Udhar diya", modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
          }
          FilledTonalButton(
            onClick = { entryMode = 2 },
            modifier = Modifier.weight(1f).height(56.dp).testTag("udhar_receive_button"),
            shape = RoundedCornerShape(16.dp),
          ) {
            Icon(Icons.Rounded.South, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Paisa mila", modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
          }
        }
      }

      if (showSearch) {
        item(key = "udhar_search") {
          OutlinedTextField(
            value = query,
            onValueChange = { if (it.length <= 40) query = it },
            singleLine = true,
            placeholder = { Text("Search by name or number") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("udhar_search_input"),
          )
        }
      }

      if (hasOverdue) {
        item(key = "udhar_filters") {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            UdharFilter.entries.forEach { option ->
              FilterChip(
                selected = activeFilter == option,
                onClick = { filter = option },
                label = { Text(option.label) },
                modifier = Modifier.testTag("udhar_filter_${option.name.lowercase(Locale.ROOT)}"),
              )
            }
          }
        }
      }

      if (state.loaded && state.balances.isEmpty()) {
        item(key = "udhar_empty") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.AccountBalanceWallet,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(48.dp),
            )
            Text(
              text = "No customers yet",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Tap \"Udhar diya\" when a customer takes something on credit. PayChime remembers who owes what and helps you remind them politely.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else if (visible.isEmpty() && state.balances.isNotEmpty()) {
        item(key = "udhar_no_match") {
          Text(
            text = "No customers match.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 16.dp),
          )
        }
      }

      items(visible, key = { it.customer.id }) { balance ->
        CustomerRow(
          balance = balance,
          nowMillis = now,
          onClick = { onOpenCustomer(balance.customer.id) },
          onRemind = { reminderId = balance.customer.id },
        )
      }

      item(key = "udhar_bottom_space") { Spacer(modifier = Modifier.size(8.dp)) }
    }
  }

  if (entryMode != 0) {
    val isCredit = entryMode == 1
    QuickEntryDialog(
      isCredit = isCredit,
      balances = state.balances,
      onDismiss = { entryMode = 0 },
      onConfirm = { existingId, name, phone, amountText, note, dueDays ->
        onQuickEntry(existingId, name, phone, isCredit, amountText, note, dueDays) { id ->
          entryMode = 0
          // After "Udhar diya" the shopkeeper usually wants to see the khata; after a payment, stay on the list.
          if (isCredit && existingId == null) onOpenCustomer(id)
        }
      },
    )
  }

  if (reminderBalance != null) {
    ReminderDialog(
      balance = reminderBalance,
      shopName = state.shopName,
      upiId = state.upiId,
      onDismiss = { reminderId = null },
      onAddNumber = { onOpenCustomer(reminderBalance.customer.id) },
      onNotify = onNotify,
    )
  }
}

@Composable
private fun CustomerRow(balance: CustomerBalance, nowMillis: Long, onClick: () -> Unit, onRemind: () -> Unit) {
  val customer = balance.customer
  val owes = balance.balancePaise > 0L
  val advance = balance.balancePaise < 0L

  OutlinedCard(
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).testTag("udhar_row_${customer.id}"),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = if (owes) 4.dp else 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      KhataAvatar(name = customer.name)
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = customer.name,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = KhataRules.statusText(balance, nowMillis),
          style = MaterialTheme.typography.bodyMedium,
          color = if (balance.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (owes || advance) {
        MoneyText(
          paise = balance.balancePaise,
          style = MaterialTheme.typography.titleMedium,
          color =
            when {
              balance.isOverdue -> MaterialTheme.colorScheme.error
              advance -> MaterialTheme.colorScheme.primary
              else -> MaterialTheme.colorScheme.onSurface
            },
          fontWeight = FontWeight.SemiBold,
        )
      }
      if (owes) {
        IconButton(onClick = onRemind, modifier = Modifier.testTag("udhar_remind_${customer.id}")) {
          Icon(
            imageVector = Icons.Rounded.NotificationsActive,
            contentDescription = "Remind ${customer.name}",
            tint = if (balance.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}
