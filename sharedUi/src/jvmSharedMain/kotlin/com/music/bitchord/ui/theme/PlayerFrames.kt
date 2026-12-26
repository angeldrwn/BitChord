package com.music.bitchord.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform

/** What the cover in the player is dressed up as. */
enum class PlayerDesign { ORIGINAL, VINYL, CD, CASSETTE, POLAROID, RETRO_WINDOW, ARCH, HEART, SIGIL }

/**
 * Draws the listener's [PlayerDesign] round the cover. Only while [expanded]:
 * shrunk to a thumbnail the cover goes back to being a plain square.
 */
@Composable
fun Modifier.playerFrame(playing: Boolean, expanded: () -> Boolean): Modifier {
    val design = LocalPersonalization.current.playerDesign
    val art = LocalPersonalization.current.sigil
    if (design == PlayerDesign.ORIGINAL) return this
    val angle = remember { mutableFloatStateOf(0f) }
    val spins = playing && (design == PlayerDesign.VINYL || design == PlayerDesign.CD || design == PlayerDesign.CASSETTE)
    LaunchedEffect(spins) {
        if (!spins) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                // A record's pace slowed down: one turn in ten seconds.
                angle.floatValue = (angle.floatValue + (now - last) / 1e9f * 36f) % 360f
                last = now
            }
        }
    }
    return drawWithContent {
        if (!expanded()) {
            drawContent()
            return@drawWithContent
        }
        when (design) {
            PlayerDesign.ORIGINAL -> drawContent()
            PlayerDesign.VINYL -> vinyl(angle.floatValue)
            PlayerDesign.CD -> compactDisc(angle.floatValue)
            PlayerDesign.CASSETTE -> cassette(angle.floatValue)
            PlayerDesign.POLAROID -> polaroid()
            PlayerDesign.RETRO_WINDOW -> retroWindow()
            PlayerDesign.ARCH -> arch()
            PlayerDesign.HEART -> heart()
            PlayerDesign.SIGIL -> sigil(art)
        }
    }
}

/** The cover scaled into [into]. */
private fun ContentDrawScope.cover(into: Rect) {
    val scale = maxOf(into.width / size.width, into.height / size.height)
    withTransform({
        clipPath(Path().apply { addRect(into) })
        translate(into.center.x - size.width * scale / 2, into.center.y - size.height * scale / 2)
        scale(scale, scale, Offset.Zero)
    }) { this@cover.drawContent() }
}

private fun circle(center: Offset, radius: Float) = Path().apply { addOval(Rect(center, radius)) }

private fun ContentDrawScope.vinyl(angle: Float) {
    val r = size.minDimension / 2
    drawCircle(Color(0xFF0E0E10), r)
    var groove = r * 0.95f
    while (groove > r * 0.66f) {
        drawCircle(Color.White.copy(alpha = 0.07f), groove, style = Stroke(r * 0.004f))
        groove -= r * 0.035f
    }
    rotate(angle) {
        clipPath(circle(center, r * 0.62f)) { this@vinyl.drawContent() }
    }
    drawCircle(Color(0xFF0E0E10), r * 0.04f)
    drawCircle(
        Brush.sweepGradient(
            0f to Color.Transparent, 0.12f to Color.White.copy(alpha = 0.16f), 0.24f to Color.Transparent,
            0.5f to Color.Transparent, 0.62f to Color.White.copy(alpha = 0.16f), 0.74f to Color.Transparent,
            1f to Color.Transparent,
        ),
        r,
    )
}

private fun ContentDrawScope.compactDisc(angle: Float) {
    val r = size.minDimension / 2
    val disc = circle(center, r).apply { addOval(Rect(center, r * 0.14f)) }
    disc.fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
    rotate(angle) {
        clipPath(disc) {
            this@compactDisc.drawContent()
            drawRect(
                Brush.sweepGradient(
                    listOf(
                        Color(0x55FF6EC7), Color(0x5540E0FF), Color(0x22FFFFFF), Color(0x55B6FF6E),
                        Color(0x55FFD86E), Color(0x22FFFFFF), Color(0x55FF6EC7),
                    ),
                ),
            )
        }
    }
    drawCircle(Color.White.copy(alpha = 0.75f), r, style = Stroke(r * 0.015f))
    drawCircle(Color.White.copy(alpha = 0.35f), r * 0.24f, style = Stroke(r * 0.09f))
    drawCircle(Color.White.copy(alpha = 0.8f), r * 0.14f, style = Stroke(r * 0.012f))
}

