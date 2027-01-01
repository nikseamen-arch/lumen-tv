@file:Suppress("DEPRECATION")

package dev.lumen.tv.ui

import android.os.Build
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.launch
import dev.lumen.tv.util.BackStep
import dev.lumen.tv.util.Grid
import dev.lumen.tv.util.backStep
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.foundation.PivotOffsets
import androidx.tv.foundation.lazy.list.TvLazyColumn
import androidx.tv.foundation.lazy.list.TvLazyRow
import androidx.tv.foundation.lazy.list.items
import dev.lumen.tv.R
import dev.lumen.tv.model.AppEntry
import dev.lumen.tv.model.QuickAction
import dev.lumen.tv.ui.components.AppMenu
import dev.lumen.tv.ui.components.AppTile
import dev.lumen.tv.ui.components.ClockCapsule
import dev.lumen.tv.ui.components.ClockView
import dev.lumen.tv.ui.components.focusFrame
import dev.lumen.tv.ui.components.ActionMenu
import dev.lumen.tv.ui.components.MenuItem
import dev.lumen.tv.ui.components.WatchCardHeight
import dev.lumen.tv.ui.components.WatchCards
import dev.lumen.tv.ui.components.WatchHint
import dev.lumen.tv.ui.components.HeroFullscreen
import dev.lumen.tv.ui.components.HeroPane
import dev.lumen.tv.ui.components.HiddenManager
import dev.lumen.tv.ui.theme.Ink
import dev.lumen.tv.ui.theme.LocalLumenStyle
import dev.lumen.tv.ui.theme.LumenStyles
import dev.lumen.tv.ui.theme.LumenText
import dev.lumen.tv.ui.theme.Paper
import dev.lumen.tv.ui.theme.Teal

@Composable
fun HomeScreen(viewModel: HomeViewModel, measure:()->Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("appearance",0) }
    var panel by remember { mutableStateOf(false) }
    var look by remember { mutableStateOf(Appearance(prefs.getInt("size",75),prefs.getBoolean("labels",false),prefs.getBoolean("styled",true),prefs.getBoolean("glow",true),prefs.getInt("glass",65),
        prefs.getBoolean("compact",true),prefs.getInt("preview",25),prefs.getBoolean("glossy",true),
        prefs.getInt("shine",20),prefs.getInt("zoom",10),prefs.getBoolean("smooth",true),prefs.getInt("speed",1),prefs.getBoolean("lite",true),prefs.getString("theme","standard") ?: "standard",prefs.getInt("frame",0)).valid()) }
    val home by viewModel.home.collectAsStateWithLifecycle()
    val clock by viewModel.clock.collectAsStateWithLifecycle()
    LaunchedEffect(home) { panel=false }
    androidx.compose.runtime.CompositionLocalProvider(LocalLumenStyle provides LumenStyles.byId(look.theme)) {
    if (panel) Panel(look, { value ->
        look=value
        prefs.edit().putInt("size",value.size).putBoolean("labels",value.labels).putBoolean("styled",value.styled).putBoolean("glow",value.glow).putInt("glass",value.transparency)
            .putBoolean("compact",value.compact).putInt("preview",value.preview).putBoolean("glossy",value.glossy)
            .putInt("shine",value.shine).putInt("zoom",value.zoom).putBoolean("smooth",value.smooth).putInt("speed",value.speed).putBoolean("lite",value.lite).putString("theme",value.theme).putInt("frame",value.frame).apply()
    }, {panel=false}, viewModel::openHidden, viewModel::expandHero,viewModel.interval.collectAsStateWithLifecycle().value,viewModel::changeInterval,measure,
        viewModel.clockOnBack.collectAsStateWithLifecycle().value,viewModel::changeBack,viewModel)
    androidx.compose.runtime.CompositionLocalProvider(LocalLook provides look) {
        Desktop(viewModel,home) { panel=true }
    }
    if (clock) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { viewModel.clock.value=false } }) {
        AndroidView(::ClockView,Modifier.fillMaxSize())
    }
    }
}

