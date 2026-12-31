package dev.lumen.tv.ui.components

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
import androidx.compose.ui.graphics.Color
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

@Composable
fun HeroPane(
    heroes: List<HeroSlide>,
    index: Int,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        Crossfade(
            targetState = index,
            animationSpec = tween(durationMillis = 900),
            label = "hero-fade",
        ) { page ->
            val slide = heroes.getOrNull(page)
            Box(Modifier.fillMaxSize()) {
                if (slide?.image != null) {
                    Image(
                        bitmap = slide.image,
                        contentDescription = stringResource(
                            R.string.hero_content_description,
                            stringResource(slide.titleRes),
                        ),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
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
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.28f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.55f),
                                ),
                            ),
                        ),
                )
                Column(Modifier.padding(start = 48.dp, top = 36.dp, end = 220.dp)) {
                    LumenText(
                        text = slide?.let { stringResource(it.titleRes) }.orEmpty(),
                        color = Paper,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                    LumenText(
                        text = slide?.let { stringResource(it.subtitleRes) }.orEmpty(),
                        color = Muted,
                        fontSize = 18.sp,
                        modifier = Modifier.padding(top = 6.dp),
                        maxLines = 1,
                    )
                }
            }
        }
        LumenText(
            text = stringResource(R.string.hero_swipe_hint),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp),
            color = Paper.copy(alpha = 0.86f),
            fontSize = 14.sp,
        )
    }
}

@Composable
fun HeroFullscreen(
    heroes: List<HeroSlide>,
    index: Int,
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
            targetState = index,
            animationSpec = tween(700),
            label = "hero-full",
        ) { page ->
            val slide = heroes.getOrNull(page)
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
            if (custom && (heroes.getOrNull(index)?.custom == true || heroes.none { it.custom })) {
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
