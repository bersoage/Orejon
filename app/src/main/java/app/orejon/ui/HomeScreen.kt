package app.orejon.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HeadsetOff
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orejon.Alert
import app.orejon.ListenService
import app.orejon.Output
import app.orejon.R

@Composable
fun HomeScreen(
    running: Boolean,
    level: Float,
    latency: Int,
    output: Output,
    volume: Float,
    cap: Float,
    alert: Alert?,
    onToggle: () -> Unit,
    onVolume: (Float) -> Unit,
    onCloseAlert: () -> Unit,
    onSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onSettings, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Filled.Settings, stringResource(R.string.settings), modifier = Modifier.size(32.dp))
            }
        }

        if (alert != null) {
            Spacer(Modifier.height(8.dp))
            Banner(alert, onCloseAlert)
        }

        Spacer(Modifier.height(16.dp))
        RouteLine(output)
        if (output == Output.BLUETOOTH) {
            Spacer(Modifier.height(8.dp))
            Hint(Icons.Filled.Warning, stringResource(R.string.bt_delay), O.Atencion)
        }

        Spacer(Modifier.height(24.dp))
        BigButton(running, level, onToggle)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(if (running) R.string.state_listening else R.string.state_paused),
            style = MaterialTheme.typography.titleLarge,
            color = if (running) O.Escuchando else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (running) Latency(latency, output)

        Spacer(Modifier.height(28.dp))
        VolumeSlider(volume, cap, onVolume)
    }
}

/** «🎤 Teléfono → 🎧 Cable»: de dónde escucha y por dónde sale, en una línea. */
@Composable
private fun RouteLine(output: Output) {
    val outIcon = when (output) {
        Output.WIRED -> Icons.Filled.Headphones
        Output.USB -> Icons.Filled.Usb
        Output.BLUETOOTH -> Icons.Filled.Bluetooth
        Output.NONE -> Icons.Filled.HeadsetOff
    }
    val none = output == Output.NONE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.Mic, null, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.input_phone), fontSize = 18.sp)
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.padding(horizontal = 10.dp).size(24.dp))
        Icon(outIcon, null, modifier = Modifier.size(28.dp), tint = if (none) O.Atencion else MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(ListenService.outputName(output)),
            fontSize = 18.sp,
            color = if (none) O.Atencion else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (none) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun Hint(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = color, fontSize = 16.sp)
    }
}

/**
 * El botón gigante. El anillo de afuera es el medidor: se infla con lo que entra por el micrófono.
 * Si se mueve, está oyendo; si queda quieto, algo anda mal.
 */
@Composable
private fun BigButton(running: Boolean, level: Float, onToggle: () -> Unit) {
    val ring by animateFloatAsState(if (running) level else 0f, tween(60), label = "anillo")
    val label = stringResource(if (running) R.string.stop else R.string.listen)
    BoxWithConstraints(Modifier.fillMaxWidth(0.82f).aspectRatio(1f), contentAlignment = Alignment.Center) {
        val ringColor = if (running) O.Escuchando else MaterialTheme.colorScheme.surfaceVariant
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val inner = r * 0.80f
            // Pista del anillo
            drawCircle(ringColor.copy(alpha = 0.18f), radius = r - 2f, center = Offset(size.width / 2, size.height / 2))
            // Lo que entra: de 0 al borde
            val w = (r - inner) * (0.15f + 0.85f * ring)
            drawCircle(ringColor, radius = inner + w / 2f, center = Offset(size.width / 2, size.height / 2), style = Stroke(width = w))
        }
        Button(
            onClick = onToggle,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (running) O.EscuchandoOscuro else MaterialTheme.colorScheme.primary,
                contentColor = if (running) Color.White else MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.size(maxWidth * 0.78f).semantics { contentDescription = label },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (running) Icons.Filled.Stop else Icons.Filled.Hearing, null, modifier = Modifier.size(64.dp))
                Spacer(Modifier.height(4.dp))
                Text(label.uppercase(), fontSize = 30.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            }
        }
    }
}

/**
 * Atraso aproximado (beta 2), para comparar cable contra Bluetooth con números.
 * Hasta 60 ms casi no se nota; más de 150 ms complica leer los labios.
 */
@Composable
private fun Latency(ms: Int, output: Output) {
    val known = ms >= 0
    val color = when {
        !known -> MaterialTheme.colorScheme.onSurfaceVariant
        ms <= 60 -> O.Escuchando
        ms <= 150 -> O.Atencion
        else -> O.Error
    }
    Text(
        if (known) stringResource(R.string.latency_ms, ms) else stringResource(R.string.latency_unknown),
        color = color,
        fontSize = 18.sp,
        modifier = Modifier.padding(top = 4.dp),
    )
    if (known && ms > 150 && output == Output.BLUETOOTH) {
        Text(
            stringResource(R.string.latency_try_wired),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** Volumen con tope: el deslizador no pasa de la raya roja (el tope se cambia en Ajustes). */
@Composable
private fun VolumeSlider(volume: Float, cap: Float, onVolume: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.volume), fontSize = 20.sp, modifier = Modifier.weight(1f))
            Text("${(volume * 100).toInt()} %", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.CenterStart) {
            val trackWidth = maxWidth
            Slider(
                value = volume,
                onValueChange = { onVolume(it.coerceAtMost(cap)) },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            // Raya del tope (el deslizador de Material deja ~10 dp a cada lado para el botón)
            val pad = 10.dp
            Box(
                Modifier
                    .padding(start = pad + (trackWidth - pad * 2) * cap - 2.dp)
                    .width(4.dp)
                    .height(36.dp)
                    .background(O.Error, RoundedCornerShape(2.dp)),
            )
        }
        Text(
            stringResource(R.string.cap_label, (cap * 100).toInt()),
            color = O.Error,
            fontSize = 15.sp,
            modifier = Modifier.align(Alignment.End),
        )
    }
}
