package app.orejon.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import app.orejon.Output

/** Qué auriculares hay conectados. Preferencia: cable, después USB-C, después Bluetooth (el que menos atrasa). */
object Routes {
    private fun kind(d: AudioDeviceInfo): Output = when (d.type) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> Output.WIRED
        AudioDeviceInfo.TYPE_USB_HEADSET -> Output.USB
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_HEARING_AID -> Output.BLUETOOTH
        else -> if (Build.VERSION.SDK_INT >= 31 && d.type == AudioDeviceInfo.TYPE_BLE_HEADSET) Output.BLUETOOTH else Output.NONE
    }

    /** El mejor auricular conectado, o null si no hay ninguno (el parlante no cuenta: acopla). */
    fun best(ctx: Context): AudioDeviceInfo? {
        val am = ctx.getSystemService(AudioManager::class.java)
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter { kind(it) != Output.NONE }
            .minByOrNull { kind(it).ordinal }
    }

    fun output(ctx: Context): Output = best(ctx)?.let { kind(it) } ?: Output.NONE
}
