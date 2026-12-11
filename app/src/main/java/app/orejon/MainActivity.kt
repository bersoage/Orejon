package app.orejon

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.orejon.audio.MicKind
import app.orejon.audio.Routes
import app.orejon.ui.HomeScreen
import app.orejon.ui.OrejonTheme
import app.orejon.ui.SettingsScreen
import app.orejon.update.UpdateDialog
import app.orejon.update.UpdateState
import app.orejon.update.Updater

class MainActivity : ComponentActivity() {
    private val updates = UpdateState()
    private val am by lazy { getSystemService(AudioManager::class.java) }

    /** Con la app adelante, la línea «De dónde → Por dónde» sigue a los auriculares que se enchufan o desenchufan. */
    private val devices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = refresh()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = refresh()
    }

    private val askPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        // Lo que cuenta es el micrófono: sin permiso de notificaciones igual escucha.
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startListening()
        else Live.show(Alert.Kind.ERROR, R.string.alert_no_mic_permission)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Updater.cleanup(this)
        setContent {
            OrejonTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.safeDrawingPadding()) { Content() }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Content() {
        val running by Live.running.collectAsStateWithLifecycle()
        val level by Live.level.collectAsStateWithLifecycle()
        val output by Live.output.collectAsStateWithLifecycle()
        val mics by Live.mics.collectAsStateWithLifecycle()
        val mic by Live.mic.collectAsStateWithLifecycle()
        val latency by Live.latency.collectAsStateWithLifecycle()
        val band by Live.band.collectAsStateWithLifecycle()
        val volume by Live.volume.collectAsStateWithLifecycle()
        val alert by Live.alert.collectAsStateWithLifecycle()
        val sound by Live.sound.collectAsStateWithLifecycle()
        val noiseAvailable by Live.noiseAvailable.collectAsStateWithLifecycle()
        var cap by remember { mutableFloatStateOf(Prefs.cap) }
        var settings by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) { updates.checkOnStart() }

        if (settings) {
            SettingsScreen(
                cap = cap,
                onCap = { c ->
                    cap = c; Prefs.cap = c
                    if (Live.volume.value > c) setVolume(c)
                },
                sound = sound,
                onSound = ::setSound,
                updates = updates,
                onBack = { settings = false },
            )
        } else {
            HomeScreen(
                running = running,
                level = level,
                latency = latency,
                band = band,
                output = output,
                mics = mics,
                mic = mic,
                onPickMic = ::pickMic,
                volume = volume,
                cap = cap,
                alert = alert,
                onToggle = { if (running) ListenService.stop(this) else tryListen() },
                onVolume = ::setVolume,
                onCloseAlert = { Live.alert.value = null },
                onSettings = { settings = true },
                sound = sound,
                noiseAvailable = noiseAvailable,
                onSound = ::setSound,
            )
        }
        UpdateDialog(updates)
    }

    /** Sonido (beta 5). El reductor de ruido cambia el micrófono, así que reinicia el audio; lo demás va en vivo. */
    private fun setSound(s: app.orejon.audio.Sound) {
        val restart = s.noise != Live.sound.value.noise
        Prefs.sound = s
        if (restart) ListenService.restart(this)
    }

    private fun setVolume(v: Float) {
        Live.volume.value = v
        Prefs.volume = v
        // Aviso de volumen alto, una sola vez y en pantalla (REQUISITOS §8)
        if (v >= Prefs.LOUD && !Prefs.warnedLoud) {
            Prefs.warnedLoud = true
            Live.show(Alert.Kind.WARN, R.string.alert_loud)
        }
    }

    private fun tryListen() {
        if (Routes.best(this) == null) {
            Live.show(Alert.Kind.WARN, R.string.alert_no_headphones)
            Buzz.alert(this)
            return
        }
        val need = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT >= 31 && Prefs.mic == MicKind.BLUETOOTH) add(Manifest.permission.BLUETOOTH_CONNECT)
        }.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        when {
            need.isEmpty() -> startListening()
            Manifest.permission.RECORD_AUDIO in need && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) &&
                getSharedPreferences("orejon", 0).getBoolean("asked_mic", false) -> {
                // Android ya no deja volver a preguntar: abrir los ajustes de la app.
                Live.show(Alert.Kind.ERROR, R.string.alert_no_mic_permission)
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
            else -> {
                getSharedPreferences("orejon", 0).edit().putBoolean("asked_mic", true).apply()
                askPermissions.launch(need.toTypedArray())
            }
        }
    }

    private fun startListening() {
        if (Live.alert.value?.kind != Alert.Kind.INFO) Live.alert.value = null
        ListenService.start(this)
    }

    private fun refresh() {
        Live.output.value = Routes.output(this)
        Live.mics.value = Routes.mics(this, getString(R.string.input_phone))
    }

    /** Eligió otro micrófono: se guarda y, si está escuchando, se vuelve a arrancar con ese. */
    private fun pickMic(k: MicKind) {
        Prefs.mic = k
        Live.mic.value = k
        if (k == MicKind.BLUETOOTH && Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            askBt.launch(Manifest.permission.BLUETOOTH_CONNECT)
            return
        }
        ListenService.restart(this)
    }

    /** Android 12+: permiso para hablar con el auricular Bluetooth. Si lo niega, se intenta igual. */
    private val askBt = registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        refresh()
        ListenService.restart(this)
    }

    override fun onStart() {
        super.onStart()
        refresh()
        am.registerAudioDeviceCallback(devices, Handler(Looper.getMainLooper()))
    }

    override fun onStop() {
        am.unregisterAudioDeviceCallback(devices)
        super.onStop()
    }
}
