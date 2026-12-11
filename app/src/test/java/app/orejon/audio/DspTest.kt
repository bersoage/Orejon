package app.orejon.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class DspTest {
    private val rate = 48000
    private val ceiling = dbToLin(-3f)

    @Test fun limitadorNuncaPasaElTope() {
        val lim = Limiter(ceiling, 120f, rate)
        // Golpe de 30 dB por encima del máximo (un portazo con toda la ganancia)
        for (i in 0 until rate) {
            val x = 30f * sin(i * 2 * Math.PI * 1000 / rate).toFloat()
            assertTrue("muestra $i", abs(lim.process(x)) <= ceiling + 1e-6f)
        }
    }

    @Test fun limitadorNoTocaLoBajo() {
        val lim = Limiter(ceiling, 120f, rate)
        for (i in 0 until 1000) {
            val x = 0.1f * sin(i * 0.1).toFloat()
            assertEquals(x, lim.process(x), 1e-6f)
        }
    }

    @Test fun limitadorSueltaDespuesDelGolpe() {
        val lim = Limiter(ceiling, 120f, rate)
        repeat(100) { lim.process(5f) }
        assertTrue(lim.reduction < 0.2f)
        repeat(rate) { lim.process(0.01f) } // un segundo de silencio
        assertTrue(lim.reduction > 0.99f)
    }

    @Test fun arrancaEnRampaSinGolpe() {
        val g = GainRamp(rate).apply { prime(4f) }
        val first = g.next(4f)
        assertTrue("primera muestra $first", first < 0.01f)
        var last = first
        repeat((0.3f * rate).toInt()) { val v = g.next(4f); assertTrue(v >= last - 1e-6f); last = v }
        assertEquals(4f, last, 0.05f)
    }

    @Test fun volumenCeroEsSilencio() {
        assertEquals(0f, volumeToGain(0f), 0f)
        assertTrue(volumeToGain(1f) > volumeToGain(0.5f))
    }
}
