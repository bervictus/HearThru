package com.bervictus.hearthru.ml

import com.bervictus.hearthru.model.SoundCategory

/**
 * Reduces false alarms by requiring 2 consecutive matching classification hops
 * for sustained sound categories while passing impulsive urgent sounds immediately.
 */
class TemporalConfirmationTracker {

    private var pendingCategory: SoundCategory? = null
    private var pendingElapsedMs: Long = 0L

    fun evaluate(
        match: YamnetCategoryMapper.MatchResult?,
        enabled: Boolean,
        nowElapsedMs: Long
    ): YamnetCategoryMapper.MatchResult? {
        if (!enabled) {
            reset()
            return match
        }

        if (match == null) {
            reset()
            return null
        }

        if (!requiresConsecutiveFrames(match.category, match.matchedLabel)) {
            reset()
            return match
        }

        val prevCategory = pendingCategory
        val prevElapsed = pendingElapsedMs
        return if (prevCategory == match.category &&
            nowElapsedMs >= prevElapsed &&
            (nowElapsedMs - prevElapsed) <= MAX_HOP_GAP_MS
        ) {
            reset()
            match
        } else {
            pendingCategory = match.category
            pendingElapsedMs = nowElapsedMs
            null
        }
    }

    fun reset() {
        pendingCategory = null
        pendingElapsedMs = 0L
    }

    companion object {
        const val MAX_HOP_GAP_MS = 1_600L

        fun requiresConsecutiveFrames(category: SoundCategory, matchedLabel: String): Boolean {
            return when (category) {
                SoundCategory.SIREN,
                SoundCategory.BABY_CRY,
                SoundCategory.DOG_BARK,
                SoundCategory.APPLIANCE_ALERT -> true
                SoundCategory.HUMAN_CALLING -> matchedLabel.trim() == YamnetCategoryMapper.SPEECH_LABEL
                SoundCategory.CAR_HORN,
                SoundCategory.GLASS_BREAK,
                SoundCategory.DOORBELL -> false
            }
        }
    }
}
