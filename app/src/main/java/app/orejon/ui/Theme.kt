package app.orejon.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Colores de Orejón: oscuro de base, alto contraste, acento naranja. Los estados nunca van solo por color. */
object O {
    val Naranja = Color(0xFFFF8A3D)
    val NaranjaOscuro = Color(0xFFC2560F)
    val Escuchando = Color(0xFF2BD99F)
    val EscuchandoOscuro = Color(0xFF0E8A63)
    val Atencion = Color(0xFFFFB300)
    val Error = Color(0xFFFF5252)
    val Info = Color(0xFF64B5F6)
}

private val Oscuro = darkColorScheme(
    primary = O.Naranja,
    onPrimary = Color(0xFF1A0E05),
    background = Color(0xFF121014),
    onBackground = Color(0xFFF4F1F6),
    surface = Color(0xFF1E1A22),
    onSurface = Color(0xFFF4F1F6),
    surfaceVariant = Color(0xFF2A2530),
    onSurfaceVariant = Color(0xFFC9C2D0),
    error = O.Error,
)

private val Claro = lightColorScheme(
    primary = O.NaranjaOscuro,
    onPrimary = Color.White,
    background = Color(0xFFFBF8FC),
    onBackground = Color(0xFF16131A),
    surface = Color.White,
    onSurface = Color(0xFF16131A),
    surfaceVariant = Color(0xFFEDE7F1),
    onSurfaceVariant = Color(0xFF4A4452),
    error = Color(0xFFC62828),
)

@Composable
fun OrejonTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Oscuro else Claro, content = content)
}
