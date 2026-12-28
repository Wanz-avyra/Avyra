/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.equalizer

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import org.koin.core.context.GlobalContext

actual fun currentAudioOutputSummary(): AudioOutputSummary? {
    val context = runCatching { GlobalContext.get().get<Context>() }.getOrNull() ?: return null
    val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null
    val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    if (devices.isEmpty()) return null

    fun rank(type: Int): Int =
        when (type) {
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> 0
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> 1
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> 2
            AudioDeviceInfo.TYPE_HEARING_AID -> 3
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> 4
            else -> 5
        }

    val device = devices.minByOrNull { rank(it.type) } ?: return null
    val title =
        device.productName?.toString()?.takeIf { it.isNotBlank() }
            ?: when (device.type) {
                AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> "USB audio"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headphones"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth audio"
                AudioDeviceInfo.TYPE_HEARING_AID -> "Hearing aid"
                else -> "Built-in speaker"
            }
    val sampleRate =
        audioManager
            .getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
            ?.toIntOrNull()
            ?.takeIf { it > 0 }
            ?: device.sampleRates.maxOrNull()
    val subtitle = sampleRate?.let { String.format(java.util.Locale.US, "%.1f kHz", it / 1000f) } ?: ""
    return AudioOutputSummary(title = title, subtitle = subtitle)
}
