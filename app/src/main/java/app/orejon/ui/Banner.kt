package app.orejon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orejon.Alert
import app.orejon.R

/**
 * Franja de aviso: ancha, de color, con ícono y texto (Ber es sordo: nada solo sonoro, y nada solo por color).
 * Queda hasta que se toca: si estaba mirando para otro lado, no se la pierde.
 */
@Composable
fun Banner(alert: Alert, onClose: () -> Unit) {
    val (bg, icon) = when (alert.kind) {
        Alert.Kind.INFO -> O.Info to Icons.Filled.Info
        Alert.Kind.WARN -> O.Atencion to Icons.Filled.Warning
        Alert.Kind.ERROR -> O.Error to Icons.Filled.Error
    }
    val fg = Color(0xFF14100A)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(16.dp))
            .clickable(onClick = onClose)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(alert.textRes),
            color = fg,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = fg, modifier = Modifier.padding(start = 8.dp))
    }
}
