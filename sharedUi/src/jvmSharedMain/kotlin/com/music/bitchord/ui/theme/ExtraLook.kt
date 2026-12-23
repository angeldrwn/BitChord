package com.music.bitchord.ui.theme

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/** Parts of the app that can have a font of their own. */
enum class FontZone(val label: String) {
    GENERAL("Toda la aplicación"),
    PAGE_TITLES("Títulos de página"),
    SECTION_HEADERS("Encabezados de sección"),
    PLAYLIST_NAMES("Nombres de playlists y álbumes"),
    SONG_TITLES("Nombres de canciones"),
    ARTISTS("Artistas y subtítulos"),
    NAV_LABELS("Barra de navegación"),
}

/** Parts of the app that can have a design of their own. */
enum class StyleZone(val label: String) {
    BOTTOM_BAR("Barra inferior"),
    MINI_PLAYER("Mini reproductor"),
    SECTION_HEADERS("Encabezados de sección"),
    COVERS("Portadas de playlists y álbumes"),
    SONG_ROWS("Filas de canciones"),
    SETTINGS_CARDS("Tarjetas de ajustes"),
}

enum class DesignStyle(
    val label: String,
    val fill: List<Color>,
    val edge: List<Color>,
    val edgeWidth: Dp,
    val gloss: Float,
) {
    ORIGINAL("Original", emptyList(), emptyList(), 0.dp, 0f),
    GLASS(
        "Glass",
        listOf(Color(0x33FFFFFF), Color(0x14FFFFFF)),
        listOf(Color(0xB3FFFFFF), Color(0x26FFFFFF)),
        1.dp, 0.12f,
    ),
    FRUTIGER_AERO(
        "Frutiger Aero",
        listOf(Color(0x8C4FC3F7), Color(0x730277BD), Color(0x8C43A047)),
        listOf(Color(0xFFE1F5FE), Color(0x8081D4FA)),
        1.5.dp, 0.45f,
    ),
    GOTHIC(
        "Gótico",
        listOf(Color(0xCC1A0508), Color(0xE6000000)),
        listOf(Color(0xFF8B0000), Color(0xFF4A4A4A), Color(0xFF8B0000)),
        2.dp, 0f,
    ),
    Y2K_PINK(
        "Rosa Y2K",
        listOf(Color(0x99FF4FA3), Color(0x99C2185B)),
        listOf(Color(0xFFFFD1E8), Color(0xFFFF80BF)),
        1.5.dp, 0.25f,
    ),
    SMOKE(
        "Humo",
        listOf(Color(0x80606066), Color(0x8038383C)),
        listOf(Color(0x40FFFFFF), Color(0x1AFFFFFF)),
        0.5.dp, 0f,
    ),
}

/** The defaults change nothing, so the desktop app and the player look as before. */
@Immutable
data class ExtraLook(
    val fonts: Map<FontZone, FontFamily> = emptyMap(),
    val styles: Map<StyleZone, DesignStyle> = emptyMap(),
    val background: ImageBitmap? = null,
    /** How much of the theme's background colour is laid over the photo. */
    val dim: Float = 0.45f,
)

val LocalExtraLook = staticCompositionLocalOf { ExtraLook() }

@Composable
fun TextStyle.zoneFont(zone: FontZone): TextStyle =
    LocalExtraLook.current.fonts[zone]?.let { copy(fontFamily = it) } ?: this

/** Transparent while a photo is set, so a row or page doesn't paint over it. */
@Composable
fun Color.pageFill(): Color = if (LocalExtraLook.current.background != null) Color.Transparent else this

private fun DrawScope.drawCover(image: ImageBitmap) {
    if (size.width < 1f || size.height < 1f) return
    val scale = max(size.width / image.width, size.height / image.height)
    val w = (size.width / scale).roundToInt().coerceIn(1, image.width)
    val h = (size.height / scale).roundToInt().coerceIn(1, image.height)
    drawImage(
        image = image,
        srcOffset = IntOffset((image.width - w) / 2, (image.height - h) / 2),
        srcSize = IntSize(w, h),
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
    )
}

/** Draws the chosen photo behind this element, veiled with [pageColor]. */
@Composable
fun Modifier.extraBackground(pageColor: Color, minDim: Float = 0f): Modifier {
    val look = LocalExtraLook.current
    val image = look.background ?: return this
    return fillMaxSize().drawBehind {
        drawRect(pageColor)
        drawCover(image)
        drawRect(pageColor.copy(alpha = max(look.dim, minDim)))
    }
}

/** Applies the design chosen for [zone]; does nothing for [DesignStyle.ORIGINAL]. */
@Composable
fun Modifier.skin(
    zone: StyleZone,
    shape: Shape,
    inset: Dp = 0.dp,
    contentPadding: Dp = 0.dp,
): Modifier {
    val style = LocalExtraLook.current.styles[zone] ?: DesignStyle.ORIGINAL
    if (style == DesignStyle.ORIGINAL) return this
    return drawWithCache {
        val pad = inset.toPx()
        val area = Size(
            (size.width - pad * 2).coerceAtLeast(0f),
            (size.height - pad / 2).coerceAtLeast(0f),
        )
        val outline = shape.createOutline(area, layoutDirection, this)
        val fill = Brush.verticalGradient(style.fill, endY = area.height)
        val edge = Brush.linearGradient(style.edge, end = Offset(area.width, area.height))
        val gloss = Brush.verticalGradient(
            0f to Color.White.copy(alpha = style.gloss),
            0.5f to Color.White.copy(alpha = style.gloss / 4),
            0.51f to Color.Transparent,
            endY = area.height,
        )
        onDrawWithContent {
            translate(pad, pad / 4) {
                drawOutline(outline, fill)
                if (style.gloss > 0f) drawOutline(outline, gloss)
            }
            drawContent()
            translate(pad, pad / 4) {
                drawOutline(outline, edge, style = Stroke(style.edgeWidth.toPx()))
            }
        }
    }.padding(contentPadding)
}
