package com.example

import android.app.Application
import com.example.audio.SoundboxAnnouncer
import com.example.data.KhataDatabase
import com.example.data.KhataRepository
import com.example.data.PayChimeDatabase
import com.example.data.PaymentEntity
import com.example.data.PaymentRepository
import com.example.data.SettingsRepository
import com.example.data.SoundboxSettings
import com.example.domain.ParsedUpiNotification
import com.example.domain.PaymentDeduplicator
import com.example.model.SupportedUpiApps
import com.example.service.SoundboxForegroundService
import com.example.service.SystemStatusHelper
import com.example.widget.PayChimeWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class PayChimeApplication : Application() {
  val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  val database: PayChimeDatabase by lazy { PayChimeDatabase.getInstance(this) }
  val paymentRepository: PaymentRepository by lazy { PaymentRepository(database.paymentDao()) }
  val khataDatabase: KhataDatabase by lazy { KhataDatabase.getInstance(this) }
  val khataRepository: KhataRepository by lazy { KhataRepository(khataDatabase) }
  val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
  val soundboxAnnouncer: SoundboxAnnouncer by lazy { SoundboxAnnouncer(this) }
  val paymentDeduplicator = PaymentDeduplicator()

  private val latestSettings = MutableStateFlow(SoundboxSettings())

  // Until the saved settings are read, latestSettings holds defaults; acting on them could start
  // the background service for a merchant who switched it off.
  @Volatile private var settingsLoaded = false

  override fun onCreate() {
    super.onCreate()
    applicationScope.launch {
      settingsRepository.settings.collect { settings ->
        latestSettings.value = settings
        settingsLoaded = true
        syncBackgroundServiceState(settings)
      }
    }

    // Keep the home-screen widget in step with payments, udhar and the settings it shows.
    applicationScope.launch {
      combine(
          settingsRepository.settings
            .map { listOf(it.storeName, it.isMuted, it.hideAmounts, it.appLockEnabled, it.isSetupComplete) }
            .distinctUntilChanged(),
          paymentRepository.allTotal,
          paymentRepository.allCount,
          khataRepository.customers,
          khataRepository.entries,
        ) { _, _, _, _, _ ->
        }
        .collect { PayChimeWidget.refreshAll(this@PayChimeApplication) }
    }
  }

  fun currentAllowBankSms(): Boolean = latestSettings.value.autoBankSmsEnabled

  fun syncBackgroundServiceState(settings: SoundboxSettings = latestSettings.value) {
    if (!settingsLoaded) return
    val listenerEnabled = SystemStatusHelper.isNotificationAccessGranted(this)
    if (listenerEnabled && settings.autoBackgroundEnabled) {
      SoundboxForegroundService.start(this)
    } else {
      SoundboxForegroundService.stop(this)
    }
  }

  fun onAutomaticUpiPaymentDetected(parsed: ParsedUpiNotification) {
    applicationScope.launch {
      val settings = runCatching { settingsRepository.settings.first() }.getOrElse { latestSettings.value }
      if (!settings.autoListenEnabled) return@launch

      // Saving can fail (for example when the phone's storage is full). The customer is still
      // standing at the counter, so the spoken alert must not depend on it.
      runCatching {
        paymentRepository.recordPayment(
          PaymentEntity(
            amount = parsed.amount,
            payerName = parsed.payerName,
            // Only a UPI ID that was really in the alert is stored; this used to be a made-up
            // handle such as "rahul47@gpay" shown on receipts as if it were real.
            upiHandle = parsed.payerVpa,
            appId = parsed.appId,
            appName = parsed.appName,
            isSimulated = false,
            timestampMillis = System.currentTimeMillis(),
          ),
        )
      }

      if (!settings.isMuted) {
        // "on Bank SMS" or "on UPI App" would sound odd, so only real app names are spoken.
        val spokenApp =
          parsed.appName.takeIf {
            parsed.appId != "bank_sms" && parsed.appId != SupportedUpiApps.OTHER_UPI_ID
          }
        soundboxAnnouncer.announcePayment(parsed.amount, settings, spokenApp, parsed.payerName)
      }
    }
  }

  override fun onTerminate() {
    soundboxAnnouncer.shutdown()
    super.onTerminate()
  }
}
