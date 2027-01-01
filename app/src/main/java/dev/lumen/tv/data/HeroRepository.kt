package dev.lumen.tv.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import dev.lumen.tv.R
import dev.lumen.tv.model.HeroSlide
import dev.lumen.tv.util.asComposeImage
import dev.lumen.tv.util.readBitmap

class HeroRepository(private val context: Context) {
    /** Список обоев без картинок: в памяти остаются только показанные. */
    fun list(customHeroUri: String?): List<HeroSlide> =
        if (customHeroUri != null && readable(customHeroUri)) BUILTIN + custom(customHeroUri) else BUILTIN

    fun image(slide: HeroSlide): ImageBitmap? = runCatching {
        if (slide.custom) decodeCustom(slide.source, MAX_EDGE) else context.assets.open(slide.source).readBitmap(MAX_EDGE)
    }.getOrNull()?.asComposeImage()

    /** Фото могли удалить или отключить носитель. Проверяем крошечной копией. */
    private fun readable(uri: String): Boolean =
        runCatching { decodeCustom(uri, 32).recycle() }.isSuccess

    private fun decodeCustom(uri: String, edge: Int): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, Uri.parse(uri))
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width
            val h = info.size.height
            val scale = minOf(1.0, edge.toDouble() / maxOf(w, h))
            decoder.setTargetSize(maxOf(1, (w * scale).toInt()), maxOf(1, (h * scale).toInt()))
        }
    }

    private companion object {
        const val MAX_EDGE = 1280
        val BUILTIN = listOf(
            HeroSlide("aurora", R.string.hero_aurora_title, R.string.hero_aurora_sub, false, "heroes/aurora.jpg"),
            HeroSlide("horizon", R.string.hero_horizon_title, R.string.hero_horizon_sub, false, "heroes/horizon.jpg"),
            HeroSlide("city", R.string.hero_city_title, R.string.hero_city_sub, false, "heroes/city.jpg"),
            HeroSlide("nebula", R.string.hero_nebula_title, R.string.hero_nebula_sub, false, "heroes/nebula.jpg"),
        )

        fun custom(uri: String) = HeroSlide("custom", R.string.hero_custom_title, R.string.hero_custom_sub, true, uri)
    }
}
