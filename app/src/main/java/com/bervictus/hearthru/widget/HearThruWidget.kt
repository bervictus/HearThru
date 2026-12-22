package com.bervictus.hearthru.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.bervictus.hearthru.MainActivity
import com.bervictus.hearthru.R
import com.bervictus.hearthru.SoundGuardApplication
import com.bervictus.hearthru.model.AppSettings
import com.bervictus.hearthru.model.EnvironmentProfile
import com.bervictus.hearthru.model.HeadsetState
import com.bervictus.hearthru.model.ListeningStatus
import com.bervictus.hearthru.model.MonitorRuntimeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class HearThruWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, WIDE_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContainer = (context.applicationContext as SoundGuardApplication).container
        val settings = appContainer.settingsRepository.settingsFlow.first()
        val runtime = appContainer.monitorStateHolder.state.value
        val headset = appContainer.audioDeviceMonitor.headsetState.value
        val palette = resolveWidgetPalette(context, settings.themeMode, settings.useDynamicColor)

        provideContent {
            GlanceTheme {
                WidgetRoot(
                    context = context,
                    size = LocalSize.current,
                    settings = settings,
                    runtime = runtime,
                    headset = headset,
                    palette = palette
                )
            }
        }
    }

    companion object {
        private val COMPACT_SIZE = DpSize(140.dp, 110.dp)
        private val WIDE_SIZE = DpSize(250.dp, 110.dp)

        private val updateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun requestWidgetUpdate(context: Context) {
            val appContext = context.applicationContext
            updateScope.launch {
                runCatching {
                    HearThruWidget().updateAll(appContext)
                }
            }
        }
    }
}

