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

/** Filtro biquad (RBJ), pasa altos. */
class HighPass(freq: Float, q: Float, sampleRate: Int) {
    private val b0: Float; private val b1: Float; private val b2: Float; private val a1: Float; private val a2: Float
    private var z1 = 0f; private var z2 = 0f

    init {
        val w = 2.0 * Math.PI * freq / sampleRate
        val cs = kotlin.math.cos(w); val alpha = kotlin.math.sin(w) / (2 * q)
        val a0 = 1 + alpha
        b0 = ((1 + cs) / 2 / a0).toFloat(); b1 = (-(1 + cs) / a0).toFloat(); b2 = b0
        a1 = (-2 * cs / a0).toFloat(); a2 = ((1 - alpha) / a0).toFloat()
    }

    fun process(x: Float): Float {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }
}

/** Pasa altos Butterworth de orden 8 (cuatro biquads): corta en seco, para medir qué hay arriba de [freq]. */
class SteepHighPass(freq: Float, sampleRate: Int) {
    private val stages = floatArrayOf(0.5098f, 0.6013f, 0.9000f, 2.5629f).map { HighPass(freq, it, sampleRate) }
    fun process(x: Float): Float { var y = x; for (s in stages) y = s.process(y); return y }
}

/**
 * Qué calidad trae de verdad el micrófono (beta 4): Android no lo dice, así que se mide del sonido.
 * Mientras alguien habla, mira cuánta energía hay arriba de 6 kHz y de 11 kHz.
 * Resultado: 8 (llamada angosta, hasta ~4 kHz), 16 (llamada buena, hasta ~8 kHz), 48 (completa) o 0 (no se sabe aún).
 */
class BandMeter(private val sampleRate: Int) {
    private val hp6 = SteepHighPass(6000f, sampleRate)
    private val hp11 = if (sampleRate > 24000) SteepHighPass(11000f, sampleRate) else null
    private var bTot = 0.0; private var b6 = 0.0; private var b11 = 0.0
    private var tot = 0.0; private var e6 = 0.0; private var e11 = 0.0
    private var heard = 0 // muestras con voz acumuladas

    fun process(x: Float) {
        bTot += x * x
        val a = hp6.process(x); b6 += a * a
        hp11?.let { val b = it.process(x); b11 += b * b }
    }

    /** Fin de un bloque de [n] muestras: cuenta solo si había sonido (no silencio). */
    fun endBlock(n: Int) {
        if (n > 0 && bTot / n > 1e-5) { // más de -50 dBFS
            tot += bTot; e6 += b6; e11 += b11; heard += n
            if (heard > sampleRate * 4) { tot *= 0.5; e6 *= 0.5; e11 *= 0.5; heard /= 2 } // olvida lo viejo de a poco
        }
        bTot = 0.0; b6 = 0.0; b11 = 0.0
    }

    fun result(): Int {
        if (heard < sampleRate / 2 || tot <= 0) return 0 // medio segundo de voz para opinar
        return when {
            e6 / tot < 3e-5 -> 8
            // Lo de arriba de 6 kHz, ¿llega a pasar los 11 kHz? En llamada buena (hasta ~8 kHz) casi nada.
            hp11 == null || e11 / e6 < 0.01 -> 16
            else -> 48
        }
    }
}

