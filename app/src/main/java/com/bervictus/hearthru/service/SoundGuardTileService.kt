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
import com.bervictus.hearthru.model.ListeningStatus

class SoundGuardTileService : TileService() {

    private val appContainer by lazy { (application as SoundGuardApplication).container }

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val isActive = appContainer.monitorStateHolder.state.value.isMonitoringActive

        if (isActive) {
            val stopIntent = Intent(this, SoundMonitorService::class.java).apply {
                action = SoundMonitorService.ACTION_STOP
            }
            runCatching { startService(stopIntent) }
            updateTileAppearance(ListeningStatus.IDLE)
            return
        }

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasAudioPermission) {
            openMainActivityForStart()
            return
        }

        val startIntent = Intent(this, SoundMonitorService::class.java).apply {
            action = SoundMonitorService.ACTION_START
        }
        try {
            ContextCompat.startForegroundService(this, startIntent)
            updateTileAppearance(ListeningStatus.LISTENING)
        } catch (e: Exception) {
            // Some OEMs block background microphone FGS start from QS tiles; open app to start cleanly
            Log.w(TAG, "Background FGS start denied from tile, opening MainActivity", e)
            openMainActivityForStart()
        }
    }

    private fun refreshTile() {
        val status = appContainer.monitorStateHolder.state.value.status
        updateTileAppearance(status)
    }

    private fun updateTileAppearance(status: ListeningStatus) {
        val tile = qsTile ?: return
        val isActive = status == ListeningStatus.LISTENING ||
            status == ListeningStatus.STANDBY_NO_HEADSET ||
            status == ListeningStatus.STANDBY_IN_CALL ||
            status == ListeningStatus.STANDBY_QUIET_HOURS ||
            status == ListeningStatus.STANDBY_SNOOZED ||
            status == ListeningStatus.ALERT_ACTIVE

        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when (status) {
                ListeningStatus.LISTENING -> getString(R.string.tile_subtitle_listening)
                ListeningStatus.STANDBY_NO_HEADSET -> getString(R.string.tile_subtitle_standby)
                ListeningStatus.STANDBY_IN_CALL -> getString(R.string.tile_subtitle_in_call)
                ListeningStatus.STANDBY_QUIET_HOURS -> getString(R.string.tile_subtitle_quiet)
                ListeningStatus.STANDBY_SNOOZED -> getString(R.string.tile_subtitle_snoozed)
                ListeningStatus.ALERT_ACTIVE -> getString(R.string.tile_subtitle_alert)
                ListeningStatus.ERROR -> getString(R.string.tile_subtitle_error)
                ListeningStatus.IDLE -> getString(R.string.tile_subtitle_idle)
            }
        }
        tile.updateTile()
    }

    private fun openMainActivityForStart() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_AUTO_START, true)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQ_OPEN_FROM_TILE,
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
        private const val TAG = "SoundGuardTileService"
        private const val REQ_OPEN_FROM_TILE = 201

        fun requestTileRefresh(context: Context) {
            runCatching {
                requestListeningState(
                    context,
                    ComponentName(context, SoundGuardTileService::class.java)
                )
            }
        }
    }
}