@Composable
private fun WidgetRoot(
    context: Context,
    size: DpSize,
    settings: AppSettings,
    runtime: MonitorRuntimeState,
    headset: HeadsetState,
    palette: WidgetPalette
) {
    val isWide = size.width >= 230.dp
    val isMonitoringActive = runtime.isMonitoringActive
    val manualPtActive = runtime.isPassThroughActive && runtime.isManualPassThrough

    val outerBorder = when {
        runtime.status == ListeningStatus.ALERT_ACTIVE || runtime.status == ListeningStatus.ERROR -> palette.error
        isMonitoringActive || manualPtActive -> palette.accentBorder
        else -> palette.border
    }

    val ledColor = when {
        runtime.status == ListeningStatus.ALERT_ACTIVE || runtime.status == ListeningStatus.ERROR -> palette.error
        runtime.status == ListeningStatus.LISTENING || runtime.isPassThroughActive -> palette.primary
        runtime.status == ListeningStatus.STANDBY_NO_HEADSET ||
            runtime.status == ListeningStatus.STANDBY_IN_CALL ||
            runtime.status == ListeningStatus.STANDBY_QUIET_HOURS ||
            runtime.status == ListeningStatus.STANDBY_SNOOZED -> palette.tertiary
        else -> palette.onSurfaceMuted
    }

    val statusText = when {
        manualPtActive -> context.getString(R.string.pass_through_btn_active, settings.passThroughGain.tag)
        runtime.status == ListeningStatus.ALERT_ACTIVE -> context.getString(R.string.status_alert)
        runtime.status == ListeningStatus.LISTENING -> context.getString(R.string.status_live)
        runtime.status == ListeningStatus.STANDBY_NO_HEADSET ||
            runtime.status == ListeningStatus.STANDBY_IN_CALL ||
            runtime.status == ListeningStatus.STANDBY_QUIET_HOURS ||
            runtime.status == ListeningStatus.STANDBY_SNOOZED -> context.getString(R.string.status_standby)
        runtime.status == ListeningStatus.ERROR -> context.getString(R.string.status_error)
        else -> context.getString(R.string.status_idle)
    }

    val statusTextColor = when {
        runtime.status == ListeningStatus.ALERT_ACTIVE || runtime.status == ListeningStatus.ERROR -> palette.error
        runtime.status == ListeningStatus.LISTENING || runtime.isPassThroughActive -> palette.primary
        runtime.status == ListeningStatus.STANDBY_NO_HEADSET ||
            runtime.status == ListeningStatus.STANDBY_IN_CALL ||
            runtime.status == ListeningStatus.STANDBY_QUIET_HOURS ||
            runtime.status == ListeningStatus.STANDBY_SNOOZED -> palette.tertiary
        else -> palette.onSurfaceMuted
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(outerBorder)
            .cornerRadius(18.dp)
            .padding(1.dp)
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(palette.cardBg)
                .cornerRadius(17.dp)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Header row — tapping opens the main app
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(7.dp)
                        .background(ledColor)
                        .cornerRadius(4.dp)
                ) {}
                Spacer(GlanceModifier.width(7.dp))
                Text(
                    text = context.getString(R.string.tab_radar_title),
                    style = TextStyle(
                        color = palette.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    ),
                    maxLines = 1
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = statusText,
                    style = TextStyle(
                        color = statusTextColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace
                    ),
                    maxLines = 1
                )
            }

            Spacer(GlanceModifier.height(10.dp))

            // Primary controls row: Listen + Hear Around
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val listenBorder = if (isMonitoringActive) palette.primary else palette.border
                val listenBg = if (isMonitoringActive) palette.primary else palette.surfaceLow
                val listenFg = if (isMonitoringActive) palette.onPrimary else palette.onSurface
                val listenLabel = if (isWide) {
                    val stateTag = if (isMonitoringActive) {
                        context.getString(R.string.widget_status_on)
                    } else {
                        context.getString(R.string.widget_status_off)
                    }
                    "${context.getString(R.string.widget_btn_listen)} • $stateTag"
                } else {
                    context.getString(R.string.widget_btn_listen)
                }

                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .background(listenBorder)
                        .cornerRadius(12.dp)
                        .padding(1.dp)
                        .clickable(actionRunCallback<ToggleMonitoringAction>())
                ) {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .background(listenBg)
                            .cornerRadius(11.dp)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            provider = ImageProvider(
                                if (isMonitoringActive) R.drawable.ic_widget_graphic_eq
                                else R.drawable.ic_widget_power
                            ),
                            contentDescription = listenLabel,
                            colorFilter = ColorFilter.tint(listenFg),
                            modifier = GlanceModifier.size(16.dp)
                        )
                        Spacer(GlanceModifier.width(6.dp))
                        Text(
                            text = listenLabel,
                            style = TextStyle(
                                color = listenFg,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            ),
                            maxLines = 1
                        )
                    }
                }

                Spacer(GlanceModifier.width(8.dp))

                val hearEnabledLook = manualPtActive || headset.isConnected
                val hearBorder = if (manualPtActive) palette.primary else palette.border
                val hearBg = if (manualPtActive) palette.primary else palette.surfaceLow
                val hearFg = when {
                    manualPtActive -> palette.onPrimary
                    hearEnabledLook -> palette.onSurface
                    else -> palette.onSurfaceMuted
                }
                val hearLabel = when {
                    isWide && manualPtActive -> "${context.getString(R.string.pass_through_btn_title)} • ${settings.passThroughGain.tag}"
                    isWide -> context.getString(R.string.pass_through_btn_title)
                    else -> context.getString(R.string.widget_btn_hear)
                }

                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .background(hearBorder)
                        .cornerRadius(12.dp)
                        .padding(1.dp)
                        .clickable(actionRunCallback<TogglePassThroughAction>())
                ) {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .background(hearBg)
                            .cornerRadius(11.dp)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_hearing),
                            contentDescription = hearLabel,
                            colorFilter = ColorFilter.tint(hearFg),
                            modifier = GlanceModifier.size(16.dp)
                        )
                        Spacer(GlanceModifier.width(6.dp))
                        Text(
                            text = hearLabel,
                            style = TextStyle(
                                color = hearFg,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            // Wide mode (4x2): quick profile selector row
            if (isWide) {
                Spacer(GlanceModifier.height(8.dp))
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(30.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val profiles = listOf(
                        EnvironmentProfile.STREET,
                        EnvironmentProfile.HOME,
                        EnvironmentProfile.OFFICE
                    )
                    profiles.forEachIndexed { index, profile ->
                        val selected = settings.activeProfile == profile
                        val pillBorder = if (selected) palette.accentBorder else palette.border
                        val pillBg = if (selected) palette.surfaceHigh else palette.surfaceLow
                        val pillFg = if (selected) palette.primary else palette.onSurfaceMuted

                        Box(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .fillMaxHeight()
                                .background(pillBorder)
                                .cornerRadius(8.dp)
                                .padding(1.dp)
                                .clickable(
                                    actionRunCallback<SelectProfileAction>(
                                        actionParametersOf(SelectProfileAction.KEY_PROFILE to profile.name)
                                    )
                                )
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .fillMaxSize()
                                    .background(pillBg)
                                    .cornerRadius(7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = context.getString(profile.shortTagRes),
                                    style = TextStyle(
                                        color = pillFg,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    maxLines = 1
                                )
                            }
                        }

                        if (index < profiles.lastIndex) {
                            Spacer(GlanceModifier.width(6.dp))
                        }
                    }
                }
            }
        }
    }
}
