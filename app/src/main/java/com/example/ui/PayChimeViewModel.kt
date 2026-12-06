package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PayChimeApplication
import com.example.data.PaymentEntity
import com.example.data.SoundboxSettings
import com.example.domain.CurrencyFormatter
import com.example.domain.UpiIdRules
import com.example.model.SoundboxLanguage
import com.example.model.SpeechSpeed
import com.example.model.SupportedUpiApps
import com.example.model.VolumeLevel
import com.example.service.InstalledUpiApp
import com.example.service.SystemReadinessStatus
import com.example.service.SystemStatusHelper
import com.example.service.UpiIntentResponse
import com.example.service.UpiTxnStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToLong
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HourlyCollection(
  val hour24: Int,
  val label: String,
  val totalAmount: Double,
  val count: Int,
)

data class AppShareSlice(
  val appId: String,
  val appName: String,
  val totalAmount: Double,
  val count: Int,
  val percentage: Float,
  val colorHex: Long,
)

data class DailyCollection(
  val dayStartMillis: Long,
  val label: String,
  val totalAmount: Double,
  val count: Int,
  val isToday: Boolean,
)

private data class LedgerTotals(
  val allTotal: Double,
  val allCount: Int,
  val liveTotal: Double,
  val liveCount: Int,
)

data class PayChimeUiState(
  val settings: SoundboxSettings = SoundboxSettings(),
  val payments: List<PaymentEntity> = emptyList(),
  val todayPayments: List<PaymentEntity> = emptyList(),
  val todayTotal: Double = 0.0,
  val allTimeTotal: Double = 0.0,
  val allTimeCount: Int = 0,
  val yesterdayTotal: Double = 0.0,
  val weeklyCollections: List<DailyCollection> = emptyList(),
  val averageToday: Double = 0.0,
  val highestToday: Double = 0.0,
  val liveTodayCount: Int = 0,
  val demoTodayCount: Int = 0,
  val hourlyCollections: List<HourlyCollection> = emptyList(),
  val appBreakdown: List<AppShareSlice> = emptyList(),
  val isSpeaking: Boolean = false,
  val ttsReady: Boolean = false,
  val readiness: SystemReadinessStatus =
    SystemReadinessStatus(
      mediaVolumePercent = 100,
      installedUpiApps = emptyList(),
    ),
  val amountInput: String = "",
  val collectAmountInput: String = "",
  val selectedSimAppId: String = "gpay",
  val autoDemoEnabled: Boolean = false,
  val historySearchQuery: String = "",
  val historyAppFilter: String = "all",
) {
  val lastPayment: PaymentEntity?
    get() = payments.firstOrNull()

  /**
   * Before shop setup is finished the app is in demo mode and sample payments count towards the
   * totals. Afterwards only real payments do, so demo money never reaches the daily report.
   */
  val countsDemoPayments: Boolean
    get() = !settings.isSetupComplete

  val hasDemoPayments: Boolean
    get() = payments.any { it.isSimulated }

  /** Share of today's goal reached, from 0 to 1, or null when no goal is set. */
  val goalProgress: Float?
    get() =
      if (settings.dailyGoal > 0L) (todayTotal / settings.dailyGoal).toFloat().coerceIn(0f, 1f) else null

  val merchantUpiReady: Boolean
    get() = UpiIdRules.isUsable(settings.merchantUpiId)

  val installedUpiApps: List<InstalledUpiApp>
    get() = readiness.installedUpiApps

  val filteredHistory: List<PaymentEntity>
    get() =
      payments.filter { item ->
        val matchesApp =
          when (historyAppFilter) {
            "all" -> true
            "live" -> !item.isSimulated
            "demo" -> item.isSimulated
            else -> item.appId == historyAppFilter
          }
        val q = historySearchQuery.trim()
        val matchesQuery =
          q.isEmpty() ||
            item.payerName.contains(q, ignoreCase = true) ||
            item.upiHandle.contains(q, ignoreCase = true) ||
            item.appName.contains(q, ignoreCase = true) ||
            CurrencyFormatter.formatInr(item.amount).contains(q, ignoreCase = true)
        matchesApp && matchesQuery
      }
}

class PayChimeViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as PayChimeApplication
  private val paymentRepository = app.paymentRepository
  private val settingsRepository = app.settingsRepository
  private val announcer = app.soundboxAnnouncer

  private val readinessFlow = MutableStateFlow(SystemStatusHelper.checkReadiness(application))
  private val amountInputFlow = MutableStateFlow("")
  private val collectAmountInputFlow = MutableStateFlow("")
  private val selectedSimAppFlow = MutableStateFlow("gpay")
  private val autoDemoFlow = MutableStateFlow(false)
  private val historySearchFlow = MutableStateFlow("")
  private val historyFilterFlow = MutableStateFlow("all")

  private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 6)
  val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

  private var autoDemoJob: Job? = null
  private var rushBurstJob: Job? = null

  private val samplePayers =
    listOf(
      "Rahul Sharma",
      "Priya Patel",
      "Amit Verma",
      "Sneha Iyer",
      "Irfan Khan",
      "Anjali Gupta",
      "Karan Singh",
      "Divya Nair",
      "Vikram Rao",
      "Neha Joshi",
      "Rohan Kulkarni",
      "Meera Reddy",
    )

  private val sampleAmounts =
    listOf(15.0, 25.0, 45.0, 60.0, 100.0, 150.0, 240.0, 499.0, 850.0, 1200.0, 2500.0)

  /** Emits the start of today, and again just after each midnight. */
  private val dayStartFlow: Flow<Long> =
    flow {
        while (true) {
          val now = System.currentTimeMillis()
          emit(CurrencyFormatter.startOfDay(now))
          val untilMidnight = CurrencyFormatter.startOfDay(now, daysAgo = -1) - now
          // Re-check at least hourly so clock or time-zone changes are picked up.
          delay(untilMidnight.coerceIn(1_000L, 3_600_000L))
        }
      }
      .distinctUntilChanged()

  // The last seven days straight from the database. Today's figures used to be worked out from the
  // 200 most recent payments and never reset at midnight while the app stayed open.
  @OptIn(ExperimentalCoroutinesApi::class)
  private val weekPaymentsFlow: Flow<List<PaymentEntity>> =
    dayStartFlow.flatMapLatest { todayStart ->
      paymentRepository.paymentsSince(CurrencyFormatter.startOfDay(todayStart, daysAgo = 6))
    }

  private val ledgerTotalsFlow: Flow<LedgerTotals> =
    combine(
      paymentRepository.allTotal,
      paymentRepository.allCount,
      paymentRepository.liveTotal,
      paymentRepository.liveCount,
    ) { allTotal, allCount, liveTotal, liveCount ->
      LedgerTotals(allTotal, allCount, liveTotal, liveCount)
    }

  val uiState: StateFlow<PayChimeUiState> =
    combine(
      settingsRepository.settings,
      paymentRepository.payments,
      announcer.isSpeaking,
      announcer.ttsReady,
      readinessFlow,
      amountInputFlow,
      collectAmountInputFlow,
      selectedSimAppFlow,
      autoDemoFlow,
      historySearchFlow,
      historyFilterFlow,
      weekPaymentsFlow,
      ledgerTotalsFlow,
    ) { values ->
      val settings = values[0] as SoundboxSettings
      @Suppress("UNCHECKED_CAST")
      val payments = values[1] as List<PaymentEntity>
      val isSpeaking = values[2] as Boolean
      val ttsReady = values[3] as Boolean
      val readiness = values[4] as SystemReadinessStatus
      val amountInput = values[5] as String
      val collectAmountInput = values[6] as String
      val selectedSimApp = values[7] as String
      val autoDemo = values[8] as Boolean
      val search = values[9] as String
      val filter = values[10] as String
      @Suppress("UNCHECKED_CAST")
      val weekPayments = values[11] as List<PaymentEntity>
      val ledger = values[12] as LedgerTotals

      val now = System.currentTimeMillis()
      val includeDemo = !settings.isSetupComplete
      val todayStart = CurrencyFormatter.startOfDay(now)
      val todayAll = weekPayments.filter { it.timestampMillis >= todayStart }
      val countedWeek = if (includeDemo) weekPayments else weekPayments.filter { !it.isSimulated }
      val todayList = countedWeek.filter { it.timestampMillis >= todayStart }
      val todaySum = todayList.sumOf { it.amount }
      val avg = if (todayList.isNotEmpty()) todaySum / todayList.size else 0.0
      val max = todayList.maxOfOrNull { it.amount } ?: 0.0
      val liveCount = todayAll.count { !it.isSimulated }
      val demoCount = todayAll.count { it.isSimulated }
      val weekly = buildWeeklyCollections(countedWeek, now)

      PayChimeUiState(
        settings = settings,
        payments = payments,
        todayPayments = todayList,
        todayTotal = todaySum,
        allTimeTotal = if (includeDemo) ledger.allTotal else ledger.liveTotal,
        allTimeCount = if (includeDemo) ledger.allCount else ledger.liveCount,
        yesterdayTotal = weekly.getOrNull(weekly.lastIndex - 1)?.totalAmount ?: 0.0,
        weeklyCollections = weekly,
        averageToday = avg,
        highestToday = max,
        liveTodayCount = liveCount,
        demoTodayCount = demoCount,
        hourlyCollections = buildHourlyCollections(todayList, now),
        appBreakdown = buildAppBreakdown(todayList),
        isSpeaking = isSpeaking,
        ttsReady = ttsReady,
        readiness = readiness,
        amountInput = amountInput,
        collectAmountInput = collectAmountInput,
        selectedSimAppId = selectedSimApp,
        autoDemoEnabled = autoDemo,
        historySearchQuery = search,
        historyAppFilter = filter,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = PayChimeUiState(),
    )

  fun refreshSystemStatus() {
    readinessFlow.value = SystemStatusHelper.checkReadiness(getApplication())
    app.syncBackgroundServiceState()
  }

  fun onAmountInputChanged(raw: String) {
    amountInputFlow.value = sanitizeDecimalInput(raw)
  }

  fun onCollectAmountChanged(raw: String) {
    collectAmountInputFlow.value = sanitizeDecimalInput(raw)
  }

  private fun sanitizeDecimalInput(raw: String): String =
    buildString {
      var dotSeen = false
      for (ch in raw) {
        if (ch.isDigit()) {
          append(ch)
        } else if (ch == '.' && !dotSeen) {
          dotSeen = true
          append(ch)
        }
      }
    }.take(9)

  fun setQuickAmount(value: Int) {
    amountInputFlow.value = value.toString()
  }

  fun setCollectQuickAmount(value: Int) {
    collectAmountInputFlow.value = value.toString()
  }

  fun selectSimApp(appId: String) {
    selectedSimAppFlow.value = appId
  }

  fun simulatePayment() {
    val parsed = amountInputFlow.value.toDoubleOrNull()
    val rounded = parsed?.let { ((it * 100.0).roundToLong()) / 100.0 }
    if (rounded == null || rounded < 1.0 || rounded > 100_000.0) {
      _toastEvents.tryEmit("Enter an amount between ₹1 and ₹1,00,000.")
      return
    }
    recordAndAnnounce(
      amount = rounded,
      appId = selectedSimAppFlow.value,
      isSimulated = true,
    )
  }

  fun recordQrCounterPayment(amountRaw: String, appId: String = "random") {
    val parsed = amountRaw.toDoubleOrNull()
    val rounded = parsed?.let { ((it * 100.0).roundToLong()) / 100.0 }
    if (rounded == null || rounded < 1.0 || rounded > 100_000.0) {
      _toastEvents.tryEmit("Enter the received ₹ amount first.")
      return
    }
    // The merchant confirmed this by hand, so it is recorded as a counter payment. It used to be
    // filed under a randomly picked UPI app with a made-up UPI handle.
    recordAndAnnounce(
      amount = rounded,
      appId = SupportedUpiApps.MANUAL_ID,
      isSimulated = false,
      customPayer = "Counter QR Customer",
    )
    collectAmountInputFlow.value = ""
  }

  fun handleRealUpiIntentResult(
    amount: Double,
    appLabel: String,
    appId: String,
    response: UpiIntentResponse,
  ) {
    when (response.status) {
      UpiTxnStatus.SUCCESS -> {
        recordAndAnnounce(
          amount = amount,
          appId = appId,
          isSimulated = false,
          customPayer = "UPI Collect (${response.txnId?.takeLast(6) ?: "Verified"})",
          customAppName = appLabel,
        )
      }
      UpiTxnStatus.SUBMITTED -> {
        _toastEvents.tryEmit("Payment submitted/pending in $appLabel. Check your UPI app for confirmation.")
      }
      UpiTxnStatus.FAILURE -> {
        _toastEvents.tryEmit("UPI payment failed in $appLabel.")
      }
      UpiTxnStatus.CANCELLED -> {
        _toastEvents.tryEmit("UPI payment cancelled.")
      }
    }
  }

  private fun recordAndAnnounce(
    amount: Double,
    appId: String,
    isSimulated: Boolean,
    customPayer: String? = null,
    customAppName: String? = null,
  ) {
    val targetApp =
      when (appId) {
        "random" -> SupportedUpiApps.knownApps.take(5).random()
        SupportedUpiApps.MANUAL_ID -> null
        else -> SupportedUpiApps.findById(appId) ?: SupportedUpiApps.knownApps.first()
      }
    val recordedAppId = targetApp?.id ?: SupportedUpiApps.MANUAL_ID
    val recordedAppName = customAppName ?: targetApp?.displayName ?: SupportedUpiApps.MANUAL_NAME
    val payer = customPayer ?: samplePayers.random()
    val firstName = payer.substringBefore(" ").lowercase().filter { it.isLetterOrDigit() }.ifBlank { "user" }
    // Sample payments get a sample handle; real ones never get an invented UPI ID.
    val handle = if (isSimulated) "$firstName${Random.nextInt(10, 99)}@$recordedAppId" else ""

    viewModelScope.launch {
      paymentRepository.recordPayment(
        PaymentEntity(
          amount = amount,
          payerName = payer,
          upiHandle = handle,
          appId = recordedAppId,
          appName = recordedAppName,
          isSimulated = isSimulated,
          timestampMillis = System.currentTimeMillis(),
        ),
      )
      announceIfUnmuted(amount, targetApp?.displayName)
    }
  }

  private fun announceIfUnmuted(amount: Double, appName: String? = null) {
    val s = uiState.value.settings
    if (!s.isMuted) {
      announcer.announcePayment(amount, s, appName)
    } else {
      _toastEvents.tryEmit("Payment saved (Soundbox is muted).")
    }
  }

  fun loadSampleShopDay() {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val cal = Calendar.getInstance().apply { timeInMillis = now }
      val currentHour = cal.get(Calendar.HOUR_OF_DAY).coerceAtLeast(10)

      val templates =
        listOf(
          Triple(60.0, "gpay", "Rahul Sharma"),
          Triple(120.0, "phonepe", "Priya Patel"),
          Triple(45.0, "paytm", "Amit Verma"),
          Triple(250.0, "gpay", "Sneha Iyer"),
          Triple(499.0, "bhim", "Irfan Khan"),
          Triple(180.0, "phonepe", "Anjali Gupta"),
          Triple(850.0, "gpay", "Karan Singh"),
          Triple(95.0, "amazon_pay", "Divya Nair"),
          Triple(320.0, "paytm", "Vikram Rao"),
          Triple(1200.0, "phonepe", "Neha Joshi"),
          Triple(150.0, "cred", "Rohan Kulkarni"),
          Triple(420.0, "gpay", "Meera Reddy"),
        )

      templates.forEachIndexed { idx, (amt, appId, payer) ->
        val appInfo = SupportedUpiApps.findById(appId) ?: SupportedUpiApps.knownApps.first()
        val hoursAgo = ((templates.size - 1 - idx) / 2).coerceAtMost((currentHour - 8).coerceAtLeast(1))
        // Early in the morning the offsets would reach back into yesterday; keep them in today.
        val ts =
          maxOf(
            now - (hoursAgo * 3_600_000L) - ((idx % 2) * 1_100_000L),
            CurrencyFormatter.startOfDay(now) + (idx + 1) * 60_000L,
          ).coerceAtMost(now)
        paymentRepository.recordPayment(
          PaymentEntity(
            amount = amt,
            payerName = payer,
            upiHandle = "${payer.substringBefore(" ").lowercase()}${12 + idx}@${appInfo.id}",
            appId = appInfo.id,
            appName = appInfo.displayName,
            isSimulated = true,
            timestampMillis = ts,
          ),
        )
      }
      _toastEvents.tryEmit("Loaded 12 sample UPI payments across today's hours.")
      announceIfUnmuted(templates.last().first, SupportedUpiApps.findById(templates.last().second)?.displayName)
    }
  }

  fun runRushHourBurst() {
    rushBurstJob?.cancel()
    rushBurstJob =
      viewModelScope.launch {
        _toastEvents.tryEmit("Rush-Hour Burst started (3 live announcements)…")
        val burst = listOf(120.0 to "gpay", 450.0 to "phonepe", 75.0 to "paytm")
        for ((idx, pair) in burst.withIndex()) {
          if (!isActive) break
          recordAndAnnounce(amount = pair.first, appId = pair.second, isSimulated = true)
          if (idx < burst.lastIndex) delay(3_400L)
        }
      }
  }

  fun replayLast() {
    val last = uiState.value.lastPayment
    if (last == null) {
      _toastEvents.tryEmit("No payment to replay yet.")
      return
    }
    replayPayment(last)
  }

  fun replayPayment(payment: PaymentEntity) {
    val s = uiState.value.settings
    if (s.isMuted) {
      _toastEvents.tryEmit("Unmute soundbox to replay voice alerts.")
      return
    }
    announcer.announcePayment(payment.amount, s, SupportedUpiApps.findById(payment.appId)?.displayName)
  }

  fun testVoice() {
    val s = uiState.value.settings
    if (s.isMuted) {
      _toastEvents.tryEmit("Soundbox is muted. Unmute to test voice.")
      return
    }
    announcer.announcePayment(125.0, s, "Google Pay")
  }

  /** Speaks today's total, like the "total" key on a shop soundbox. */
  fun announceTodayTotal() {
    val state = uiState.value
    if (state.settings.isMuted) {
      _toastEvents.tryEmit("Unmute soundbox to hear today's total.")
      return
    }
    announcer.announceDailyTotal(state.todayTotal, state.todayPayments.size, state.settings)
  }

  fun setDailyGoal(rupees: Long) {
    viewModelScope.launch { settingsRepository.setDailyGoal(rupees) }
  }

  fun setRepeatAnnouncement(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setRepeatAnnouncement(enabled) }
  }

  fun setAnnounceApp(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setAnnounceApp(enabled) }
  }

  fun toggleMute() {
    val next = !uiState.value.settings.isMuted
    if (next) announcer.stop()
    viewModelScope.launch { settingsRepository.setMuted(next) }
  }

  fun updateStoreName(name: String) {
    viewModelScope.launch { settingsRepository.updateStoreName(name) }
  }

  fun updateMerchantUpiId(upiId: String) {
    val cleanUpi = upiId.trim()
    if (!UpiIdRules.isUsable(cleanUpi)) {
      _toastEvents.tryEmit("Enter your own UPI ID, like yourshop@okaxis.")
      return
    }
    viewModelScope.launch {
      settingsRepository.updateMerchantUpiId(cleanUpi)
      _toastEvents.tryEmit("Merchant UPI ID saved.")
    }
  }

  fun completeShopSetup(storeName: String, merchantUpiId: String) {
    val cleanUpi = merchantUpiId.trim()
    if (!UpiIdRules.isUsable(cleanUpi)) {
      _toastEvents.tryEmit("Enter your own UPI ID, like yourshop@okaxis.")
      return
    }
    toggleAutoDemo(false)
    viewModelScope.launch {
      settingsRepository.updateStoreName(storeName)
      settingsRepository.updateMerchantUpiId(cleanUpi)
      settingsRepository.setSetupComplete(true)
      _toastEvents.tryEmit("Shop setup complete! Demo controls hidden on Soundbox.")
    }
  }

  fun setSetupComplete(completed: Boolean) {
    if (completed) {
      toggleAutoDemo(false)
    }
    viewModelScope.launch {
      settingsRepository.setSetupComplete(completed)
    }
  }

  fun setAutoListenEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setAutoListenEnabled(enabled) }
  }

  fun setAutoBankSmsEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setAutoBankSmsEnabled(enabled) }
  }

  fun setAutoBackgroundEnabled(enabled: Boolean) {
    viewModelScope.launch {
      settingsRepository.setAutoBackgroundEnabled(enabled)
      app.syncBackgroundServiceState(uiState.value.settings.copy(autoBackgroundEnabled = enabled))
    }
  }

  fun setLanguage(language: SoundboxLanguage) {
    viewModelScope.launch {
      settingsRepository.setLanguage(language)
      if (!announcer.isLanguageAvailable(language) && language != SoundboxLanguage.EN) {
        _toastEvents.tryEmit("If ${language.displayName} voice isn't installed, check System Voice Data in Settings.")
      }
    }
  }

  fun setVolumeLevel(level: VolumeLevel) {
    viewModelScope.launch { settingsRepository.setVolumeLevel(level) }
  }

  fun setSpeechSpeed(speed: SpeechSpeed) {
    viewModelScope.launch { settingsRepository.setSpeechSpeed(speed) }
  }

  fun setChimeEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setChimeEnabled(enabled) }
  }

  fun setVibrateEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setVibrateEnabled(enabled) }
  }

  fun setKeepScreenAwake(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setKeepScreenAwake(enabled) }
  }

  fun setDemoRushHour(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setDemoRushHour(enabled) }
    if (autoDemoFlow.value) {
      toggleAutoDemo(true)
    }
  }

  fun toggleAutoDemo(enabled: Boolean) {
    autoDemoFlow.value = enabled
    autoDemoJob?.cancel()
    if (enabled) {
      autoDemoJob =
        viewModelScope.launch {
          while (isActive) {
            val isFast = uiState.value.settings.demoRushHour
            val waitMs = if (isFast) Random.nextLong(3_200L, 5_200L) else Random.nextLong(6_500L, 10_500L)
            delay(waitMs)
            if (!isActive) break
            recordAndAnnounce(amount = sampleAmounts.random(), appId = "random", isSimulated = true)
          }
        }
    }
  }

  fun setHistorySearch(query: String) {
    historySearchFlow.value = query
  }

  fun setHistoryAppFilter(appId: String) {
    historyFilterFlow.value = appId
  }

  fun deletePayment(id: Long) {
    viewModelScope.launch { paymentRepository.deletePayment(id) }
  }

  /** Removes sample and demo payments only. Real payments stay in the ledger. */
  fun resetDemoData() {
    toggleAutoDemo(false)
    rushBurstJob?.cancel()
    viewModelScope.launch {
      paymentRepository.clearSimulatedPayments()
      _toastEvents.tryEmit("Demo payments removed. Real payments were kept.")
    }
  }

  fun clearHistory() {
    viewModelScope.launch {
      paymentRepository.clearAllPayments()
      _toastEvents.tryEmit("Payment history cleared.")
    }
  }

  fun buildDailySummaryShareText(): String {
    val state = uiState.value
    val sb = StringBuilder()
    val date = SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH).format(System.currentTimeMillis())
    sb.appendLine("${state.settings.storeName} — PayChime daily report")
    sb.appendLine(date)
    if (state.countsDemoPayments && state.demoTodayCount > 0) {
      sb.appendLine("(Includes demo payments: finish shop setup to report real payments only.)")
    }
    sb.appendLine()
    sb.appendLine("Today's Collection: ${CurrencyFormatter.formatInr(state.todayTotal)}")
    sb.appendLine("Total Payments: ${state.todayPayments.size}")
    sb.appendLine("Average Ticket: ${CurrencyFormatter.formatInr(state.averageToday)}")
    if (state.settings.dailyGoal > 0L) {
      val pct = ((state.goalProgress ?: 0f) * 100).toInt()
      sb.appendLine("Daily Goal: ${CurrencyFormatter.formatInr(state.settings.dailyGoal.toDouble())} ($pct% reached)")
    }
    if (state.appBreakdown.isNotEmpty()) {
      sb.appendLine("\nBy UPI App:")
      state.appBreakdown.forEach { slice ->
        sb.appendLine("• ${slice.appName}: ${CurrencyFormatter.formatInr(slice.totalAmount)} (${slice.count})")
      }
    }
    return sb.toString().trim()
  }

  private fun buildHourlyCollections(
    todayPayments: List<PaymentEntity>,
    nowMillis: Long,
  ): List<HourlyCollection> {
    if (todayPayments.isEmpty()) return emptyList()
    val currentCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val currentHour = currentCal.get(Calendar.HOUR_OF_DAY)
    val earliestPaymentHour =
      todayPayments.minOf { tsItem ->
        Calendar.getInstance().apply { timeInMillis = tsItem.timestampMillis }.get(Calendar.HOUR_OF_DAY)
      }
    val startHour = minOf(earliestPaymentHour, (currentHour - 5).coerceAtLeast(8))
    val endHour = maxOf(currentHour, startHour + 5).coerceAtMost(23)

    val byHour =
      todayPayments.groupBy { item ->
        Calendar.getInstance().apply { timeInMillis = item.timestampMillis }.get(Calendar.HOUR_OF_DAY)
      }

    return (startHour..endHour).map { hr ->
      val list = byHour[hr].orEmpty()
      val label =
        when {
          hr == 0 -> "12a"
          hr < 12 -> "${hr}a"
          hr == 12 -> "12p"
          else -> "${hr - 12}p"
        }
      HourlyCollection(
        hour24 = hr,
        label = label,
        totalAmount = list.sumOf { it.amount },
        count = list.size,
      )
    }
  }

  private fun buildWeeklyCollections(
    weekPayments: List<PaymentEntity>,
    nowMillis: Long,
  ): List<DailyCollection> {
    val dayLabel = SimpleDateFormat("EEE", Locale.ENGLISH)
    return (6 downTo 0).map { daysAgo ->
      val start = CurrencyFormatter.startOfDay(nowMillis, daysAgo)
      val end = CurrencyFormatter.startOfDay(nowMillis, daysAgo - 1)
      val items = weekPayments.filter { it.timestampMillis in start until end }
      DailyCollection(
        dayStartMillis = start,
        label = if (daysAgo == 0) "Today" else dayLabel.format(start),
        totalAmount = items.sumOf { it.amount },
        count = items.size,
        isToday = daysAgo == 0,
      )
    }
  }

  private fun buildAppBreakdown(todayPayments: List<PaymentEntity>): List<AppShareSlice> {
    if (todayPayments.isEmpty()) return emptyList()
    val grandTotal = todayPayments.sumOf { it.amount }.coerceAtLeast(1.0)
    return todayPayments
      .groupBy { it.appId }
      .map { (appId, items) ->
        val known = SupportedUpiApps.findById(appId)
        val sum = items.sumOf { it.amount }
        AppShareSlice(
          appId = appId,
          appName = items.first().appName,
          totalAmount = sum,
          count = items.size,
          percentage = ((sum / grandTotal) * 100.0).toFloat(),
          colorHex = known?.brandColorHex ?: 0xFF0B7A5C,
        )
      }
      .sortedByDescending { it.totalAmount }
  }

  override fun onCleared() {
    autoDemoJob?.cancel()
    rushBurstJob?.cancel()
    super.onCleared()
  }
}
