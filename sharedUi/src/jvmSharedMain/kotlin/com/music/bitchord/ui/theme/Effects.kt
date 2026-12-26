package com.music.bitchord.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class ScreenEffect { NONE, SPARKLES, HEARTS, SNOW }

private const val PARTICLES = 28

/** Small things drifting over what this is put on. It takes no touches. */
@Composable
fun Modifier.movingEffects(effect: ScreenEffect, color: Color): Modifier {
    if (effect == ScreenEffect.NONE) return this
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds.floatValue = (it - start) / 1e9f }
    }
    return drawWithContent {
        drawContent()
        particles(effect, color, seconds.floatValue)
    }
}

@Composable
fun EffectsLayer(effect: ScreenEffect, color: Color) {
    Box(Modifier.fillMaxSize().movingEffects(effect, color))
}

private fun DrawScope.particles(effect: ScreenEffect, color: Color, time: Float) {
    repeat(PARTICLES) { i ->
        // Fixed by the particle's number, so each keeps its own path.
        val a = (i * 0.618034f) % 1f
        val b = (i * 0.381966f + 0.17f) % 1f
        val big = (3f + (i % 5)) * density
        val sway = sin(time * 0.8f + i) * 10f * density
        val fall = (b + time * (0.025f + a * 0.03f)) % 1f
        when (effect) {
            ScreenEffect.NONE -> Unit
            ScreenEffect.SNOW -> drawCircle(
                Color.White.copy(alpha = 0.55f), big * 0.55f, Offset(a * size.width + sway, fall * size.height),
            )
            ScreenEffect.HEARTS -> heartAt(
                Offset(a * size.width + sway, (1f - fall) * size.height), big * 1.2f, color.copy(alpha = 0.6f),
            )
            ScreenEffect.SPARKLES -> {
                val glow = abs(sin((time * 0.5f + a) * PI.toFloat()))
                sparkleAt(Offset(a * size.width, b * size.height), big * (0.5f + glow), Color.White.copy(alpha = glow * 0.8f))
            }
        }
    }
}

private fun DrawScope.sparkleAt(at: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(at.x, at.y - r * 1.6f)
        quadraticTo(at.x, at.y, at.x + r, at.y)
        quadraticTo(at.x, at.y, at.x, at.y + r * 1.6f)
        quadraticTo(at.x, at.y, at.x - r, at.y)
        quadraticTo(at.x, at.y, at.x, at.y - r * 1.6f)
    }
    drawPath(path, color)
}

private fun DrawScope.heartAt(at: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(at.x, at.y + r)
        cubicTo(at.x - r * 1.6f, at.y - r * 0.2f, at.x - r * 0.6f, at.y - r * 1.3f, at.x, at.y - r * 0.4f)
        cubicTo(at.x + r * 0.6f, at.y - r * 1.3f, at.x + r * 1.6f, at.y - r * 0.2f, at.x, at.y + r)
        close()
    }
    drawPath(path, color)
}
