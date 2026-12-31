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

fun Drawable.toSoftwareBitmap(width: Int, height: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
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

/** Итоговая длинная сторона не больше maxEdge; поток открывается дважды, целиком в память не читается. */
fun decodeSampled(open: () -> InputStream?, maxEdge: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val probe = open() ?: return null
    probe.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val longest = max(bounds.outWidth, bounds.outHeight)
    var sample = 1
    while (longest / (sample * 2) >= maxEdge) sample *= 2
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = open()?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
    val edge = max(decoded.width, decoded.height)
    if (edge <= maxEdge) return decoded
    val k = maxEdge.toFloat() / edge
    return Bitmap.createScaledBitmap(
        decoded,
        (decoded.width * k).toInt().coerceAtLeast(1),
        (decoded.height * k).toInt().coerceAtLeast(1),
        true,
    )
}

fun InputStream.readBitmap(maxEdge: Int): Bitmap? {
    val bytes = use { it.readBytes() }
    return decodeSampled({ bytes.inputStream() }, maxEdge)
}

/** Маленькая размытая копия для фона: считается один раз вместо размытия всего экрана. */
fun Bitmap.softBackdrop(): Bitmap {
    val w = 128
    val h = (height * w / width).coerceIn(1, 256)
    val small = Bitmap.createScaledBitmap(this, w, h, true)
    var src = IntArray(w * h)
    small.getPixels(src, 0, w, 0, 0, w, h)
    repeat(3) {
        src = boxBlur(src, w, h, 3, horizontal = true)
        src = boxBlur(src, w, h, 3, horizontal = false)
    }
    return Bitmap.createBitmap(src, w, h, Bitmap.Config.ARGB_8888)
}

private fun boxBlur(src: IntArray, w: Int, h: Int, radius: Int, horizontal: Boolean): IntArray {
    val out = IntArray(src.size)
    val count = radius * 2 + 1
    for (y in 0 until h) {
        for (x in 0 until w) {
            var r = 0
            var g = 0
            var b = 0
            for (d in -radius..radius) {
                val xx = if (horizontal) (x + d).coerceIn(0, w - 1) else x
                val yy = if (horizontal) y else (y + d).coerceIn(0, h - 1)
                val p = src[yy * w + xx]
                r += p shr 16 and 0xFF
                g += p shr 8 and 0xFF
                b += p and 0xFF
            }
            out[y * w + x] = (0xFF shl 24) or (r / count shl 16) or (g / count shl 8) or (b / count)
        }
    }
    return out
}
