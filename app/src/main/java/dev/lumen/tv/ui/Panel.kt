package dev.lumen.tv.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import dev.lumen.tv.ui.theme.LocalLumenStyle
import dev.lumen.tv.ui.theme.LumenStyles
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import dev.lumen.tv.R
import dev.lumen.tv.ui.theme.LumenText
import dev.lumen.tv.ui.components.focusFrame
import dev.lumen.tv.util.SystemIntents
import dev.lumen.tv.util.WatchReport
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Appearance(val size:Int=75,val labels:Boolean=false,val styled:Boolean=true,val glow:Boolean=true,val transparency:Int=65,
    val compact:Boolean=true,val preview:Int=25,val glossy:Boolean=true,val shine:Int=20,
    val zoom:Int=10,val smooth:Boolean=true,val speed:Int=1,val lite:Boolean=true,val theme:String="standard",val frame:Int=0) {
    /** Повреждённое или чужое значение не должно ронять экран. */
    fun valid()=copy(size=size.coerceIn(60,90),transparency=transparency.coerceIn(0,100),
        preview=if(preview in dev.lumen.tv.util.Grid.previews) preview else 25,shine=shine.coerceIn(5,50),
        zoom=zoom.coerceIn(0,15),speed=speed.coerceIn(0,2),frame=frame.coerceIn(0,2))
    val vertical get()=if(!smooth) 0 else if(lite) 165 else listOf(235,320,400)[speed]
    val horizontal get()=if(!smooth) 0 else if(lite) 105 else listOf(120,180,240)[speed]
}
val LocalLook = staticCompositionLocalOf { Appearance() }

private const val WATCH=9

private const val WATCH_APPS=10
private const val WATCH_CHECK=11

