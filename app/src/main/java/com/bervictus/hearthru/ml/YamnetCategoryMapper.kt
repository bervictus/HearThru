package com.bervictus.hearthru.ml

import com.bervictus.hearthru.model.CategorySensitivityBias
import com.bervictus.hearthru.model.SoundCategory
import kotlin.math.max

class YamnetCategoryMapper {

    data class MatchResult(
        val category: SoundCategory,
        val matchedLabel: String,
        val confidence: Float
    )

    fun sensitivityToConfidenceThreshold(sensitivity: Float): Float {
        val clamped = sensitivity.coerceIn(0f, 1f)
        // Low sensitivity (0.0) -> 0.80, balanced (0.5) -> 0.525, high (1.0) -> 0.25
        return (0.80f - clamped * 0.55f).coerceIn(0.25f, 0.80f)
    }

    fun speechRmsThresholdDb(sensitivity: Float): Float {
        val clamped = sensitivity.coerceIn(0f, 1f)
        // Low sensitivity (0.0) -> -12 dBFS (very loud), high (1.0) -> -24 dBFS (moderately loud/close)
        return (-12f - clamped * 12f).coerceIn(-24f, -12f)
    }

    fun effectiveConfidenceThreshold(
        sensitivity: Float,
        category: SoundCategory,
        categoryBiases: Map<SoundCategory, CategorySensitivityBias> = emptyMap()
    ): Float {
        val delta = categoryBiases[category]?.thresholdDelta ?: 0f
        return (sensitivityToConfidenceThreshold(sensitivity) + delta).coerceIn(0.20f, 0.90f)
    }

    fun effectiveSpeechRmsThresholdDb(
        sensitivity: Float,
        categoryBiases: Map<SoundCategory, CategorySensitivityBias> = emptyMap()
    ): Float {
        val delta = categoryBiases[SoundCategory.HUMAN_CALLING]?.speechDbDelta ?: 0f
        return (speechRmsThresholdDb(sensitivity) + delta).coerceIn(-28f, -8f)
    }

    fun categoryForLabel(rawLabel: String): SoundCategory? {
        val label = rawLabel.trim()
        return when {
            label in CAR_HORN_LABELS -> SoundCategory.CAR_HORN
            label in SIREN_LABELS -> SoundCategory.SIREN
            label in GLASS_BREAK_LABELS -> SoundCategory.GLASS_BREAK
            label in CALLING_LABELS || label == SPEECH_LABEL -> SoundCategory.HUMAN_CALLING
            label in BABY_CRY_LABELS -> SoundCategory.BABY_CRY
            label in DOG_BARK_LABELS -> SoundCategory.DOG_BARK
            label in DOORBELL_LABELS -> SoundCategory.DOORBELL
            label in APPLIANCE_ALERT_LABELS -> SoundCategory.APPLIANCE_ALERT
            else -> null
        }
    }

