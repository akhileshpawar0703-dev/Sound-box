package com.example.ui.screens

import com.example.ui.ExportPeriod
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.rounded.FileDownload
import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PaymentEntity
import com.example.domain.CurrencyFormatter
import com.example.model.SupportedUpiApps
import com.example.ui.PayChimeUiState
import com.example.ui.components.PaymentListItem
import com.example.ui.components.PaymentReceiptDialog
import com.example.ui.theme.JetBrainsMono

private val ExportChoices =
  listOf(
    ExportPeriod.TODAY to R.string.export_today,
    ExportPeriod.LAST_7_DAYS to R.string.export_last_7_days,
    ExportPeriod.THIS_MONTH to R.string.export_this_month,
    ExportPeriod.ALL_TIME to R.string.export_all_time,
  )

@Composable
fun HistoryScreen(
  uiState: PayChimeUiState,
  onSearchChanged: (String) -> Unit,
  onFilterChanged: (String) -> Unit,
  onReplayPayment: (PaymentEntity) -> Unit,
  onDeletePayment: (Long) -> Unit,
  onClearHistory: () -> Unit,
  onBuildShareText: () -> String,
  modifier: Modifier = Modifier,
  onExportCsv: (ExportPeriod) -> Unit = {},
) {
  val context = LocalContext.current
  var showClearDialog by remember { mutableStateOf(false) }
  var selectedReceipt by remember { mutableStateOf<PaymentEntity?>(null) }

  val demoMode = !uiState.settings.isSetupComplete
  val filterOptions =
    remember(demoMode) {
      (if (demoMode) listOf("all" to "All", "live" to "Live", "demo" to "Demo") else listOf("all" to "All")) +
        SupportedUpiApps.knownApps.take(4).map { it.id to it.displayName }
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(key = "title_row") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.recent_payments_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          if (uiState.payments.isNotEmpty()) {
            Row {
              IconButton(
                onClick = {
                  val sendIntent =
                    Intent(Intent.ACTION_SEND).apply {
                      type = "text/plain"
                      putExtra(Intent.EXTRA_TEXT, onBuildShareText())
                    }
                  runCatching {
                    context.startActivity(Intent.createChooser(sendIntent, "Share Daily Report"))
                  }
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("share_history_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Share,
                  contentDescription = stringResource(R.string.history_export_summary),
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
              Box {
                var exportMenuOpen by remember { mutableStateOf(false) }
                IconButton(
                  onClick = { exportMenuOpen = true },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("export_csv_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = stringResource(R.string.history_export_csv),
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
                DropdownMenu(
                  expanded = exportMenuOpen,
                  onDismissRequest = { exportMenuOpen = false },
                ) {
                  ExportChoices.forEach { (period, labelRes) ->
                    DropdownMenuItem(
                      text = { Text(stringResource(labelRes)) },
                      onClick = {
                        exportMenuOpen = false
                        onExportCsv(period)
                      },
                      modifier = Modifier.testTag("export_${period.fileLabel}"),
                    )
                  }
                }
              }
              IconButton(
                onClick = { showClearDialog = true },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("clear_history_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeleteOutline,
                  contentDescription = stringResource(R.string.clear),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // KPI Strip
      item(key = "kpi_strip") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          SummaryMetricCard(
            label = stringResource(R.string.kpi_today_total),
            value = CurrencyFormatter.formatInr(uiState.todayTotal),
            modifier = Modifier.weight(1.2f),
          )
          SummaryMetricCard(
            label = stringResource(R.string.kpi_today_count),
            value = uiState.todayPayments.size.toString(),
            modifier = Modifier.weight(0.8f),
          )
          SummaryMetricCard(
            label = stringResource(R.string.kpi_avg_ticket),
            value = CurrencyFormatter.formatInr(uiState.averageToday),
            modifier = Modifier.weight(1f),
          )
        }
      }

      // Search Input
      item(key = "search_bar") {
        OutlinedTextField(
          value = uiState.historySearchQuery,
          onValueChange = onSearchChanged,
          modifier = Modifier.fillMaxWidth().testTag("history_search_input"),
          singleLine = true,
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (uiState.historySearchQuery.isNotEmpty()) {
              IconButton(
                onClick = { onSearchChanged("") },
                modifier = Modifier.testTag("clear_history_search_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = stringResource(R.string.clear),
                )
              }
            }
          },
          placeholder = { Text(stringResource(R.string.history_search_hint)) },
          shape = RoundedCornerShape(14.dp),
        )
      }

      // App Filter Chips
      item(key = "app_filters") {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          filterOptions.forEach { (id, label) ->
            FilterChip(
              selected = uiState.historyAppFilter == id,
              onClick = { onFilterChanged(id) },
              label = { Text(label) },
              modifier = Modifier.testTag("history_filter_$id"),
            )
          }
        }
      }

      val filtered = uiState.filteredHistory
      if (filtered.isEmpty()) {
        item(key = "empty_history") {
          ElevatedCard(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.ReceiptLong,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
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
        itemsIndexed(filtered, key = { _, item -> item.id }) { index, payment ->
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape =
              when {
                filtered.size == 1 -> RoundedCornerShape(18.dp)
                index == 0 -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                index == filtered.lastIndex ->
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
              if (index < filtered.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
              }
            }
          }
        }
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

  if (showClearDialog) {
    AlertDialog(
      onDismissRequest = { showClearDialog = false },
      title = { Text(stringResource(R.string.history_clear_confirm_title)) },
      text = { Text(stringResource(R.string.history_clear_confirm_body)) },
      confirmButton = {
        Button(
          onClick = {
            onClearHistory()
            showClearDialog = false
          },
          modifier = Modifier.testTag("confirm_clear_history_button"),
        ) {
          Text(stringResource(R.string.clear))
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearDialog = false }) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }
}

@Composable
private fun SummaryMetricCard(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  ElevatedCard(
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = value,
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
