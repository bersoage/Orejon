package app.orejon.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Process
import android.util.Log
import kotlin.math.sqrt

/**
 * Motor de audio (docs/ARQUITECTURA.md §2): un hilo de prioridad alta que lee el micrófono, procesa y escribe en
 * los auriculares. Beta 1: micrófono del teléfono → ganancia con rampa → limitador → auriculares (estéreo, mismo
 * sonido en los dos oídos).
 *
 * [volume] se lee en cada bloque (el deslizador). [onLevel] recibe el nivel 0..1 para el medidor.
 * [onFail] se llama desde el hilo de audio si el micrófono o la salida se caen.
 */
class Engine(
    private val ctx: Context,
    private val volume: () -> Float,
    private val onLevel: (Float) -> Unit,
    private val onFail: (Throwable) -> Unit,
) {
    @Volatile private var running = false
    private var thread: Thread? = null

    /** Tope del limitador: -3 dBFS. Fijo; el tope que elige Ber es el del deslizador. */
    private val ceiling = dbToLin(-3f)

    @SuppressLint("MissingPermission") // el servicio solo arranca con el permiso del micrófono concedido
    fun start(output: AudioDeviceInfo?) {
        if (running) return
        val am = ctx.getSystemService(AudioManager::class.java)
        val rate = am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48000
        val frames = (am.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 256).coerceIn(64, 1024)

        val inFmt = AudioFormat.Builder().setSampleRate(rate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()
        val minIn = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord.Builder()
            .setAudioSource(MediaRecorder.AudioSource.MIC) // probar VOICE_RECOGNITION / UNPROCESSED en el Xiaomi
            .setAudioFormat(inFmt)
            .setBufferSizeInBytes(maxOf(minIn, frames * 2 * 4))
            .build()

        val outFmt = AudioFormat.Builder().setSampleRate(rate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
        val minOut = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
                )
                .setAudioFormat(outFmt)
                .setBufferSizeInBytes(minOut)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
        } catch (e: Exception) {
            rec.release(); throw e
        }
        if (rec.state != AudioRecord.STATE_INITIALIZED || track.state != AudioTrack.STATE_INITIALIZED) {
            rec.release(); track.release()
            throw IllegalStateException("audio no inicializado (mic ${rec.state}, salida ${track.state})")
        }
        if (output != null) track.setPreferredDevice(output)

        running = true
        thread = Thread({ loop(rec, track, rate, frames) }, "orejon-audio").apply { start() }
    }

    private fun loop(rec: AudioRecord, track: AudioTrack, rate: Int, frames: Int) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val inBuf = ShortArray(frames)
        val outBuf = ShortArray(frames * 2)
        val limiter = Limiter(ceiling, releaseMs = 120f, sampleRate = rate)
        val gain = GainRamp(rate).apply { prime(volumeToGain(volume())) }
        var meterAcc = 0.0
        var meterN = 0
        try {
            rec.startRecording()
            track.play()
            Log.i(TAG, "escuchando: $rate Hz, bloques de $frames, salida ${track.routedDevice?.productName}")
            while (running) {
                val n = rec.read(inBuf, 0, frames)
                if (n < 0) throw IllegalStateException("el micrófono devolvió $n")
                if (n == 0) continue
                val target = volumeToGain(volume())
                for (i in 0 until n) {
                    val x = inBuf[i] / 32768f
                    meterAcc += x * x
                    val y = limiter.process(x * gain.next(target))
                    val s = (y * 32767f).toInt().toShort()
                    outBuf[2 * i] = s
                    outBuf[2 * i + 1] = s
                }
                meterN += n
                if (meterN >= rate / 20) { // 20 veces por segundo alcanza para el anillo
                    onLevel(meterLevel(sqrt(meterAcc / meterN).toFloat()))
                    meterAcc = 0.0; meterN = 0
                }
                val w = track.write(outBuf, 0, n * 2)
                if (w < 0) throw IllegalStateException("la salida devolvió $w")
            }
        } catch (e: Throwable) {
            if (running) { running = false; onFail(e) }
        } finally {
            runCatching { rec.stop() }; rec.release()
            runCatching { track.pause(); track.flush(); track.stop() }; track.release()
            onLevel(0f)
        }
    }

    fun stop() {
        running = false
        thread?.join(500)
        thread = null
    }

    private companion object { const val TAG = "Orejon" }
}
