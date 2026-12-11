package cn.satinau.wear17plus.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.dynamicColorScheme

private val SatinAuWearColors = ColorScheme(
    primary = Color(0xFF4CC9F0),
    onPrimary = Color(0xFF00202A),
    primaryContainer = Color(0xFF0A4B63),
    onPrimaryContainer = Color(0xFFC9F0FF),
    secondary = Color(0xFF56E39F),
    onSecondary = Color(0xFF002112),
    secondaryContainer = Color(0xFF144B34),
    onSecondaryContainer = Color(0xFFBDF7D7),
    background = Color(0xFF04060A),
    onBackground = Color(0xFFF3F6FA),
    surfaceContainer = Color(0xFF141922),
    surfaceContainerHigh = Color(0xFF1E2532),
    onSurface = Color(0xFFF3F6FA),
    onSurfaceVariant = Color(0xFF9AA5B4),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2B0000)
)

@Composable
fun Plus17WearTheme(
    useDynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = remember(context, useDynamicColor) {
        if (useDynamicColor) {
            runCatching { dynamicColorScheme(context) }.getOrNull() ?: SatinAuWearColors
        } else {
            SatinAuWearColors
        }
    }
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
