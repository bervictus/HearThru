package com.bervictus.hearthru.model

import androidx.annotation.StringRes
import com.bervictus.hearthru.R

enum class AlertUrgency(@StringRes val badgeLabelRes: Int) {
    CRITICAL(R.string.urgency_critical),
    ATTENTION(R.string.urgency_attention),
    INFO(R.string.urgency_info)
}

enum class SoundCategory(
    @StringRes val displayNameRes: Int,
    @StringRes val shortDescriptionRes: Int,
    @StringRes val ttsPhraseRes: Int,
    val urgency: AlertUrgency
) {
    CAR_HORN(
        displayNameRes = R.string.cat_car_horn_name,
        shortDescriptionRes = R.string.cat_car_horn_desc,
        ttsPhraseRes = R.string.cat_car_horn_tts,
        urgency = AlertUrgency.CRITICAL
    ),
    SIREN(
        displayNameRes = R.string.cat_siren_name,
        shortDescriptionRes = R.string.cat_siren_desc,
        ttsPhraseRes = R.string.cat_siren_tts,
        urgency = AlertUrgency.CRITICAL
    ),
    GLASS_BREAK(
        displayNameRes = R.string.cat_glass_break_name,
        shortDescriptionRes = R.string.cat_glass_break_desc,
        ttsPhraseRes = R.string.cat_glass_break_tts,
        urgency = AlertUrgency.CRITICAL
    ),
    HUMAN_CALLING(
        displayNameRes = R.string.cat_human_calling_name,
        shortDescriptionRes = R.string.cat_human_calling_desc,
        ttsPhraseRes = R.string.cat_human_calling_tts,
        urgency = AlertUrgency.ATTENTION
    ),
    BABY_CRY(
        displayNameRes = R.string.cat_baby_cry_name,
        shortDescriptionRes = R.string.cat_baby_cry_desc,
        ttsPhraseRes = R.string.cat_baby_cry_tts,
        urgency = AlertUrgency.ATTENTION
    ),
    DOG_BARK(
        displayNameRes = R.string.cat_dog_bark_name,
        shortDescriptionRes = R.string.cat_dog_bark_desc,
        ttsPhraseRes = R.string.cat_dog_bark_tts,
        urgency = AlertUrgency.ATTENTION
    ),
    DOORBELL(
        displayNameRes = R.string.cat_doorbell_name,
        shortDescriptionRes = R.string.cat_doorbell_desc,
        ttsPhraseRes = R.string.cat_doorbell_tts,
        urgency = AlertUrgency.INFO
    ),
    APPLIANCE_ALERT(
        displayNameRes = R.string.cat_appliance_alert_name,
        shortDescriptionRes = R.string.cat_appliance_alert_desc,
        ttsPhraseRes = R.string.cat_appliance_alert_tts,
        urgency = AlertUrgency.INFO
    )
}

enum class EnvironmentProfile(
    @StringRes val displayNameRes: Int,
    @StringRes val shortTagRes: Int,
    val categories: Set<SoundCategory>,
    val sensitivity: Float,
    val autoResumeMedia: Boolean
) {
    STREET(
        displayNameRes = R.string.profile_street_name,
        shortTagRes = R.string.profile_street_tag,
        categories = setOf(
            SoundCategory.CAR_HORN,
            SoundCategory.SIREN,
            SoundCategory.DOG_BARK,
            SoundCategory.GLASS_BREAK
        ),
        sensitivity = 0.38f,
        autoResumeMedia = true
    ),
    HOME(
        displayNameRes = R.string.profile_home_name,
        shortTagRes = R.string.profile_home_tag,
        categories = setOf(
            SoundCategory.DOORBELL,
            SoundCategory.HUMAN_CALLING,
            SoundCategory.BABY_CRY,
            SoundCategory.GLASS_BREAK,
            SoundCategory.APPLIANCE_ALERT
        ),
        sensitivity = 0.62f,
        autoResumeMedia = true
    ),
    OFFICE(
        displayNameRes = R.string.profile_office_name,
        shortTagRes = R.string.profile_office_tag,
        categories = setOf(
            SoundCategory.HUMAN_CALLING,
            SoundCategory.SIREN,
            SoundCategory.DOORBELL
        ),
        sensitivity = 0.55f,
        autoResumeMedia = false
    ),
    CUSTOM(
        displayNameRes = R.string.profile_custom_name,
        shortTagRes = R.string.profile_custom_tag,
        categories = emptySet(),
        sensitivity = 0.50f,
        autoResumeMedia = true
    )
}

enum class MediaAlertBehavior {
    PAUSE_RESUME,
    DUCK,
    PAUSE_MANUAL;

    fun next(): MediaAlertBehavior = when (this) {
        PAUSE_RESUME -> DUCK
        DUCK -> PAUSE_MANUAL
        PAUSE_MANUAL -> PAUSE_RESUME
    }
}

