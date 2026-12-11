package app.orejon.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** No se pudo abrir el micrófono Bluetooth (no conectó a tiempo o Android lo rechazó). */
class BtMicException(msg: String) : Exception(msg)

/**
 * Micrófono Bluetooth (docs/ARQUITECTURA.md §3). Android solo lo deja usar en «modo llamada»:
 * Android 12+ con setCommunicationDevice; antes, con startBluetoothSco y esperando que conecte.
 * [off] se llama SIEMPRE al terminar, también si algo falla, para que el teléfono no quede en modo llamada.
 * Se llama desde el hilo de audio (puede esperar unos segundos).
 */
object Bt {
    private const val TAG = "Orejon"

    fun on(ctx: Context, am: AudioManager) {
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        if (Build.VERSION.SDK_INT >= 31) {
            val d = am.availableCommunicationDevices
                .filter { it.type == AudioDeviceInfo.TYPE_BLE_HEADSET || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
                .minByOrNull { if (it.type == AudioDeviceInfo.TYPE_BLE_HEADSET) 0 else 1 }
                ?: throw BtMicException("no hay auricular Bluetooth para llamadas")
            if (!am.setCommunicationDevice(d)) throw BtMicException("Android rechazó ${d.productName}")
            // Esperar a que el cambio se aplique (suele tardar menos de un segundo)
            val until = System.currentTimeMillis() + 4000
            while (am.communicationDevice?.id != d.id) {
                if (System.currentTimeMillis() > until) throw BtMicException("${d.productName} no conectó a tiempo")
                Thread.sleep(50)
            }
            Log.i(TAG, "micrófono Bluetooth: ${d.productName} (tipo ${d.type})")
        } else {
            val ok = CountDownLatch(1)
            val rx = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    if (i.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE, -1) == AudioManager.SCO_AUDIO_STATE_CONNECTED) ok.countDown()
                }
            }
            ContextCompat.registerReceiver(
                ctx, rx, IntentFilter(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED), ContextCompat.RECEIVER_EXPORTED,
            )
            try {
                @Suppress("DEPRECATION") am.startBluetoothSco()
                @Suppress("DEPRECATION") am.isBluetoothScoOn = true
                if (!ok.await(5, TimeUnit.SECONDS)) throw BtMicException("el auricular no conectó el micrófono a tiempo")
            } finally {
                runCatching { ctx.unregisterReceiver(rx) }
            }
            Log.i(TAG, "micrófono Bluetooth por SCO conectado")
        }
    }

    fun off(am: AudioManager) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 31) am.clearCommunicationDevice()
            else {
                @Suppress("DEPRECATION") am.isBluetoothScoOn = false
                @Suppress("DEPRECATION") am.stopBluetoothSco()
            }
        }
        runCatching { am.mode = AudioManager.MODE_NORMAL }
    }
}
