package com.hyperos.clash120hz.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import com.hyperos.clash120hz.R
import com.hyperos.clash120hz.core.FixManager
import com.hyperos.clash120hz.shizuku.ShizukuHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class QuickFixTileService : TileService() {

    companion object {
        private const val TAG = "QuickFixTileService"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        super.onStartListening()
        updateTile(isProcessing = false)
    }

    override fun onClick() {
        super.onClick()
        Log.d(TAG, "Quick Settings Tile clicked")

        updateTile(isProcessing = true)

        serviceScope.launch {
            try {
                FixManager.triggerFix(force = true, source = "Quick Settings Tile")
            } finally {
                withContext(Dispatchers.Main) {
                    updateTile(isProcessing = false)
                }
            }
        }
    }

    private fun updateTile(isProcessing: Boolean) {
        val tile = qsTile ?: return

        tile.label = getString(R.string.tile_label)

        if (isProcessing) {
            tile.state = Tile.STATE_ACTIVE
            tile.subtitle = "Applicando fix..."
        } else {
            val authorized = ShizukuHelper.isAuthorized()
            tile.state = if (authorized) Tile.STATE_INACTIVE else Tile.STATE_UNAVAILABLE
            tile.subtitle = if (authorized) "Tocca per 120Hz" else "Richiede Shizuku"
        }

        tile.updateTile()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
