package app.void_player.ui.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlin.math.min

/**
 * Liquid glass surface: backdrop blur + edge refraction + vibrancy,
 * gradient highlight rim. API 33+ for the lens; below that a plain
 * tinted surface with the same rim.
 */
@Composable
fun GlassSurface(
    backdrop: LayerBackdrop,
    shape: Shape = RoundedCornerShape(28.dp),
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val powerManager = context.getSystemService(android.content.Context.POWER_SERVICE)
        as? android.os.PowerManager
    val batterySaver = powerManager?.isPowerSaveMode == true
    val chosen = GlassSettings.intensity.collectAsState().value
    val intensity = if (batterySaver && chosen == GlassIntensity.Full) {
        GlassIntensity.Light
    } else {
        chosen
    }
    if (Build.VERSION.SDK_INT >= 33 && intensity != GlassIntensity.Off) {
        Box(
            modifier = modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(if (intensity == GlassIntensity.Light) 6.dp.toPx() else 12.dp.toPx())
                    lens(
                        16.dp.toPx(),
                        min(32.dp.toPx(), size.minDimension),
                        chromaticAberration = false
                    )
                },
                onDrawSurface = {
                    drawRect(Color.Black.copy(alpha = 0.45f))
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.35f),
                                Color.White.copy(alpha = 0.05f)
                            )
                        ),
                        cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()),
                        style = Stroke(1.dp.toPx())
                    )
                }
            )
        ) {
            content()
        }
    } else {
        Box(
            modifier = modifier.background(
                Color(0xFF1A1A1A),
                shape
            )
        ) {
            content()
        }
    }
}

/** Tinted-glass dialog: translucent surface with highlight rim. */
@Composable
fun GlassDialog(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .background(
                    Color(0xFF141414).copy(alpha = 0.92f),
                    RoundedCornerShape(28.dp)
                )
                .border(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.35f),
                            Color.White.copy(alpha = 0.05f)
                        )
                    ),
                    RoundedCornerShape(28.dp)
                )
                .padding(24.dp)
        ) {
            content()
        }
    }
}

enum class GlassIntensity { Off, Light, Full }

object GlassSettings {
    private val _intensity =
        kotlinx.coroutines.flow.MutableStateFlow(GlassIntensity.Full)
    val intensity: kotlinx.coroutines.flow.StateFlow<GlassIntensity> = _intensity

    private val _dynamicColor = kotlinx.coroutines.flow.MutableStateFlow(false)
    val dynamicColor: kotlinx.coroutines.flow.StateFlow<Boolean> = _dynamicColor
    private val _lightTheme = kotlinx.coroutines.flow.MutableStateFlow(false)
    val lightTheme: kotlinx.coroutines.flow.StateFlow<Boolean> = _lightTheme

    fun load(context: android.content.Context) {
        val prefs = context.getSharedPreferences("appearance", android.content.Context.MODE_PRIVATE)
        _intensity.value = GlassIntensity.entries.getOrElse(
            prefs.getInt("glass", GlassIntensity.Full.ordinal)
        ) { GlassIntensity.Full }
        _dynamicColor.value = prefs.getBoolean("dynamic_color", false)
        _lightTheme.value = prefs.getBoolean("light_theme", false)
    }

    fun setIntensity(context: android.content.Context, value: GlassIntensity) {
        _intensity.value = value
        context.getSharedPreferences("appearance", android.content.Context.MODE_PRIVATE)
            .edit().putInt("glass", value.ordinal).apply()
    }

    fun setLightTheme(context: android.content.Context, value: Boolean) {
        _lightTheme.value = value
        context.getSharedPreferences("appearance", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("light_theme", value).apply()
    }

    fun setDynamicColor(context: android.content.Context, value: Boolean) {
        _dynamicColor.value = value
        context.getSharedPreferences("appearance", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("dynamic_color", value).apply()
    }
}