    fun match(
        labels: List<Pair<String, Float>>,
        rmsDb: Float,
        enabledCategories: Set<SoundCategory>,
        sensitivity: Float,
        categoryBiases: Map<SoundCategory, CategorySensitivityBias> = emptyMap()
    ): MatchResult? {
        if (enabledCategories.isEmpty() || labels.isEmpty()) return null

        val speechMinDb = effectiveSpeechRmsThresholdDb(sensitivity, categoryBiases)
        val humanThreshold = effectiveConfidenceThreshold(sensitivity, SoundCategory.HUMAN_CALLING, categoryBiases)
        val speechMinConfidence = max(humanThreshold, SPEECH_MIN_CONFIDENCE_FLOOR)

        var best: MatchResult? = null

        for ((rawLabel, score) in labels) {
            val label = rawLabel.trim()
            if (label.isEmpty()) continue

            val candidate: MatchResult? = when {
                SoundCategory.CAR_HORN in enabledCategories &&
                    label in CAR_HORN_LABELS &&
                    score >= effectiveConfidenceThreshold(sensitivity, SoundCategory.CAR_HORN, categoryBiases) ->
                    MatchResult(SoundCategory.CAR_HORN, label, score)

                SoundCategory.SIREN in enabledCategories &&
                    label in SIREN_LABELS &&
                    score >= effectiveConfidenceThreshold(sensitivity, SoundCategory.SIREN, categoryBiases) ->
                    MatchResult(SoundCategory.SIREN, label, score)

                SoundCategory.GLASS_BREAK in enabledCategories &&
                    label in GLASS_BREAK_LABELS &&
                    score >= effectiveConfidenceThreshold(sensitivity, SoundCategory.GLASS_BREAK, categoryBiases) ->
                    MatchResult(SoundCategory.GLASS_BREAK, label, score)

                SoundCategory.HUMAN_CALLING in enabledCategories &&
                    label in CALLING_LABELS &&
                    score >= humanThreshold ->
                    MatchResult(SoundCategory.HUMAN_CALLING, label, score)

                SoundCategory.HUMAN_CALLING in enabledCategories &&
                    label == SPEECH_LABEL &&
                    score >= speechMinConfidence &&
                    rmsDb >= speechMinDb ->
                    MatchResult(SoundCategory.HUMAN_CALLING, SPEECH_LABEL, score)

                SoundCategory.BABY_CRY in enabledCategories &&
                    label in BABY_CRY_LABELS &&
                    score >= effectiveConfidenceThreshold(sensitivity, SoundCategory.BABY_CRY, categoryBiases) ->
                    MatchResult(SoundCategory.BABY_CRY, label, score)

                SoundCategory.DOG_BARK in enabledCategories &&
                    label in DOG_BARK_LABELS &&
                    score >= effectiveConfidenceThreshold(sensitivity, SoundCategory.DOG_BARK, categoryBiases) ->
                    MatchResult(SoundCategory.DOG_BARK, label, score)

                SoundCategory.DOORBELL in enabledCategories &&
                    label in DOORBELL_LABELS &&
                    score >= effectiveConfidenceThreshold(sensitivity, SoundCategory.DOORBELL, categoryBiases) ->
                    MatchResult(SoundCategory.DOORBELL, label, score)

                SoundCategory.APPLIANCE_ALERT in enabledCategories &&
                    label in APPLIANCE_ALERT_LABELS &&
                    score >= effectiveConfidenceThreshold(sensitivity, SoundCategory.APPLIANCE_ALERT, categoryBiases) ->
                    MatchResult(SoundCategory.APPLIANCE_ALERT, label, score)

                else -> null
            }

            if (candidate != null && (best == null || candidate.confidence > best.confidence)) {
                best = candidate
            }
        }

        return best
    }

    companion object {
        private const val SPEECH_MIN_CONFIDENCE_FLOOR = 0.50f
        const val SPEECH_LABEL = "Speech"

        val CAR_HORN_LABELS = setOf(
            "Vehicle horn, car horn, honking",
            "Air horn, truck horn",
            "Toot",
            "Train horn",
            "Bicycle bell"
        )

        val DOORBELL_LABELS = setOf(
            "Doorbell",
            "Ding-dong",
            "Bell",
            "Chime",
            "Knock"
        )

        val SIREN_LABELS = setOf(
            "Siren",
            "Civil defense siren",
            "Police car (siren)",
            "Ambulance (siren)",
            "Fire engine, fire truck (siren)",
            "Emergency vehicle",
            "Smoke detector, smoke alarm",
            "Fire alarm",
            "Alarm",
            "Buzzer"
        )

        val CALLING_LABELS = setOf(
            "Shout",
            "Yell",
            "Screaming",
            "Bellow",
            "Whoop",
            "Children shouting"
        )

        val BABY_CRY_LABELS = setOf(
            "Baby cry, infant cry",
            "Crying, sobbing",
            "Whimper"
        )

        val DOG_BARK_LABELS = setOf(
            "Bark",
            "Dog",
            "Yip",
            "Howl",
            "Growling",
            "Bow-wow"
        )

        val GLASS_BREAK_LABELS = setOf(
            "Glass",
            "Shatter",
            "Breaking",
            "Smash, crash",
            "Crash",
            "Chink, clink"
        )

        val APPLIANCE_ALERT_LABELS = setOf(
            "Microwave oven",
            "Beep, bleep",
            "Kettle whistle",
            "Telephone bell ringing",
            "Ringtone",
            "Telephone",
            "Water tap, faucet",
            "Boiling"
        )
    }
}
