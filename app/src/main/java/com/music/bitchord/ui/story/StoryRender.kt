package com.music.bitchord.ui.story

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.cos
import kotlin.math.sin

/** The story's own coordinates: 9:16, the size it is exported at. */
internal const val STORY_W = 1080
internal const val STORY_H = 1920

internal enum class StoryBackground { COVER, PHOTO, GRADIENT }

internal enum class CardStyle { CARD, POLAROID, COVER_ONLY }

/** Something laid on the background that a finger can move, resize and turn. */
internal data class Piece(
    val id: Int,
    val x: Float = STORY_W / 2f,
    val y: Float = STORY_H / 2f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    /** Set for a text; null for a sticker and for the song. */
    val text: String? = null,
    val color: Int = 0xFFFFFFFF.toInt(),
    /** "app", "serif", "mono" or an imported font's file name. */
    val font: String = "app",
    val sticker: Bitmap? = null,
) {
    val isSong get() = text == null && sticker == null
}

internal data class StoryDesign(
    val background: StoryBackground = StoryBackground.COVER,
    val photo: Bitmap? = null,
    val top: Int = 0xFF241332.toInt(),
    val bottom: Int = 0xFF09070D.toInt(),
    val card: CardStyle = CardStyle.CARD,
    val pieces: List<Piece> = listOf(Piece(id = 0)),
)

/** Draws the design. The preview and the exported picture are this one function. */
internal class StoryRenderer(
    private val cover: Bitmap?,
    private val title: String,
    private val artist: String,
    private val typeface: (String) -> Typeface,
) {
    private val smooth = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /** The cover shrunk to a few pixels: stretched back up, that is the blur. */
    private val blurred = cover?.let { Bitmap.createScaledBitmap(it, 24, 24, true) }

    fun draw(canvas: Canvas, design: StoryDesign, selected: Int? = null) {
        drawBackground(canvas, design)
        design.pieces.forEach { piece ->
            val (width, height) = sizeOf(piece, design.card)
            canvas.save()
            canvas.translate(piece.x, piece.y)
            canvas.rotate(piece.rotation)
            canvas.scale(piece.scale, piece.scale)
            val box = RectF(-width / 2, -height / 2, width / 2, height / 2)
            when {
                piece.sticker != null -> canvas.drawBitmap(piece.sticker, null, box, smooth)
                piece.text != null -> drawText(canvas, piece, box)
                else -> drawSong(canvas, design.card, box)
            }
            if (piece.id == selected) {
                val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 4f / piece.scale
                    color = 0xCCFFFFFF.toInt()
                }
                canvas.drawRoundRect(box, 16f, 16f, outline)
            }
            canvas.restore()
        }
    }

    /** The topmost piece under a point, in story coordinates. */
    fun pieceAt(design: StoryDesign, x: Float, y: Float): Int? = design.pieces.lastOrNull { piece ->
        val (width, height) = sizeOf(piece, design.card)
        val angle = Math.toRadians(-piece.rotation.toDouble())
        val dx = x - piece.x
        val dy = y - piece.y
        val localX = (dx * cos(angle) - dy * sin(angle)) / piece.scale
        val localY = (dx * sin(angle) + dy * cos(angle)) / piece.scale
        localX >= -width / 2 && localX <= width / 2 && localY >= -height / 2 && localY <= height / 2
    }?.id

    private fun textPaint(piece: Piece) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 76f
        color = piece.color
        typeface = this@StoryRenderer.typeface(piece.font)
        textAlign = Paint.Align.CENTER
        setShadowLayer(10f, 0f, 3f, 0x88000000.toInt())
    }

    private fun sizeOf(piece: Piece, card: CardStyle): Pair<Float, Float> = when {
        piece.sticker != null -> 360f to 360f * piece.sticker.height / piece.sticker.width
        piece.text != null -> {
            val paint = textPaint(piece)
            val lines = piece.text.split('\n')
            (lines.maxOf { paint.measureText(it) } + 40f) to (lines.size * paint.fontSpacing + 24f)
        }
        card == CardStyle.CARD -> 800f to 1000f
        card == CardStyle.POLAROID -> 780f to 960f
        else -> 800f to 800f
    }

    private fun drawBackground(canvas: Canvas, design: StoryDesign) {
        val full = RectF(0f, 0f, STORY_W.toFloat(), STORY_H.toFloat())
        val image = when (design.background) {
            StoryBackground.COVER -> blurred
            StoryBackground.PHOTO -> design.photo
            StoryBackground.GRADIENT -> null
        }
        if (image != null) {
            drawCropped(canvas, image, full)
            if (design.background == StoryBackground.COVER) canvas.drawColor(0x66000000)
        } else {
            val paint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, full.bottom, design.top, design.bottom, Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(full, paint)
        }
    }

    private fun drawCropped(canvas: Canvas, image: Bitmap, into: RectF) {
        val scale = maxOf(into.width() / image.width, into.height() / image.height)
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(
                into.centerX() - image.width * scale / 2,
                into.centerY() - image.height * scale / 2,
            )
        }
        canvas.save()
        canvas.clipRect(into)
        canvas.drawBitmap(image, matrix, smooth)
        canvas.restore()
    }

    private fun drawArt(canvas: Canvas, into: RectF, corner: Float) {
        val clip = Path().apply { addRoundRect(into, corner, corner, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)
        if (cover != null) drawCropped(canvas, cover, into) else canvas.drawColor(0xFF333333.toInt())
        canvas.restore()
    }

    private fun drawSong(canvas: Canvas, style: CardStyle, box: RectF) {
        if (style == CardStyle.COVER_ONLY) {
            drawArt(canvas, box, 36f)
            return
        }
        val polaroid = style == CardStyle.POLAROID
        val panel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (polaroid) 0xFFF6F2EA.toInt() else 0x99000000.toInt()
        }
        val corner = if (polaroid) 8f else 48f
        canvas.drawRoundRect(box, corner, corner, panel)
        val pad = if (polaroid) 36f else 48f
        val side = box.width() - pad * 2
        val art = RectF(box.left + pad, box.top + pad, box.right - pad, box.top + pad + side)
        drawArt(canvas, art, if (polaroid) 4f else 28f)

        val heading = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 52f
            color = if (polaroid) 0xFF1B1B1B.toInt() else 0xFFFFFFFF.toInt()
            typeface = Typeface.create(this@StoryRenderer.typeface("app"), Typeface.BOLD)
        }
        val detail = TextPaint(heading).apply {
            textSize = 40f
            color = if (polaroid) 0xFF666666.toInt() else 0xB3FFFFFF.toInt()
            typeface = this@StoryRenderer.typeface("app")
        }
        fun line(text: String, paint: TextPaint, baseline: Float) {
            val fitted = TextUtils.ellipsize(text, paint, side, TextUtils.TruncateAt.END).toString()
            canvas.drawText(fitted, art.left, baseline, paint)
        }
        line(title, heading, art.bottom + 72f)
        line(artist, detail, art.bottom + 130f)
    }

    private fun drawText(canvas: Canvas, piece: Piece, box: RectF) {
        val paint = textPaint(piece)
        var baseline = box.top + 12f - paint.fontMetrics.ascent
        piece.text.orEmpty().split('\n').forEach { line ->
            canvas.drawText(line, 0f, baseline, paint)
            baseline += paint.fontSpacing
        }
    }
}