@Composable
fun Panel(look:Appearance, change:(Appearance)->Unit, close:()->Unit, hidden:()->Unit, hero:()->Unit,minutes:Int, setMinutes:(Int)->Unit, measure:()->Unit,clockOnBack:Boolean,setBack:(Boolean)->Unit,vm:HomeViewModel) {
    val context=LocalContext.current
    val style=LocalLumenStyle.current
    val themeName=stringResource(style.nameRes)
    var page by remember { mutableStateOf(-1) }
    var selected by remember { mutableStateOf(0) }
    val titles=listOf("Внешний вид","Пользователи и аккаунты","Видео и звук","Пульты и устройства","Приложения","Сеть","Обои и заставка","Универсальный доступ","Система","Продолжить просмотр","Приложения в ряду","Проверка доступа")
    fun open(intent:Intent) {
        try { context.startActivity(intent) } catch (_:Exception) {
            runCatching { context.startActivity(SystemIntents.settings()) }
        }
    }
    fun system(action:String) = open(Intent(action))
    var measured by remember { mutableStateOf(0) }
    val memory by produceState<Long?>(null,page,measured) {
        if(page==8) value=withContext(Dispatchers.IO) { android.os.Debug.getPss()/1024 }
    }
    fun back() { if(page<0) close() else page=when(page) { WATCH -> 4; WATCH_APPS,WATCH_CHECK -> WATCH; else -> -1 } }
    Dialog(onDismissRequest={back()}, properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Row(Modifier.fillMaxSize().background(Brush.linearGradient(style.screen)),
            verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.Center) {
            if(page<0) Column(Modifier.fillMaxWidth(.45f),horizontalAlignment=Alignment.CenterHorizontally) {
                Box(Modifier.size(196.dp).clip(RoundedCornerShape(42.dp)).background(Brush.verticalGradient(listOf(Color(0xffaeb8cc),Color(0xff50576b)))),contentAlignment=Alignment.Center){
                    Image(painterResource(R.drawable.ic_settings),null,Modifier.size(166.dp))
                }
                LumenText("Настройки",Modifier.padding(top=22.dp),color=style.screenText,fontSize=27.sp)
            }
            key(page) {
                val first=remember { FocusRequester() }
                val entries=mutableListOf<Pair<String,()->Unit>>()
                fun item(label:String, action:()->Unit){entries.add(label to action)}
                fun toggle(b:Boolean)=if(b) "Вкл." else "Выкл."
                val watch by vm.watchSettings.collectAsStateWithLifecycle()
                val watchApps by vm.watchApps.collectAsStateWithLifecycle()
                val report by vm.watchReport.collectAsStateWithLifecycle()
                val busy by vm.watchBusy.collectAsStateWithLifecycle()
                val denied by vm.watchDenied.collectAsStateWithLifecycle()
                LaunchedEffect(Unit) { if(page==WATCH) vm.loadWatch() }
                when(page) {
                    -1 -> titles.take(WATCH).forEachIndexed { i,t -> item(t){selected=i;page=i} }
                    0 -> {
                        item("Тема      $themeName"){change(look.copy(theme=LumenStyles.after(look.theme).id))}
                        item("Облегчённый режим      "+toggle(look.lite)){change(look.copy(lite=!look.lite))}
                        item("Рабочий стол      "+if(look.compact)"Apple TV" else "Стандартный") {
                            change(look.copy(compact=!look.compact))
                        }
                        item("Видимость второго ряда      ${if(look.compact)look.preview else 100}%") {
                            val values=dev.lumen.tv.util.Grid.previews
                            change(look.copy(compact=true,preview=if(!look.compact) 15 else values[(values.indexOf(look.preview)+1)%values.size]))
                        }
                        item("Глянцевые иконки      "+toggle(look.glossy && !look.lite)){change(look.copy(lite=false,glossy=look.lite || !look.glossy))}
                        item("Интенсивность глянца      ${look.shine}%"){change(look.copy(lite=false,glossy=true,shine=if(look.shine>=50)5 else look.shine+5))}
                        item("Рамка фокуса      "+listOf("Тонкая","Средняя","Толстая")[look.frame]){change(look.copy(frame=(look.frame+1)%3))}
                        item("Увеличение иконки      ${look.zoom}%"){change(look.copy(zoom=if(look.zoom>=15)0 else look.zoom+5))}
                        item("Плавная анимация      "+toggle(look.smooth)){change(look.copy(smooth=!look.smooth))}
                        item("Скорость анимации      "+if(look.lite)"Турбо" else listOf("Быстрая","Плавная","Медленная")[look.speed]){
                            change(look.copy(lite=false,smooth=true,speed=(look.speed+1)%3))
                        }
                        item("Стиль плиток      "+if(look.styled)"Lumen" else "Без подложки"){change(look.copy(styled=!look.styled))}
                        item("Размер логотипа      ${look.size}%"){change(look.copy(size=if(look.size>=90)60 else look.size+5))}
                        item("Всегда показывать названия      "+toggle(look.labels)){change(look.copy(labels=!look.labels))}
                        item("Подсветка      "+toggle(look.glow && !look.lite)){change(look.copy(lite=false,glow=look.lite || !look.glow))}
                        item("Прозрачность стекла      ${look.transparency}%") {
                            change(look.copy(transparency=if(look.transparency>=100)0 else look.transparency+5))
                        }
                        item("Восстановить оформление"){change(Appearance())}
                    }
                    1 -> item("Аккаунты Android TV"){system(Settings.ACTION_SYNC_SETTINGS)}
                    2 -> {
                        item("Экран"){system(Settings.ACTION_DISPLAY_SETTINGS)}
                        item("Звук"){system(Settings.ACTION_SOUND_SETTINGS)}
                        item("Источники HDMI"){open(SystemIntents.inputs(context.packageManager))}
                    }
                    3 -> { item("Bluetooth"){system(Settings.ACTION_BLUETOOTH_SETTINGS)};item("Клавиатура"){system(Settings.ACTION_INPUT_METHOD_SETTINGS)}
                        item("«Назад» в начале экрана      "+if(clockOnBack)"Часы" else "Ничего"){setBack(!clockOnBack)} }
                    4 -> {
                        item("Скрытые приложения"){close();hidden()}
                        item("Продолжить просмотр"){page=WATCH}
                        item("Все приложения"){system(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)}
                        item("Домашний экран"){system(Settings.ACTION_HOME_SETTINGS)}
                    }
                    5 -> { item("Wi-Fi"){open(SystemIntents.wifi())};item("Настройки сети"){system(Settings.ACTION_WIRELESS_SETTINGS)} }
                    6 -> {
                        val intervals=dev.lumen.tv.util.Wallpaper.minutes
                        val label=when {
                            minutes==0 -> "Выключена"
                            minutes<60 -> "$minutes мин"
                            else -> "${minutes/60} ч"
                        }
                        item("Автосмена обоев      $label") {
                            setMinutes(intervals[(intervals.indexOf(minutes)+1)%intervals.size])
                        }
                        item("Выбрать обои или своё фото"){close();hero()}
                        item("Заставка Android TV"){
                            if(runCatching { context.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }.isFailure) {
                                android.widget.Toast.makeText(context,"Найдите «Заставка» в настройках приставки и выберите «Lumen: часы»",android.widget.Toast.LENGTH_LONG).show()
                                open(SystemIntents.settings())
                            }
                        }
                    }
                    7 -> {item("Специальные возможности"){system(Settings.ACTION_ACCESSIBILITY_SETTINGS)};item("Субтитры"){system(Settings.ACTION_CAPTIONING_SETTINGS)}}
                    8 -> {
                        item("Проверить плавность  ·  20 с"){close();measure()}
                        val result=context.getSharedPreferences("frames",0).getString("summary",null)
                        // Итог прежнего замера без подробностей считался неверно
                        val details=context.getSharedPreferences("frames",0).getString("stages",null)
                        if(result!=null && !details.isNullOrEmpty()) { item(result){close();measure()};item(context.getSharedPreferences("frames",0).getString("details","").orEmpty()){close();measure()};item(details){close();measure()} }
                        item("Память лаунчера      "+(memory?.let { "$it МБ" } ?: "…")){measured++}
                        item("Об устройстве"){system(Settings.ACTION_DEVICE_INFO_SETTINGS)}
                        item("Дата и время"){system(Settings.ACTION_DATE_SETTINGS)}
                        item("Настройки Android TV"){open(SystemIntents.settings())}
                    }
                    WATCH -> {
                        item("Показывать ряд      "+toggle(watch.on)){vm.toggleWatch()}
                        item("Вид      "+if(watch.always) "Всегда на экране" else "По кнопке «Вверх»"){vm.changeWatch(watch.copy(always=!watch.always))}
                        item("Сколько карточек      ${watch.count}"){vm.changeWatch(watch.copy(count=if(watch.count>=4)2 else watch.count+1))}
                        if(watchApps.isNotEmpty()) item("Приложения в ряду      ${watchApps.count { it !in watch.off }} из ${watchApps.size}"){page=WATCH_APPS}
                        item("Проверить доступ"){page=WATCH_CHECK;vm.checkWatchNext()}
                        if(denied) item("Разрешения Lumen"){open(SystemIntents.appDetails(context.packageName))}
                    }
                    WATCH_APPS -> watchApps.forEach { pkg ->
                        item(vm.appLabel(pkg)+"      "+toggle(pkg !in watch.off)){vm.toggleWatchApp(pkg)}
                    }
                    WATCH_CHECK -> item(if(busy) "Проверяю…" else "Проверить ещё раз"){vm.checkWatchNext()}
                }
                Column(Modifier.fillMaxWidth(if(page<0).88f else .62f).verticalScroll(rememberScrollState()).padding(vertical=12.dp)) {
                    if(page>=0) LumenText(titles[page],Modifier.align(Alignment.CenterHorizontally).padding(bottom=24.dp),color=style.screenText,fontSize=26.sp)
                    if(page==0) Row(Modifier.align(Alignment.CenterHorizontally).padding(bottom=18.dp),horizontalArrangement=Arrangement.spacedBy(18.dp)) {
                        // Образец рамки на тёмной и светлой плитке
                        listOf(Color(0xff14181f),Color(0xfff1f4fa)).forEach { tile ->
                            Box(Modifier.size(112.dp,63.dp).clip(RoundedCornerShape(16.dp)).background(tile).focusFrame(look.frame,style.frame))
                        }
                    }
                    entries.forEachIndexed { index,entry ->
                        var focus by remember { mutableStateOf(false) }
                        val ink=if(focus) style.rowFocusText else style.screenText
                        Row(Modifier.fillMaxWidth().padding(vertical=2.dp).height(43.dp)
                            .then(if(index==(if(page<0)selected else 0)) Modifier.focusRequester(first) else Modifier)
                            .onFocusChanged{focus=it.isFocused}.clip(RoundedCornerShape(11.dp))
                            .background(if(focus)style.rowFocus else Color.Transparent)
                            .clickable(onClick=entry.second).padding(horizontal=18.dp),
                            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                            LumenText(entry.first,color=ink,fontSize=18.sp,maxLines=1)
                            LumenText("›",color=ink,fontSize=22.sp)
                        }
                    }
                    val note=when(page) {
                        WATCH -> if(denied) "Android не дал разрешение, поэтому ряд не включён. Если вопрос больше не появляется, включите его в разрешениях Lumen."
                            else "Ряд появляется, когда есть недосмотренное в приложениях, которые сами сообщают о просмотре. Постеров нет: Lumen не выходит в интернет."
                        WATCH_CHECK -> report?.verdict()
                        else -> null
                    }
                    if(note!=null) Column(Modifier.padding(horizontal=18.dp,vertical=14.dp)) {
                        val shown=vm.cards.collectAsStateWithLifecycle().value.size
                        if(page==WATCH_CHECK) report?.lines(vm::appLabel)?.plus(buildList {
                            if(watch.on) add("Сейчас в ряду" to "$shown")
                            val silent=vm.silentPlayers.collectAsStateWithLifecycle().value
                            if(silent.isNotEmpty()) add("Не сообщают о просмотре" to silent.joinToString(", "))
                            if(vm.removedCards>0) add("Убрано вами" to "${vm.removedCards}")
                        })?.forEach { (name,value) ->
                            Row(Modifier.padding(vertical=5.dp)) {
                                LumenText(name,Modifier.width(270.dp),color=style.screenText.copy(alpha=.7f),fontSize=17.sp,maxLines=1)
                                LumenText(value,color=style.screenText,fontSize=17.sp,maxLines=2)
                            }
                        }
                        LumenText(note,Modifier.padding(top=12.dp),color=style.screenText.copy(alpha=.75f),fontSize=15.sp,maxLines=4)
                    }
                }
                LaunchedEffect(Unit){first.requestFocus()}
            }
        }
    }
}
