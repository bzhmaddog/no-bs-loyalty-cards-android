package com.brokenpipe.myloyaltycards

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import androidx.compose.ui.graphics.Canvas as ComposeCanvas

/** Sharp at half a phone's width, and six of them stay well within what a widget may hold. */
private const val WIDTH = 480
private const val HEIGHT = (WIDTH / TILE_RATIO).toInt()
private const val CORNER = WIDTH * 0.07f

/** The same tile as [CardTile], for the widget, which can't show composables. */
fun drawTile(context: Context, card: Card): Bitmap {
    val shop = findShop(card.name)
    val background = tileBackground(card, shop)
    val picture = card.picture?.let { BitmapFactory.decodeFile(it.path) }
    val content = createBitmap(WIDTH, HEIGHT)
    val canvas = Canvas(content)
    canvas.drawColor(background.toArgb())
    when {
        picture != null -> canvas.drawPicture(picture)
        shop != null && card.picture == null -> {
            CanvasDrawScope().draw(
                Density(context),
                LayoutDirection.Ltr,
                ComposeCanvas(canvas),
                Size(WIDTH.toFloat(), HEIGHT.toFloat()),
            ) { ShopLogo(context.resources.getStringArray(shop.logo)).draw(this) }
            if (!shop.isExactly(card.name)) {
                val text = layout(card.name, HEIGHT * 0.12f, captionColor(background).toArgb(), maxLines = 1)
                canvas.drawCentered(text, HEIGHT * 0.95f - text.height)
            }
        }

        else -> {
            val text = fittingName(card.name, captionColor(background).toArgb())
            canvas.drawCentered(text, (HEIGHT - text.height) / 2f)
        }
    }
    return rounded(content)
}

private fun Canvas.drawPicture(picture: Bitmap) {
    drawColor(pictureBackground(picture).toArgb())
    val scaleX = WIDTH.toFloat() / picture.width
    val scaleY = HEIGHT.toFloat() / picture.height
    val scale = if (fillsTile(picture)) maxOf(scaleX, scaleY) else minOf(scaleX, scaleY)
    val matrix = Matrix().apply {
        setScale(scale, scale)
        postTranslate((WIDTH - picture.width * scale) / 2, (HEIGHT - picture.height * scale) / 2)
    }
    drawBitmap(picture, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
}

private fun Canvas.drawCentered(text: Layout, top: Float) =
    withTranslation((WIDTH - text.width) / 2f, top) { text.draw(this) }

/** The name as large as fits. A single word shrinks rather than breaking in the middle. */
private fun fittingName(name: String, color: Int): Layout {
    val lines = if (' ' in name.trim()) 2 else 1
    val sizes = generateSequence(HEIGHT * 0.25f) { it * 0.93f }.takeWhile { it > HEIGHT * 0.12f }
    val layouts = sizes.map { layout(name, it, color, lines) }
    return layouts.firstOrNull { text ->
        val words = name.trim().split(' ')
        text.getEllipsisCount(text.lineCount - 1) == 0 && words.all { text.paint.measureText(it) <= text.width }
    } ?: layouts.last()
}

private fun layout(text: String, size: Float, color: Int, maxLines: Int): Layout {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.DEFAULT_BOLD
    }
    return StaticLayout.Builder.obtain(text, 0, text.length, paint, (WIDTH * 0.86f).toInt())
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setMaxLines(maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()
}

private fun rounded(content: Bitmap): Bitmap {
    val result = createBitmap(WIDTH, HEIGHT)
    val canvas = Canvas(result)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = BitmapShader(content, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }
    canvas.drawRoundRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), CORNER, CORNER, fill)
    // Keeps black tiles visible on a black wallpaper.
    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0x50FFFFFF
    }
    canvas.drawRoundRect(1.5f, 1.5f, WIDTH - 1.5f, HEIGHT - 1.5f, CORNER, CORNER, border)
    return result
}
