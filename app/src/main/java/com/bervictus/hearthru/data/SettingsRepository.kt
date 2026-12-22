package com.bervictus.hearthru.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bervictus.hearthru.ml.AcousticFingerprintExtractor
import com.bervictus.hearthru.model.AlertEvent
import com.bervictus.hearthru.model.AlertUrgency
import com.bervictus.hearthru.model.AppSettings
import com.bervictus.hearthru.model.CategorySensitivityBias
import com.bervictus.hearthru.model.CustomSoundProfile
import com.bervictus.hearthru.model.EnvironmentProfile
import com.bervictus.hearthru.model.MediaAlertBehavior
import com.bervictus.hearthru.model.PassThroughGain
import com.bervictus.hearthru.model.PassThroughMode
import com.bervictus.hearthru.model.SoundCategory
import com.bervictus.hearthru.model.ThemeMode
import com.bervictus.hearthru.model.defaultMediaBehavior
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sound_guard_prefs"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_PROFILE = stringPreferencesKey("active_profile")
        val ENABLED_CATEGORIES = stringSetPreferencesKey("enabled_categories")
        val SENSITIVITY = floatPreferencesKey("sensitivity")
        val SELECTED_MIC_ID = intPreferencesKey("selected_mic_id")
        val HEADSET_ONLY_MODE = booleanPreferencesKey("headset_only_mode")
        val AUTO_RESUME_MEDIA = booleanPreferencesKey("auto_resume_media")
        val MEDIA_ALERT_BEHAVIOR = stringPreferencesKey("media_alert_behavior")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val FLASH_ALERT_ENABLED = booleanPreferencesKey("flash_alert_enabled")
        val RINGTONE_URI = stringPreferencesKey("ringtone_uri")
        val RINGTONE_TITLE = stringPreferencesKey("ringtone_title")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val CALIBRATION_MODE = booleanPreferencesKey("calibration_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val AUTO_PASS_THROUGH = booleanPreferencesKey("auto_pass_through")
        val PASS_THROUGH_GAIN = stringPreferencesKey("pass_through_gain")
        val PASS_THROUGH_MODE = stringPreferencesKey("pass_through_mode")
        val FALSE_ALARM_FILTER_ENABLED = booleanPreferencesKey("false_alarm_filter_enabled")
        val CUSTOM_SOUNDS_JSON = stringPreferencesKey("custom_sounds_json")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val CATEGORY_BIASES_JSON = stringPreferencesKey("category_biases_json")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_HOURS_START_MIN = intPreferencesKey("quiet_hours_start_min")
        val QUIET_HOURS_END_MIN = intPreferencesKey("quiet_hours_end_min")
        val HEADSET_PROMPT_ENABLED = booleanPreferencesKey("headset_prompt_enabled")
        val ALERT_HISTORY_JSON = stringPreferencesKey("alert_history_json")
    }

    private val safeData: Flow<Preferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }

    val settingsFlow: Flow<AppSettings> = safeData.map { prefs ->
        val rawCategories = prefs[Keys.ENABLED_CATEGORIES]
        val enabledCategories = if (rawCategories == null) {
            EnvironmentProfile.STREET.categories
        } else {
            rawCategories.mapNotNull { name ->
                runCatching { SoundCategory.valueOf(name) }.getOrNull()
            }.toSet()
        }

        val activeProfile = prefs[Keys.ACTIVE_PROFILE]?.let { raw ->
            runCatching { EnvironmentProfile.valueOf(raw) }.getOrNull()
        } ?: if (rawCategories == null) {
            EnvironmentProfile.STREET
        } else {
            EnvironmentProfile.CUSTOM
        }

        AppSettings(
            activeProfile = activeProfile,
            enabledCategories = enabledCategories,
            sensitivity = (prefs[Keys.SENSITIVITY] ?: EnvironmentProfile.STREET.sensitivity).coerceIn(0f, 1f),
            selectedMicDeviceId = prefs[Keys.SELECTED_MIC_ID],
            headsetOnlyMode = prefs[Keys.HEADSET_ONLY_MODE] ?: true,
            mediaAlertBehavior = prefs[Keys.MEDIA_ALERT_BEHAVIOR]?.let { raw ->
                runCatching { MediaAlertBehavior.valueOf(raw) }.getOrNull()
            } ?: when (prefs[Keys.AUTO_RESUME_MEDIA]) {
                false -> MediaAlertBehavior.PAUSE_MANUAL
                else -> MediaAlertBehavior.PAUSE_RESUME
            },
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            flashAlertEnabled = prefs[Keys.FLASH_ALERT_ENABLED] ?: false,
            ringtoneUri = prefs[Keys.RINGTONE_URI],
            ringtoneTitle = prefs[Keys.RINGTONE_TITLE],
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: false,
            calibrationModeEnabled = prefs[Keys.CALIBRATION_MODE] ?: false,
            themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
                runCatching { ThemeMode.valueOf(raw) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            autoPassThroughOnAlert = prefs[Keys.AUTO_PASS_THROUGH] ?: true,
            passThroughGain = prefs[Keys.PASS_THROUGH_GAIN]?.let { raw ->
                runCatching { PassThroughGain.valueOf(raw) }.getOrNull()
            } ?: PassThroughGain.CLEAR,
            passThroughMode = prefs[Keys.PASS_THROUGH_MODE]?.let { raw ->
                runCatching { PassThroughMode.valueOf(raw) }.getOrNull()
            } ?: PassThroughMode.NATURAL,
            falseAlarmFilterEnabled = prefs[Keys.FALSE_ALARM_FILTER_ENABLED] ?: true,
            customSounds = decodeCustomSounds(prefs[Keys.CUSTOM_SOUNDS_JSON]),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            categoryBiases = decodeCategoryBiases(prefs[Keys.CATEGORY_BIASES_JSON]),
            quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
            quietHoursStartMinutes = (prefs[Keys.QUIET_HOURS_START_MIN] ?: (23 * 60)).coerceIn(0, 1439),
            quietHoursEndMinutes = (prefs[Keys.QUIET_HOURS_END_MIN] ?: (7 * 60)).coerceIn(0, 1439),
            headsetPromptEnabled = prefs[Keys.HEADSET_PROMPT_ENABLED] ?: true
        )
    }

    val historyFlow: Flow<List<AlertEvent>> = safeData.map { prefs ->
        decodeHistory(prefs[Keys.ALERT_HISTORY_JSON])
    }

    suspend fun applyProfile(profile: EnvironmentProfile) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROFILE] = profile.name
            if (profile != EnvironmentProfile.CUSTOM) {
                prefs[Keys.ENABLED_CATEGORIES] = profile.categories.map { it.name }.toSet()
                prefs[Keys.SENSITIVITY] = profile.sensitivity.coerceIn(0f, 1f)
                prefs[Keys.AUTO_RESUME_MEDIA] = profile.autoResumeMedia
                prefs[Keys.MEDIA_ALERT_BEHAVIOR] = profile.defaultMediaBehavior.name
            }
        }
    }

    suspend fun toggleCategory(category: SoundCategory) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.ENABLED_CATEGORIES]
                ?.toMutableSet()
                ?: EnvironmentProfile.STREET.categories.map { it.name }.toMutableSet()
            if (current.contains(category.name)) {
                current.remove(category.name)
            } else {
                current.add(category.name)
            }
            prefs[Keys.ENABLED_CATEGORIES] = current
            prefs[Keys.ACTIVE_PROFILE] = EnvironmentProfile.CUSTOM.name
        }
    }

    suspend fun setSensitivity(value: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SENSITIVITY] = value.coerceIn(0f, 1f)
            prefs[Keys.ACTIVE_PROFILE] = EnvironmentProfile.CUSTOM.name
        }
    }

    suspend fun setSelectedMicDeviceId(deviceId: Int?) {
        context.dataStore.edit { prefs ->
            if (deviceId == null) {
                prefs.remove(Keys.SELECTED_MIC_ID)
            } else {
                prefs[Keys.SELECTED_MIC_ID] = deviceId
            }
        }
    }

    suspend fun setHeadsetOnlyMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HEADSET_ONLY_MODE] = enabled
        }
    }

    suspend fun setAutoResumeMedia(enabled: Boolean) {
        setMediaAlertBehavior(
            if (enabled) MediaAlertBehavior.PAUSE_RESUME else MediaAlertBehavior.PAUSE_MANUAL
        )
    }

    suspend fun setMediaAlertBehavior(behavior: MediaAlertBehavior) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MEDIA_ALERT_BEHAVIOR] = behavior.name
            prefs[Keys.AUTO_RESUME_MEDIA] = behavior != MediaAlertBehavior.PAUSE_MANUAL
            prefs[Keys.ACTIVE_PROFILE] = EnvironmentProfile.CUSTOM.name
        }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VIBRATION_ENABLED] = enabled
        }
    }

    suspend fun setFlashAlertEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FLASH_ALERT_ENABLED] = enabled
        }
    }

    suspend fun setRingtone(uri: String?, title: String?) {
        context.dataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(Keys.RINGTONE_URI)
                prefs.remove(Keys.RINGTONE_TITLE)
            } else {
                prefs[Keys.RINGTONE_URI] = uri
                if (title.isNullOrBlank()) {
                    prefs.remove(Keys.RINGTONE_TITLE)
                } else {
                    prefs[Keys.RINGTONE_TITLE] = title
                }
            }
        }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TTS_ENABLED] = enabled
        }
    }

    suspend fun setCalibrationMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CALIBRATION_MODE] = enabled
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setAutoPassThrough(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_PASS_THROUGH] = enabled
        }
    }

    suspend fun setPassThroughGain(gain: PassThroughGain) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PASS_THROUGH_GAIN] = gain.name
        }
    }

    suspend fun setPassThroughMode(mode: PassThroughMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PASS_THROUGH_MODE] = mode.name
        }
    }

    suspend fun setFalseAlarmFilterEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FALSE_ALARM_FILTER_ENABLED] = enabled
        }
    }

    suspend fun addCustomSound(profile: CustomSoundProfile) {
        context.dataStore.edit { prefs ->
            val current = decodeCustomSounds(prefs[Keys.CUSTOM_SOUNDS_JSON]).toMutableList()
            current.removeAll { it.id == profile.id }
            current.add(0, profile)
            prefs[Keys.CUSTOM_SOUNDS_JSON] = encodeCustomSounds(current.take(MAX_CUSTOM_SOUNDS))
        }
    }

    suspend fun toggleCustomSound(id: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val updated = decodeCustomSounds(prefs[Keys.CUSTOM_SOUNDS_JSON]).map { sound ->
                if (sound.id == id) sound.copy(enabled = enabled) else sound
            }
            if (updated.isEmpty()) {
                prefs.remove(Keys.CUSTOM_SOUNDS_JSON)
            } else {
                prefs[Keys.CUSTOM_SOUNDS_JSON] = encodeCustomSounds(updated)
            }
        }
    }

    suspend fun deleteCustomSound(id: String) {
        context.dataStore.edit { prefs ->
            val updated = decodeCustomSounds(prefs[Keys.CUSTOM_SOUNDS_JSON]).filterNot { it.id == id }
            if (updated.isEmpty()) {
                prefs.remove(Keys.CUSTOM_SOUNDS_JSON)
            } else {
                prefs[Keys.CUSTOM_SOUNDS_JSON] = encodeCustomSounds(updated)
            }
        }
    }

    suspend fun markAlertFalseAlarm(alertId: String) {
        context.dataStore.edit { prefs ->
            val history = decodeHistory(prefs[Keys.ALERT_HISTORY_JSON])
            val target = history.firstOrNull { it.id == alertId } ?: return@edit
            if (target.isFalseAlarm || target.isTest) return@edit

            val updatedHistory = history.map { item ->
                if (item.id == alertId) item.copy(isFalseAlarm = true) else item
            }
            prefs[Keys.ALERT_HISTORY_JSON] = encodeHistory(updatedHistory)

            val customId = target.customSoundId
            if (!customId.isNullOrBlank()) {
                val updatedSounds = decodeCustomSounds(prefs[Keys.CUSTOM_SOUNDS_JSON]).map { sound ->
                    if (sound.id == customId) {
                        sound.copy(matchThreshold = (sound.matchThreshold + 0.04f).coerceIn(0.70f, 0.94f))
                    } else {
                        sound
                    }
                }
                if (updatedSounds.isNotEmpty()) {
                    prefs[Keys.CUSTOM_SOUNDS_JSON] = encodeCustomSounds(updatedSounds)
                }
            } else {
                val biases = decodeCategoryBiases(prefs[Keys.CATEGORY_BIASES_JSON]).toMutableMap()
                val nextBias = when (biases[target.category] ?: CategorySensitivityBias.NORMAL) {
                    CategorySensitivityBias.SENSITIVE -> CategorySensitivityBias.NORMAL
                    CategorySensitivityBias.NORMAL -> CategorySensitivityBias.STRICT
                    CategorySensitivityBias.STRICT -> CategorySensitivityBias.STRICT
                }
                if (nextBias == CategorySensitivityBias.NORMAL) {
                    biases.remove(target.category)
                } else {
                    biases[target.category] = nextBias
                }
                if (biases.isEmpty()) {
                    prefs.remove(Keys.CATEGORY_BIASES_JSON)
                } else {
                    prefs[Keys.CATEGORY_BIASES_JSON] = encodeCategoryBiases(biases)
                }
            }
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setCategoryBias(category: SoundCategory, bias: CategorySensitivityBias) {
        context.dataStore.edit { prefs ->
            val current = decodeCategoryBiases(prefs[Keys.CATEGORY_BIASES_JSON]).toMutableMap()
            if (bias == CategorySensitivityBias.NORMAL) {
                current.remove(category)
            } else {
                current[category] = bias
            }
            if (current.isEmpty()) {
                prefs.remove(Keys.CATEGORY_BIASES_JSON)
            } else {
                prefs[Keys.CATEGORY_BIASES_JSON] = encodeCategoryBiases(current)
            }
        }
    }

    suspend fun resetCategoryBiases() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.CATEGORY_BIASES_JSON)
        }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUIET_HOURS_ENABLED] = enabled
        }
    }

    suspend fun setQuietHoursRange(startMinutes: Int, endMinutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUIET_HOURS_START_MIN] = startMinutes.coerceIn(0, 1439)
            prefs[Keys.QUIET_HOURS_END_MIN] = endMinutes.coerceIn(0, 1439)
        }
    }

    suspend fun setHeadsetPromptEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HEADSET_PROMPT_ENABLED] = enabled
        }
    }

    suspend fun deleteAlert(alertId: String) {
        context.dataStore.edit { prefs ->
            val current = decodeHistory(prefs[Keys.ALERT_HISTORY_JSON]).filterNot { it.id == alertId }
            if (current.isEmpty()) {
                prefs.remove(Keys.ALERT_HISTORY_JSON)
            } else {
                prefs[Keys.ALERT_HISTORY_JSON] = encodeHistory(current)
            }
        }
    }

    suspend fun recordAlert(event: AlertEvent) {
        context.dataStore.edit { prefs ->
            val current = decodeHistory(prefs[Keys.ALERT_HISTORY_JSON]).toMutableList()
            current.add(0, event)
            val trimmed = current.take(MAX_HISTORY_ITEMS)
            prefs[Keys.ALERT_HISTORY_JSON] = encodeHistory(trimmed)
        }
    }

    suspend fun clearHistory() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.ALERT_HISTORY_JSON)
        }
    }

    private fun encodeHistory(items: List<AlertEvent>): String {
        val array = JSONArray()
        for (item in items) {
            val obj = JSONObject()
                .put("id", item.id)
                .put("category", item.category.name)
                .put("matchedLabel", item.matchedLabel)
                .put("confidence", item.confidence.toDouble())
                .put("timestampMs", item.timestampMs)
                .put("isTest", item.isTest)
                .put("isFalseAlarm", item.isFalseAlarm)
            if (!item.customSoundId.isNullOrBlank()) {
                obj.put("customSoundId", item.customSoundId)
            }
            if (!item.customSoundName.isNullOrBlank()) {
                obj.put("customSoundName", item.customSoundName)
            }
            if (item.customUrgency != null) {
                obj.put("customUrgency", item.customUrgency.name)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeHistory(raw: String?): List<AlertEvent> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val categoryName = obj.optString("category")
                    val category = runCatching { SoundCategory.valueOf(categoryName) }.getOrNull()
                        ?: continue
                    val timestampMs = obj.optLong("timestampMs", 0L).coerceAtLeast(0L)
                    val rawId = obj.optString("id").trim()
                    val safeId = rawId.ifEmpty { "legacy_${category.name}_${timestampMs}_$i" }
                    val rawConfidence = obj.optDouble("confidence", 0.0)
                    val safeConfidence = if (rawConfidence.isFinite()) {
                        rawConfidence.toFloat().coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val customId = obj.optString("customSoundId").takeIf { it.isNotBlank() }
                    val customName = obj.optString("customSoundName").takeIf { it.isNotBlank() }
                    val customUrgency = obj.optString("customUrgency")
                        .takeIf { it.isNotBlank() }
                        ?.let { runCatching { AlertUrgency.valueOf(it) }.getOrNull() }
                    add(
                        AlertEvent(
                            id = safeId,
                            category = category,
                            matchedLabel = obj.optString("matchedLabel"),
                            confidence = safeConfidence,
                            timestampMs = timestampMs,
                            isTest = obj.optBoolean("isTest", false),
                            isFalseAlarm = obj.optBoolean("isFalseAlarm", false),
                            customSoundId = customId,
                            customSoundName = customName,
                            customUrgency = customUrgency
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeCustomSounds(items: List<CustomSoundProfile>): String {
        val array = JSONArray()
        for (item in items) {
            val fpArray = JSONArray()
            item.fingerprint.forEach { v ->
                fpArray.put(if (v.isFinite()) v.toDouble() else 0.0)
            }
            val obj = JSONObject()
                .put("id", item.id)
                .put("name", item.name.take(40))
                .put("urgency", item.urgency.name)
                .put("fingerprint", fpArray)
                .put("minRmsDb", item.minRmsDb.toDouble())
                .put("matchThreshold", item.matchThreshold.toDouble())
                .put("enabled", item.enabled)
                .put("createdAtMs", item.createdAtMs)
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeCustomSounds(raw: String?): List<CustomSoundProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until minOf(array.length(), MAX_CUSTOM_SOUNDS)) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    val fpJson = obj.optJSONArray("fingerprint") ?: continue
                    if (fpJson.length() != AcousticFingerprintExtractor.NUM_BANDS) continue
                    val fp = List(fpJson.length()) { idx ->
                        val v = fpJson.optDouble(idx, Double.NaN)
                        if (v.isFinite()) v.toFloat() else return@buildList
                    }
                    val urgency = runCatching {
                        AlertUrgency.valueOf(obj.optString("urgency"))
                    }.getOrDefault(AlertUrgency.ATTENTION)
                    val rawMinRms = obj.optDouble("minRmsDb", -35.0)
                    val minRmsDb = if (rawMinRms.isFinite()) rawMinRms.toFloat().coerceIn(-50f, -10f) else -35f
                    val rawThreshold = obj.optDouble("matchThreshold", 0.84)
                    val threshold = if (rawThreshold.isFinite()) rawThreshold.toFloat().coerceIn(0.70f, 0.94f) else 0.84f
                    add(
                        CustomSoundProfile(
                            id = id,
                            name = name.take(40),
                            urgency = urgency,
                            fingerprint = fp,
                            minRmsDb = minRmsDb,
                            matchThreshold = threshold,
                            enabled = obj.optBoolean("enabled", true),
                            createdAtMs = obj.optLong("createdAtMs", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeCategoryBiases(biases: Map<SoundCategory, CategorySensitivityBias>): String {
        val obj = JSONObject()
        biases.forEach { (category, bias) ->
            if (bias != CategorySensitivityBias.NORMAL) {
                obj.put(category.name, bias.name)
            }
        }
        return obj.toString()
    }

    private fun decodeCategoryBiases(raw: String?): Map<SoundCategory, CategorySensitivityBias> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val categoryName = keys.next()
                    val category = runCatching { SoundCategory.valueOf(categoryName) }.getOrNull()
                        ?: continue
                    val biasName = obj.optString(categoryName)
                    val bias = runCatching { CategorySensitivityBias.valueOf(biasName) }.getOrNull()
                        ?: continue
                    if (bias != CategorySensitivityBias.NORMAL) {
                        put(category, bias)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    companion object {
        private const val MAX_HISTORY_ITEMS = 50
        const val MAX_CUSTOM_SOUNDS = 8
    }
}
