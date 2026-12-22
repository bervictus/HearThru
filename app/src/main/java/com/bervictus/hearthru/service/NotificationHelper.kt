package com.bervictus.hearthru.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.bervictus.hearthru.MainActivity
import com.bervictus.hearthru.R
import com.bervictus.hearthru.model.AlertEvent
import com.bervictus.hearthru.model.ListeningStatus
import kotlin.math.roundToInt

class NotificationHelper(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannels() {
        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR_ID,
            context.getString(R.string.notification_channel_monitor_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_monitor_desc)
            setShowBadge(false)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_ALERT_ID,
            context.getString(R.string.notification_channel_alert_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_alert_desc)
            enableVibration(false) // Managed directly by AlertVibrator for custom long-short-long waveform
            setSound(null, null) // Managed directly by AlertSoundPlayer for RingtonePicker + TTS control
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val promptChannel = NotificationChannel(
            CHANNEL_PROMPT_ID,
            context.getString(R.string.notification_channel_prompt_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_prompt_desc)
            enableVibration(false)
            setSound(null, null)
            setShowBadge(false)
        }

        notificationManager.createNotificationChannel(monitorChannel)
        notificationManager.createNotificationChannel(alertChannel)
        notificationManager.createNotificationChannel(promptChannel)
    }

    fun buildMonitorNotification(
        status: ListeningStatus,
        micLabel: String,
        headsetLabel: String?,
        isPassThroughActive: Boolean = false
    ): Notification {
        ensureChannels()

        val title = when {
            status == ListeningStatus.ALERT_ACTIVE -> context.getString(R.string.notif_monitor_title_alert)
            isPassThroughActive -> context.getString(R.string.notif_monitor_title_passthrough)
            status == ListeningStatus.LISTENING -> context.getString(R.string.notif_monitor_title_listening)
            status == ListeningStatus.STANDBY_NO_HEADSET -> context.getString(R.string.notif_monitor_title_standby)
            status == ListeningStatus.STANDBY_IN_CALL -> context.getString(R.string.notif_monitor_title_in_call)
            status == ListeningStatus.STANDBY_QUIET_HOURS -> context.getString(R.string.notif_monitor_title_quiet)
            status == ListeningStatus.STANDBY_SNOOZED -> context.getString(R.string.notif_monitor_title_snoozed)
            status == ListeningStatus.ERROR -> context.getString(R.string.notif_monitor_title_error)
            else -> context.getString(R.string.app_name)
        }

        val subtitle = when {
            status == ListeningStatus.ALERT_ACTIVE -> context.getString(R.string.notif_monitor_subtitle_alert)
            isPassThroughActive -> context.getString(R.string.notif_monitor_subtitle_passthrough)
            status == ListeningStatus.LISTENING -> if (headsetLabel != null) {
                context.getString(R.string.notif_monitor_subtitle_mic_headset, micLabel, headsetLabel)
            } else {
                context.getString(R.string.notif_monitor_subtitle_mic, micLabel)
            }
            status == ListeningStatus.STANDBY_NO_HEADSET -> context.getString(R.string.notif_monitor_subtitle_standby)
            status == ListeningStatus.STANDBY_IN_CALL -> context.getString(R.string.notif_monitor_subtitle_in_call)
            status == ListeningStatus.STANDBY_QUIET_HOURS -> context.getString(R.string.notif_monitor_subtitle_quiet)
            status == ListeningStatus.STANDBY_SNOOZED -> context.getString(R.string.notif_monitor_subtitle_snoozed)
            status == ListeningStatus.ERROR -> context.getString(R.string.notif_monitor_subtitle_error)
            else -> context.getString(R.string.notif_monitor_subtitle_idle)
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_APP,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            context,
            REQ_STOP_SERVICE,
            Intent(context, SoundMonitorService::class.java).apply {
                action = SoundMonitorService.ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_MONITOR_ID)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppIntent)

        if (status == ListeningStatus.STANDBY_SNOOZED) {
            val resumeIntent = PendingIntent.getService(
                context,
                REQ_RESUME_SNOOZE,
                Intent(context, SoundMonitorService::class.java).apply {
                    action = SoundMonitorService.ACTION_RESUME_SNOOZE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                R.drawable.ic_stat_shield,
                context.getString(R.string.action_resume_snooze),
                resumeIntent
            )
        } else if (status == ListeningStatus.LISTENING && !isPassThroughActive) {
            val snoozeIntent = PendingIntent.getService(
                context,
                REQ_SNOOZE_30M,
                Intent(context, SoundMonitorService::class.java).apply {
                    action = SoundMonitorService.ACTION_SNOOZE
                    putExtra(
                        SoundMonitorService.EXTRA_SNOOZE_DURATION_MS,
                        SoundMonitorService.DEFAULT_SNOOZE_DURATION_MS
                    )
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                R.drawable.ic_stat_shield,
                context.getString(R.string.action_snooze_30m),
                snoozeIntent
            )
        }

        return builder
            .addAction(
                R.drawable.ic_stat_shield,
                context.getString(R.string.action_stop),
                stopIntent
            )
            .build()
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun updateMonitorNotification(
        status: ListeningStatus,
        micLabel: String,
        headsetLabel: String?,
        isPassThroughActive: Boolean = false
    ) {
        if (!canPostNotifications()) return
        runCatching {
            notificationManager.notify(
                MONITOR_NOTIFICATION_ID,
                buildMonitorNotification(status, micLabel, headsetLabel, isPassThroughActive)
            )
        }
    }

    fun showAlertNotification(event: AlertEvent) {
        if (!canPostNotifications()) return
        ensureChannels()

        val confidencePercent = (event.confidence * 100f).roundToInt()
        val categoryName = event.customSoundName?.takeIf { it.isNotBlank() }
            ?: context.getString(event.category.displayNameRes)
        val title = if (event.isTest) {
            context.getString(R.string.notif_alert_title_test, categoryName)
        } else {
            context.getString(R.string.notif_alert_title_real, categoryName)
        }
        val text = context.getString(R.string.notif_alert_body_format, event.matchedLabel, confidencePercent)

        val openAppIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_APP_ALERT,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = PendingIntent.getService(
            context,
            REQ_DISMISS_ALERT,
            Intent(context, SoundMonitorService::class.java).apply {
                action = SoundMonitorService.ACTION_DISMISS_ALERT
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERT_ID)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(8_000L)
            .setContentIntent(openAppIntent)
            .addAction(
                R.drawable.ic_stat_shield,
                context.getString(R.string.action_dismiss),
                dismissIntent
            )
            .build()

        runCatching {
            notificationManager.notify(ALERT_NOTIFICATION_ID, notification)
        }
    }

    fun cancelAlertNotification() {
        notificationManager.cancel(ALERT_NOTIFICATION_ID)
    }

    fun showHeadsetPromptNotification(headsetName: String) {
        if (!canPostNotifications()) return
        ensureChannels()

        val startIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_FROM_PROMPT,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_AUTO_START, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_PROMPT_ID)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(context.getString(R.string.notif_headset_prompt_title))
            .setContentText(context.getString(R.string.notif_headset_prompt_body, headsetName))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(45_000L)
            .setContentIntent(startIntent)
            .addAction(
                R.drawable.ic_stat_shield,
                context.getString(R.string.action_start_listening),
                startIntent
            )
            .build()

        runCatching {
            notificationManager.notify(PROMPT_NOTIFICATION_ID, notification)
        }
    }

    fun cancelHeadsetPromptNotification() {
        notificationManager.cancel(PROMPT_NOTIFICATION_ID)
    }

    companion object {
        const val CHANNEL_MONITOR_ID = "sound_guard_monitor_channel"
        const val CHANNEL_ALERT_ID = "sound_guard_alert_channel"
        const val CHANNEL_PROMPT_ID = "sound_guard_prompt_channel"
        const val MONITOR_NOTIFICATION_ID = 1001
        const val ALERT_NOTIFICATION_ID = 1002
        const val PROMPT_NOTIFICATION_ID = 1003

        private const val REQ_OPEN_APP = 10
        private const val REQ_STOP_SERVICE = 11
        private const val REQ_OPEN_APP_ALERT = 12
        private const val REQ_DISMISS_ALERT = 13
        private const val REQ_OPEN_FROM_PROMPT = 14
        private const val REQ_SNOOZE_30M = 15
        private const val REQ_RESUME_SNOOZE = 16
    }
}
