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

class BandMeterTest {
    private val rate = 48000

    private fun measure(freqs: List<Double>): Int {
        val m = BandMeter(rate)
        val block = 240
        var t = 0
        repeat(rate * 2 / block) {
            for (i in 0 until block) {
                var x = 0.0
                for (f in freqs) x += 0.05 * kotlin.math.sin(2 * Math.PI * f * t / rate)
                m.process(x.toFloat()); t++
            }
            m.endBlock(block)
        }
        return m.result()
    }

    @Test fun llamadaAngosta() = org.junit.Assert.assertEquals(8, measure(listOf(300.0, 800.0, 1500.0, 2500.0, 3300.0)))
    @Test fun llamadaBuena() = org.junit.Assert.assertEquals(16, measure(listOf(300.0, 1500.0, 3300.0, 6500.0, 7500.0)))
    @Test fun completa() = org.junit.Assert.assertEquals(48, measure(listOf(300.0, 1500.0, 7500.0, 12000.0)))
    @Test fun silencioNoOpina() {
        val m = BandMeter(rate)
        repeat(400) { repeat(240) { m.process(0f) }; m.endBlock(240) }
        org.junit.Assert.assertEquals(0, m.result())
    }
}
