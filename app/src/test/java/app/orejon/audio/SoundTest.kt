package app.orejon.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class SoundTest {
    private val rate = 48000

    /** Ganancia en dB de una cadena de filtros para un seno de [freq] Hz (después de asentarse). */
    private fun gainDb(freq: Float, f: (Float) -> Float): Float {
        var acc = 0.0; var n = 0
        for (i in 0 until rate) {
            val y = f(sin(2 * PI * freq * i / rate).toFloat())
            if (i > rate / 2) { acc += y * y; n++ }
        }
        return linToDb(sqrt(acc / n).toFloat() * sqrt(2f))
    }

    @Test fun picoSubeLoQueDice() {
        val b = Biquad.peaking(2000f, 0.8f, 6f, rate)
        assertEquals(6f, gainDb(2000f) { b.process(it) }, 0.3f)
        val c = Biquad.peaking(2000f, 0.8f, 6f, rate)
        assertEquals(0f, gainDb(100f) { c.process(it) }, 0.5f)
    }

    @Test fun estantesBajosYAltos() {
        val lo = Biquad.lowShelf(300f, -10f, rate)
        assertEquals(-10f, gainDb(40f) { lo.process(it) }, 0.5f)
        val hi = Biquad.highShelf(2000f, 10f, rate)
        assertEquals(10f, gainDb(12000f) { hi.process(it) }, 0.7f)
    }

    @Test fun planoNoHaceNada() = assertEquals(0, EqPreset.FLAT.filters(rate).size)

    @Test fun silencioLimpioBajaLoFlojoYDejaLoFuerte() {
        val g = Gate(rate)
        val flojo = gainDb(1000f) { g.process(it * dbToLin(-65f)) } + 65f
        assertTrue("flojo bajó $flojo dB", flojo < -20f)
        val g2 = Gate(rate)
        val fuerte = gainDb(1000f) { g2.process(it * dbToLin(-20f)) } + 20f
        assertEquals(0f, fuerte, 0.3f)
    }

    @Test fun balance() {
        assertEquals(Pair(1f, 1f), balanceGains(0f))
        assertEquals(Pair(1f, 0.5f), balanceGains(-0.5f))
        assertEquals(Pair(0f, 1f), balanceGains(1f))
        assertEquals(Pair(1f, 0f), balanceGains(-3f))
    }
}
