package com.bervictus.hearthru.ml

import android.content.Context
import androidx.annotation.StringRes
import com.bervictus.hearthru.R

object YamnetLabelLocalizer {

    @StringRes
    fun resolveLabelRes(rawLabel: String): Int? = when (rawLabel.trim()) {
        // Car Horn
        "Vehicle horn, car horn, honking" -> R.string.label_car_horn
        "Air horn, truck horn" -> R.string.label_truck_horn
        "Train horn" -> R.string.label_train_horn
        "Bicycle bell" -> R.string.label_bike_bell
        "Toot" -> R.string.label_horn_blast

        // Siren & Alarms
        "Ambulance (siren)" -> R.string.label_ambulance_siren
        "Police car (siren)" -> R.string.label_police_siren
        "Fire engine, fire truck (siren)" -> R.string.label_fire_truck_siren
        "Smoke detector, smoke alarm" -> R.string.label_smoke_alarm
        "Fire alarm" -> R.string.label_fire_alarm
        "Siren", "Civil defense siren", "Emergency vehicle" -> R.string.label_emergency_siren
        "Alarm", "Buzzer" -> R.string.label_alarm_sound

        // Glass & Crash
        "Glass", "Shatter", "Breaking", "Chink, clink" -> R.string.label_breaking_glass
        "Smash, crash", "Crash" -> R.string.label_impact_crash

        // Human Calling
        "Shout", "Yell", "Bellow", "Whoop", "Children shouting" -> R.string.label_shouting
        "Screaming" -> R.string.label_screaming
        YamnetCategoryMapper.SPEECH_LABEL -> R.string.matched_loud_speech

        // Baby Cry
        "Baby cry, infant cry", "Crying, sobbing", "Whimper" -> R.string.label_baby_crying

        // Dog Bark
        "Bark", "Dog", "Yip", "Bow-wow" -> R.string.label_dog_barking
        "Growling" -> R.string.label_dog_growling
        "Howl" -> R.string.label_dog_howling

        // Doorbell
        "Doorbell", "Ding-dong", "Bell", "Chime" -> R.string.label_doorbell
        "Knock" -> R.string.label_door_knock

        // Appliance & Phone
        "Microwave oven" -> R.string.label_microwave
        "Kettle whistle", "Boiling" -> R.string.label_kettle_boiling
        "Telephone bell ringing", "Ringtone", "Telephone" -> R.string.label_phone_ringing
        "Water tap, faucet" -> R.string.label_running_water
        "Beep, bleep" -> R.string.label_device_beep

        else -> null
    }

    fun localize(context: Context, rawLabel: String): String {
        val resId = resolveLabelRes(rawLabel) ?: return rawLabel
        return context.getString(resId)
    }
}
