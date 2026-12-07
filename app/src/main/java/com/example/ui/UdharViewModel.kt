package com.example.ui

import android.app.Application
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PayChimeApplication
import com.example.data.KhataCustomerEntity
import com.example.data.KhataEntryEntity
import com.example.domain.CustomerBalance
import com.example.domain.KhataRules
import com.example.domain.KhataSummary
import com.example.domain.ProfileRules
import com.example.domain.UpiIdRules
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UdharUiState(
  val balances: List<CustomerBalance> = emptyList(),
  val summary: KhataSummary = KhataSummary(),
  /** Each customer's ledger lines, newest first. */
  val entries: Map<Long, List<KhataEntryEntity>> = emptyMap(),
  val shopName: String = "",
  /** The merchant's real UPI ID for reminders; empty until one is set. */
  val upiId: String = "",
  val loaded: Boolean = false,
)

/** The offline udhar (credit) ledger. Everything is stored in a database on this phone only. */
class UdharViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as PayChimeApplication
  private val repository = app.khataRepository

  private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

  private val _exportEvents = MutableSharedFlow<ExportedFile>(extraBufferCapacity = 1)
  val exportEvents: SharedFlow<ExportedFile> = _exportEvents.asSharedFlow()

  val uiState: StateFlow<UdharUiState> =
    combine(repository.customers, repository.entries, app.settingsRepository.settings) { customers, entries, settings ->
        val balances = KhataRules.balances(customers, entries, System.currentTimeMillis())
        UdharUiState(
          balances = balances,
          summary = KhataRules.summarize(balances),
          entries = entries.groupBy { it.customerId },
          shopName = if (settings.isSetupComplete) settings.storeName else "",
          upiId = if (settings.isSetupComplete && UpiIdRules.isUsable(settings.merchantUpiId)) settings.merchantUpiId.trim() else "",
          loaded = true,
        )
      }
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UdharUiState())

  private fun say(message: String) {
    _toastEvents.tryEmit(message)
  }

  fun notify(message: String) = say(message)

  /** Adds a customer. [onAdded] receives the new id so the screen can open the ledger. */
  fun addCustomer(name: String, phone: String, onAdded: (Long) -> Unit = {}) {
    val cleanName = KhataRules.cleanText(name, KhataRules.MAX_NAME)
    val cleanPhone = ProfileRules.normalizePhone(phone)
    if (cleanName.isEmpty()) {
      say("Enter the customer's name.")
      return
    }
    if (!ProfileRules.isValidPhone(cleanPhone)) {
      say("Enter a valid 10 digit mobile number, or leave it empty.")
      return
    }
    val duplicate =
      uiState.value.balances.any {
        it.customer.name.equals(cleanName, ignoreCase = true) && it.customer.phone == cleanPhone
      }
    if (duplicate) {
      say("$cleanName is already in your khata.")
      return
    }
    viewModelScope.launch {
      val id = runCatching { repository.addCustomer(KhataCustomerEntity(name = cleanName, phone = cleanPhone)) }.getOrNull()
      if (id == null) say("Could not save. Please try again.") else onAdded(id)
    }
  }

  fun updateCustomer(customer: KhataCustomerEntity, name: String, phone: String) {
    val cleanName = KhataRules.cleanText(name, KhataRules.MAX_NAME)
    val cleanPhone = ProfileRules.normalizePhone(phone)
    if (cleanName.isEmpty()) {
      say("Enter the customer's name.")
      return
    }
    if (!ProfileRules.isValidPhone(cleanPhone)) {
      say("Enter a valid 10 digit mobile number, or leave it empty.")
      return
    }
    viewModelScope.launch {
      val ok =
        runCatching { repository.updateCustomer(customer.copy(name = cleanName, phone = cleanPhone)) }.isSuccess
      say(if (ok) "Customer updated." else "Could not save. Please try again.")
    }
  }

  fun deleteCustomer(id: Long, onDeleted: () -> Unit = {}) {
    viewModelScope.launch {
      val ok = runCatching { repository.deleteCustomer(id) }.isSuccess
      if (ok) {
        onDeleted()
        say("Customer and their entries removed.")
      } else {
        say("Could not delete. Please try again.")
      }
    }
  }

  /**
   * Notes udhar given ([isCredit] true) or money received back (false) for a customer already in
   * the khata. [dueDays] is how many days the customer promised to pay within; 0 for no date.
   */
  fun addEntry(customerId: Long, isCredit: Boolean, amountText: String, note: String, dueDays: Int) {
    val paise = KhataRules.parseRupeesToPaise(amountText)
    if (paise == null) {
      say("Enter an amount between ₹0.01 and ₹1,00,00,000.")
      return
    }
    val name = uiState.value.balances.firstOrNull { it.customer.id == customerId }?.customer?.name.orEmpty()
    viewModelScope.launch { saveEntry(customerId, name, isCredit, paise, note, dueDays) }
  }

  /**
   * One step for the shopkeeper: pick an existing customer, or type a new name, then the amount.
   * A new customer is created on the spot. Returns the customer through [onDone] so the screen can
   * open their page.
   */
  fun quickEntry(
    existingId: Long?,
    name: String,
    phone: String,
    isCredit: Boolean,
    amountText: String,
    note: String,
    dueDays: Int,
    onDone: (Long) -> Unit = {},
  ) {
    val paise = KhataRules.parseRupeesToPaise(amountText)
    if (paise == null) {
      say("Enter an amount between ₹0.01 and ₹1,00,00,000.")
      return
    }
    val known = uiState.value.balances
    val cleanName = KhataRules.cleanText(name, KhataRules.MAX_NAME)
    // A name that already exists is the same customer, even when typed without picking the chip.
    val matchId = existingId ?: known.firstOrNull { it.customer.name.equals(cleanName, ignoreCase = true) }?.customer?.id
    if (matchId == null) {
      val cleanPhone = ProfileRules.normalizePhone(phone)
      if (cleanName.isEmpty()) {
        say("Enter the customer's name.")
        return
      }
      if (!isCredit) {
        say("Pick a customer who owes you.")
        return
      }
      if (!ProfileRules.isValidPhone(cleanPhone)) {
        say("Enter a valid 10 digit mobile number, or leave it empty.")
        return
      }
      viewModelScope.launch {
        val id = runCatching { repository.addCustomer(KhataCustomerEntity(name = cleanName, phone = cleanPhone)) }.getOrNull()
        if (id == null) {
          say("Could not save. Please try again.")
        } else {
          saveEntry(id, cleanName, isCredit, paise, note, dueDays)
          onDone(id)
        }
      }
      return
    }
    val displayName = known.firstOrNull { it.customer.id == matchId }?.customer?.name ?: cleanName
    viewModelScope.launch {
      if (saveEntry(matchId, displayName, isCredit, paise, note, dueDays)) onDone(matchId)
    }
  }

  private suspend fun saveEntry(
    customerId: Long,
    customerName: String,
    isCredit: Boolean,
    paise: Long,
    note: String,
    dueDays: Int,
  ): Boolean {
    val now = System.currentTimeMillis()
    val entry =
      KhataEntryEntity(
        customerId = customerId,
        isCredit = isCredit,
        amountPaise = paise,
        note = KhataRules.cleanText(note, KhataRules.MAX_NOTE),
        timestampMillis = now,
        dueMillis = if (isCredit) KhataRules.dueAfterDays(dueDays, now) else 0L,
      )
    val ok = runCatching { repository.addEntry(entry) }.isSuccess
    val amount = KhataRules.formatPaise(paise)
    val who = if (customerName.isBlank()) "" else if (isCredit) " to $customerName" else " from $customerName"
    say(
      when {
        !ok -> "Could not save. Please try again."
        isCredit -> "Udhar of $amount given$who."
        else -> "$amount received$who."
      },
    )
    return ok
  }

  fun deleteEntry(id: Long) {
    viewModelScope.launch {
      val ok = runCatching { repository.deleteEntry(id) }.isSuccess
      say(if (ok) "Entry removed." else "Could not delete. Please try again.")
    }
  }

  /** Writes the whole ledger to a CSV file and hands it to the share sheet. */
  fun exportCsv() {
    val state = uiState.value
    val entryCount = state.entries.values.sumOf { it.size }
    if (entryCount == 0) {
      say("There are no udhar entries to export yet.")
      return
    }
    viewModelScope.launch {
      val uri =
        runCatching {
            withContext(Dispatchers.IO) {
              val context = getApplication<Application>()
              val dir = File(context.cacheDir, "exports").apply { mkdirs() }
              // Older exports hold customer names; do not leave them lying around.
              dir.listFiles()?.forEach { it.delete() }
              val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(System.currentTimeMillis())
              val file = File(dir, "paychime-udhar-$stamp.csv")
              val customers = state.balances.map { it.customer }
              file.writeText(KhataRules.buildCsv(customers, state.entries.values.flatten()), Charsets.UTF_8)
              FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
          }
          .getOrNull()
      if (uri == null) say("Could not create the export file.") else _exportEvents.tryEmit(ExportedFile(uri, entryCount))
    }
  }
}
