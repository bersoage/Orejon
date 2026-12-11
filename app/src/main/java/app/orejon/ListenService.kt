package app.orejon

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.orejon.audio.Engine
import app.orejon.audio.Routes

/**
 * Servicio en primer plano de tipo micrófono (docs/ARQUITECTURA.md §4): sigue escuchando con la pantalla apagada
 * o con otra app adelante. La notificación muestra la ruta y tiene «Parar».
 *
 * Si se desconectan los auriculares, pausa y avisa en pantalla, con notificación y vibración (PENDIENTES 2).
 */
class ListenService : Service() {
    private var engine: Engine? = null
    private var wake: PowerManager.WakeLock? = null
    private val main = Handler(Looper.getMainLooper())
    private val am by lazy { getSystemService(AudioManager::class.java) }

    private val devices = object : AudioDeviceCallback() {
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
            Live.output.value = Routes.output(this@ListenService)
            if (engine != null && Live.output.value == Output.NONE) unplugged()
        }
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            Live.output.value = Routes.output(this@ListenService)
        }
    }

    /** Android lo manda justo antes de pasar el sonido al parlante: cortar ya, antes de que acople. */
    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { if (engine != null) unplugged() }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopListening(null)
            else -> startListening()
        }
        return START_NOT_STICKY
    }

    private fun startListening() {
        val out = Routes.best(this)
        // Primero el primer plano: Android lo exige enseguida de startForegroundService.
        ServiceCompat.startForeground(
            this, NOTIF_ID, listeningNotification(Routes.output(this)),
            if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0,
        )
        if (engine != null) return
        if (out == null) { stopListening(Alert(Alert.Kind.WARN, R.string.alert_no_headphones)); return }
        Live.output.value = Routes.output(this)

        val e = Engine(this, { Live.volume.value }, { Live.level.value = it }, { Live.latency.value = it }) { err ->
            Log.e(TAG, "el audio se cayó", err)
            main.post { stopListening(Alert(Alert.Kind.ERROR, R.string.alert_audio_failed)) }
        }
        try {
            e.start(out)
        } catch (err: Exception) {
            Log.e(TAG, "no arrancó el audio", err)
            stopListening(Alert(Alert.Kind.ERROR, R.string.alert_mic_busy))
            return
        }
        engine = e
        am.registerAudioDeviceCallback(devices, main)
        ContextCompat.registerReceiver(this, noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
        wake = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Orejon:escuchar").apply { acquire(6 * 60 * 60 * 1000L) }
        Live.running.value = true
    }

    private fun unplugged() = stopListening(Alert(Alert.Kind.WARN, R.string.alert_unplugged))

    /** Para todo. Si hay [alert], la muestra en pantalla, la notifica y vibra. */
    private fun stopListening(alert: Alert?) {
        engine?.let {
            it.stop()
            runCatching { am.unregisterAudioDeviceCallback(devices) }
            runCatching { unregisterReceiver(noisy) }
        }
        engine = null
        wake?.let { if (it.isHeld) it.release() }
        wake = null
        Live.running.value = false
        Live.level.value = 0f
        Live.latency.value = -1
        if (alert != null) {
            Live.alert.value = alert
            Buzz.alert(this)
            alertNotification(alert)
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (engine != null) stopListening(null)
        super.onDestroy()
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun listeningNotification(out: Output): Notification {
        val stop = PendingIntent.getService(
            this, 1, Intent(this, ListenService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, OrejonApp.CH_LISTEN)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(getString(R.string.notif_listening))
            .setContentText(getString(R.string.route_line, getString(R.string.input_phone), getString(outputName(out))))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .addAction(0, getString(R.string.stop), stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    /** Aviso visible aunque la app esté atrás o la pantalla apagada. */
    private fun alertNotification(alert: Alert) {
        val n = NotificationCompat.Builder(this, OrejonApp.CH_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(alert.textRes))
            .setStyle(NotificationCompat.BigTextStyle().bigText(getString(alert.textRes)))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .build()
        runCatching { getSystemService(NotificationManager::class.java).notify(NOTIF_ALERT_ID, n) }
    }

    companion object {
        private const val TAG = "Orejon"
        private const val NOTIF_ID = 1
        private const val NOTIF_ALERT_ID = 2
        const val ACTION_STOP = "app.orejon.STOP"

        fun start(ctx: Context) = ContextCompat.startForegroundService(ctx, Intent(ctx, ListenService::class.java))
        fun stop(ctx: Context) { ctx.startService(Intent(ctx, ListenService::class.java).setAction(ACTION_STOP)) }

        fun outputName(o: Output): Int = when (o) {
            Output.WIRED -> R.string.output_wired
            Output.USB -> R.string.output_usb
            Output.BLUETOOTH -> R.string.output_bluetooth
            Output.NONE -> R.string.output_none
        }
    }
}
