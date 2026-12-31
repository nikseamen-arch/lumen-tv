package dev.lumen.tv.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.InputStream
import kotlin.math.max
import kotlin.math.min

fun Drawable.toSoftwareBitmap(width: Int, height: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val old = copyBounds()
    val ratio = if (intrinsicWidth > 0 && intrinsicHeight > 0)
        min(width.toFloat() / intrinsicWidth, height.toFloat() / intrinsicHeight) else 0f
    val w = if (ratio > 0) (intrinsicWidth * ratio).toInt().coerceAtLeast(1) else width
    val h = if (ratio > 0) (intrinsicHeight * ratio).toInt().coerceAtLeast(1) else height
    val x = (width - w) / 2
    val y = (height - h) / 2
    try {
        setBounds(x, y, x + w, y + h)
        draw(canvas)
    } finally {
        bounds = old
    }
    return bitmap
}

fun Bitmap.asComposeImage(): ImageBitmap = asImageBitmap()

fun Bitmap.sampleAccent(): Color {
    if (width == 0 || height == 0) return Color(0xFF3DCCC7)
    var r = 0L
    var g = 0L
    var b = 0L
    var n = 0L
    val sx = max(1, width / 8)
    val sy = max(1, height / 8)
    var y = sy / 2
    while (y < height) {
        var x = sx / 2
        while (x < width) {
            val pixel = getPixel(x, y)
            if (android.graphics.Color.alpha(pixel) < 96) { x += sx; continue }
            r += android.graphics.Color.red(pixel)
            g += android.graphics.Color.green(pixel)
            b += android.graphics.Color.blue(pixel)
            n++
            x += sx
        }
        y += sy
    }
    if (n == 0L) return Color(0xFF3DCCC7)
    val rr = (r / n).toInt().coerceIn(48, 210)
    val gg = (g / n).toInt().coerceIn(48, 210)
    val bb = (b / n).toInt().coerceIn(48, 210)
    return Color(
        red = rr / 255f,
        green = gg / 255f,
        blue = bb / 255f,
    )
}

fun placeholderBitmap(seed: String, label: String): Bitmap {
    val (start, end) = paletteFor(seed)
    val width = 320
    val height = 320
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(
        0f,
        0f,
        width.toFloat(),
        height.toFloat(),
        start,
        end,
        Shader.TileMode.CLAMP,
    )
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    paint.shader = null
    paint.color = android.graphics.Color.WHITE
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = 120f
    paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    val letter = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "•"
    canvas.drawText(letter, width / 2f, height / 2f + 42f, paint)
    return bitmap
}

fun paletteFor(seed: String): Pair<Int, Int> {
    val palettes = arrayOf(
        0xFF1C6E78.toInt() to 0xFF102E34.toInt(),
        0xFF8C3A4C.toInt() to 0xFF341820.toInt(),
        0xFF2C6A48.toInt() to 0xFF12261A.toInt(),
        0xFF3A4E92.toInt() to 0xFF161C36.toInt(),
        0xFF8A5A2A.toInt() to 0xFF342414.toInt(),
        0xFF245E86.toInt() to 0xFF102433.toInt(),
    )
    val hash = seed.fold(0) { acc, c -> acc * 31 + c.code }
    return palettes[Math.floorMod(hash, palettes.size)]
}

fun decodeSampled(bytes: ByteArray, maxEdge: Int): Bitmap? {
    if (bytes.isEmpty()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

fun InputStream.readBitmap(maxEdge: Int): Bitmap? = use { decodeSampled(it.readBytes(), maxEdge) }

private fun sampleSize(width: Int, height: Int, maxEdge: Int): Int {
    var size = 1
    val longest = max(width, height)
    while (longest / size > maxEdge * 2) size *= 2
    return min(size, 16).coerceAtLeast(1)
}
