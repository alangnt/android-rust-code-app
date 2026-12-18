package dev.rustrunner.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val RustOrange = Color(0xFFE57A44)

// Dark only: the syntax colours are tuned for a dark background.
private val Dark = darkColorScheme(
    primary = RustOrange,
    onPrimary = Color(0xFF2B1206),
    surface = Color(0xFF1E1F22),
    onSurface = Color(0xFFDCDDE0),
    surfaceContainerLowest = Color(0xFF17181A),
    surfaceContainer = Color(0xFF26272B),
    surfaceContainerHigh = Color(0xFF2E3034),
    background = Color(0xFF1E1F22),
)

@Composable
fun RustRunnerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Dark, content = content)
}
