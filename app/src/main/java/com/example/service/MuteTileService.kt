package com.example.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.PayChimeApplication
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * A Quick Settings tile that mutes and unmutes the soundbox from the notification shade, for the
 * moments a customer is on the phone or the shop needs to be quiet. Payments are still saved.
 */
class MuteTileService : TileService() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val settings
    get() = (application as PayChimeApplication).settingsRepository

  override fun onStartListening() {
    super.onStartListening()
    scope.launch { render(settings.settings.first().isMuted) }
  }

  override fun onClick() {
    super.onClick()
    scope.launch {
      val nowMuted = !settings.settings.first().isMuted
      settings.setMuted(nowMuted)
      if (nowMuted) (application as PayChimeApplication).soundboxAnnouncer.stop()
      render(nowMuted)
    }
  }

  override fun onDestroy() {
    scope.cancel()
    super.onDestroy()
  }

  private fun render(muted: Boolean) {
    val tile = qsTile ?: return
    tile.state = if (muted) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
    tile.label = getString(R.string.tile_label)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      tile.subtitle = getString(if (muted) R.string.tile_muted else R.string.tile_sound_on)
    }
    tile.updateTile()
  }
}
