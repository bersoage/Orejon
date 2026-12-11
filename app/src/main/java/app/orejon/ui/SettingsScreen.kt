package app.orejon.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orejon.Prefs
import app.orejon.R
import app.orejon.update.UpdateState
import app.orejon.update.Updater
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    cap: Float,
    onCap: (Float) -> Unit,
    sound: app.orejon.audio.Sound,
    onSound: (app.orejon.audio.Sound) -> Unit,
    updates: UpdateState,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(56.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), modifier = Modifier.size(30.dp))
            }
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        Section(stringResource(R.string.safety)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.volume_cap), fontSize = 18.sp, modifier = Modifier.weight(1f))
                Text("${(cap * 100).toInt()} %", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = O.Error)
            }
            Slider(value = cap, onValueChange = onCap, valueRange = Prefs.CAP_MIN..1f)
            Text(stringResource(R.string.volume_cap_help), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.limiter_always), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Section(stringResource(R.string.sound)) { SoundSettings(sound, onSound) }

        Section(stringResource(R.string.updates)) {
            Button(onClick = { scope.launch { updates.checkNow() } }, enabled = !updates.checking) {
                Text(stringResource(R.string.check_updates), fontSize = 17.sp)
            }
            updates.message?.let { Text(it, modifier = Modifier.padding(top = 8.dp)) }
        }

        Section(stringResource(R.string.about)) { About() }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(16.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(18.dp))
            .padding(16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/** Firma estándar del proyecto (REGLAS.md 4): texto a la izquierda, ícono grande a la derecha. */
@Composable
private fun About() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.version_space) +
                    (if (Updater.installed > 0) "beta ${Updater.installed}" else stringResource(R.string.dev_low)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.created_by))
            Text(stringResource(R.string.made_in), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Image(painterResource(R.drawable.ic_orejon), contentDescription = null, modifier = Modifier.size(104.dp))
    }
}