val EnvironmentProfile.defaultMediaBehavior: MediaAlertBehavior
    get() = if (autoResumeMedia) MediaAlertBehavior.PAUSE_RESUME else MediaAlertBehavior.PAUSE_MANUAL

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

enum class PassThroughGain(val multiplier: Float, val tag: String) {
    NATURAL(1.0f, "1.0x"),
    CLEAR(1.5f, "1.5x"),
    BOOST(2.0f, "2.0x")
}

enum class PassThroughMode {
    NATURAL,
    VOICE_FOCUS,
    WIND_GUARD
}

data class CustomSoundProfile(
    val id: String,
    val name: String,
    val urgency: AlertUrgency = AlertUrgency.ATTENTION,
    val fingerprint: List<Float>,
    val minRmsDb: Float = -35f,
    val matchThreshold: Float = 0.84f,
    val enabled: Boolean = true,
    val createdAtMs: Long = 0L
)

enum class CategorySensitivityBias(
    @StringRes val labelRes: Int,
    val thresholdDelta: Float,
    val speechDbDelta: Float
) {
    STRICT(R.string.bias_strict, +0.12f, +3f),
    NORMAL(R.string.bias_normal, 0f, 0f),
    SENSITIVE(R.string.bias_sensitive, -0.12f, -3f)
}

enum class ListeningStatus {
    IDLE,
    STANDBY_NO_HEADSET,
    STANDBY_IN_CALL,
    STANDBY_QUIET_HOURS,
    STANDBY_SNOOZED,
    LISTENING,
    ALERT_ACTIVE,
    ERROR
}

data class InputMicOption(
    val deviceId: Int?,
    val displayName: String,
    val deviceTypeLabel: String,
    val isBuiltIn: Boolean,
    val isBluetooth: Boolean,
    val isRecommended: Boolean
)

data class HeadsetState(
    val isConnected: Boolean = false,
    val deviceName: String? = null,
    val connectionType: String? = null
)

data class AlertEvent(
    val id: String,
    val category: SoundCategory,
    val matchedLabel: String,
    val confidence: Float,
    val timestampMs: Long,
    val isTest: Boolean = false,
    val isFalseAlarm: Boolean = false,
    val customSoundId: String? = null,
    val customSoundName: String? = null,
    val customUrgency: AlertUrgency? = null
) {
    val effectiveUrgency: AlertUrgency
        get() = customUrgency ?: category.urgency
}

data class LiveSoundScore(
    val label: String,
    val score: Float,
    val matchedCategory: SoundCategory? = null
)

data class AppSettings(
    val activeProfile: EnvironmentProfile = EnvironmentProfile.STREET,
    val enabledCategories: Set<SoundCategory> = EnvironmentProfile.STREET.categories,
    val sensitivity: Float = EnvironmentProfile.STREET.sensitivity,
    val selectedMicDeviceId: Int? = null,
    val headsetOnlyMode: Boolean = true,
    val mediaAlertBehavior: MediaAlertBehavior = MediaAlertBehavior.PAUSE_RESUME,
    val vibrationEnabled: Boolean = true,
    val flashAlertEnabled: Boolean = false,
    val ringtoneUri: String? = null,
    val ringtoneTitle: String? = null,
    val ttsEnabled: Boolean = false,
    val calibrationModeEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val autoPassThroughOnAlert: Boolean = true,
    val passThroughGain: PassThroughGain = PassThroughGain.CLEAR,
    val passThroughMode: PassThroughMode = PassThroughMode.NATURAL,
    val falseAlarmFilterEnabled: Boolean = true,
    val customSounds: List<CustomSoundProfile> = emptyList(),
    val onboardingCompleted: Boolean = false,
    val categoryBiases: Map<SoundCategory, CategorySensitivityBias> = emptyMap(),
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartMinutes: Int = 23 * 60,
    val quietHoursEndMinutes: Int = 7 * 60,
    val headsetPromptEnabled: Boolean = true
) {
    val autoResumeMedia: Boolean
        get() = mediaAlertBehavior != MediaAlertBehavior.PAUSE_MANUAL
}

data class MonitorRuntimeState(
    val status: ListeningStatus = ListeningStatus.IDLE,
    val audioLevelDb: Float = -60f,
    val normalizedLevel: Float = 0f,
    val activeAlert: AlertEvent? = null,
    val errorMessage: String? = null,
    val liveTopScores: List<LiveSoundScore> = emptyList(),
    val isPassThroughActive: Boolean = false,
    val isManualPassThrough: Boolean = false,
    val passThroughEndElapsedMs: Long = 0L,
    val snoozeEndElapsedMs: Long = 0L
) {
    val isMonitoringActive: Boolean
        get() = status == ListeningStatus.LISTENING ||
            status == ListeningStatus.STANDBY_NO_HEADSET ||
            status == ListeningStatus.STANDBY_IN_CALL ||
            status == ListeningStatus.STANDBY_QUIET_HOURS ||
            status == ListeningStatus.STANDBY_SNOOZED ||
            status == ListeningStatus.ALERT_ACTIVE
}
