package app.void_player.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import app.void_player.ui.glass.GlassSettings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VoidColorScheme = darkColorScheme(
    primary = VoidPrimary,
    onPrimary = VoidOnPrimary,
    background = VoidBlack,
    onBackground = VoidOnSurface,
    surface = VoidSurface,
    onSurface = VoidOnSurface,
    surfaceVariant = VoidSurfaceVariant,
    onSurfaceVariant = VoidOnSurfaceVariant,
    outline = VoidOutline
)

private val VoidShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun VoidTheme(content: @Composable () -> Unit) {
    val dynamic = GlassSettings.dynamicColor.collectAsState().value
    val light = GlassSettings.lightTheme.collectAsState().value
    val accent by animateColorAsState(
        Accent.color.collectAsState().value,
        animationSpec = androidx.compose.animation.core.tween(400),
        label = "accent"
    )
    val base = if (light) {
        lightColorScheme(
            primary = VoidPrimary,
            background = Color(0xFFF7F7F7),
            surface = Color.White,
            surfaceVariant = Color(0xFFECECEC),
            onSurface = Color.Black,
            onSurfaceVariant = Color(0xFF555555)
        )
    } else if (dynamic && Build.VERSION.SDK_INT >= 31) {
        dynamicDarkColorScheme(LocalContext.current).copy(
            background = VoidBlack,
            surface = VoidSurface
        )
    } else {
        VoidColorScheme
    }
    val scheme = base.copy(
        primary = accent,
        onPrimary = Color.Black,
        primaryContainer = accent.copy(alpha = 0.25f),
        onPrimaryContainer = accent
    )
    MaterialTheme(
        colorScheme = scheme,
        typography = VoidTypography,
        shapes = VoidShapes,
        content = content
    )
}
