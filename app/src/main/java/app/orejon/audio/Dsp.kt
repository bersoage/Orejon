package app.orejon.audio

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

/** dB a factor lineal. */
fun dbToLin(db: Float): Float = 10f.pow(db / 20f)

/** Factor lineal (o nivel 0..1) a dB. Cero da -120. */
fun linToDb(x: Float): Float = if (x <= 1e-6f) -120f else 20f * log10(x)

/**
 * Limitador de seguridad. Siempre prendido, no se puede apagar (CLAUDE.md: reglas que no se negocian).
 * Ataque instantáneo: ninguna muestra pasa nunca de [ceiling]. Suelta despacio ([releaseMs]) para que no "bombee".
 */
class Limiter(private val ceiling: Float, releaseMs: Float, sampleRate: Int) {
    private val release = 1f - kotlin.math.exp(-1f / (releaseMs / 1000f * sampleRate))
    private var env = 1f

    /** Cuánto está bajando ahora (1 = nada). */
    val reduction: Float get() = env

    fun process(x: Float): Float {
        val a = abs(x)
        val need = if (a > ceiling) ceiling / a else 1f
        env = if (need < env) need else env + (1f - env) * release
        if (env > need) env = need
        // Red de seguridad por si algún redondeo se pasa: recorte duro en el tope.
        return (x * env).coerceIn(-ceiling, ceiling)
    }
}

/**
 * Ganancia con rampa: al arrancar sube de 0 al valor pedido en [rampMs] (nunca un golpe al empezar),
 * y los cambios del deslizador se suavizan para que no hagan "clic".
 */
class GainRamp(private val sampleRate: Int, rampMs: Float = 300f, smoothMs: Float = 50f) {
    private val rampLen = (rampMs / 1000f * sampleRate).toInt().coerceAtLeast(1)
    private val smooth = 1f - kotlin.math.exp(-1f / (smoothMs / 1000f * sampleRate))
    private var pos = 0
    private var current = 0f

    /** Factor para la próxima muestra, yendo hacia [target] (lineal). */
    fun next(target: Float): Float {
        current += (target - current) * smooth
        if (pos < rampLen) {
            pos++
            return current * pos / rampLen
        }
        return current
    }

    /** Vuelve a empezar: la próxima muestra arranca la rampa desde 0 hacia [target]. */
    fun prime(target: Float) { current = target; pos = 0 }
}

/** Volumen del deslizador (0..1) a ganancia en dB: de -30 dB a +24 dB. Cero es silencio. */
fun volumeToGain(v: Float): Float = if (v <= 0.001f) 0f else dbToLin(-30f + 54f * v.coerceIn(0f, 1f))

/** Nivel de entrada (RMS lineal) a 0..1 para el medidor: de -60 dBFS a 0 dBFS. */
fun meterLevel(rms: Float): Float = ((linToDb(rms) + 60f) / 60f).coerceIn(0f, 1f)
