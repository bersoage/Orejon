package app.orejon.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orejon.R
import app.orejon.audio.EqPreset
import app.orejon.audio.Sound
import kotlin.math.abs
import kotlin.math.roundToInt

/** Pantalla principal (beta 5): atajos de ecualizador, reductor de ruido y silencio limpio. */
@Composable
fun SoundControls(sound: Sound, noiseAvailable: Boolean, onSound: (Sound) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.eq_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (p in EqPreset.entries) {
                FilterChip(
                    selected = sound.eq == p,
                    onClick = { onSound(sound.copy(eq = p)) },
                    label = {
                        Text(
                            stringResource(eqName(p)), fontSize = 15.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Toggle(stringResource(R.string.noise_reducer), stringResource(R.string.noise_reducer_help), sound.noise) {
            onSound(sound.copy(noise = it))
        }
        if (sound.noise && !noiseAvailable) {
            Text(stringResource(R.string.noise_unavailable), color = O.Atencion, fontSize = 14.sp)
        }
        Toggle(stringResource(R.string.gate), stringResource(R.string.gate_help), sound.gate) {
            onSound(sound.copy(gate = it))
        }
    }
}

/** Ajustes (beta 5): corte de graves y balance. */
@Composable
fun SoundSettings(sound: Sound, onSound: (Sound) -> Unit) {
    Toggle(stringResource(R.string.low_cut), stringResource(R.string.low_cut_help), sound.lowCut) {
        onSound(sound.copy(lowCut = it))
    }
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.balance), fontSize = 18.sp, modifier = Modifier.weight(1f))
        val pct = (abs(sound.balance) * 100).roundToInt()
        Text(
            when {
                pct == 0 -> stringResource(R.string.balance_center)
                sound.balance < 0 -> stringResource(R.string.balance_left, pct)
                else -> stringResource(R.string.balance_right, pct)
            },
            fontSize = 18.sp, fontWeight = FontWeight.Bold,
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.left_short), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Slider(
            value = sound.balance,
            // Se pega al centro cerca del medio, que con el dedo es difícil acertarle
            onValueChange = { onSound(sound.copy(balance = if (abs(it) < 0.04f) 0f else it)) },
            valueRange = -1f..1f,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.right_short), fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
    OutlinedButton(onClick = { onSound(sound.copy(balance = 0f)) }, enabled = sound.balance != 0f) {
        Text(stringResource(R.string.balance_center), fontSize = 16.sp)
    }
}

@Composable
private fun Toggle(title: String, help: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 18.sp)
            Text(help, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = on, onCheckedChange = onChange)
    }
}

private fun eqName(p: EqPreset) = when (p) {
    EqPreset.VOICES -> R.string.eq_voices
    EqPreset.TREBLE -> R.string.eq_treble
    EqPreset.STREET -> R.string.eq_street
    EqPreset.FLAT -> R.string.eq_flat
}
