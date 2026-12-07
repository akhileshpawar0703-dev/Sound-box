package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.example.PayChimeApplication
import com.example.domain.CurrencyFormatter
import com.example.model.SupportedUpiApps
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The home-screen widget. The buttons run here, with no need to open the app. */
class PayChimeWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
    runAsync(context) { PayChimeWidget.updateAll(context) }
  }

  override fun onReceive(context: Context, intent: Intent) {
    when (intent.action) {
      ACTION_REPLAY -> runAsync(context) { replayLast(context) }
      ACTION_SAY_TOTAL -> runAsync(context) { sayTotal(context) }
      ACTION_TOGGLE_MUTE -> runAsync(context) { toggleMute(context) }
      Intent.ACTION_DATE_CHANGED,
      Intent.ACTION_TIME_CHANGED,
      Intent.ACTION_TIMEZONE_CHANGED -> runAsync(context) { PayChimeWidget.updateAll(context) }
      else -> super.onReceive(context, intent)
    }
  }

  /** Runs [block] off the main thread while keeping this broadcast alive until it finishes. */
  private fun runAsync(context: Context, block: suspend () -> Unit) {
    val pending = goAsync()
    val app = context.applicationContext as PayChimeApplication
    app.applicationScope.launch {
      try {
        runCatching { block() }
      } finally {
        pending.finish()
      }
    }
  }

  private suspend fun replayLast(context: Context) {
    val app = context.applicationContext as PayChimeApplication
    val settings = app.settingsRepository.settings.first()
    if (settings.isMuted) {
      toast(context, "Unmute the soundbox to replay.")
      return
    }
    val last = app.paymentRepository.latestPayment(includeDemo = !settings.isSetupComplete)
    if (last == null) {
      toast(context, "No payment to replay yet.")
      return
    }
    app.soundboxAnnouncer.announcePayment(
      last.amount,
      settings,
      SupportedUpiApps.findById(last.appId)?.displayName,
      last.payerName,
    )
    awaitSpeech(app)
  }

  private suspend fun sayTotal(context: Context) {
    val app = context.applicationContext as PayChimeApplication
    val settings = app.settingsRepository.settings.first()
    if (settings.isMuted) {
      toast(context, "Unmute the soundbox to hear today's total.")
      return
    }
    val now = System.currentTimeMillis()
    val today =
      app.paymentRepository
        .paymentsBetween(CurrencyFormatter.startOfDay(now), CurrencyFormatter.startOfDay(now, daysAgo = -1))
        .filter { !it.isSimulated || !settings.isSetupComplete }
    app.soundboxAnnouncer.announceDailyTotal(today.sumOf { it.amount }, today.size, settings)
    awaitSpeech(app)
  }

  private suspend fun toggleMute(context: Context) {
    val app = context.applicationContext as PayChimeApplication
    val nowMuted = !app.settingsRepository.settings.first().isMuted
    if (nowMuted) app.soundboxAnnouncer.stop()
    app.settingsRepository.setMuted(nowMuted)
    PayChimeWidget.updateAll(context)
  }

  /**
   * A broadcast may only stay open for a few seconds, so wait for the voice to begin and finish,
   * but never longer than that. This keeps the app running until the sentence has been spoken.
   */
  private suspend fun awaitSpeech(app: PayChimeApplication) {
    withTimeoutOrNull(3_000L) { app.soundboxAnnouncer.isSpeaking.first { it } } ?: return
    withTimeoutOrNull(6_000L) { app.soundboxAnnouncer.isSpeaking.first { !it } }
  }

  private fun toast(context: Context, message: String) {
    Handler(Looper.getMainLooper()).post { Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show() }
  }

  companion object {
    const val ACTION_REPLAY = "com.example.widget.REPLAY"
    const val ACTION_SAY_TOTAL = "com.example.widget.SAY_TOTAL"
    const val ACTION_TOGGLE_MUTE = "com.example.widget.TOGGLE_MUTE"
  }
}
