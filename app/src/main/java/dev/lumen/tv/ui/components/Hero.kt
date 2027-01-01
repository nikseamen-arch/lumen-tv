package dev.lumen.tv.ui.components

import android.graphics.BitmapShader
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Shader
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import dev.lumen.tv.R
import dev.lumen.tv.model.HeroSlide
import dev.lumen.tv.ui.theme.LumenText
import dev.lumen.tv.ui.theme.Muted
import dev.lumen.tv.ui.theme.Paper
import androidx.compose.ui.text.font.FontWeight

/**
 * Обои вместе с затемнением сверху и снизу за один проход. Отдельные полупрозрачные слои на весь экран
 * заметно тормозят графику приставок.
 */
private fun Modifier.shadedWallpaper(image: ImageBitmap): Modifier = drawWithCache {
    val bitmap = image.asAndroidBitmap()
    val scale = maxOf(size.width / bitmap.width, size.height / bitmap.height)
    val picture = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(Matrix().apply {
            setScale(scale, scale)
            postTranslate((size.width - bitmap.width * scale) / 2f, (size.height - bitmap.height * scale) / 2f)
        })
    }
    val stops = FloatArray(21) { it / 20f }
    val light = IntArray(stops.size) { i -> (255 * wallpaperLight(stops[i])).toInt().let { android.graphics.Color.rgb(it, it, it) } }
    val shade = LinearGradient(0f, 0f, 0f, size.height, light, stops, Shader.TileMode.CLAMP)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { shader = ComposeShader(picture, shade, PorterDuff.Mode.MULTIPLY) }
    onDrawBehind { drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) }
}

/** Доля света на высоте y (0 — верх): сверху темнее под часами и названием, снизу — под приложениями. */
private fun wallpaperLight(y: Float): Float {
    val edges = if (y < .5f) .28f * (1f - y * 2f) else .55f * (y * 2f - 1f)
    val bottom = .54f * ((y - .48f) / .52f).coerceIn(0f, 1f)
    return (1f - edges) * (1f - bottom)
}

@Composable
fun HeroPane(
    hero: HeroSlide?,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        Crossfade(
            targetState = hero,
            animationSpec = tween(durationMillis = 900),
            label = "hero-fade",
        ) { slide ->
            Box(Modifier.fillMaxSize()) {
                val image = slide?.image
                if (image != null) {
                    val label = stringResource(R.string.hero_content_description, stringResource(slide.titleRes))
                    Box(Modifier.fillMaxSize().graphicsLayer().shadedWallpaper(image).semantics { contentDescription = label })
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF12343A), Color(0xFF07080C)),
                                ),
                            ),
                    )
                }
                val name=slide?.let { stringResource(it.titleRes) }.orEmpty()
                androidx.tv.material3.Text(
                    name.uppercase(), modifier=Modifier.padding(start=44.dp,top=36.dp,end=185.dp),
                    color=Color.White.copy(alpha=.94f),fontSize=29.sp,letterSpacing=4.sp,
                    fontWeight=FontWeight.Light,maxLines=1,
                    overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }

    }
}

@Composable
fun HeroFullscreen(
    hero: HeroSlide?,
    custom: Boolean,
    onStep: (Int) -> Unit,
    onPick: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    val stage = remember { FocusRequester() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Crossfade(
            targetState = hero,
            animationSpec = tween(700),
            label = "hero-full",
        ) { slide ->
            Box(Modifier.fillMaxSize()) {
                if (slide?.image != null) {
                    Image(
                        bitmap = slide.image,
                        contentDescription = stringResource(slide.titleRes),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(0.35f), Color.Transparent, Color.Black.copy(0.62f)),
                            ),
                        ),
                )
                Column(Modifier.padding(start = 48.dp, top = 48.dp)) {
                    LumenText(
                        text = slide?.let { stringResource(it.titleRes) }.orEmpty(),
                        color = Paper,
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    LumenText(
                        text = stringResource(R.string.hero_nav_hint),
                        color = Muted,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = 108.dp)
                .focusRequester(stage)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionLeft -> {
                            onStep(-1)
                            true
                        }
                        Key.DirectionRight -> {
                            onStep(1)
                            true
                        }
                        else -> false
                    }
                }
                .focusable(),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 48.dp, bottom = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeroButton(stringResource(R.string.hero_pick), onPick)
            if (custom && hero?.custom == true) {
                HeroButton(stringResource(R.string.hero_clear), onClear)
            }
            HeroButton(stringResource(R.string.hero_close), onClose)
        }
    }
    LaunchedEffect(Unit) {
        runCatching { stage.requestFocus() }
    }
}

@Composable
private fun HeroButton(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.12f),
            contentColor = Paper,
            focusedContainerColor = Paper,
            focusedContentColor = Color(0xFF07080C),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
    ) {
        LumenText(
            text = label,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            fontSize = 16.sp,
        )
    }
}
