package app.orejon.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTimestamp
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
 * Beta 2 (menos atraso): la cola de salida arranca en dos bloques y crece solo si se corta el sonido; si el
 * micrófono se atrasa (sonido acumulado), se tira lo viejo para que siempre suene lo último.
 *
 * [volume] se lee en cada bloque (el deslizador). [onLevel] recibe el nivel 0..1 para el medidor.
 * [onLatency] recibe el atraso aproximado en ms (micrófono + salida), o -1 si Android no lo informa.
 * [onFail] se llama desde el hilo de audio si el micrófono o la salida se caen.
 */
class Engine(
    private val ctx: Context,
    private val volume: () -> Float,
    private val sound: () -> Sound,
    private val onLevel: (Float) -> Unit,
    private val onLatency: (Int) -> Unit,
    private val onBand: (Int) -> Unit,
    private val onNoiseAvailable: (Boolean) -> Unit,
    private val onFail: (Throwable) -> Unit,
) {
    @Volatile private var running = false
    private var thread: Thread? = null

    /** Tope del limitador: -3 dBFS. Fijo; el tope que elige Ber es el del deslizador. */
    private val ceiling = dbToLin(-3f)

    /**
     * Arranca en otro hilo (el micrófono Bluetooth puede tardar unos segundos en conectar).
     * Si algo falla, avisa por [onFail]: [BtMicException] si fue el Bluetooth.
     * [output] es el auricular elegido; [outKind] su tipo; [mic] de dónde escuchar.
     */
    fun start(output: AudioDeviceInfo?, outKind: app.orejon.Output, mic: Mic) {
        if (running) return
        running = true
        thread = Thread({ run(output, outKind, mic) }, "orejon-audio").apply { start() }
    }

    private fun run(output: AudioDeviceInfo?, outKind: app.orejon.Output, mic: Mic) {
        val am = ctx.getSystemService(AudioManager::class.java)
        val bt = mic.kind == MicKind.BLUETOOTH
        try {
            if (bt) Bt.on(ctx, am)
            if (!running) return
            open(am, output, outKind, mic)
        } catch (e: Throwable) {
            if (running) { running = false; onFail(e) }
        } finally {
            if (bt) Bt.off(am) // siempre: que el teléfono no quede en modo llamada
        }
    }

    @SuppressLint("MissingPermission") // el servicio solo arranca con el permiso del micrófono concedido
    private fun open(am: AudioManager, output: AudioDeviceInfo?, outKind: app.orejon.Output, mic: Mic) {
        val rate = am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48000
        val frames = (am.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 256).coerceIn(64, 1024)
        val bt = mic.kind == MicKind.BLUETOOTH
        // Micrófono y salida en el mismo auricular Bluetooth: el sonido también va por el modo llamada.
        val callOut = bt && outKind == app.orejon.Output.BLUETOOTH

        val inFmt = AudioFormat.Builder().setSampleRate(rate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()
        val minIn = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val noise = sound().noise
        // Bluetooth: VOICE_RECOGNITION, sin los filtros de llamada que dejaban la voz robótica (beta 4).
        // Teléfono/USB con el reductor apagado (beta 5): micrófono crudo, que escucha lo lejano; el modo voz
        // (VOICE_RECOGNITION) trata lo que está lejos como ruido y solo deja pasar lo que está pegado.
        val raw = am.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
        val source = when {
            bt || noise -> MediaRecorder.AudioSource.VOICE_RECOGNITION
            raw -> MediaRecorder.AudioSource.UNPROCESSED
            else -> MediaRecorder.AudioSource.MIC
        }
        val rec = AudioRecord.Builder()
            .setAudioSource(source)
            .setAudioFormat(inFmt)
            .setBufferSizeInBytes(maxOf(minIn, frames * 2 * 4))
            .build()

        val outFmt = AudioFormat.Builder().setSampleRate(rate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
        val minOut = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(if (callOut) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
                )
                .setAudioFormat(outFmt)
                .setBufferSizeInBytes(maxOf(minOut, frames * 4 * 8)) // lugar para crecer; lo que se usa lo fija bufferSizeInFrames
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
        // Con todo por el mismo Bluetooth, el modo llamada ya manda el sonido ahí: no forzar el auricular de música.
        if (output != null && !callOut) track.setPreferredDevice(output)
        // Bluetooth: el micrófono de llamada del auricular (el de la lista de Android 12+ es la salida, no sirve acá).
        val inDev = if (bt) Routes.btMicInput(ctx) else (mic.dev ?: Routes.phoneMic(ctx))
        inDev?.let { rec.setPreferredDevice(it) }
        // Cola de salida mínima: dos bloques. Si se corta, el hilo la agranda de a un bloque.
        track.bufferSizeInFrames = (frames * 2).coerceAtMost(track.bufferCapacityInFrames)
        Log.i(TAG, "micrófono: ${mic.kind} ${mic.name}, fuente $source")

        // Reductor de ruido del propio teléfono (beta 5): se prende y apaga en vivo desde el bucle.
        val ns = if (noise && android.media.audiofx.NoiseSuppressor.isAvailable())
            runCatching { android.media.audiofx.NoiseSuppressor.create(rec.audioSessionId) }.getOrNull() else null
        if (noise) onNoiseAvailable(ns != null)
        try {
            loop(rec, track, rate, frames, ns)
        } finally {
            ns?.release()
        }
    }

    private fun loop(rec: AudioRecord, track: AudioTrack, rate: Int, frames: Int, ns: android.media.audiofx.NoiseSuppressor?) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val inBuf = ShortArray(frames)
        val outBuf = ShortArray(frames * 2)
        val limiter = Limiter(ceiling, releaseMs = 120f, sampleRate = rate)
        val gain = GainRamp(rate).apply { prime(volumeToGain(volume())) }
        var meterAcc = 0.0
        var meterN = 0
        var written = 0L // muestras escritas en la salida
        var read = 0L // muestras leídas (o tiradas) del micrófono
        var underruns = 0
        // Cola de salida que queremos (en muestras). No confiamos en bufferSizeInFrames: hay equipos que lo ignoran.
        var want = frames * 2
        val outTs = AudioTimestamp()
        val inTs = AudioTimestamp()
        val scrap = ShortArray(frames)
        val blockMs = frames * 1000.0 / rate
        val band = BandMeter(rate)
        val lowCut = HighPass(100f, 0.707f, rate)
        val gate = Gate(rate)
        var eqPreset: EqPreset? = null
        var eq = emptyArray<Biquad>()
        var nsOn: Boolean? = null
        // Si el micrófono acumula más que esto, se tira lo viejo
        val maxInMs = maxOf(30.0, blockMs * 3)
        try {
            rec.startRecording()
            track.play()
            Log.i(TAG, "escuchando: $rate Hz, bloques de $frames, cola ${track.bufferSizeInFrames}/${track.bufferCapacityInFrames}, salida ${track.routedDevice?.productName}")
            while (running) {
                val n = rec.read(inBuf, 0, frames)
                if (n < 0) throw IllegalStateException("el micrófono devolvió $n")
                if (n == 0) continue
                read += n
                val target = volumeToGain(volume())
                val snd = sound()
                if (snd.eq != eqPreset) { eqPreset = snd.eq; eq = snd.eq.filters(rate) }
                if (ns != null && nsOn == null) { nsOn = true; runCatching { ns.enabled = true } }
                val (gl, gr) = balanceGains(snd.balance)
                for (i in 0 until n) {
                    val x = inBuf[i] / 32768f
                    meterAcc += x * x
                    band.process(x)
                    // Cadena: corte de graves → ecualizador → silencio limpio → volumen → limitador (siempre)
                    var v = if (snd.lowCut) lowCut.process(x) else x
                    for (f in eq) v = f.process(v)
                    if (snd.gate) v = gate.process(v)
                    val y = limiter.process(v * gain.next(target))
                    outBuf[2 * i] = (y * gl * 32767f).toInt().toShort()
                    outBuf[2 * i + 1] = (y * gr * 32767f).toInt().toShort()
                }
                // Si en la cola ya hay más de lo que queremos, este bloque se tira: siempre suena lo último.
                val queued = written - (track.playbackHeadPosition.toLong() and 0xFFFFFFFFL)
                if (queued <= want) {
                    val w = track.write(outBuf, 0, n * 2)
                    if (w < 0) throw IllegalStateException("la salida devolvió $w")
                    written += w / 2
                }
                band.endBlock(n)
                meterN += n
                if (meterN >= rate / 20) { // 20 veces por segundo alcanza para el anillo y el atraso
                    onLevel(meterLevel(sqrt(meterAcc / meterN).toFloat()))
                    onBand(band.result())
                    meterAcc = 0.0; meterN = 0

                    // Si se cortó el sonido, la cola era muy corta para este teléfono: un bloque más.
                    val u = track.underrunCount
                    if (u > underruns) {
                        underruns = u
                        if (want + frames <= track.bufferCapacityInFrames) {
                            want += frames
                            track.bufferSizeInFrames = want
                            Log.i(TAG, "cortes de sonido: $u, cola ahora $want")
                        }
                    }

                    val now = System.nanoTime()
                    // Atraso del micrófono: cuánto hace que se captó lo último que leímos
                    var inMs = -1.0
                    if (rec.getTimestamp(inTs, AudioTimestamp.TIMEBASE_MONOTONIC) == AudioRecord.SUCCESS) {
                        val capturedAt = inTs.nanoTime + (read - inTs.framePosition) * 1e9 / rate
                        inMs = (now - capturedAt) / 1e6
                        if (inMs > maxInMs) {
                            // Sonido acumulado: tirar lo viejo para volver a estar al día
                            var drop = ((inMs - blockMs) * rate / 1000).toInt()
                            while (drop > 0) {
                                val d = rec.read(scrap, 0, minOf(drop, frames), AudioRecord.READ_NON_BLOCKING)
                                if (d <= 0) break
                                read += d; drop -= d
                            }
                        }
                    }
                    // Atraso de la salida: lo escrito que todavía no sonó
                    var outMs = -1.0
                    if (track.getTimestamp(outTs)) {
                        val played = outTs.framePosition + (now - outTs.nanoTime) * rate / 1e9
                        outMs = (written - played) * 1000.0 / rate
                    }
                    onLatency(if (inMs >= 0 && outMs >= 0) (inMs.coerceAtMost(maxInMs) + outMs).toInt() else -1)
                }
            }
        } catch (e: Throwable) {
            if (running) { running = false; onFail(e) }
        } finally {
            runCatching { rec.stop() }; rec.release()
            runCatching { track.pause(); track.flush(); track.stop() }; track.release()
            onLevel(0f)
            onLatency(-1)
            onBand(0)
        }
    }

    fun stop() {
        running = false
        thread?.join(2000) // incluye devolver el Bluetooth a la normalidad
        thread = null
    }

    private companion object { const val TAG = "Orejon" }
}