private fun ContentDrawScope.cassette(angle: Float) {
    val w = size.width
    val h = size.height
    drawRoundRect(Color(0xFF1C1A22), Offset(0f, h * 0.08f), Size(w, h * 0.84f), CornerRadius(w * 0.06f))
    cover(Rect(w * 0.07f, h * 0.15f, w * 0.93f, h * 0.60f))
    drawRoundRect(Color(0xFFF1E9D8), Offset(w * 0.22f, h * 0.64f), Size(w * 0.56f, h * 0.2f), CornerRadius(h * 0.1f))
    listOf(w * 0.34f, w * 0.66f).forEach { x ->
        val hub = Offset(x, h * 0.74f)
        drawCircle(Color(0xFF1C1A22), h * 0.075f, hub)
        rotate(angle * 3, hub) {
            repeat(6) { tooth ->
                rotate(tooth * 60f, hub) {
                    drawRect(Color(0xFFF1E9D8), Offset(x - w * 0.008f, hub.y - h * 0.072f), Size(w * 0.016f, h * 0.035f))
                }
            }
        }
    }
    listOf(0.04f to 0.12f, 0.96f to 0.12f, 0.04f to 0.88f, 0.96f to 0.88f).forEach { (x, y) ->
        drawCircle(Color(0xFF8A8794), w * 0.012f, Offset(w * x, h * y))
    }
}

private fun ContentDrawScope.polaroid() {
    val w = size.width
    rotate(-3f) {
        drawRect(Color(0xFFF7F3EA), Offset(w * 0.05f, size.height * 0.02f), Size(w * 0.9f, size.height * 0.96f))
        this@polaroid.cover(Rect(w * 0.10f, size.height * 0.07f, w * 0.90f, size.height * 0.80f))
        // A strip of tape holding it up.
        rotate(4f) {
            drawRect(Color(0xAAE9D9A8), Offset(w * 0.36f, -size.height * 0.02f), Size(w * 0.28f, size.height * 0.08f))
        }
    }
}

private fun DrawScope.bevel(at: Offset, box: Size, raised: Boolean, line: Float) {
    val light = if (raised) Color.White else Color(0xFF55565A)
    val dark = if (raised) Color(0xFF55565A) else Color.White
    drawRect(light, at, Size(box.width, line))
    drawRect(light, at, Size(line, box.height))
    drawRect(dark, Offset(at.x, at.y + box.height - line), Size(box.width, line))
    drawRect(dark, Offset(at.x + box.width - line, at.y), Size(line, box.height))
}

private fun ContentDrawScope.retroWindow() {
    val w = size.width
    val h = size.height
    val line = w * 0.008f
    drawRect(Color(0xFFC3C3C7))
    bevel(Offset.Zero, size, raised = true, line = line)
    val bar = Size(w * 0.96f, h * 0.09f)
    drawRect(
        Brush.horizontalGradient(listOf(Color(0xFF0A246A), Color(0xFF3A8DDE))),
        Offset(w * 0.02f, h * 0.02f),
        bar,
    )
    repeat(3) { i ->
        val box = Size(h * 0.062f, h * 0.062f)
        val at = Offset(w * 0.96f - (i + 1) * box.width * 1.15f, h * 0.034f)
        drawRect(Color(0xFFC3C3C7), at, box)
        bevel(at, box, raised = true, line = line * 0.7f)
    }
    cover(Rect(w * 0.04f, h * 0.14f, w * 0.96f, h * 0.96f))
    bevel(Offset(w * 0.035f, h * 0.135f), Size(w * 0.93f, h * 0.83f), raised = false, line = line)
}

private fun ContentDrawScope.arch() {
    val w = size.width
    val h = size.height
    fun shape(inset: Float) = Path().apply {
        moveTo(inset, h - inset)
        lineTo(inset, h * 0.45f)
        cubicTo(inset, h * 0.2f, w * 0.3f, h * 0.08f, w / 2, inset)
        cubicTo(w * 0.7f, h * 0.08f, w - inset, h * 0.2f, w - inset, h * 0.45f)
        lineTo(w - inset, h - inset)
        close()
    }
    clipPath(shape(w * 0.04f)) { this@arch.drawContent() }
    drawPath(shape(w * 0.04f), Color(0xFFB08D57), style = Stroke(w * 0.012f))
    drawPath(shape(w * 0.012f), Color(0xFF8B0000), style = Stroke(w * 0.018f))
}

private fun ContentDrawScope.heart() {
    val w = size.width
    val h = size.height
    val shape = Path().apply {
        moveTo(w / 2, h * 0.97f)
        cubicTo(w * 0.1f, h * 0.70f, 0f, h * 0.50f, 0f, h * 0.30f)
        cubicTo(0f, h * 0.02f, w * 0.38f, -h * 0.02f, w / 2, h * 0.22f)
        cubicTo(w * 0.62f, -h * 0.02f, w, h * 0.02f, w, h * 0.30f)
        cubicTo(w, h * 0.50f, w * 0.9f, h * 0.70f, w / 2, h * 0.97f)
        close()
    }
    clipPath(shape) { this@heart.drawContent() }
    drawPath(shape, Color(0xFFFF8AC4), style = Stroke(w * 0.02f))
}

/** The cover set back a little, with the sigil pictures growing round it. */
private fun ContentDrawScope.sigil(art: SigilArt?) {
    val w = size.width
    val h = size.height
    if (art == null) {
        drawContent()
        return
    }
    cover(Rect(w * 0.11f, h * 0.11f, w * 0.89f, h * 0.89f))
    stamp(art.frame, w * 0.70f, h * 0.29f, w * 0.66f)
    stamp(art.cross, w * 0.08f, h * 0.36f, w * 0.37f, mirrored = true)
    stamp(art.swirl, w * 0.30f, h * 0.94f, w * 0.56f)
}
