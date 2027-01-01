@file:Suppress("DEPRECATION")

package dev.lumen.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import dev.lumen.tv.util.ConfirmKey
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.foundation.lazy.list.TvLazyColumn
import androidx.tv.foundation.lazy.list.items
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import dev.lumen.tv.R
import dev.lumen.tv.model.AppEntry
import dev.lumen.tv.ui.theme.LocalLumenStyle
import dev.lumen.tv.ui.theme.LumenText
import dev.lumen.tv.ui.theme.Paper

class MenuItem(val sign: String, val label: String, val danger: Boolean = false, val run: () -> Unit)

@Composable
fun AppMenu(
    app: AppEntry,
    onMove: () -> Unit,
    onHide: () -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
) = ActionMenu(app.label, app.packageName, listOf(
    MenuItem("↔", stringResource(R.string.menu_move), run = onMove),
    MenuItem("−", stringResource(R.string.menu_hide), run = onHide),
    MenuItem("ⓘ", stringResource(R.string.menu_info), run = onInfo),
    MenuItem("×", stringResource(R.string.menu_uninstall), danger = true, run = onUninstall),
))

@Composable
fun ActionMenu(title: String, key: String, items: List<MenuItem>) {
    val focus=remember { FocusRequester() }
    val confirm=remember(key){ConfirmKey()}
    var selected by remember(key){mutableIntStateOf(0)}
    val style=LocalLumenStyle.current
    Scrim {
        Column(Modifier.width(326.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(style.menu))
            .focusRequester(focus).onPreviewKeyEvent { e ->
                val down=e.type==KeyEventType.KeyDown
                val k=e.nativeKeyEvent
                when(e.key) {
                    Key.DirectionUp,Key.DirectionDown -> {
                        if(down) selected=(selected+if(e.key==Key.DirectionDown)1 else -1).coerceIn(0,items.lastIndex)
                        true
                    }
                    Key.DirectionCenter,Key.Enter,Key.NumPadEnter,Key.ButtonA -> {
                        if(confirm.accept(down,k.repeatCount,k.downTime,k.isCanceled)) items[selected].run()
                        true
                    }
                    else -> false
                }
            }.focusable().padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            LumenText(title,Modifier.padding(start=12.dp,top=6.dp,bottom=12.dp),color=style.screenText,fontSize=21.sp,maxLines=1)
            items.forEachIndexed { index,item ->
                val focused=selected==index
                // Красный «Удалить» читается и на тёмной, и на светлой подсветке.
                val color=when {item.danger -> Color(0xffd63a47)
                    focused -> style.rowFocusText
                    else -> style.screenText }
                Row(Modifier.fillMaxWidth().height(45.dp).clip(RoundedCornerShape(12.dp))
                    .background(if(focused) style.rowFocus else style.menuRow)
                    .pointerInput(key,index){detectTapGestures { item.run() }}
                    .padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically) {
                    LumenText(item.sign,Modifier.width(32.dp),color=color,fontSize=21.sp)
                    LumenText(item.label,color=color,fontSize=17.sp,maxLines=1)
                }
            }
        }
    }
    LaunchedEffect(key){focus.requestFocus()}
}

@Composable
fun HiddenManager(
    apps: List<AppEntry>,
    onShow: (String) -> Unit,
    onClose: () -> Unit,
) {
    val first = remember { FocusRequester() }
    val style = LocalLumenStyle.current
    Scrim {
        Column(
            modifier = Modifier
                .width(520.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(style.menu))
                .padding(18.dp),
        ) {
            LumenText(
                text = stringResource(R.string.hidden_title),
                color = style.screenText,
                fontSize = 22.sp,
            )
            if (apps.isEmpty()) {
                LumenText(
                    text = stringResource(R.string.hidden_empty),
                    color = style.screenText.copy(alpha = 0.7f),
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 16.dp, bottom = 16.dp),
                )
                MenuButton(stringResource(R.string.hero_close), first, onClose)
            } else {
                TvLazyColumn(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(apps, key = { it.packageName }) { app ->
                        val requester = if (app == apps.first()) first else null
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            LumenText(
                                text = app.label,
                                color = style.screenText,
                                fontSize = 16.sp,
                                maxLines = 1,
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                            )
                            MenuButton(
                                label = stringResource(R.string.hidden_show),
                                requester = requester,
                                onClick = { onShow(app.packageName) },
                            )
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(apps.firstOrNull()?.packageName) {
        runCatching { first.requestFocus() }
    }
}

@Composable
private fun Scrim(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun MenuButton(
    label: String,
    requester: FocusRequester?,
    onClick: () -> Unit,
) {
    val style = LocalLumenStyle.current
    Surface(
        onClick = onClick,
        modifier = if (requester != null) Modifier.focusRequester(requester) else Modifier,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(14.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = style.menuRow,
            contentColor = style.screenText,
            focusedContainerColor = style.rowFocus,
            focusedContentColor = style.rowFocusText,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
    ) {
        LumenText(
            text = label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            fontSize = 16.sp,
        )
    }
}
