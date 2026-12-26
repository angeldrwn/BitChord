package com.music.bitchord.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** The pictures the cybersigil style is made of. The app loads them. */
class SigilArt(
    val skull: ImageBitmap,
    val frame: ImageBitmap,
    val bones: ImageBitmap,
    val centipede: ImageBitmap,
    val swirl: ImageBitmap,
    val cross: ImageBitmap,
)

/** Where an ornament sits, which decides the picture and the zone it follows. */
enum class SigilPlace(val zone: SurfaceZone) {
    COVER(SurfaceZone.CARDS),

    /** The edge-to-edge cover of a playlist, whose top corner is under the bar. */
    BANNER(SurfaceZone.CARDS),
    ROW(SurfaceZone.ROWS),
    CHIP(SurfaceZone.CHIPS),
    NAV(SurfaceZone.NAV_BAR),
}

/** [image] centred on ([x], [y]), [width] wide, keeping its own shape. */
internal fun DrawScope.stamp(image: ImageBitmap, x: Float, y: Float, width: Float, mirrored: Boolean = false) {
    val height = width * image.height / image.width
    scale(if (mirrored) -1f else 1f, 1f, Offset(x, y)) {
        drawImage(
            image = image,
            dstOffset = IntOffset((x - width / 2).roundToInt(), (y - height / 2).roundToInt()),
            dstSize = IntSize(width.roundToInt(), height.roundToInt()),
        )
    }
}

/**
 * Lays the ornament for [place] over what it is put on, spilling past its
 * edges. Put it before any clip, or the spill is cut off.
 */
@Composable
fun Modifier.sigilOrnament(place: SigilPlace): Modifier {
    val personal = LocalPersonalization.current
    val art = personal.sigil ?: return this
    if (personal.styles[place.zone] != SurfaceStyle.SIGIL) return this
    return drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        when (place) {
            SigilPlace.COVER, SigilPlace.BANNER -> {
                val top = if (place == SigilPlace.BANNER) h * 0.26f else h * 0.19f
                stamp(art.skull, w - s * 0.14f, top, s * 0.44f)
                stamp(art.cross, s * 0.07f, h - s * 0.24f, s * 0.27f)
            }
            SigilPlace.ROW -> stamp(art.bones, w * 0.74f, h / 2, h * 1.2f * art.bones.width / art.bones.height)
            SigilPlace.CHIP -> stamp(art.bones, w / 2, -h * 0.12f, minOf(w * 1.05f, 92.dp.toPx()))
            SigilPlace.NAV -> {
                stamp(art.centipede, w * 0.74f, -h * 0.22f, w * 0.32f)
                stamp(art.centipede, w * 0.38f, h * 1.12f, w * 0.32f, mirrored = true)
            }
        }
    }
}
