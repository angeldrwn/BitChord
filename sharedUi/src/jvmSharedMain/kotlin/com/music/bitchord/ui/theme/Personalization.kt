package com.music.bitchord.ui.theme

import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Where a font of the listener's own can replace the general one. */
enum class FontZone { SCREEN_TITLES, SECTION_HEADINGS, PLAYLIST_NAMES, SONG_TITLES, NAV_LABELS }

/** The parts of a page that can take a design of their own. */
enum class SurfaceZone { CARDS, ROWS, CHIPS, NAV_BAR }

enum class SurfaceStyle { ORIGINAL, SHELF, GOTHIC, FRUTIGER_AERO, GLASS, Y2K_PINK }

/**
 * What the listener chose under "Extra personalization". The default changes
 * nothing, which is what the desktop app, the TV app and the player get.
 */
data class Personalization(
    val fonts: Map<FontZone, FontFamily> = emptyMap(),
    val styles: Map<SurfaceZone, SurfaceStyle> = emptyMap(),
    val hasWallpaper: Boolean = false,
    /** Drawn in place of the player's artwork colours, under [playerVeil]. */
    val playerWallpaper: ImageBitmap? = null,
    val playerVeil: Color = Color.Transparent,
)

val LocalPersonalization = staticCompositionLocalOf { Personalization() }

/** The wallpaper as the player's backdrop, cropped to fill. */
@Composable
fun PlayerWallpaper(modifier: Modifier = Modifier) {
    val personal = LocalPersonalization.current
    val image = personal.playerWallpaper ?: return
    Box(
        modifier.drawBehind {
            val scale = maxOf(size.width / image.width, size.height / image.height)
            val width = (image.width * scale).roundToInt()
            val height = (image.height * scale).roundToInt()
            clipRect {
                drawImage(
                    image = image,
                    dstOffset = IntOffset(
                        ((size.width - width) / 2).roundToInt(),
                        ((size.height - height) / 2).roundToInt(),
                    ),
                    dstSize = IntSize(width, height),
                )
                drawRect(personal.playerVeil)
            }
        },
    )
}

/** This style in [zone]'s own font, if it has one. */
@Composable
fun TextStyle.inZone(zone: FontZone): TextStyle {
    val family = LocalPersonalization.current.fonts[zone] ?: return this
    // The bundled scale's spacing is measured for SF Pro; another face sets its own.
    return copy(fontFamily = family, letterSpacing = 0.sp)
}

@Composable
private fun styleOf(zone: SurfaceZone): SurfaceStyle =
    LocalPersonalization.current.styles[zone] ?: SurfaceStyle.ORIGINAL

/** The outline [zone] is cut to: [original] unless its design has its own. */
@Composable
fun zoneShape(zone: SurfaceZone, original: Shape): Shape = when (styleOf(zone)) {
    SurfaceStyle.ORIGINAL -> original
    SurfaceStyle.SHELF -> RoundedCornerShape(14.dp)
    SurfaceStyle.GOTHIC -> CutCornerShape(10.dp)
    SurfaceStyle.FRUTIGER_AERO -> RoundedCornerShape(16.dp)
    SurfaceStyle.GLASS -> RoundedCornerShape(20.dp)
    SurfaceStyle.Y2K_PINK -> RoundedCornerShape(18.dp)
}

private class Look(val fill: Brush, val gloss: Brush?, val edge: Brush)

private fun lookOf(style: SurfaceStyle, dark: Boolean, panel: Color, accent: Color): Look? = when (style) {
    SurfaceStyle.ORIGINAL -> null
    // A profile's shelf: a soft panel of the theme's own colour with a fine rim.
    SurfaceStyle.SHELF -> Look(
        fill = SolidColor(panel.copy(alpha = 0.72f)),
        gloss = null,
        edge = SolidColor(accent.copy(alpha = 0.45f)),
    )
    SurfaceStyle.GOTHIC -> Look(
        fill = Brush.verticalGradient(
            listOf(
                Color(0xFF12060A).copy(alpha = if (dark) 0.80f else 0.14f),
                Color(0xFF4A0A14).copy(alpha = if (dark) 0.65f else 0.20f),
            ),
        ),
        gloss = null,
        edge = Brush.verticalGradient(listOf(Color(0xFFB08D57), Color(0xFF8B0000), Color(0xFFB08D57))),
    )
    SurfaceStyle.FRUTIGER_AERO -> Look(
        fill = Brush.verticalGradient(listOf(Color(0x8036A8F5), Color(0x4D1FC8A9), Color(0x667ED957))),
        gloss = Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.45f),
            0.48f to Color.White.copy(alpha = 0.10f),
            0.50f to Color.Transparent,
        ),
        edge = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.9f), Color(0x9900C2FF))),
    )
    SurfaceStyle.GLASS -> Look(
        fill = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.07f))),
        gloss = Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.18f),
            0.4f to Color.Transparent,
        ),
        edge = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.65f), Color.Gray.copy(alpha = 0.25f))),
    )
    SurfaceStyle.Y2K_PINK -> Look(
        fill = Brush.verticalGradient(listOf(Color(0x80FF4FB0), Color(0x66C2186B))),
        gloss = Brush.verticalGradient(0f to Color.White.copy(alpha = 0.22f), 0.45f to Color.Transparent),
        edge = Brush.linearGradient(listOf(Color(0xFFFFB6DE), Color(0xFFFF2D95))),
    )
}

/** A panel behind the content: rows, chips and the tab bar. */
@Composable
fun Modifier.zonePanel(zone: SurfaceZone, shape: Shape): Modifier {
    val look = lookOf(
        styleOf(zone),
        MaterialTheme.colorScheme.background.luminance() < 0.5f,
        MaterialTheme.colorScheme.surfaceVariant,
        MaterialTheme.colorScheme.primary,
    ) ?: return this
    return clip(shape)
        .drawWithContent {
            drawRect(look.fill)
            look.gloss?.let { drawRect(it) }
            drawContent()
        }
        .border(1.dp, look.edge, shape)
}

/** A frame over artwork: the picture stays as it is, under a rim and a shine. */
@Composable
fun Modifier.zoneFrame(zone: SurfaceZone, shape: Shape): Modifier {
    val style = styleOf(zone)
    val look = lookOf(
        style,
        MaterialTheme.colorScheme.background.luminance() < 0.5f,
        MaterialTheme.colorScheme.surfaceVariant,
        MaterialTheme.colorScheme.primary,
    ) ?: return this
    val width = if (style == SurfaceStyle.GOTHIC) 2.dp else 1.5.dp
    return clip(shape)
        .drawWithContent {
            drawContent()
            look.gloss?.let { drawRect(it) }
        }
        .border(width, look.edge, shape)
}
