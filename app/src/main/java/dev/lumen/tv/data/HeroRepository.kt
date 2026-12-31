package dev.lumen.tv.data

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import dev.lumen.tv.R
import dev.lumen.tv.model.HeroSlide
import dev.lumen.tv.util.asComposeImage
import dev.lumen.tv.util.readBitmap
import dev.lumen.tv.util.sampleAccent

class HeroRepository(private val context: Context) {
    fun load(customHeroUri: String?): List<HeroSlide> {
        val slides = BUILTIN.map { spec ->
            val bitmap = runCatching {
                context.assets.open(spec.asset).readBitmap(MAX_EDGE)
            }.getOrNull()
            HeroSlide(
                id = spec.id,
                titleRes = spec.titleRes,
                subtitleRes = spec.subtitleRes,
                image = bitmap?.asComposeImage(),
                accent = bitmap?.sampleAccent() ?: spec.fallback,
                custom = false,
            )
        }
        val custom = customHeroUri?.let { decodeCustom(it) }
        return if (custom != null) slides + custom else slides
    }

    private fun decodeCustom(uriString: String): HeroSlide? {
        val bitmap = runCatching {
            val source = android.graphics.ImageDecoder.createSource(context.contentResolver, Uri.parse(uriString))
            android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val scale = minOf(1.0, MAX_EDGE.toDouble() / maxOf(w, h))
                decoder.setTargetSize(maxOf(1, (w * scale).toInt()), maxOf(1, (h * scale).toInt()))
            }
        }.getOrNull() ?: return null
        return HeroSlide(
            id = "custom",
            titleRes = R.string.hero_custom_title,
            subtitleRes = R.string.hero_custom_sub,
            image = bitmap.asComposeImage(),
            accent = bitmap.sampleAccent(),
            custom = true,
        )
    }

    private data class Spec(
        val id: String,
        val asset: String,
        val titleRes: Int,
        val subtitleRes: Int,
        val fallback: Color,
    )

    private companion object {
        const val MAX_EDGE = 1280
        val BUILTIN = listOf(
            Spec("aurora", "heroes/aurora.jpg", R.string.hero_aurora_title, R.string.hero_aurora_sub, Color(0xFF1C8C86)),
            Spec("horizon", "heroes/horizon.jpg", R.string.hero_horizon_title, R.string.hero_horizon_sub, Color(0xFFC47A45)),
            Spec("city", "heroes/city.jpg", R.string.hero_city_title, R.string.hero_city_sub, Color(0xFF3E6E9A)),
            Spec("nebula", "heroes/nebula.jpg", R.string.hero_nebula_title, R.string.hero_nebula_sub, Color(0xFF2E6F8A)),
        )
    }
}
