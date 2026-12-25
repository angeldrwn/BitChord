package com.music.bitchord.ui.theme

import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.Box
import com.music.bitchord.ui.story.StoryStudioHost
import androidx.core.graphics.ColorUtils
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.PersonalizationStore
import kotlin.math.roundToInt

fun fontFamilyOf(name: String): FontFamily = FontFamily(Font(PersonalizationStore.fontFile(name)))

/** The app's theme with the listener's choices laid over it. */
@Composable
fun PersonalizedTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val appFont by AppSettings.appFont.collectAsStateWithLifecycle()
    val state by PersonalizationStore.state.collectAsStateWithLifecycle()
    val general = remember(state.generalFont) { state.generalFont?.let(::fontFamilyOf) }
    val zoneFonts = remember(state.zoneFonts) { state.zoneFonts.mapValues { fontFamilyOf(it.value) } }
    val tint = state.tint
    val webPageOpen by PersonalizationStore.webPageOpen.collectAsStateWithLifecycle()
    val colors = remember(tint, darkTheme) { tint?.let { tintedColors(it, darkTheme) } }
    // The player sets its own type in white, so its veil is always the dark one.
    val playerVeil = remember(tint) { tint?.let { shade(it, 0.55f, 0.08f) } ?: Color.Black }
    val personalization = Personalization(
        fonts = zoneFonts,
        styles = state.styles,
        hasWallpaper = state.wallpaper != null,
        playerWallpaper = state.wallpaper,
        playerVeil = playerVeil.copy(alpha = state.wallpaperDim.coerceAtLeast(MIN_PLAYER_DIM)),
        playerDesign = state.playerDesign,
        shelves = state.shelves,
    )
    BitChordTheme(darkTheme = darkTheme, font = appFont, fontOverride = general, colorsOverride = colors) {
        CompositionLocalProvider(LocalPersonalization provides personalization) {
            // The app's own black is left in place when there is no colour to use.
            val duotone = tint?.takeIf { state.monochrome && !webPageOpen }
            Box(Modifier.duotone(duotone), propagateMinConstraints = true) { content() }
            StoryStudioHost()
        }
    }
}

private const val MIN_PLAYER_DIM = 0.45f

/** [tint]'s hue at [lightness], keeping [saturation] of its own colourfulness. */
private fun shade(tint: Int, saturation: Float, lightness: Float): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(tint, hsl)
    hsl[1] = (hsl[1] * saturation).coerceIn(0f, 1f)
    hsl[2] = lightness
    return Color(ColorUtils.HSLToColor(hsl))
}

/** The whole scheme drawn from the wallpaper's dominant colour. */
private fun tintedColors(tint: Int, dark: Boolean): ColorScheme {
    fun c(saturation: Float, ifDark: Float, ifLight: Float) = shade(tint, saturation, if (dark) ifDark else ifLight)
    val background = c(0.6f, 0.07f, 0.96f)
    val surface = c(0.55f, 0.11f, 0.93f)
    val variant = c(0.5f, 0.18f, 0.88f)
    val ink = c(0.3f, 0.97f, 0.08f)
    val softInk = c(0.35f, 0.74f, 0.32f)
    val accent = c(0.95f, 0.76f, 0.32f)
    val onAccent = c(0.9f, 0.10f, 0.98f)
    val line = c(0.45f, 0.28f, 0.80f)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = variant,
        onPrimaryContainer = ink,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = variant,
        onSecondaryContainer = ink,
        background = background,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = variant,
        onSurfaceVariant = softInk,
        surfaceContainerLowest = background,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = variant,
        surfaceContainerHighest = variant,
        outline = line,
        outlineVariant = line,
    )
}

/** The wallpaper cropped to fill, under a veil of [veil] so text stays readable. */
fun DrawScope.drawWallpaper(image: ImageBitmap, veil: Color, dim: Float) {
    val scale = maxOf(size.width / image.width, size.height / image.height)
    val width = (image.width * scale).roundToInt()
    val height = (image.height * scale).roundToInt()
    clipRect {
        drawImage(
            image = image,
            dstOffset = IntOffset(((size.width - width) / 2).roundToInt(), ((size.height - height) / 2).roundToInt()),
            dstSize = IntSize(width, height),
        )
        drawRect(veil.copy(alpha = dim))
    }
}

@Composable
fun Modifier.wallpaper(): Modifier {
    val state by PersonalizationStore.state.collectAsStateWithLifecycle()
    val image = state.wallpaper ?: return this
    val veil = MaterialTheme.colorScheme.background
    return drawBehind { drawWallpaper(image, veil, state.wallpaperDim) }
}

/**
 * Repaints everything underneath, covers included, in shades between a near
 * black and a pale tone of [tint]: each pixel keeps only how light it was.
 */
private fun Modifier.duotone(tint: Int?): Modifier {
    if (tint == null) return this
    val dark = shade(tint, 1f, 0.03f)
    val light = shade(tint, 0.95f, 0.88f)
    fun row(from: Float, to: Float): FloatArray {
        val span = to - from
        return floatArrayOf(span * 0.2126f, span * 0.7152f, span * 0.0722f, 0f, from * 255f)
    }
    val paint = Paint().apply {
        colorFilter = ColorFilter.colorMatrix(
            ColorMatrix(
                row(dark.red, light.red) + row(dark.green, light.green) + row(dark.blue, light.blue) +
                    floatArrayOf(0f, 0f, 0f, 1f, 0f),
            ),
        )
    }
    return drawWithContent {
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(Offset.Zero, size), paint)
            drawContent()
            canvas.restore()
        }
    }
}
