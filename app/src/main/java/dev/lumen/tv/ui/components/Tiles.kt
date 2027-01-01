package dev.lumen.tv.ui.components

import dev.lumen.tv.model.AppEntry
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface
import androidx.compose.foundation.BorderStroke
import dev.lumen.tv.ui.theme.LumenText
import dev.lumen.tv.ui.theme.Paper
import dev.lumen.tv.ui.theme.Teal

private val TileShape = RoundedCornerShape(16.dp)

/** Рамка выбранной плитки: тонкая, средняя или толстая. У двух последних есть контур другой яркости, чтобы она читалась на любом фоне. */
fun Modifier.focusFrame(level:Int,color:Color):Modifier {
    if(level<=0) return border(1.5.dp,color,TileShape)
    val line=if(level==1) 2.5.dp else 3.5.dp
    val contour=if(color.luminance()>.35f) Color.Black.copy(alpha=.72f) else Color.White.copy(alpha=.85f)
    return drawBehind {
        val w=line.toPx()
        val inset=Offset(w/2,w/2)
        val box=Size(size.width-w,size.height-w)
        val round=CornerRadius(16.dp.toPx()-w/2)
        drawRoundRect(contour,inset,box,round,Stroke(w+2.dp.toPx()))
        drawRoundRect(color,inset,box,round,Stroke(w))
    }
}

@Composable
fun AppTile(entry:AppEntry,w:Dp,h:Dp,selected:Boolean,marked:Boolean,iconRes:Int?,
            onClick:()->Unit,onLong:()->Unit,labelColor:Color=Paper) {
    val look=dev.lumen.tv.ui.LocalLook.current
    val focus by animateFloatAsState(if(selected)1f else 0f,tween(look.horizontal),label="focus")
    val caption by animateFloatAsState(if(selected || look.labels)1f else 0f,
        tween(if(look.smooth && !look.lite)150 else 0),label="caption")

    Column(Modifier.width(w),horizontalAlignment=Alignment.CenterHorizontally) {
        Box(Modifier.size(w,h).graphicsLayer {
            val scale=1f+look.zoom/100f*focus
            scaleX=scale
            scaleY=scale
            shape=TileShape
            shadowElevation=if(look.glow && !look.lite) 10.dp.toPx()*focus else 0f
            // Готовая картинка вместо пяти слоёв на каждый кадр. Увеличенная плитка рисуется заново, чтобы остаться чёткой
            compositingStrategy=if(focus==0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }.pointerInput(entry.packageName,onClick,onLong) {
            detectTapGestures(onTap={onClick()},onLongPress={onLong()})
        }.then(if(marked) Modifier.border(2.dp,Teal,TileShape) else Modifier)) {
            TileFace(entry.packageName,entry.banner,entry.icon,iconRes,entry.accent,entry.label,entry.tileColor)
            if(look.glossy && !look.lite) {
                val amount=look.shine/100f
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to Color.White.copy(alpha=amount),
                    .38f to Color.White.copy(alpha=amount*.23f),
                    .61f to Color.Transparent,
                    1f to Color.Black.copy(alpha=amount*.32f)),TileShape)
                    .border(1.dp,Brush.verticalGradient(listOf(Color.White.copy(alpha=amount*1.35f),Color.Transparent)),TileShape))
            }
        }
        if(!look.lite || selected || look.labels) LumenText(entry.label,Modifier.graphicsLayer { alpha=if(look.lite) 1f else caption }.padding(top=7.dp),color=labelColor,
            fontSize=13.sp,maxLines=1)
    }
}

@Composable
private fun TileFace(
    packageName: String,
    banner: ImageBitmap?,
    icon: ImageBitmap?,
    iconRes: Int?,
    accent: Color,
    label: String,
    tileColor: Int?,
) {
    val look = dev.lumen.tv.ui.LocalLook.current
    val base = (tileColor ?: dev.lumen.tv.util.brandBackground(packageName))?.let { Color(it or 0xFF000000.toInt()) } ?: when (iconRes) {
        dev.lumen.tv.R.drawable.ic_settings -> Color(0xFF667181)
        dev.lumen.tv.R.drawable.ic_wifi -> Color(0xFF007CC5)
        dev.lumen.tv.R.drawable.ic_inputs -> Color(0xFF433A91)
        else -> {
            val light = accent.red * .299f + accent.green * .587f + accent.blue * .114f
            val target = if (light > .55f) Color(0xFF12182A) else Color(0xFFF1F4FA)
            androidx.compose.ui.graphics.lerp(accent, target, .72f)
        }
    }
    val brush = remember(base) { Brush.verticalGradient(listOf(
        androidx.compose.ui.graphics.lerp(base, Color.White, .15f),
        base,
        androidx.compose.ui.graphics.lerp(base, Color.Black, .16f),
    )) }
    Box(
        modifier = Modifier.fillMaxSize().then(if (look.styled || iconRes!=null) Modifier.background(brush, TileShape).border(1.dp, Color.White.copy(alpha = .18f), TileShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        when {
            iconRes != null -> Image(
                painter = painterResource(iconRes), contentDescription = label,
                modifier = Modifier.fillMaxSize(.68f),
            )
            icon != null -> Image(
                bitmap = icon, contentDescription = label,
                modifier = Modifier.fillMaxWidth(.87f).fillMaxHeight(look.size/100f), contentScale = ContentScale.Fit,
            )
            banner != null -> Image(
                bitmap = banner, contentDescription = label,
                modifier = Modifier.fillMaxSize().clip(TileShape),
                contentScale = ContentScale.Fit,
            )
            else -> Unit
        }
    }
}
