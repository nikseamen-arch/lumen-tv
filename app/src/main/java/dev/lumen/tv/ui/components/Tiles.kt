package dev.lumen.tv.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface
import androidx.compose.foundation.BorderStroke
import dev.lumen.tv.ui.theme.LocalLumenStyle
import dev.lumen.tv.ui.theme.LumenText
import dev.lumen.tv.ui.theme.Paper

private val TileShape = RoundedCornerShape(16.dp)

@Composable
fun AppTile(
    label: String,
    banner: ImageBitmap?,
    icon: ImageBitmap?,
    accent: Color,
    focusRequester: FocusRequester,
    dimmed: Boolean,
    marked: Boolean,
    iconRes: Int? = null,
    labelColor: Color = Paper,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val style = LocalLumenStyle.current
    var hasFocus by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (hasFocus) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "tile-scale",
    )
    val lift by animateFloatAsState(
        targetValue = if (hasFocus) -10f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "tile-lift",
    )
    val dim by animateFloatAsState(
        targetValue = if (dimmed && !hasFocus) 0.58f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tile-dim",
    )
    Column(
        modifier = Modifier.width(132.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(108.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationY = lift
                    alpha = dim
                    shadowElevation = if (hasFocus) 28f else 0f
                    shape = TileShape
                    clip = false
                    ambientShadowColor = accent.copy(alpha = 0.55f)
                    spotShadowColor = accent.copy(alpha = 0.85f)
                }
                .then(
                    if (marked) {
                        Modifier.border(2.dp, style.focusBorder, TileShape)
                    } else {
                        Modifier
                    },
                ),
        ) {
            Surface(
                onClick = onClick,
                onLongClick = onLongClick,
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester)
                    .onFocusChanged {
                        val now = it.isFocused || it.hasFocus
                        if (now != hasFocus) {
                            hasFocus = now
                            if (now) onFocused()
                        }
                    },
                shape = ClickableSurfaceDefaults.shape(shape = TileShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color.Transparent,
                    contentColor = Paper,
                    focusedContainerColor = Color.Transparent,
                    focusedContentColor = Paper,
                    pressedContainerColor = Color.White.copy(alpha = 0.08f),
                    pressedContentColor = Paper,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = Paper,
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 0.97f),
                glow = ClickableSurfaceDefaults.glow(
                    focusedGlow = Glow(accent.copy(alpha = 0.45f), 18.dp),
                ),
                border = ClickableSurfaceDefaults.border(
                    focusedBorder = Border(
                        border = BorderStroke(2.dp, style.focusBorder),
                        shape = TileShape,
                    ),
                ),
            ) {
                TileFace(banner = banner, icon = icon, iconRes = iconRes, accent = accent, label = label)
                if (hasFocus) Sheen()
            }
        }
        LumenText(
            text = label,
            modifier = Modifier
                .padding(top = 8.dp)
                .height(22.dp)
                .graphicsLayer { this.alpha = if (hasFocus) 1f else 0f },
            fontSize = 14.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun TileFace(
    banner: ImageBitmap?,
    icon: ImageBitmap?,
    iconRes: Int?,
    accent: Color,
    label: String,
) {
    val style = LocalLumenStyle.current
    val fill = style.tileFill
    val brush = if (fill != null) {
        SolidColor(fill)
    } else {
        Brush.linearGradient(listOf(accent.copy(alpha = 0.95f), accent.copy(alpha = 0.45f)))
    }
    when {
        banner != null && iconRes == null -> Image(
            bitmap = banner,
            contentDescription = label,
            modifier = Modifier.fillMaxSize().clip(TileShape),
            contentScale = ContentScale.Crop,
        )
        else -> Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(TileShape)
                .background(brush),
            contentAlignment = Alignment.Center,
        ) {
            when {
                iconRes != null -> Image(
                    painter = painterResource(iconRes),
                    contentDescription = label,
                    modifier = Modifier.size(46.dp),
                    colorFilter = ColorFilter.tint(style.tileContent),
                )
                icon != null -> Image(
                    bitmap = icon,
                    contentDescription = label,
                    modifier = Modifier.size(64.dp),
                )
                banner != null -> Image(
                    bitmap = banner,
                    contentDescription = label,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

@Composable
private fun Sheen() {
    // Блик проходит один раз при получении фокуса, дальше плитка не перерисовывается.
    val progress = remember { Animatable(-0.4f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1.4f, tween(durationMillis = 700, easing = LinearEasing))
    }
    val shift = progress.value
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.28f),
                        Color.Transparent,
                    ),
                    start = Offset(shift * 280f, 0f),
                    end = Offset(shift * 280f + 70f, 220f),
                ),
            ),
    )
}
