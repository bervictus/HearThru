package com.bervictus.hearthru.widget

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.bervictus.hearthru.MainActivity
import com.bervictus.hearthru.R
import com.bervictus.hearthru.SoundGuardApplication
import com.bervictus.hearthru.model.EnvironmentProfile
import com.bervictus.hearthru.service.SoundMonitorService

class ToggleMonitoringAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val appContainer = (context.applicationContext as SoundGuardApplication).container
        val isActive = appContainer.monitorStateHolder.state.value.isMonitoringActive

        if (isActive) {
            val stopIntent = Intent(context, SoundMonitorService::class.java).apply {
                action = SoundMonitorService.ACTION_STOP
            }
            runCatching { context.startService(stopIntent) }
            HearThruWidget.requestWidgetUpdate(context)
            return
        }

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasAudioPermission) {
            launchMainActivity(context, MainActivity.EXTRA_AUTO_START)
            return
        }

        val startIntent = Intent(context, SoundMonitorService::class.java).apply {
            action = SoundMonitorService.ACTION_START
        }
        try {
            ContextCompat.startForegroundService(context, startIntent)
        } catch (e: Exception) {
            Log.w(TAG, "Background FGS start blocked from widget; opening MainActivity", e)
            launchMainActivity(context, MainActivity.EXTRA_AUTO_START)
        }
        HearThruWidget.requestWidgetUpdate(context)
    }

    companion object {
        private const val TAG = "ToggleMonitoringAction"
    }
}

class TogglePassThroughAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val appContainer = (context.applicationContext as SoundGuardApplication).container
        appContainer.audioDeviceMonitor.refreshDevices()

        val runtime = appContainer.monitorStateHolder.state.value
        val headset = appContainer.audioDeviceMonitor.headsetState.value
        val inCall = appContainer.audioDeviceMonitor.isInCall.value
        val manualActive = runtime.isPassThroughActive && runtime.isManualPassThrough

        if (manualActive) {
            val stopIntent = Intent(context, SoundMonitorService::class.java).apply {
                action = SoundMonitorService.ACTION_TOGGLE_PASS_THROUGH
            }
            runCatching { context.startService(stopIntent) }
            HearThruWidget.requestWidgetUpdate(context)
            return
        }

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasAudioPermission) {
            launchMainActivity(context, MainActivity.EXTRA_AUTO_PASS_THROUGH)
            return
        }

        if (!headset.isConnected) {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(
                    context.applicationContext,
                    R.string.error_passthrough_no_headset,
                    Toast.LENGTH_SHORT
                ).show()
            }
            return
        }

        if (inCall) {
            return
        }

        val startIntent = Intent(context, SoundMonitorService::class.java).apply {
            action = SoundMonitorService.ACTION_TOGGLE_PASS_THROUGH
        }
        try {
            ContextCompat.startForegroundService(context, startIntent)
        } catch (e: Exception) {
            Log.w(TAG, "Background pass-through FGS blocked from widget; opening MainActivity", e)
            launchMainActivity(context, MainActivity.EXTRA_AUTO_PASS_THROUGH)
        }
        HearThruWidget.requestWidgetUpdate(context)
    }

    companion object {
        private const val TAG = "TogglePassThroughAction"
    }
}

class SelectProfileAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val profileName = parameters[KEY_PROFILE] ?: return
        val profile = runCatching { EnvironmentProfile.valueOf(profileName) }.getOrNull() ?: return
        if (profile == EnvironmentProfile.CUSTOM) return

        val appContainer = (context.applicationContext as SoundGuardApplication).container
        appContainer.settingsRepository.applyProfile(profile)
        HearThruWidget.requestWidgetUpdate(context)
    }

    companion object {
        val KEY_PROFILE = ActionParameters.Key<String>("profile_name")
    }
}

private fun launchMainActivity(context: Context, extraKey: String) {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(extraKey, true)
    }
    runCatching { context.startActivity(intent) }
}
