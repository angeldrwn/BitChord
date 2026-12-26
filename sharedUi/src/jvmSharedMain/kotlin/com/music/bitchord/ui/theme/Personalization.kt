package com.music.bitchord.ui.theme

import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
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
enum class FontZone { SCREEN_TITLES, SECTION_HEADINGS, PLAYLIST_NAMES, SONG_TITLES, NOW_PLAYING, LYRICS, NAV_LABELS }

/** The parts of a page that can take a design of their own. */
enum class SurfaceZone { CARDS, ROWS, CHIPS, NAV_BAR }

enum class SurfaceStyle { ORIGINAL, SHELF, GOTHIC, FRUTIGER_AERO, GLASS, Y2K_PINK, NEON, HOLOGRAPHIC, CHROME, RETRO_PC, COQUETTE, LEOPARD, SUNSET, SIGIL }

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
    val playerDesign: PlayerDesign = PlayerDesign.ORIGINAL,
    /** Rows of covers stood on a ledge, as on a profile's shelves. */
    val shelves: Boolean = false,
    /** Repaints the player's cover in the app's colour. */
    val coverFilter: ColorFilter? = null,
    val titleScale: Float = 1f,
    /** Set while the cybersigil style is in use anywhere. */
    val sigil: SigilArt? = null,
    /** Repaints a whole window, for the ones that open over the app. */
    val windowFilter: ColorFilter? = null,
    val effect: ScreenEffect = ScreenEffect.NONE,
    val effectColor: Color = Color.White,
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
    SurfaceStyle.NEON -> RoundedCornerShape(12.dp)
    SurfaceStyle.HOLOGRAPHIC -> RoundedCornerShape(22.dp)
    SurfaceStyle.CHROME -> RoundedCornerShape(9.dp)
    SurfaceStyle.RETRO_PC -> RoundedCornerShape(0.dp)
    SurfaceStyle.COQUETTE -> RoundedCornerShape(24.dp)
    SurfaceStyle.LEOPARD -> RoundedCornerShape(16.dp)
    SurfaceStyle.SUNSET -> RoundedCornerShape(14.dp)
    SurfaceStyle.SIGIL -> CutCornerShape(12.dp)
}

private class Look(
    val fill: Brush,
    val gloss: Brush?,
    val edge: Brush,
    val width: Dp = 1.dp,
    /** Drawn over the fill and under the content. */
    val pattern: (DrawScope.() -> Unit)? = null,
)

/** Rosettes scattered on a fixed grid, so they stay put from frame to frame. */
private fun DrawScope.leopardSpots() {
    val cell = 26.dp.toPx()
    var row = 0
    while (row * cell < size.height) {
        var column = 0
        while (column * cell < size.width) {
            val seed = (row * 31 + column * 17) % 13
            val center = Offset(
                column * cell + (seed % 5) * cell * 0.16f + if (row % 2 == 0) 0f else cell / 2,
                row * cell + (seed % 3) * cell * 0.22f + cell * 0.25f,
            )
            val radius = cell * (0.17f + (seed % 4) * 0.025f)
            drawCircle(Color(0x66B5651D), radius * 0.7f, center)
            repeat(3) { i ->
                drawArc(
                    color = Color(0xB31A0A05),
                    startAngle = seed * 27f + i * 120f,
                    sweepAngle = 75f,
                    useCenter = false,
                    topLeft = center - Offset(radius, radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(radius * 0.45f),
                )
            }
            column++
        }
        row++
    }
}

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
    SurfaceStyle.NEON -> Look(
        fill = SolidColor(Color(0xFF0B0616).copy(alpha = if (dark) 0.75f else 0.12f)),
        gloss = null,
        edge = Brush.linearGradient(listOf(Color(0xFF00F5FF), Color(0xFFFF00E5))),
        width = 2.dp,
    )
    SurfaceStyle.HOLOGRAPHIC -> Look(
        fill = Brush.linearGradient(
            listOf(Color(0x55FF9AD5), Color(0x558AD7FF), Color(0x55B8FFB0), Color(0x55FFF0A0), Color(0x55C9A6FF)),
        ),
        gloss = Brush.linearGradient(0.35f to Color.Transparent, 0.5f to Color.White.copy(alpha = 0.2f), 0.65f to Color.Transparent),
        edge = Brush.linearGradient(listOf(Color(0xFFFFC2E8), Color(0xFFB5E8FF), Color(0xFFE2C6FF))),
    )
    SurfaceStyle.CHROME -> Look(
        fill = Brush.verticalGradient(
            0f to Color(0x99E9EEF5), 0.45f to Color(0x55808A99), 0.55f to Color(0x88303743), 1f to Color(0x66C7CFDB),
        ),
        gloss = null,
        edge = Brush.verticalGradient(listOf(Color.White, Color(0xFF5B6472), Color(0xFFDCE3EE))),
        width = 1.5.dp,
    )
    SurfaceStyle.RETRO_PC -> Look(
        fill = SolidColor(if (dark) Color(0xB3505258) else Color(0xCCC3C3C7)),
        gloss = null,
        edge = Brush.linearGradient(0.5f to Color(0xFFF2F2F2), 0.5f to Color(0xFF3C3D41)),
        width = 2.5.dp,
    )
    SurfaceStyle.COQUETTE -> Look(
        fill = Brush.verticalGradient(listOf(Color(0x66FFD6E4), Color(0x40FFB3CB))),
        gloss = null,
        edge = SolidColor(Color(0xFFFFC4D9)),
        pattern = {
            // A lace hem along the top and bottom.
            val step = 9.dp.toPx()
            var x = step / 2
            while (x < size.width) {
                drawCircle(Color(0x99FFE3EE), step * 0.3f, Offset(x, 0f))
                drawCircle(Color(0x99FFE3EE), step * 0.3f, Offset(x, size.height))
                x += step
            }
        },
    )
    SurfaceStyle.LEOPARD -> Look(
        fill = Brush.verticalGradient(listOf(Color(0x73FF6FB5), Color(0x73D9337F))),
        gloss = null,
        edge = SolidColor(Color(0xFF1A0A05)),
        width = 2.dp,
        pattern = { leopardSpots() },
    )
    SurfaceStyle.SUNSET -> Look(
        fill = Brush.verticalGradient(listOf(Color(0x80FF8A3D), Color(0x73E0457B), Color(0x805B2A86))),
        gloss = null,
        edge = SolidColor(Color(0xFFFFC36B)),
    )
    SurfaceStyle.SIGIL -> Look(
        fill = SolidColor(Color(0xFF12081A).copy(alpha = if (dark) 0.72f else 0.10f)),
        gloss = null,
        edge = SolidColor(Color(0xCCC9B6E8)),
        pattern = { sigilCorners() },
    )
}