@Composable
private fun Desktop(viewModel:HomeViewModel, home:Int, settings:()->Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val root = remember { FocusRequester() }
    val order = remember(state.apps,state.hiddenPackages,state.dockOrder) {
        val shown=state.apps.filterNot { it.packageName in state.hiddenPackages }
        val indexed=shown.associateBy { it.packageName }
        val pinned=state.dockOrder.toHashSet()
        state.dockOrder.mapNotNull { indexed[it] } + shown.filterNot { it.packageName in pinned }
    }
    val names = QuickAction.entries.map { it.label() }
    val shortcuts = remember(names) { QuickAction.entries.zip(names) { action,name -> AppEntry(action.key,name,null,null,Teal) }.reversed() }
    val cells = remember(order,shortcuts) { order.take(9) + shortcuts + order.drop(9) }
    var selected by remember { mutableStateOf<String?>(null) }
    var prior by remember { mutableStateOf(0) }
    val lastStep=remember { longArrayOf(0L) }
    var turns by remember { mutableStateOf(0) }
    // Новое значение ставит сетку сразу на место, без прокрутки через весь список
    var jump by remember { mutableStateOf(0) }
    var homeSeen by remember { mutableStateOf(home) }
    // Ряд «Продолжить просмотр»: -1 — выбраны приложения
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val watch by viewModel.watchSettings.collectAsStateWithLifecycle()
    var cardAt by remember { mutableStateOf(-1) }
    fun start(instant:Boolean) {
        cardAt=-1
        selected=null
        prior=0
        turns=0
        if(instant) jump++
    }
    if(homeSeen!=home) {
        homeSeen=home
        start(true)
    }
    val moving = state.reorderPackage
    val card = if(cardAt>=0 && moving==null) cards.getOrNull(cardAt.coerceAtMost(cards.lastIndex)) else null
    val cardIndex = if(card==null) -1 else cards.indexOf(card)
    val current = cells.indexOfFirst { it.packageName == (moving ?: selected) }
        .takeIf { it >= 0 } ?: prior.coerceIn(0,cells.lastIndex)
    val rowCount=(cells.size+5)/6
    val top=current/6
    val look=LocalLook.current
    val column by key(jump) { animateFloatAsState((current%6).toFloat(),tween(look.horizontal),label="focus column") }
    val motion = key(rowCount,jump) { animateFloatAsState((turns*rowCount+top).toFloat(),
        tween(look.vertical),label="vertical navigation") }
    val active=cells[current]
    val overlay=state.heroExpanded || state.showHidden || state.menuPackage!=null || state.cardMenu!=null
    fun select(i:Int) {
        prior=i
        selected=cells[i].packageName

    }
    fun activate(entry:AppEntry, long:Boolean) {
        val pkg=entry.packageName
        val action=QuickAction.entries.find { it.key==pkg }
        when {
            action==QuickAction.Settings -> if(long) viewModel.openHidden() else settings()
            action!=null -> viewModel.openAction(action)
            long -> viewModel.openMenu(pkg)
            else -> viewModel.openApp(pkg)
        }
    }
    val target=card?.key ?: active.packageName
    fun fire(long:Boolean) {
        if(card==null) activate(active,long) else if(long) viewModel.openCardMenu(card) else viewModel.openCard(card)
    }
    LaunchedEffect(cards.isEmpty()) { if(cards.isEmpty()) cardAt=-1 }
    val scope=rememberCoroutineScope()
    var hold by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var pressed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.focusToken,overlay,state.loading) {
        if(!overlay) root.requestFocus()
    }
    LaunchedEffect(home) {
        // Удержание OK, начатое до «Домой», уже ничего не запускает
        hold?.cancel()
        pressed=null
    }
    val seenBack=remember { intArrayOf(state.backToken) }
    LaunchedEffect(state.backToken) {
        if(state.backToken==seenBack[0]) return@LaunchedEffect
        seenBack[0]=state.backToken
        when(backStep(if(cardAt>=0) 1 else current,viewModel.clockOnBack.value)) {
            BackStep.Start -> start(kotlin.math.abs(turns*rowCount+top)>2)
            BackStep.Clock -> viewModel.clock.value=true
            BackStep.Nothing -> Unit
        }
    }
    LaunchedEffect(moving,state.dockOrder) {
        if(moving!=null) select(current)
    }
    BoxWithConstraints(Modifier.fillMaxSize().focusRequester(root)
        .onPreviewKeyEvent { e ->
            if(overlay) return@onPreviewKeyEvent true
            val down=e.type==KeyEventType.KeyDown
            val native=e.nativeKeyEvent
            when(e.key) {
                Key.DirectionCenter,Key.Enter,Key.NumPadEnter,Key.ButtonA -> {
                    if(down && native.repeatCount==0 && pressed==null) {
                        hold?.cancel()
                        pressed=target
                        if(moving==null) hold=scope.launch {
                            kotlinx.coroutines.delay(530)
                            if(pressed==target) {
                                pressed=null
                                fire(true)
                            }
                        }
                    } else if(!down) {
                        hold?.cancel()
                        val valid=pressed==target && !native.isCanceled
                        pressed=null
                        if(valid) {
                            if(moving!=null) viewModel.commitReorder()
                            else fire(native.eventTime-native.downTime>=530)
                        }
                    }
                    true
                }
                Key.DirectionUp,Key.DirectionDown,Key.DirectionLeft,Key.DirectionRight -> {
                    if(down) {
                        hold?.cancel()
                        pressed=null
                        val x=when(e.key){Key.DirectionLeft -> -1; Key.DirectionRight -> 1; else -> 0}
                        val y=when(e.key){Key.DirectionUp -> -1; Key.DirectionDown -> 1; else -> 0}
                        val period=if(y==0)look.horizontal else look.vertical
                        if(native.repeatCount>0 && native.eventTime-lastStep[0]<(if(look.lite) maxOf(90,period) else period*2/3))
                            return@onPreviewKeyEvent true
                        lastStep[0]=native.eventTime
                        if(card!=null) {
                            when {
                                x!=0 -> cardAt=(cardIndex+x).coerceIn(0,cards.lastIndex)
                                // Удержание останавливается на карточках
                                native.repeatCount>0 -> Unit
                                y>0 || rowCount==1 -> cardAt=-1
                                else -> {
                                    cardAt=-1
                                    turns--
                                    select(Grid.cycle(current,cells.size,-1))
                                }
                            }
                        } else if(moving!=null) {
                            val i=order.indexOfFirst { it.packageName==moving }
                            if(i>=0) viewModel.nudge(Grid.move(i,order.size,x,y)-i)
                        } else if(y<0 && top==0 && cards.isNotEmpty()) {
                            cardAt=(current%6)*cards.size/6
                        } else if(y!=0) {
                            if(rowCount>1) {
                                if(y>0 && top==rowCount-1) turns++
                                if(y<0 && top==0) turns--
                                select(Grid.cycle(current,cells.size,y))
                            }
                        } else select(Grid.move(current,cells.size,x,0))
                    }
                    true
                }
                else -> false
            }
        }.focusable()) {
        val gap=maxWidth*.016f
        val side=maxWidth*.047f
        val w=(maxWidth-side*2-gap*5)/6
        val h=minOf(w*9/16,maxHeight*.17f)
        val rowH=h+maxHeight*.069f
        val pad=maxHeight*.021f
        val fraction=if(look.compact)look.preview else 100
        val preview=Grid.previewHeight(rowH.value,h.value,pad.value*.65f,fraction).dp
        val heroHeight=maxHeight-rowH-preview-if(fraction==100) maxHeight*.026f else 0.dp
        val strength=(100-LocalLook.current.transparency)/100f
        val edge=RoundedCornerShape(h*.32f)
        val style=LocalLumenStyle.current
        val glass=if(strength>0f) style.minGlass+(1f-style.minGlass)*strength else 0f
        // Обои и стекло не меняются при листании: графика хранит их готовой картинкой и не рисует заново.
        // Чёрная основа делает её непрозрачной, поэтому подложка окна под ней не нужна.
        Box(Modifier.fillMaxSize().graphicsLayer(compositingStrategy=CompositingStrategy.Offscreen).background(Color.Black)) {
            HeroPane(state.hero,Modifier.fillMaxSize())
            if(glass>0f) Box(Modifier.padding(start=side*.51f,top=heroHeight,end=side*.51f)
                .fillMaxWidth().height(rowH)
                .background(style.glass.copy(alpha=glass),edge)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha=.33f*glass*style.sheen),
                    Color.White.copy(alpha=.06f*glass*style.sheen),Color.Black.copy(alpha=.15f*glass*style.sheen))),edge)
                .border(1.dp,Brush.verticalGradient(listOf(style.edge.copy(alpha=.66f*glass),
                    style.edge.copy(alpha=.12f*glass))),edge))
        }
        val window=(androidx.compose.ui.platform.LocalContext.current as? android.app.Activity)?.window
        LaunchedEffect(window) { window?.setBackgroundDrawable(null) }
        Box(Modifier.fillMaxWidth().padding(top=heroHeight).height(rowH*2).clipToBounds()) {
            // Все ряды созданы заранее: листание только сдвигает их и ничего не создаёт заново
            val strips=Grid.strips(rowCount)
            val activeStrip=Math.floorMod(turns*rowCount+top,strips)
            for(strip in 0 until strips) {
                val row=strip%rowCount
                key(strip) {
                    Row(Modifier.fillMaxWidth().height(rowH)
                        .graphicsLayer {
                            val relative=Grid.place(strip,motion.value,strips)
                            translationY=rowH.toPx()*relative
                            alpha=when {
                                relative<=-1f || relative>=2f -> 0f
                                look.lite -> 1f
                                else -> (1f+relative).coerceIn(0f,1f)
                            }
                        }
                        .padding(horizontal=side,vertical=pad*.65f),
                        horizontalArrangement=Arrangement.spacedBy(gap)) {
                        repeat(6) { col ->
                            val i=row*6+col
                            val entry=cells.getOrNull(i)
                            if(entry!=null) key(entry.packageName) {
                                val action=QuickAction.entries.find { it.key==entry.packageName }
                                AppTile(entry,w,h,card==null && i==current && strip==activeStrip,
                                    moving==entry.packageName,action?.icon(),
                                    { cardAt=-1; select(i); if(moving!=null) viewModel.commitReorder() else activate(entry,false) },
                                    { cardAt=-1; select(i); if(moving==null) activate(entry,true) },
                                    if(glass>0f && strip==activeStrip) style.glassText else Paper)
                            }
                        }
                    }
                }
            }
            if(moving==null && card==null) {
                val factor=1f+look.zoom/100f
                Box(Modifier.width(w).height(h).graphicsLayer {
                    translationX=side.toPx()+(w+gap).toPx()*column
                    translationY=pad.toPx()*.65f+(turns*rowCount+top-motion.value).coerceIn(-1f,1f)*rowH.toPx()
                    scaleX=factor
                    scaleY=factor
                }
                    .focusFrame(look.frame,style.frame))
            }
        }
        if(cards.isNotEmpty() && moving==null) {
            if(watch.always || card!=null) WatchCards(cards,cardIndex,(maxWidth-side*2-gap*3)/4,gap,
                Modifier.padding(start=side,top=heroHeight-22.dp-WatchCardHeight-27.dp),
                { cardAt=it; viewModel.openCard(cards[it]) },{ cardAt=it; viewModel.openCardMenu(cards[it]) })
            // Подсказка видна там, где «Вверх» действительно откроет ряд
            else if(top==0) WatchHint(cards.size,Modifier.align(Alignment.TopCenter).padding(top=heroHeight-40.dp)) { cardAt=0 }
        }
        ClockCapsule(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 28.dp, end = 48.dp),
        )
        state.message?.let { text ->
            LumenText(
                text = text,
                color = Ink,
                fontSize = 16.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Paper)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
        if (state.reorderPackage != null) {
            LumenText(
                text = stringResource(R.string.reorder_hint),
                color = Paper,
                fontSize = 15.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 28.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        if (overlay) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = viewModel::onBack,
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
            ) {
                if (state.heroExpanded) {
                    HeroFullscreen(
                        hero = state.hero,
                        custom = state.hasCustomHero,
                        onStep = viewModel::stepHero,
                        onPick = viewModel::pickImage,
                        onClear = viewModel::clearCustomHero,
                        onClose = viewModel::onBack,
                    )
                }
                state.cardMenu?.let { chosen ->
                    ActionMenu(chosen.title,chosen.key,listOf(
                        MenuItem("▸",stringResource(R.string.watch_resume)) { viewModel.openCard(chosen) },
                        MenuItem("−",stringResource(R.string.watch_drop)) { viewModel.dropCard(chosen) },
                        MenuItem("×",stringResource(R.string.watch_mute,chosen.app)) { viewModel.muteApp(chosen.packageName) },
                    ))
                }
                state.menuPackage?.let { pkg ->
                    state.apps.find { it.packageName == pkg }?.let { app ->
                        AppMenu(
                            app = app,
                            onMove = { viewModel.beginMove(pkg) },
                            onHide = {
                                val keys=cells.map { it.packageName }
                                val next=Grid.neighbor(keys,pkg) ?: QuickAction.Settings.key
                                selected=next
                                prior=keys.indexOf(next).coerceAtLeast(0)
                                viewModel.hide(pkg)
                            },
                            onInfo = { viewModel.appInfo(pkg) },
                            onUninstall = { viewModel.uninstall(pkg) },
                        )
                    }
                }
                if (state.showHidden) {
                    HiddenManager(
                        apps = state.apps.filter { it.packageName in state.hiddenPackages },
                        onShow = viewModel::unhide,
                        onClose = viewModel::onBack,
                    )
                }
            }
        }
    }
}

@Composable
private fun BlurredBackdrop(
    image: androidx.compose.ui.graphics.ImageBitmap?,
    accent: Color,
) {
    Box(Modifier.fillMaxSize().clipToBounds()) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.12f
                        scaleY = 1.12f
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            renderEffect = android.graphics.RenderEffect.createBlurEffect(
                                70f,
                                70f,
                                android.graphics.Shader.TileMode.CLAMP,
                            ).asComposeRenderEffect()
                        }
                    },
                contentScale = ContentScale.Crop,
            )
        }
        val veil = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.5f else 0.78f
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = veil)))
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.30f), Color.Transparent),
                        radius = 900f,
                    ),
                ),
        )
    }
}

@Composable
private fun QuickAction.label(): String = when (this) {
    QuickAction.Settings -> stringResource(R.string.action_settings)
    QuickAction.Wifi -> stringResource(R.string.action_wifi)
    QuickAction.Inputs -> stringResource(R.string.action_inputs)
}

private fun QuickAction.icon(): Int = when (this) {
    QuickAction.Settings -> R.drawable.ic_settings
    QuickAction.Wifi -> R.drawable.ic_wifi
    QuickAction.Inputs -> R.drawable.ic_inputs
}
