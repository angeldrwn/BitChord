package com.music.bitchord.ui.theme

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
    val personalization = Personalization(zoneFonts, state.styles, state.wallpaper != null)
    BitChordTheme(darkTheme = darkTheme, font = appFont, fontOverride = general) {
        CompositionLocalProvider(LocalPersonalization provides personalization, content = content)
    }
}

/**
 * The theme as it ships, for the player, its queue and the now playing bar,
 * which personalization leaves alone.
 */
@Composable
fun OriginalLook(content: @Composable () -> Unit) {
    val appFont by AppSettings.appFont.collectAsStateWithLifecycle()
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    BitChordTheme(darkTheme = dark, font = appFont) {
        CompositionLocalProvider(LocalPersonalization provides Personalization(), content = content)
    }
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
