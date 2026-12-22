package com.bervictus.hearthru

import android.media.AudioDeviceInfo
import android.os.Build
import com.bervictus.hearthru.audio.AudioDeviceMonitor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioDevicePolicyTest {

    @Test
    fun bleSpeakerIsNotTreatedAsHeadset() {
        assertFalse(
            AudioDeviceMonitor.isHeadsetOutputType(
                type = AudioDeviceInfo.TYPE_BLE_SPEAKER,
                sdkInt = Build.VERSION_CODES.S
            )
        )
        assertFalse(
            AudioDeviceMonitor.isHeadsetOutputType(
                type = AudioDeviceInfo.TYPE_BLE_SPEAKER,
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE
            )
        )
    }

    @Test
    fun bleHeadsetOnlyCountsOnApi31Plus() {
        assertFalse(
            AudioDeviceMonitor.isHeadsetOutputType(
                type = AudioDeviceInfo.TYPE_BLE_HEADSET,
                sdkInt = Build.VERSION_CODES.R
            )
        )
        assertTrue(
            AudioDeviceMonitor.isHeadsetOutputType(
                type = AudioDeviceInfo.TYPE_BLE_HEADSET,
                sdkInt = Build.VERSION_CODES.S
            )
        )
    }

    @Test
    fun standardHeadsetOutputTypesReturnTrue() {
        assertTrue(AudioDeviceMonitor.isHeadsetOutputType(AudioDeviceInfo.TYPE_WIRED_HEADSET, Build.VERSION_CODES.P))
        assertTrue(AudioDeviceMonitor.isHeadsetOutputType(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, Build.VERSION_CODES.P))
        assertTrue(AudioDeviceMonitor.isHeadsetOutputType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, Build.VERSION_CODES.P))
        assertTrue(AudioDeviceMonitor.isHeadsetOutputType(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, Build.VERSION_CODES.P))
        assertTrue(AudioDeviceMonitor.isHeadsetOutputType(AudioDeviceInfo.TYPE_USB_HEADSET, Build.VERSION_CODES.P))
    }

    @Test
    fun builtinSpeakerIsNotTreatedAsHeadset() {
        assertFalse(AudioDeviceMonitor.isHeadsetOutputType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, Build.VERSION_CODES.UPSIDE_DOWN_CAKE))
        assertFalse(AudioDeviceMonitor.isHeadsetOutputType(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE, Build.VERSION_CODES.UPSIDE_DOWN_CAKE))
    }
}
