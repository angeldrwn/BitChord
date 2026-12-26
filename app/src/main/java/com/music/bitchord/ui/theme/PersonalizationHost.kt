package com.music.bitchord.ui.theme

import com.music.bitchord.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.BitmapFactory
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
    val duotone = remember(tint) { tint?.let { duotoneFilter(shade(it, 1f, 0.03f), shade(it, 0.95f, 0.88f)) } }
    val colors = remember(tint, darkTheme) { tint?.let { tintedColors(it, darkTheme) } }
    // The player sets its own type in white, so its veil is always the dark one.
    val playerVeil = remember(tint) { tint?.let { shade(it, 0.55f, 0.08f) } ?: Color.Black }
    val usesSigil = state.playerDesign == PlayerDesign.SIGIL || state.styles.containsValue(SurfaceStyle.SIGIL)
    val resources = LocalContext.current.resources
    val sigil = remember(usesSigil) {
        if (!usesSigil) return@remember null
        fun picture(id: Int) = BitmapFactory.decodeResource(resources, id).asImageBitmap()
        SigilArt(
            skull = picture(R.drawable.sigil_skull),
            frame = picture(R.drawable.sigil_frame),
            bones = picture(R.drawable.sigil_bones),
            centipede = picture(R.drawable.sigil_centipede),
            swirl = picture(R.drawable.sigil_swirl),
            cross = picture(R.drawable.sigil_cross),
        )
    }
    val effectColor = tint?.let { shade(it, 0.95f, 0.75f) } ?: Color(0xFFFF6FB5)
    val personalization = Personalization(
        fonts = zoneFonts,
        styles = state.styles,
        hasWallpaper = state.wallpaper != null,
        playerWallpaper = state.wallpaper,
        playerVeil = playerVeil.copy(alpha = state.wallpaperDim.coerceAtLeast(MIN_PLAYER_DIM)),
        playerDesign = state.playerDesign,
        shelves = state.shelves,
        // Everything is already repainted when the whole app is in one colour.
        coverFilter = duotone?.takeIf { state.tintCover && !state.monochrome },
        titleScale = state.titleScale,
        sigil = sigil,
        windowFilter = duotone?.takeIf { state.monochrome },
        effect = state.effect,
        effectColor = effectColor,
    )
    BitChordTheme(darkTheme = darkTheme, font = appFont, fontOverride = general, colorsOverride = colors) {
        CompositionLocalProvider(LocalPersonalization provides personalization) {
            // The app's own black is left in place when there is no colour to use.
            Box(Modifier.filtered(duotone?.takeIf { state.monochrome }), propagateMinConstraints = true) { content() }
            EffectsLayer(state.effect, effectColor)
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

