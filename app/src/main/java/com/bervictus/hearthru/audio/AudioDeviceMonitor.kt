package com.bervictus.hearthru.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.bervictus.hearthru.R
import com.bervictus.hearthru.model.HeadsetState
import com.bervictus.hearthru.model.InputMicOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AudioDeviceMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var registered = false

    private val _inputMics = MutableStateFlow<List<InputMicOption>>(emptyList())
    val inputMics: StateFlow<List<InputMicOption>> = _inputMics.asStateFlow()

    private val _headsetState = MutableStateFlow(HeadsetState())
    val headsetState: StateFlow<HeadsetState> = _headsetState.asStateFlow()

    private val _isInCall = MutableStateFlow(false)
    val isInCall: StateFlow<Boolean> = _isInCall.asStateFlow()

    private var modeListener: Any? = null

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }
    }

    fun start() {
        if (registered) return
        audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val listener = AudioManager.OnModeChangedListener { mode ->
                _isInCall.value = isCallAudioMode(mode)
            }
            audioManager.addOnModeChangedListener(appContext.mainExecutor, listener)
            modeListener = listener
        }
        registered = true
        refreshDevices()
        refreshCallState()
    }

    fun stop() {
        if (!registered) return
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (modeListener as? AudioManager.OnModeChangedListener)?.let { listener ->
                audioManager.removeOnModeChangedListener(listener)
            }
            modeListener = null
        }
        registered = false
    }

    fun refreshCallState() {
        _isInCall.value = isCallAudioMode(audioManager.mode)
    }

    private fun isCallAudioMode(mode: Int): Boolean {
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mode == AudioManager.MODE_CALL_SCREENING)
    }

    fun refreshDevices() {
        val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)

        val mappedMics = inputs
            .filter { device ->
                device.isSource && isUserSelectableMicType(device.type)
            }
            .map { device ->
                val isBuiltIn = device.type == AudioDeviceInfo.TYPE_BUILTIN_MIC
                val isBluetooth = isBluetoothMic(device.type)
                val typeLabel = micTypeLabel(device.type)
                val productName = device.productName?.toString()?.trim().orEmpty()
                val displayName = when {
                    isBuiltIn -> appContext.getString(R.string.mic_builtin_name)
                    productName.isNotEmpty() -> "$productName ($typeLabel)"
                    else -> typeLabel
                }
                InputMicOption(
                    deviceId = device.id,
                    displayName = displayName,
                    deviceTypeLabel = typeLabel,
                    isBuiltIn = isBuiltIn,
                    isBluetooth = isBluetooth,
                    isRecommended = isBuiltIn
                )
            }
            .distinctBy { it.deviceId }
            .sortedWith(
                compareByDescending<InputMicOption> { it.isBuiltIn }
                    .thenBy { it.isBluetooth }
                    .thenBy { it.displayName }
            )

        _inputMics.value = if (mappedMics.isNotEmpty()) {
            mappedMics
        } else {
            listOf(
                InputMicOption(
                    deviceId = null,
                    displayName = appContext.getString(R.string.mic_builtin_name),
                    deviceTypeLabel = appContext.getString(R.string.mic_type_default),
                    isBuiltIn = true,
                    isBluetooth = false,
                    isRecommended = true
                )
            )
        }

        val activeHeadset = outputs.firstOrNull { isHeadsetOutput(it.type) }
        _headsetState.value = if (activeHeadset != null) {
            val label = headsetTypeLabel(activeHeadset.type)
            val name = activeHeadset.productName?.toString()?.trim().orEmpty().ifEmpty { label }
            HeadsetState(
                isConnected = true,
                deviceName = name,
                connectionType = label
            )
        } else {
            HeadsetState(isConnected = false)
        }
        refreshCallState()
    }

    fun findInputDeviceInfo(deviceId: Int?): AudioDeviceInfo? {
        if (deviceId == null) return null
        return audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
            .firstOrNull { it.id == deviceId && it.isSource }
    }

    private fun isUserSelectableMicType(type: Int): Boolean {
        return when (type) {
            AudioDeviceInfo.TYPE_BUILTIN_MIC,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET -> true
            else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                type == AudioDeviceInfo.TYPE_BLE_HEADSET
        }
    }

    private fun isBluetoothMic(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) return true
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            type == AudioDeviceInfo.TYPE_BLE_HEADSET
    }

    private fun isHeadsetOutput(type: Int): Boolean = isHeadsetOutputType(type, Build.VERSION.SDK_INT)

    private fun micTypeLabel(type: Int): String = when {
        type == AudioDeviceInfo.TYPE_BUILTIN_MIC -> appContext.getString(R.string.mic_type_builtin)
        type == AudioDeviceInfo.TYPE_WIRED_HEADSET -> appContext.getString(R.string.mic_type_wired)
        type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> appContext.getString(R.string.mic_type_bluetooth)
        type == AudioDeviceInfo.TYPE_USB_HEADSET || type == AudioDeviceInfo.TYPE_USB_DEVICE -> appContext.getString(R.string.mic_type_usb)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_HEADSET -> appContext.getString(R.string.mic_type_ble)
        else -> appContext.getString(R.string.mic_type_external)
    }

    private fun headsetTypeLabel(type: Int): String = when {
        type == AudioDeviceInfo.TYPE_WIRED_HEADSET || type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> appContext.getString(R.string.headset_type_wired)
        type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> appContext.getString(R.string.headset_type_bluetooth)
        type == AudioDeviceInfo.TYPE_USB_HEADSET -> appContext.getString(R.string.headset_type_usb)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_HEADSET -> appContext.getString(R.string.headset_type_ble)
        else -> appContext.getString(R.string.headset_type_generic)
    }

    companion object {
        @SuppressLint("InlinedApi")
        fun isHeadsetOutputType(type: Int, sdkInt: Int = Build.VERSION.SDK_INT): Boolean {
            return when (type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_USB_HEADSET -> true
                else -> sdkInt >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_HEADSET
            }
        }
    }
}
