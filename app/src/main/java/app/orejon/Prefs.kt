package app.orejon

import android.content.Context
import android.content.SharedPreferences

/** Ajustes guardados (docs/ARQUITECTURA.md §6). Nada más se guarda. */
object Prefs {
    private lateinit var p: SharedPreferences

    fun init(c: Context) {
        p = c.getSharedPreferences("orejon", Context.MODE_PRIVATE)
        Live.volume.value = volume.coerceAtMost(cap)
        Live.mic.value = mic
    }

    /** Volumen del deslizador, 0..1. */
    var volume: Float
        get() = p.getFloat("volume", 0.5f)
        set(v) = p.edit().putFloat("volume", v).apply()

    /** De dónde escuchar (beta 3). */
    var mic: app.orejon.audio.MicKind
        get() = runCatching { app.orejon.audio.MicKind.valueOf(p.getString("mic", "PHONE")!!) }.getOrDefault(app.orejon.audio.MicKind.PHONE)
        set(v) = p.edit().putString("mic", v.name).apply()

    /** Tope de volumen: el deslizador no pasa de acá. Entre 0.5 y 1. */
    var cap: Float
        get() = p.getFloat("cap", 0.8f)
        set(v) = p.edit().putFloat("cap", v.coerceIn(CAP_MIN, 1f)).apply()

    /** Ya se avisó una vez del volumen alto (REQUISITOS §8). */
    var warnedLoud: Boolean
        get() = p.getBoolean("warned_loud", false)
        set(v) = p.edit().putBoolean("warned_loud", v).apply()

    const val CAP_MIN = 0.5f
    /** Desde acá se avisa que el volumen está alto. */
    const val LOUD = 0.7f
}