/** Filtro biquad genérico (RBJ). Beta 5: ecualizador y corte de graves. */
class Biquad private constructor(
    private val b0: Float, private val b1: Float, private val b2: Float,
    private val a1: Float, private val a2: Float,
) {
    private var z1 = 0f; private var z2 = 0f

    fun process(x: Float): Float {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    companion object {
        private fun make(b0: Double, b1: Double, b2: Double, a0: Double, a1: Double, a2: Double) =
            Biquad((b0 / a0).toFloat(), (b1 / a0).toFloat(), (b2 / a0).toFloat(), (a1 / a0).toFloat(), (a2 / a0).toFloat())

        /** Realce o recorte de [db] alrededor de [freq]. */
        fun peaking(freq: Float, q: Float, db: Float, rate: Int): Biquad {
            val a = 10.0.pow(db / 40.0); val w = 2 * Math.PI * freq / rate
            val cs = kotlin.math.cos(w); val al = kotlin.math.sin(w) / (2 * q)
            return make(1 + al * a, -2 * cs, 1 - al * a, 1 + al / a, -2 * cs, 1 - al / a)
        }

        /** Sube o baja [db] todo lo que está por debajo de [freq]. */
        fun lowShelf(freq: Float, db: Float, rate: Int): Biquad {
            val a = 10.0.pow(db / 40.0); val w = 2 * Math.PI * freq / rate
            val cs = kotlin.math.cos(w); val al = kotlin.math.sin(w) / 2 * kotlin.math.sqrt(2.0)
            val sa = 2 * kotlin.math.sqrt(a) * al
            return make(
                a * ((a + 1) - (a - 1) * cs + sa), 2 * a * ((a - 1) - (a + 1) * cs), a * ((a + 1) - (a - 1) * cs - sa),
                (a + 1) + (a - 1) * cs + sa, -2 * ((a - 1) + (a + 1) * cs), (a + 1) + (a - 1) * cs - sa,
            )
        }

        /** Sube o baja [db] todo lo que está por encima de [freq]. */
        fun highShelf(freq: Float, db: Float, rate: Int): Biquad {
            val a = 10.0.pow(db / 40.0); val w = 2 * Math.PI * freq / rate
            val cs = kotlin.math.cos(w); val al = kotlin.math.sin(w) / 2 * kotlin.math.sqrt(2.0)
            val sa = 2 * kotlin.math.sqrt(a) * al
            return make(
                a * ((a + 1) + (a - 1) * cs + sa), -2 * a * ((a - 1) + (a + 1) * cs), a * ((a + 1) + (a - 1) * cs - sa),
                (a + 1) - (a - 1) * cs + sa, 2 * ((a - 1) - (a + 1) * cs), (a + 1) - (a - 1) * cs - sa,
            )
        }
    }
}

/** Atajos de ecualizador (beta 5). */
enum class EqPreset { VOICES, TREBLE, STREET, FLAT;

    fun filters(rate: Int): Array<Biquad> = when (this) {
        VOICES -> arrayOf(Biquad.lowShelf(250f, -6f, rate), Biquad.peaking(2000f, 0.8f, 6f, rate))
        TREBLE -> arrayOf(Biquad.highShelf(2000f, 10f, rate), Biquad.peaking(4000f, 1f, 4f, rate))
        STREET -> arrayOf(Biquad.lowShelf(300f, -10f, rate), Biquad.peaking(2500f, 1f, 6f, rate))
        FLAT -> emptyArray()
    }
}

/**
 * "Silencio limpio" (beta 5): expansor hacia abajo. Por debajo de [thresholdDb] baja el sonido de a 1:3, hasta
 * [floorDb] como mucho. Abre rápido (no se come el principio de las palabras) y cierra lento (no corta las colas).
 */
class Gate(sampleRate: Int, private val thresholdDb: Float = -50f, private val floorDb: Float = -24f) {
    private val att = kotlin.math.exp(-1.0 / (0.002 * sampleRate)).toFloat()
    private val rel = kotlin.math.exp(-1.0 / (0.100 * sampleRate)).toFloat()
    private val gAtt = kotlin.math.exp(-1.0 / (0.003 * sampleRate)).toFloat()
    private val gRel = kotlin.math.exp(-1.0 / (0.150 * sampleRate)).toFloat()
    private var env = 0f
    private var g = 1f

    fun process(x: Float): Float {
        val a = abs(x)
        env = if (a > env) att * env + (1 - att) * a else rel * env + (1 - rel) * a
        val under = thresholdDb - linToDb(env)
        val want = if (under <= 0f) 1f else dbToLin(maxOf(floorDb, -2f * under)) // 1:3 → baja 2 dB por cada dB
        g = if (want > g) gAtt * g + (1 - gAtt) * want else gRel * g + (1 - gRel) * want
        return x * g
    }
}

/** Balance izquierda/derecha: -1 (todo izquierda) .. 1 (todo derecha). Nunca sube, solo baja el otro lado. */
fun balanceGains(b: Float): Pair<Float, Float> {
    val c = b.coerceIn(-1f, 1f)
    return Pair(if (c > 0) 1f - c else 1f, if (c < 0) 1f + c else 1f)
}

/** Ajustes de sonido (beta 5). El motor los lee en cada bloque. */
data class Sound(
    val noise: Boolean = false,
    val gate: Boolean = false,
    val lowCut: Boolean = true,
    val eq: EqPreset = EqPreset.VOICES,
    val balance: Float = 0f,
)
