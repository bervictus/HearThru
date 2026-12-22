package com.bervictus.hearthru.service

import android.Manifest
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import androidx.core.content.ContextCompat
import com.bervictus.hearthru.MainActivity
import com.bervictus.hearthru.R
import com.bervictus.hearthru.SoundGuardApplication
import com.bervictus.hearthru.model.PassThroughGain

class PassThroughTileService : TileService() {

    private val appContainer by lazy { (application as SoundGuardApplication).container }

    override fun onStartListening() {
        super.onStartListening()
        appContainer.audioDeviceMonitor.refreshDevices()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        appContainer.audioDeviceMonitor.refreshDevices()

        val runtime = appContainer.monitorStateHolder.state.value
        val headset = appContainer.audioDeviceMonitor.headsetState.value
        val inCall = appContainer.audioDeviceMonitor.isInCall.value
        val manualActive = runtime.isPassThroughActive && runtime.isManualPassThrough

        if (manualActive) {
            val stopIntent = Intent(this, SoundMonitorService::class.java).apply {
                action = SoundMonitorService.ACTION_TOGGLE_PASS_THROUGH
            }
            runCatching { startService(stopIntent) }
            updateTileAppearance(
                manualActive = false,
                headsetConnected = headset.isConnected,
                inCall = inCall
            )
            return
        }

        if (!headset.isConnected || inCall) {
            updateTileAppearance(
                manualActive = false,
                headsetConnected = headset.isConnected,
                inCall = inCall
            )
            return
        }

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasAudioPermission) {
            openMainActivityForPassThrough()
            return
        }

        val startIntent = Intent(this, SoundMonitorService::class.java).apply {
            action = SoundMonitorService.ACTION_TOGGLE_PASS_THROUGH
        }
        try {
            ContextCompat.startForegroundService(this, startIntent)
            updateTileAppearance(
                manualActive = true,
                headsetConnected = true,
                inCall = false
            )
        } catch (e: Exception) {
            // Android 14+ / OEMs may block background microphone FGS start from QS tiles
            Log.w(TAG, "Background pass-through FGS blocked from tile, opening MainActivity", e)
            openMainActivityForPassThrough()
        }
    }

    private fun refreshTile() {
        val runtime = appContainer.monitorStateHolder.state.value
        val headset = appContainer.audioDeviceMonitor.headsetState.value
        val inCall = appContainer.audioDeviceMonitor.isInCall.value
        updateTileAppearance(
            manualActive = runtime.isPassThroughActive && runtime.isManualPassThrough,
            headsetConnected = headset.isConnected,
            inCall = inCall
        )
    }

    private fun updateTileAppearance(
        manualActive: Boolean,
        headsetConnected: Boolean,
        inCall: Boolean
    ) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.pass_through_btn_title)

        tile.state = when {
            manualActive -> Tile.STATE_ACTIVE
            !headsetConnected || inCall -> Tile.STATE_UNAVAILABLE
            else -> Tile.STATE_INACTIVE
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                manualActive -> getString(R.string.pass_through_btn_active, cachedGainTag)
                inCall -> getString(R.string.tile_subtitle_in_call)
                !headsetConnected -> getString(R.string.pass_through_btn_need_headset)
                else -> getString(R.string.tile_subtitle_idle)
            }
        }
        tile.updateTile()
    }

    private fun openMainActivityForPassThrough() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_AUTO_PASS_THROUGH, true)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQ_OPEN_FROM_PT_TILE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        private const val TAG = "PassThroughTileService"
        private const val REQ_OPEN_FROM_PT_TILE = 202

        @Volatile
        var cachedGainTag: String = PassThroughGain.CLEAR.tag

        fun requestTileRefresh(context: Context) {
            runCatching {
                requestListeningState(
                    context,
                    ComponentName(context, PassThroughTileService::class.java)
                )
            }
        }
    }
}
