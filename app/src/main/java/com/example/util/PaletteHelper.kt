package com.example.util

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SongPaletteColors(
    val primary: Color,
    val secondary: Color,
    val darkBackground: Color,
    val surfaceTint: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

object PaletteHelper {
    private val cache = mutableMapOf<String, SongPaletteColors>()

    private fun harmonizeColor(color: Color): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(
            android.graphics.Color.rgb(
                (color.red * 255).toInt(),
                (color.green * 255).toInt(),
                (color.blue * 255).toInt()
            ),
            hsv
        )
        val hue = hsv[0]
        // Shift unwanted green / lime / yellow-green hues into the sky cyan–indigo family
        if (hue in 68f..172f) {
            hsv[0] = if (hue < 120f) 226f else 199f
            hsv[1] = hsv[1].coerceIn(0.45f, 0.78f)
            hsv[2] = hsv[2].coerceIn(0.65f, 0.96f)
            return Color(android.graphics.Color.HSVToColor(hsv))
        }
        return color
    }

    suspend fun extractColors(context: Context, song: Song?): SongPaletteColors = withContext(Dispatchers.IO) {
        if (song == null) return@withContext defaultColors()
        val cached = cache[song.id]
        if (cached != null) return@withContext cached

        val bitmap: Bitmap? = AlbumArtHelper.getArtworkBitmap(context, song)
        if (bitmap == null) return@withContext defaultColors()

        try {
            val palette = Palette.from(bitmap)
                .maximumColorCount(16)
                .clearFilters()
                .generate()

            val dominant = palette.dominantSwatch?.rgb
            val vibrant = palette.vibrantSwatch?.rgb ?: dominant
            val darkVibrant = palette.darkVibrantSwatch?.rgb ?: palette.darkMutedSwatch?.rgb
            val lightVibrant = palette.lightVibrantSwatch?.rgb ?: palette.lightMutedSwatch?.rgb
            val muted = palette.mutedSwatch?.rgb

            val primaryColor = harmonizeColor(if (vibrant != null) Color(vibrant) else Color(0xFF38BDF8))
            val secondaryColor = harmonizeColor(if (muted != null) Color(muted) else Color(0xFF818CF8))
            val accentColor = harmonizeColor(if (lightVibrant != null) Color(lightVibrant) else Color(0xFF7DD3FC))

            val darkBg = if (darkVibrant != null) {
                val c = harmonizeColor(Color(darkVibrant))
                Color(c.red * 0.22f, c.green * 0.22f, c.blue * 0.24f, 1f)
            } else if (dominant != null) {
                val c = harmonizeColor(Color(dominant))
                Color(c.red * 0.18f, c.green * 0.18f, c.blue * 0.22f, 1f)
            } else {
                Color(0xFF060913)
            }

            val surface = primaryColor.copy(alpha = 0.22f)

            val result = SongPaletteColors(
                primary = primaryColor,
                secondary = secondaryColor,
                darkBackground = darkBg,
                surfaceTint = surface,
                accent = accentColor,
                textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFF94A3B8)
            )
            cache[song.id] = result
            result
        } catch (e: Exception) {
            defaultColors()
        }
    }

    fun defaultColors(): SongPaletteColors {
        return SongPaletteColors(
            primary = Color(0xFF38BDF8),
            secondary = Color(0xFF818CF8),
            darkBackground = Color(0xFF060913),
            surfaceTint = Color(0x2E38BDF8),
            accent = Color(0xFFA78BFA),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF94A3B8)
        )
    }
}

@Composable
fun rememberSongPalette(song: Song?, context: Context): SongPaletteColors {
    var rawPalette by remember(song?.id) { mutableStateOf(PaletteHelper.defaultColors()) }

    LaunchedEffect(song?.id) {
        if (song != null) {
            rawPalette = PaletteHelper.extractColors(context, song)
        } else {
            rawPalette = PaletteHelper.defaultColors()
        }
    }

    val animatedPrimary by animateColorAsState(rawPalette.primary, animationSpec = tween(500), label = "animPrimary")
    val animatedSecondary by animateColorAsState(rawPalette.secondary, animationSpec = tween(500), label = "animSecondary")
    val animatedDarkBg by animateColorAsState(rawPalette.darkBackground, animationSpec = tween(500), label = "animDarkBg")
    val animatedAccent by animateColorAsState(rawPalette.accent, animationSpec = tween(500), label = "animAccent")
    val animatedSurface by animateColorAsState(rawPalette.surfaceTint, animationSpec = tween(500), label = "animSurface")

    return SongPaletteColors(
        primary = animatedPrimary,
        secondary = animatedSecondary,
        darkBackground = animatedDarkBg,
        surfaceTint = animatedSurface,
        accent = animatedAccent,
        textPrimary = rawPalette.textPrimary,
        textSecondary = rawPalette.textSecondary
    )
}
