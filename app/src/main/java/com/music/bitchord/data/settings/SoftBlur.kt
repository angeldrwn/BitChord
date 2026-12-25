package com.music.bitchord.data.settings

import android.graphics.Bitmap

/**
 * A smooth blur for a picture that will be stretched over a whole screen:
 * three box passes, which together look like a Gaussian, on a copy no larger
 * than [side] pixels.
 */
internal fun softBlur(source: Bitmap, side: Int = 360, radius: Int = 18): Bitmap {
    val scale = side.toFloat() / maxOf(source.width, source.height)
    val width = (source.width * scale).toInt().coerceAtLeast(1)
    val height = (source.height * scale).toInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(source, width, height, true)
    var from = IntArray(width * height)
    scaled.getPixels(from, 0, width, 0, 0, width, height)
    var to = IntArray(width * height)
    repeat(3) {
        boxPass(from, to, lines = height, length = width, lineStep = width, step = 1, radius = radius)
        boxPass(to, from, lines = width, length = height, lineStep = 1, step = width, radius = radius)
    }
    return Bitmap.createBitmap(from, width, height, Bitmap.Config.ARGB_8888)
}

/** A running average along every line, the edge pixel repeated past the end. */
private fun boxPass(from: IntArray, to: IntArray, lines: Int, length: Int, lineStep: Int, step: Int, radius: Int) {
    val window = radius * 2 + 1
    for (line in 0 until lines) {
        val start = line * lineStep
        fun at(i: Int) = from[start + i.coerceIn(0, length - 1) * step]
        var red = 0
        var green = 0
        var blue = 0
        for (i in -radius..radius) {
            val p = at(i)
            red += p shr 16 and 0xFF
            green += p shr 8 and 0xFF
            blue += p and 0xFF
        }
        for (i in 0 until length) {
            to[start + i * step] =
                (0xFF shl 24) or ((red / window) shl 16) or ((green / window) shl 8) or (blue / window)
            val add = at(i + radius + 1)
            val drop = at(i - radius)
            red += (add shr 16 and 0xFF) - (drop shr 16 and 0xFF)
            green += (add shr 8 and 0xFF) - (drop shr 8 and 0xFF)
            blue += (add and 0xFF) - (drop and 0xFF)
        }
    }
}
