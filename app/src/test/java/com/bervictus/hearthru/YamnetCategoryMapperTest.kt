package com.bervictus.hearthru

import com.bervictus.hearthru.ml.YamnetCategoryMapper
import com.bervictus.hearthru.ml.YamnetLabelLocalizer
import com.bervictus.hearthru.model.AlertUrgency
import com.bervictus.hearthru.model.CategorySensitivityBias
import com.bervictus.hearthru.model.EnvironmentProfile
import com.bervictus.hearthru.model.SoundCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YamnetCategoryMapperTest {

    private val mapper = YamnetCategoryMapper()
    private val allCategories = SoundCategory.entries.toSet()

    @Test
    fun matchesCarHorn() {
        val result = mapper.match(
            labels = listOf("Vehicle horn, car horn, honking" to 0.78f),
            rmsDb = -30f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertNotNull(result)
        assertEquals(SoundCategory.CAR_HORN, result?.category)
    }

    @Test
    fun matchesDoorbellAndKnock() {
        val doorbell = mapper.match(
            labels = listOf("Doorbell" to 0.65f),
            rmsDb = -30f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertEquals(SoundCategory.DOORBELL, doorbell?.category)

        val knock = mapper.match(
            labels = listOf("Knock" to 0.62f),
            rmsDb = -30f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertEquals(SoundCategory.DOORBELL, knock?.category)
    }

    @Test
    fun matchesSirenAndFireAlarm() {
        val siren = mapper.match(
            labels = listOf("Ambulance (siren)" to 0.70f),
            rmsDb = -28f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertEquals(SoundCategory.SIREN, siren?.category)

        val fireAlarm = mapper.match(
            labels = listOf("Fire alarm" to 0.72f),
            rmsDb = -25f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertEquals(SoundCategory.SIREN, fireAlarm?.category)
    }

    @Test
    fun matchesShoutEvenAtModerateVolume() {
        val shout = mapper.match(
            labels = listOf("Shout" to 0.66f),
            rmsDb = -30f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertEquals(SoundCategory.HUMAN_CALLING, shout?.category)
    }

    @Test
    fun speechRespectsRmsVolumeGate() {
        val quietSpeech = mapper.match(
            labels = listOf("Speech" to 0.90f),
            rmsDb = -35f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertNull(quietSpeech)

        val loudSpeech = mapper.match(
            labels = listOf("Speech" to 0.85f),
            rmsDb = -10f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertNotNull(loudSpeech)
        assertEquals(SoundCategory.HUMAN_CALLING, loudSpeech?.category)
    }

    @Test
    fun disabledCategoryNeverTriggers() {
        val result = mapper.match(
            labels = listOf("Vehicle horn, car horn, honking" to 0.99f),
            rmsDb = -8f,
            enabledCategories = setOf(SoundCategory.SIREN, SoundCategory.DOORBELL),
            sensitivity = 1.0f
        )
        assertNull(result)
    }

    @Test
    fun higherSensitivityLowersConfidenceThreshold() {
        val low = mapper.sensitivityToConfidenceThreshold(0.1f)
        val balanced = mapper.sensitivityToConfidenceThreshold(0.5f)
        val high = mapper.sensitivityToConfidenceThreshold(0.9f)
        assertTrue(low > balanced)
        assertTrue(balanced > high)
    }

    @Test
    fun categoryForLabelMapsKnownAndUnknownLabels() {
        assertEquals(SoundCategory.CAR_HORN, mapper.categoryForLabel("Vehicle horn, car horn, honking"))
        assertEquals(SoundCategory.DOORBELL, mapper.categoryForLabel("Knock"))
        assertEquals(SoundCategory.SIREN, mapper.categoryForLabel("Fire alarm"))
        assertEquals(SoundCategory.HUMAN_CALLING, mapper.categoryForLabel("Speech"))
        assertEquals(SoundCategory.HUMAN_CALLING, mapper.categoryForLabel("Shout"))
        assertEquals(SoundCategory.BABY_CRY, mapper.categoryForLabel("Baby cry, infant cry"))
        assertEquals(SoundCategory.DOG_BARK, mapper.categoryForLabel("Bark"))
        assertEquals(SoundCategory.GLASS_BREAK, mapper.categoryForLabel("Shatter"))
        assertEquals(SoundCategory.APPLIANCE_ALERT, mapper.categoryForLabel("Microwave oven"))
        assertNull(mapper.categoryForLabel("Music"))
        assertNull(mapper.categoryForLabel("Silence"))
    }

    @Test
    fun matchesNewExtendedCategoriesAndUrgencyTiers() {
        val baby = mapper.match(
            labels = listOf("Baby cry, infant cry" to 0.75f),
            rmsDb = -30f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertEquals(SoundCategory.BABY_CRY, baby?.category)
        assertEquals(AlertUrgency.ATTENTION, baby?.category?.urgency)

        val dog = mapper.match(
            labels = listOf("Bark" to 0.70f),
            rmsDb = -28f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertEquals(SoundCategory.DOG_BARK, dog?.category)

        val glass = mapper.match(
            labels = listOf("Shatter" to 0.80f),
            rmsDb = -20f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertEquals(SoundCategory.GLASS_BREAK, glass?.category)
        assertEquals(AlertUrgency.CRITICAL, glass?.category?.urgency)

        val appliance = mapper.match(
            labels = listOf("Kettle whistle" to 0.68f),
            rmsDb = -26f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertEquals(SoundCategory.APPLIANCE_ALERT, appliance?.category)
        assertEquals(AlertUrgency.INFO, appliance?.category?.urgency)
    }

    @Test
    fun presetProfilesContainExpectedCategoriesAndMediaBehavior() {
        assertTrue(SoundCategory.CAR_HORN in EnvironmentProfile.STREET.categories)
        assertTrue(SoundCategory.SIREN in EnvironmentProfile.STREET.categories)
        assertTrue(EnvironmentProfile.STREET.autoResumeMedia)

        assertTrue(SoundCategory.BABY_CRY in EnvironmentProfile.HOME.categories)
        assertTrue(SoundCategory.APPLIANCE_ALERT in EnvironmentProfile.HOME.categories)
        assertTrue(SoundCategory.DOORBELL in EnvironmentProfile.HOME.categories)

        assertTrue(SoundCategory.HUMAN_CALLING in EnvironmentProfile.OFFICE.categories)
        assertEquals(false, EnvironmentProfile.OFFICE.autoResumeMedia)
    }

    @Test
    fun allTrackedYamnetLabelsHaveLocalizedStringMappings() {
        val allLabels = YamnetCategoryMapper.CAR_HORN_LABELS +
            YamnetCategoryMapper.DOORBELL_LABELS +
            YamnetCategoryMapper.SIREN_LABELS +
            YamnetCategoryMapper.CALLING_LABELS +
            YamnetCategoryMapper.BABY_CRY_LABELS +
            YamnetCategoryMapper.DOG_BARK_LABELS +
            YamnetCategoryMapper.GLASS_BREAK_LABELS +
            YamnetCategoryMapper.APPLIANCE_ALERT_LABELS +
            setOf(YamnetCategoryMapper.SPEECH_LABEL)

        for (label in allLabels) {
            assertNotNull("Missing localized string mapping for YAMNet label: $label", YamnetLabelLocalizer.resolveLabelRes(label))
        }
        assertNull(YamnetLabelLocalizer.resolveLabelRes("Music"))
    }

    @Test
    fun categorySensitivityBiasAdjustsThresholdAndSpeechRmsGate() {
        // At sensitivity 0.50f: baseThreshold = 0.525f, speechRms = -18.0 dBFS
        val dogNormal = mapper.match(
            labels = listOf("Bark" to 0.58f),
            rmsDb = -25f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertEquals(SoundCategory.DOG_BARK, dogNormal?.category)

        val dogStrict = mapper.match(
            labels = listOf("Bark" to 0.58f),
            rmsDb = -25f,
            enabledCategories = allCategories,
            sensitivity = 0.50f,
            categoryBiases = mapOf(SoundCategory.DOG_BARK to CategorySensitivityBias.STRICT)
        )
        assertNull(dogStrict)

        val sirenNormal = mapper.match(
            labels = listOf("Siren" to 0.45f),
            rmsDb = -25f,
            enabledCategories = allCategories,
            sensitivity = 0.50f
        )
        assertNull(sirenNormal)

        val sirenSensitive = mapper.match(
            labels = listOf("Siren" to 0.45f),
            rmsDb = -25f,
            enabledCategories = allCategories,
            sensitivity = 0.50f,
            categoryBiases = mapOf(SoundCategory.SIREN to CategorySensitivityBias.SENSITIVE)
        )
        assertEquals(SoundCategory.SIREN, sirenSensitive?.category)

        // Speech RMS gate checks: NORMAL (-18 dB), SENSITIVE (-21 dB), STRICT (-15 dB)
        assertNull(
            mapper.match(
                labels = listOf("Speech" to 0.85f),
                rmsDb = -20f,
                enabledCategories = allCategories,
                sensitivity = 0.50f
            )
        )
        assertEquals(
            SoundCategory.HUMAN_CALLING,
            mapper.match(
                labels = listOf("Speech" to 0.85f),
                rmsDb = -20f,
                enabledCategories = allCategories,
                sensitivity = 0.50f,
                categoryBiases = mapOf(SoundCategory.HUMAN_CALLING to CategorySensitivityBias.SENSITIVE)
            )?.category
        )
        assertNull(
            mapper.match(
                labels = listOf("Speech" to 0.85f),
                rmsDb = -16f,
                enabledCategories = allCategories,
                sensitivity = 0.50f,
                categoryBiases = mapOf(SoundCategory.HUMAN_CALLING to CategorySensitivityBias.STRICT)
            )
        )
    }
}
