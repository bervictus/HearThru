package com.bervictus.hearthru.di

import android.content.Context
import com.bervictus.hearthru.audio.AlertFlashController
import com.bervictus.hearthru.audio.AlertSoundPlayer
import com.bervictus.hearthru.audio.AlertVibrator
import com.bervictus.hearthru.audio.AudioDeviceMonitor
import com.bervictus.hearthru.audio.MediaFocusController
import com.bervictus.hearthru.data.MonitorStateHolder
import com.bervictus.hearthru.data.SettingsRepository
import com.bervictus.hearthru.service.NotificationHelper

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val settingsRepository = SettingsRepository(appContext)
    val monitorStateHolder = MonitorStateHolder()
    val audioDeviceMonitor = AudioDeviceMonitor(appContext)
    val mediaFocusController = MediaFocusController(appContext)
    val alertVibrator = AlertVibrator(appContext)
    val alertFlashController = AlertFlashController(appContext)
    val alertSoundPlayer = AlertSoundPlayer(appContext)
    val notificationHelper = NotificationHelper(appContext)
}
