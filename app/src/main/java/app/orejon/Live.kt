package app.orejon

import kotlinx.coroutines.flow.MutableStateFlow

/** Por dónde sale el sonido. */
enum class Output { NONE, WIRED, USB, BLUETOOTH }

/** Un aviso en pantalla (Ber es sordo: nunca solo sonido). [id] distingue dos avisos con el mismo texto. */
data class Alert(val kind: Kind, val textRes: Int, val id: Long = System.nanoTime()) {
    enum class Kind { INFO, WARN, ERROR }
}

/** Estado en vivo compartido entre el servicio y la pantalla. */
object Live {
    val running = MutableStateFlow(false)
    /** Nivel de entrada 0..1 (para el anillo del botón). */
    val level = MutableStateFlow(0f)
    /** Atraso aproximado en ms (micrófono + salida), o -1 si no se sabe. */
    val latency = MutableStateFlow(-1)
    /** Calidad que trae el micrófono, medida del sonido: 8, 16 o 48 (kHz), 0 si no se sabe aún. */
    val band = MutableStateFlow(0)
    val output = MutableStateFlow(Output.NONE)
    /** Micrófonos conectados (el del teléfono siempre primero) y el elegido. */
    val mics = MutableStateFlow<List<app.orejon.audio.Mic>>(emptyList())
    val mic = MutableStateFlow(app.orejon.audio.MicKind.PHONE)
    /** Volumen del deslizador 0..1. El motor lo lee en cada bloque. */
    val volume = MutableStateFlow(0.5f)
    /** Reductor de ruido, silencio limpio, corte de graves, ecualizador y balance (beta 5). */
    val sound = MutableStateFlow(app.orejon.audio.Sound())
    /** El teléfono tiene reductor de ruido propio (se sabe al escuchar). */
    val noiseAvailable = MutableStateFlow(true)
    val alert = MutableStateFlow<Alert?>(null)

    fun show(kind: Alert.Kind, textRes: Int) { alert.value = Alert(kind, textRes) }
}
