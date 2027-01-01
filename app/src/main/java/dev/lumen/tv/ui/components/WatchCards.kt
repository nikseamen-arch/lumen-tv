package dev.lumen.tv.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lumen.tv.R
import dev.lumen.tv.model.WatchCard
import dev.lumen.tv.ui.LocalLook
import dev.lumen.tv.ui.theme.LocalLumenStyle
import dev.lumen.tv.ui.theme.LumenText
import dev.lumen.tv.ui.theme.Paper
import kotlin.math.pow

val WatchCardHeight = 76.dp
private val CardShape = RoundedCornerShape(16.dp)

/** Ряд «Продолжить просмотр». Без постеров: у Lumen нет доступа в интернет. */
@Composable
fun WatchCards(cards: List<WatchCard>, selected: Int, width: Dp, gap: Dp, modifier: Modifier,
               onClick: (Int) -> Unit, onLong: (Int) -> Unit) {
    Column(modifier) {
        // Длинное название выбранной карточки целиком видно над рядом
        LumenText(cards.getOrNull(selected)?.title ?: stringResource(R.string.watch_title), Modifier.height(27.dp), color = Paper, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            cards.forEachIndexed { index, card -> key(card.key) {
                Card(card, index == selected, Modifier.width(width).height(WatchCardHeight)
                    .pointerInput(card.key, index) { detectTapGestures(onTap = { onClick(index) }, onLongPress = { onLong(index) }) })
            } }
        }
    }
}

@Composable
private fun Card(card: WatchCard, selected: Boolean, modifier: Modifier) {
    val look = LocalLook.current
    val style = LocalLumenStyle.current
    val fill = remember(card.accent) {
        // Яркие цвета гасим сильнее, иначе белый текст на них не читается
        val keep = (.12f / card.accent.luminance().coerceAtLeast(.12f)).pow(.45f)
        Brush.linearGradient(listOf(lerp(Color.Black, card.accent, .75f * keep), lerp(Color.Black, card.accent, .45f * keep)))
    }
    Box(Modifier.graphicsLayer {
        val scale = if (selected) 1f + look.zoom / 100f else 1f
        scaleX = scale
        scaleY = scale
    }) {
        Box(modifier.clip(CardShape).background(fill).border(1.dp, Color.White.copy(alpha = .18f), CardShape)) {
            Row(Modifier.padding(start = 12.dp, top = 12.dp, end = 12.dp)) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                    if (card.icon != null) Image(card.icon, card.app, Modifier.fillMaxSize(.84f), contentScale = ContentScale.Fit)
                }
                Column(Modifier.padding(start = 10.dp)) {
                    LumenText(card.title, color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    LumenText(card.note, Modifier.padding(top = 2.dp), color = Paper.copy(alpha = .78f), fontSize = 12.sp, maxLines = 1)
                }
            }
            if (card.progress != null) Box(Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                .fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = .25f))) {
                Box(Modifier.fillMaxWidth(card.progress).fillMaxHeight().background(Paper))
            }
        }
        if (selected) Box(Modifier.matchParentSize().focusFrame(look.frame, style.frame))
    }
}

/** Подсказка, за которой спрятан ряд. */
@Composable
fun WatchHint(count: Int, modifier: Modifier, onClick: () -> Unit) {
    LumenText(
        stringResource(R.string.watch_hint, count),
        modifier.pointerInput(Unit) { detectTapGestures { onClick() } }
            .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .5f))
            .border(1.dp, Color.White.copy(alpha = .16f), RoundedCornerShape(50))
            .padding(horizontal = 15.dp, vertical = 6.dp),
        color = Paper, fontSize = 13.sp,
    )
}