/** Thin thorns growing in from two opposite corners. */
private fun DrawScope.sigilCorners() {
    val u = minOf(size.height, 56.dp.toPx())
    val thorn = Path().apply {
        moveTo(0f, u * 0.55f)
        quadraticTo(u * 0.08f, u * 0.08f, u * 0.9f, 0f)
        quadraticTo(u * 0.2f, u * 0.16f, 0f, u * 0.55f)
        moveTo(u * 0.06f, u * 0.3f)
        quadraticTo(u * 0.5f, u * 0.28f, u * 0.62f, u * 0.66f)
        quadraticTo(u * 0.38f, u * 0.34f, u * 0.05f, u * 0.38f)
        moveTo(u * 0.3f, u * 0.06f)
        quadraticTo(u * 0.34f, u * 0.3f, u * 0.2f, u * 0.5f)
        quadraticTo(u * 0.27f, u * 0.27f, u * 0.22f, u * 0.09f)
    }
    val ink = Color(0x8CD9DEF5)
    drawPath(thorn, ink)
    rotate(180f) { drawPath(thorn, ink) }
}

/** Repaints what it is put on in shades of one colour, keeping only how light it was. */
fun duotoneFilter(dark: Color, light: Color): ColorFilter {
    fun row(from: Float, to: Float): FloatArray {
        val span = to - from
        return floatArrayOf(span * 0.2126f, span * 0.7152f, span * 0.0722f, 0f, from * 255f)
    }
    return ColorFilter.colorMatrix(
        ColorMatrix(
            row(dark.red, light.red) + row(dark.green, light.green) + row(dark.blue, light.blue) +
                floatArrayOf(0f, 0f, 0f, 1f, 0f),
        ),
    )
}

fun Modifier.filtered(filter: ColorFilter?): Modifier {
    if (filter == null) return this
    val paint = Paint().apply { colorFilter = filter }
    return drawWithContent {
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(Offset.Zero, size), paint)
            drawContent()
            canvas.restore()
        }
    }
}

@Composable
fun Modifier.tintedCover(): Modifier = filtered(LocalPersonalization.current.coverFilter)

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
            look.pattern?.invoke(this)
            look.gloss?.let { drawRect(it) }
            drawContent()
        }
        .border(look.width, look.edge, shape)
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
    val width = if (style == SurfaceStyle.GOTHIC) 2.dp else maxOf(1.5.dp, look.width)
    val spill = if (zone == SurfaceZone.CARDS) sigilOrnament(SigilPlace.COVER) else this
    return spill.clip(shape)
        .drawWithContent {
            drawContent()
            look.gloss?.let { drawRect(it) }
        }
        .border(width, look.edge, shape)
}

/** The band and ledge a row of covers stands on, when shelves are switched on. */
@Composable
fun Modifier.profileShelf(): Modifier {
    if (!LocalPersonalization.current.shelves) return this
    val wood = MaterialTheme.colorScheme.primary
    return drawBehind {
        val lip = 7.dp.toPx()
        val face = 13.dp.toPx()
        val top = size.height - lip - face
        drawRect(wood.copy(alpha = 0.16f), size = Size(size.width, top))
        drawRect(
            Brush.verticalGradient(listOf(wood.copy(alpha = 0.55f), wood.copy(alpha = 0.32f)), top, top + lip),
            Offset(0f, top),
            Size(size.width, lip),
        )
        drawRect(
            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.12f)), top + lip, size.height),
            Offset(0f, top + lip),
            Size(size.width, face),
        )
    }.padding(bottom = 26.dp)
}

/**
 * For a window of its own, such as the player's sheet, which the app's colour
 * and moving effects do not otherwise reach.
 */
@Composable
fun Modifier.ownWindowLook(): Modifier {
    val personal = LocalPersonalization.current
    return movingEffects(personal.effect, personal.effectColor).filtered(personal.windowFilter)
}
