package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class SoundboxForegroundService : Service() {

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
  }

  override fun onDestroy() {
    foregroundReady = false
    super.onDestroy()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    // Every startForegroundService() call must be answered with startForeground(), even when the
    // service is about to stop. Stopping first used to crash the app if "stop" arrived while
    // the service was still starting.
    promoteToForeground()
    foregroundReady = true

    if (intent?.action == ACTION_STOP || stopRequested) {
      stopForeground(STOP_FOREGROUND_REMOVE)
      stopSelf()
      return START_NOT_STICKY
    }
    return START_STICKY
  }

  private fun promoteToForeground() {
    val notification = buildNotification()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java) ?: return
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          getString(R.string.fg_channel_name),
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = getString(R.string.fg_channel_desc)
          setShowBadge(false)
        }
      manager.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(): Notification {
    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val pendingOpen =
      PendingIntent.getActivity(
        this,
        0,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      // Status-bar icons must be a white shape on transparency; a full-colour launcher icon
      // shows up as a blank square.
      .setSmallIcon(R.drawable.ic_stat_soundbox)
      .setContentTitle(getString(R.string.fg_notif_title))
      .setContentText(getString(R.string.fg_notif_body))
      .setContentIntent(pendingOpen)
      .setOngoing(true)
      .setSilent(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .build()
  }

  companion object {
    private const val CHANNEL_ID = "paychime_soundbox_live"
    private const val NOTIFICATION_ID = 4001
    private const val ACTION_STOP = "com.example.action.STOP_SOUNDBOX"

    /** True once the running service has called startForeground(). */
    @Volatile private var foregroundReady = false

    /** Set when a stop is asked for; a service that is still starting checks it and stops itself. */
    @Volatile private var stopRequested = false

    fun start(context: Context) {
      stopRequested = false
      val intent = Intent(context, SoundboxForegroundService::class.java)
      runCatching {
        ContextCompat.startForegroundService(context, intent)
      }
    }

    fun stop(context: Context) {
      stopRequested = true
      if (!foregroundReady) return
      val intent = Intent(context, SoundboxForegroundService::class.java)
      runCatching { context.stopService(intent) }
    }
  }
}
