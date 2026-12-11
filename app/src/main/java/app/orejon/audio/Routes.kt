package app.orejon.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import app.orejon.Output

/** De dónde escucha (beta 3). */
enum class MicKind { PHONE, USB, WIRED, BLUETOOTH }

/** Un micrófono para elegir. [dev] es null para el del teléfono si Android no lo lista. */
data class Mic(val kind: MicKind, val name: String, val dev: AudioDeviceInfo?)

/** Qué auriculares hay conectados. Preferencia: cable, después USB-C, después Bluetooth (el que menos atrasa). */
object Routes {
    private fun kind(d: AudioDeviceInfo): Output = when (d.type) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> Output.WIRED
        // Beta 2: placas USB-C como el FiiO BTR13 por cable aparecen como «dispositivo USB», no como «auricular USB».
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY -> Output.USB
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

    private fun micKind(d: AudioDeviceInfo): MicKind? = when (d.type) {
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> MicKind.PHONE
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY -> MicKind.USB
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> MicKind.WIRED
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> MicKind.BLUETOOTH
        else -> if (Build.VERSION.SDK_INT >= 31 && d.type == AudioDeviceInfo.TYPE_BLE_HEADSET) MicKind.BLUETOOTH else null
    }

    /**
     * Los micrófonos disponibles, uno por tipo: el del teléfono siempre primero.
     * Bluetooth: en Android 12+ se mira la lista de dispositivos de llamada (es la que vale para abrirlo);
     * si hay LE Audio, se prefiere (suena mejor que el modo llamada clásico).
     */
    fun mics(ctx: Context, phoneName: String): List<Mic> {
        val am = ctx.getSystemService(AudioManager::class.java)
        val inputs = am.getDevices(AudioManager.GET_DEVICES_INPUTS).toList()
        val bt = if (Build.VERSION.SDK_INT >= 31) {
            am.availableCommunicationDevices.filter { micKind(it) == MicKind.BLUETOOTH } + inputs.filter { micKind(it) == MicKind.BLUETOOTH }
        } else inputs.filter { micKind(it) == MicKind.BLUETOOTH }
        val out = mutableListOf(Mic(MicKind.PHONE, phoneName, inputs.firstOrNull { micKind(it) == MicKind.PHONE }))
        for (k in listOf(MicKind.USB, MicKind.WIRED)) {
            inputs.firstOrNull { micKind(it) == k }?.let { out += Mic(k, it.productName?.toString().orEmpty(), it) }
        }
        bt.minByOrNull { if (Build.VERSION.SDK_INT >= 31 && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET) 0 else 1 }
            ?.let { out += Mic(MicKind.BLUETOOTH, it.productName?.toString().orEmpty(), it) }
        return out
    }

    /** La entrada de llamada del auricular Bluetooth (LE Audio si hay). */
    fun btMicInput(ctx: Context): AudioDeviceInfo? =
        ctx.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_INPUTS)
            .filter { micKind(it) == MicKind.BLUETOOTH }
            .minByOrNull { if (Build.VERSION.SDK_INT >= 31 && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET) 0 else 1 }

    /** El micrófono del teléfono, para que no se lo lleve un auricular o una placa USB que también tenga micrófono. */
    fun phoneMic(ctx: Context): AudioDeviceInfo? =
        ctx.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_INPUTS)
            .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
}
