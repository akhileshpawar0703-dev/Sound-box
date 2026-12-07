package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.PayChimeApplication
import com.example.R
import com.example.domain.CurrencyFormatter
import com.example.domain.KhataRules
import com.example.domain.WidgetModel
import com.example.domain.WidgetRules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Builds and refreshes the home-screen widget: today's total, payments, udhar baaki, and buttons to
 * replay the last payment, say today's total and mute. It reads only the databases on this phone.
 */
object PayChimeWidget {
  private val lock = Mutex()

  private fun widgetIds(context: Context): IntArray {
    val manager = AppWidgetManager.getInstance(context)
    return manager.getAppWidgetIds(ComponentName(context, PayChimeWidgetProvider::class.java))
  }

  /** Refreshes every widget in the background; does nothing when no widget is on a home screen. */
  fun refreshAll(context: Context) {
    val app = context.applicationContext as PayChimeApplication
    if (widgetIds(app).isEmpty()) return
    app.applicationScope.launch { runCatching { updateAll(app) } }
  }

  /** Refreshes every widget and returns when done. Safe to call from any thread. */
  suspend fun updateAll(context: Context) {
    val app = context.applicationContext as PayChimeApplication
    val ids = widgetIds(app)
    if (ids.isEmpty()) return
    lock.withLock {
      val model = loadModel(app)
      AppWidgetManager.getInstance(app).updateAppWidget(ids, buildViews(app, model))
    }
  }

  suspend fun loadModel(app: PayChimeApplication): WidgetModel {
    val settings = app.settingsRepository.settings.first()
    val now = System.currentTimeMillis()
    val today =
      app.paymentRepository
        .paymentsBetween(CurrencyFormatter.startOfDay(now), CurrencyFormatter.startOfDay(now, daysAgo = -1))
        .filter { !it.isSimulated || !settings.isSetupComplete }
    val customers = app.khataRepository.customers.first()
    val entries = app.khataRepository.entries.first()
    val summary = KhataRules.summarize(KhataRules.balances(customers, entries, now))
    return WidgetRules.build(
      shopName = settings.storeName,
      todayTotal = today.sumOf { it.amount },
      todayCount = today.size,
      udharOwedPaise = summary.totalOwedPaise,
      udharCustomers = summary.customersOwing,
      muted = settings.isMuted,
      hideAmounts = settings.hideAmounts,
      appLockEnabled = settings.appLockEnabled,
    )
  }

  private fun buildViews(context: Context, model: WidgetModel): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_paychime)
    views.setTextViewText(R.id.widget_shop, model.shopName)
    views.setTextViewText(R.id.widget_total, model.totalText)
    views.setTextViewText(R.id.widget_count, model.countText)
    views.setTextViewText(R.id.widget_udhar, model.udharText)
    views.setViewVisibility(R.id.widget_udhar, if (model.udharText.isEmpty()) View.GONE else View.VISIBLE)
    views.setViewVisibility(R.id.widget_status, if (model.muted) View.VISIBLE else View.GONE)
    val muteLabel = context.getString(if (model.muted) R.string.widget_unmute else R.string.widget_mute)
    views.setTextViewText(R.id.widget_mute_label, muteLabel)
    views.setContentDescription(R.id.widget_mute_icon, muteLabel)
    views.setImageViewResource(
      R.id.widget_mute_icon,
      if (model.muted) R.drawable.ic_widget_sound_off else R.drawable.ic_widget_sound_on,
    )

    views.setOnClickPendingIntent(R.id.widget_root, openApp(context, 0, null))
    views.setOnClickPendingIntent(R.id.widget_qr, openApp(context, 10, MainActivity.ROUTE_QR))
    views.setOnClickPendingIntent(R.id.widget_udhar_button, openApp(context, 11, MainActivity.ROUTE_UDHAR))
    views.setOnClickPendingIntent(R.id.widget_replay, actionIntent(context, 1, PayChimeWidgetProvider.ACTION_REPLAY))
    views.setOnClickPendingIntent(R.id.widget_say_total, actionIntent(context, 2, PayChimeWidgetProvider.ACTION_SAY_TOTAL))
    views.setOnClickPendingIntent(R.id.widget_mute, actionIntent(context, 3, PayChimeWidgetProvider.ACTION_TOGGLE_MUTE))
    return views
  }

  /** Opens PayChime, optionally straight on one screen (the QR code, the udhar khata). */
  private fun openApp(context: Context, requestCode: Int, route: String?): PendingIntent {
    val intent =
      Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    if (route != null) intent.putExtra(MainActivity.EXTRA_ROUTE, route)
    return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  }

  private fun actionIntent(context: Context, requestCode: Int, action: String): PendingIntent =
    PendingIntent.getBroadcast(
      context,
      requestCode,
      Intent(context, PayChimeWidgetProvider::class.java).setAction(action),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
