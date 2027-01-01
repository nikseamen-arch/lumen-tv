package dev.lumen.tv.ui

import android.app.Application
import dev.lumen.tv.util.Wallpaper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.lumen.tv.R
import dev.lumen.tv.data.AppRepository
import dev.lumen.tv.data.HeroRepository
import dev.lumen.tv.data.PreferencesRepository
import dev.lumen.tv.data.UserPrefs
import dev.lumen.tv.data.WatchNext
import dev.lumen.tv.util.WatchReport
import dev.lumen.tv.util.WatchRow
import dev.lumen.tv.util.watchRow
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import dev.lumen.tv.model.AppEntry
import dev.lumen.tv.model.HeroSlide
import dev.lumen.tv.model.HomeEffect
import dev.lumen.tv.model.HomeUiState
import dev.lumen.tv.model.QuickAction
import dev.lumen.tv.model.WatchCard
import dev.lumen.tv.model.WatchSettings
import dev.lumen.tv.util.DockOrder
import dev.lumen.tv.util.SystemIntents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val apps = AppRepository(app)
    private val heroes = HeroRepository(app)
    private val prefs = PreferencesRepository(app)

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val _effects = MutableSharedFlow<HomeEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<HomeEffect> = _effects.asSharedFlow()

    private var rawApps: List<AppEntry> = emptyList()
    private var userPrefs = UserPrefs()
    private var slides: List<HeroSlide> = emptyList()
    private var reorderSnapshot: List<String>? = null
    private var appsLoaded = false
    private var prefsLoaded = false
    private var ensuredDock = false
    private var loadGeneration = 0
    private val wall = app.getSharedPreferences("wallpaper",0)
    val interval = MutableStateFlow(wall.getInt("minutes",60))
    private var since = wall.getLong("since",0L)
    private var savedIndex = wall.getInt("index",0)
    private var unregister: (() -> Unit)? = null

    private val remote = app.getSharedPreferences("remote",0)
    /** «Назад» в начале рабочего стола открывает часы. Хранится отдельно от оформления. */
    val clockOnBack = MutableStateFlow(remote.getString("back","none")=="clock")
    val clock = MutableStateFlow(false)

    private val watchNext = WatchNext(app)
    val watchReport = MutableStateFlow<WatchReport?>(null)
    val watchBusy = MutableStateFlow(false)

    private val watchStore = app.getSharedPreferences("watch",0)
    val watchSettings = MutableStateFlow(WatchSettings(
        on = watchStore.getBoolean("on",false),
        always = watchStore.getBoolean("always",false),
        count = watchStore.getInt("count",4).coerceIn(2,4),
        off = watchStore.getStringSet("off",null).orEmpty().toSet(),
    ))
    val cards = MutableStateFlow<List<WatchCard>>(emptyList())
    /** Приложения, которые сами сообщают о просмотре. */
    val watchApps = MutableStateFlow<List<String>>(emptyList())
    private var gone = watchStore.getStringSet("gone",null).orEmpty().toSet()
    private var watchRows:List<WatchRow> = emptyList()
    private var watchJob:kotlinx.coroutines.Job?=null
    private var turnOnAfterAsk=false
    val silentPlayers = MutableStateFlow<List<String>>(emptyList())
    val watchDenied = MutableStateFlow(false)
    /** Растёт с каждым нажатием «Домой»: экран возвращается к началу. */
    val home = MutableStateFlow(0)

    // Картинки читаются по одной. Отменённая очередь не занимает память
    @OptIn(ExperimentalCoroutinesApi::class)
    private val heroIo = Dispatchers.IO.limitedParallelism(1)
    private var heroJob:kotlinx.coroutines.Job?=null
    private var expandPicked=false

    private var refreshJob:kotlinx.coroutines.Job?=null
    private var lastLoad=0L
    init {
        unregister = apps.listen { refreshApps() }
        viewModelScope.launch {
            prefs.flow.collect { snapshot ->
                val customChanged = snapshot.customHero != userPrefs.customHero
                val openedCustom = prefsLoaded && customChanged && !snapshot.customHero.isNullOrBlank()
                userPrefs = snapshot
                prefsLoaded = true
                if (slides.isEmpty() || customChanged) {
                    slides = withContext(Dispatchers.IO) { heroes.list(snapshot.customHero) }
                    savedIndex = savedIndex.coerceIn(0,slides.lastIndex.coerceAtLeast(0))
                    showHero(savedIndex)
                    if(since<=0 || since>System.currentTimeMillis()) armHeroClock()
                }
                publish(bumpFocus = false)
                if (openedCustom && slides.lastOrNull()?.custom == true) {
                    showHero(slides.lastIndex)
                    // После «Домой» выбранное фото ставится, но просмотр не открывается
                    if (expandPicked) _state.update { it.copy(heroExpanded = true) }
                    expandPicked = false
                    armHeroClock()
                }
            }
        }
        refreshApps()
        viewModelScope.launch {
            while (isActive) {
                val current = _state.value
                val elapsed=Wallpaper.elapsed(System.currentTimeMillis(),since,interval.value)
                if (elapsed>0 && slides.size>1 && !current.heroExpanded && !clock.value) {
                    val idx=((current.heroIndex+elapsed)%slides.size).toInt()
                    showHero(idx)
                    since+=elapsed*interval.value*60000L
                    persistWall()
                }
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    fun refreshApps() {
        refreshJob?.cancel()
        val generation = ++loadGeneration
        refreshJob=viewModelScope.launch {
            if(appsLoaded) kotlinx.coroutines.delay(180)
            val loaded = withContext(Dispatchers.IO) { apps.loadApps() }
            if (generation != loadGeneration) return@launch
            lastLoad=android.os.SystemClock.elapsedRealtime()
            rawApps = loaded
            appsLoaded = true
            publish(bumpFocus = _state.value.loading)
        }
    }

    fun onHostResume() {
        if(refreshJob?.isActive!=true && android.os.SystemClock.elapsedRealtime()-lastLoad>60000L) refreshApps()
        _state.update { it.copy(focusToken = it.focusToken + 1) }
        if(watchSettings.value.on) loadWatch(twice = true)
    }

    fun onBack() {
        val current = _state.value
        when {
            current.cardMenu != null ->
                _state.update { it.copy(cardMenu = null, focusToken = it.focusToken + 1) }
            current.menuPackage != null ->
                _state.update { it.copy(menuPackage = null, focusToken = it.focusToken + 1) }
            current.showHidden ->
                _state.update { it.copy(showHidden = false, focusToken = it.focusToken + 1) }
            current.reorderPackage != null -> cancelReorder()
            current.heroExpanded ->
                _state.update { it.copy(heroExpanded = false, focusToken = it.focusToken + 1) }
            else -> _state.update { it.copy(backToken = it.backToken + 1) }
        }
    }

    /** «Домой»: закрыть всё открытое, отменить перестановку и вернуться к первой плитке. */
    fun onHome() {
        val snapshot = reorderSnapshot
        reorderSnapshot = null
        expandPicked = false
        clock.value = false
        _state.update {
            it.copy(
                dockOrder = if (it.reorderPackage != null && snapshot != null) snapshot else it.dockOrder,
                reorderPackage = null,
                menuPackage = null,
                cardMenu = null,
                showHidden = false,
                heroExpanded = false,
                focusToken = it.focusToken + 1,
            )
        }
        home.value++
    }

    /** «Проверить доступ»: сначала разрешение, затем одно чтение. */
    fun checkWatchNext(ask: Boolean = true) {
        if (watchBusy.value) return
        if (ask && !watchNext.allowed) {
            _effects.tryEmit(HomeEffect.AskWatchNext)
            return
        }
        watchBusy.value = true
        viewModelScope.launch {
            val signal = android.os.CancellationSignal()
            val reading = viewModelScope.async(Dispatchers.IO) { watchNext.check(signal) }
            watchReport.value = withTimeoutOrNull(8_000) { reading.await() } ?: run {
                // Отмена может ждать ответа прошивки, поэтому не на главном потоке
                launch(Dispatchers.IO) { runCatching { signal.cancel() } }
                WatchReport(watchNext.allowed, problem = "Нет ответа 8 секунд")
            }
            silentPlayers.value = withContext(Dispatchers.IO) { watchNext.silentPlayers(rawApps.map { it.packageName }) }.map(::appLabel).take(4)
            watchBusy.value = false
        }
    }

    fun onWatchPermission() {
        watchDenied.value = !watchNext.allowed
        if (turnOnAfterAsk && watchNext.allowed) changeWatch(watchSettings.value.copy(on = true))
        if (!turnOnAfterAsk) checkWatchNext(ask = false)
        turnOnAfterAsk = false
    }

    fun toggleWatch() {
        val now = watchSettings.value
        if (!now.on && !watchNext.allowed) {
            turnOnAfterAsk = true
            _effects.tryEmit(HomeEffect.AskWatchNext)
        } else changeWatch(now.copy(on = !now.on))
    }

    fun changeWatch(value: WatchSettings) {
        watchSettings.value = value
        watchStore.edit().putBoolean("on",value.on).putBoolean("always",value.always)
            .putInt("count",value.count).putStringSet("off",value.off).apply()
        publishCards()
        loadWatch()
    }

    /**
     * Читает список заново. Плеер может записать место уже после возврата на рабочий стол,
     * поэтому при возврате читаем дважды. Без фоновых таймеров.
     */
    fun loadWatch(twice: Boolean = false) {
        if (!watchNext.allowed) {
            watchRows = emptyList()
            publishCards()
            return
        }
        watchJob?.cancel()
        watchJob = viewModelScope.launch {
            for (pause in if (twice) listOf(700L, 4_000L) else listOf(0L)) {
                kotlinx.coroutines.delay(pause)
                val report = withContext(Dispatchers.IO) { watchNext.check(android.os.CancellationSignal()) }
                // При сбое остаются прежние карточки
                if (report.problem != null) continue
                watchRows = report.rows
                val fresh = gone intersect watchRows.map { it.key }.toSet()
                if (fresh != gone) {
                    gone = fresh
                    watchStore.edit().putStringSet("gone",gone).apply()
                }
                publishCards()
            }
        }
    }

    private fun publishCards() {
        val settings = watchSettings.value
        watchApps.value = (watchRows.map { it.pkg } + settings.off).distinct().filter { pkg -> rawApps.any { it.packageName == pkg } }
        // У ряда свой список приложений: скрытое с рабочего стола здесь не прячется
        val shown = rawApps.associateBy { it.packageName }
        cards.value = if (!settings.on) emptyList() else
            watchRow(watchRows, settings.count, shown.keys, settings.off, gone).map { row ->
                val app = shown.getValue(row.pkg)
                WatchCard(row.key, row.pkg, app.label, row.title.ifEmpty { app.label }, note(row, app.label), row.progress, app.icon ?: app.banner, app.accent)
            }
        _state.update { now -> if (now.cardMenu != null && cards.value.none { it.key == now.cardMenu.key }) now.copy(cardMenu = null) else now }
    }

    /** Включённое заново приложение возвращает и убранные карточки. */
    fun toggleWatchApp(packageName: String) {
        val now = watchSettings.value
        if (packageName in now.off) {
            gone = gone.filterNot { it.startsWith("$packageName|") }.toSet()
            watchStore.edit().putStringSet("gone",gone).apply()
            changeWatch(now.copy(off = now.off - packageName))
        } else changeWatch(now.copy(off = now.off + packageName))
    }

    val removedCards: Int get() = gone.size

    private fun note(row: WatchRow, app: String): String {
        val episode = when {
            row.episode.isEmpty() -> ""
            row.episode.all { it.isDigit() } -> getApplication<Application>().getString(R.string.watch_episode, row.episode)
            else -> row.episode
        }
        val left = row.minutesLeft
        val time = when {
            row.next -> text(R.string.watch_next)
            left >= 60 -> getApplication<Application>().getString(R.string.watch_left_hours, left / 60, left % 60)
            left > 0 -> getApplication<Application>().getString(R.string.watch_left, left)
            else -> ""
        }
        return listOf(episode, time).filter { it.isNotEmpty() }.joinToString(" · ").ifEmpty { app }
            .replaceFirstChar { it.uppercase() }
    }

    fun openCard(card: WatchCard) {
        _state.update { it.copy(cardMenu = null) }
        val link = watchRows.firstOrNull { it.key == card.key }?.let(watchNext::intent)
        val app = apps.launchIntent(card.packageName)
        val effect = when {
            link != null && app != null && card.packageName in WatchNext.OPEN_FIRST -> HomeEffect.OpenInside(app, link)
            else -> (link ?: app)?.let { HomeEffect.OpenIntent(it) }
        }
        if (effect == null) fail(text(R.string.launch_failed)) else _effects.tryEmit(effect)
    }

    fun openCardMenu(card: WatchCard) {
        _state.update { it.copy(cardMenu = card, focusToken = it.focusToken + 1) }
    }

    /** Убирает карточку только из Lumen: в самом приложении ничего не меняется. */
    fun dropCard(card: WatchCard) {
        gone = gone + card.key
        watchStore.edit().putStringSet("gone",gone).apply()
        publishCards()
    }

    fun muteApp(packageName: String) {
        changeWatch(watchSettings.value.let { it.copy(off = it.off + packageName) })
    }

    fun appLabel(packageName: String): String =
        rawApps.firstOrNull { it.packageName == packageName }?.label ?: packageName

    fun changeBack(showClock: Boolean) {
        clockOnBack.value = showClock
        remote.edit().putString("back",if(showClock)"clock" else "none").apply()
    }

    fun expandHero() {
        if (_state.value.heroes.isEmpty()) return
        _state.update { it.copy(heroExpanded = true) }
    }

    fun stepHero(delta: Int) {
        if (slides.isEmpty()) return
        showHero(Math.floorMod(_state.value.heroIndex + delta, slides.size))
        armHeroClock()
    }

    /** Новые обои появляются, когда уже загружены. Прежние живут до конца перехода. */
    private fun showHero(index: Int) {
        val slide = slides.getOrNull(index) ?: return
        _state.update { it.copy(heroIndex = index) }
        heroJob?.cancel()
        val shown = _state.value.hero
        if (shown?.image != null && shown.copy(image = null) == slide) return
        heroJob = viewModelScope.launch {
            val image = withContext(heroIo) { heroes.image(slide) }
            _state.update { it.copy(hero = slide.copy(image = image)) }
        }
    }

    fun openApp(packageName: String) {
        if (_state.value.reorderPackage != null) {
            commitReorder()
            return
        }
        val intent = apps.launchIntent(packageName)
        if (intent == null) fail(text(R.string.launch_failed)) else _effects.tryEmit(HomeEffect.OpenIntent(intent))
    }

    fun openAction(action: QuickAction) {
        val intent = when (action) {
            QuickAction.Settings -> SystemIntents.settings()
            QuickAction.Wifi -> SystemIntents.wifi()
            QuickAction.Inputs -> SystemIntents.inputs(getApplication<Application>().packageManager)
        }
        _effects.tryEmit(HomeEffect.OpenIntent(intent))
    }

    fun openMenu(packageName: String) {
        if (_state.value.reorderPackage != null) return
        _state.update { it.copy(menuPackage = packageName, showHidden = false) }
    }

    fun openHidden() {
        _state.update { it.copy(showHidden = true, menuPackage = null) }
    }

    fun beginMove(packageName: String) {
        if (rawApps.none { it.packageName == packageName }) return
        val current = _state.value.dockOrder
        reorderSnapshot = current
        val next = current + rawApps.map { it.packageName }.filter {
            it !in current && it !in _state.value.hiddenPackages
        }
        _state.update { it.copy(menuPackage = null, reorderPackage = packageName, dockOrder = next) }
    }

    fun nudge(delta: Int) {
        val packageName = _state.value.reorderPackage ?: return
        val moved = DockOrder.move(_state.value.dockOrder, packageName, delta)
        if (moved == _state.value.dockOrder) return
        _state.update { it.copy(dockOrder = moved) }
    }

    fun commitReorder() {
        val current = _state.value
        if (current.reorderPackage == null) return
        reorderSnapshot = null
        _state.update { it.copy(reorderPackage = null, focusToken = it.focusToken + 1) }
        viewModelScope.launch { prefs.setDock(current.dockOrder, ready = true) }
    }

    fun cancelReorder() {
        val snapshot = reorderSnapshot ?: return
        reorderSnapshot = null
        _state.update { it.copy(dockOrder = snapshot, reorderPackage = null, focusToken = it.focusToken + 1) }
    }

    fun hide(packageName: String) {
        viewModelScope.launch { prefs.setVisibility(packageName, hidden = true) }
        _state.update { it.copy(menuPackage = null, hiddenPackages = it.hiddenPackages + packageName) }
    }

    fun unhide(packageName: String) {
        viewModelScope.launch { prefs.setVisibility(packageName, hidden = false) }
    }

    fun appInfo(packageName: String) {
        _state.update { it.copy(menuPackage = null) }
        _effects.tryEmit(HomeEffect.OpenIntent(SystemIntents.appDetails(packageName)))
    }

    fun uninstall(packageName: String) {
        _state.update { it.copy(menuPackage = null) }
        _effects.tryEmit(HomeEffect.OpenIntent(SystemIntents.uninstall(packageName)))
    }

    fun pickImage() {
        expandPicked = true
        _effects.tryEmit(HomeEffect.PickImage)
    }

    fun setCustomHero(uri: String) {
        viewModelScope.launch { prefs.setCustomHero(uri) }
    }

    fun clearCustomHero() {
        viewModelScope.launch { prefs.setCustomHero(null) }
        armHeroClock()
    }

    fun fail(text: String) {
        _state.update { it.copy(message = text) }
        viewModelScope.launch {
            kotlinx.coroutines.delay(2600)
            _state.update { if (it.message == text) it.copy(message = null) else it }
        }
    }

    override fun onCleared() {
        unregister?.invoke()
        unregister = null
    }

    private fun publish(bumpFocus: Boolean) {
        val hidden = userPrefs.hidden
        val visible = rawApps.filter { it.packageName !in hidden }
        var dock = userPrefs.dockOrder.filter { pkg -> visible.any { it.packageName == pkg } }
        if (prefsLoaded && !userPrefs.dockReady && !ensuredDock && visible.isNotEmpty()) {
            ensuredDock = true
            dock = visible.take(6).map { it.packageName }
            val initial = dock
            viewModelScope.launch { prefs.setDock(initial, ready = true) }
        }
        val count = slides.size
        _state.update { prev ->
            prev.copy(
                loading = !appsLoaded || !prefsLoaded,
                apps = rawApps,
                hiddenPackages = hidden,
                dockOrder = if (prev.reorderPackage != null &&
                    visible.any { it.packageName == prev.reorderPackage }) {
                    prev.dockOrder.filter { pkg -> visible.any { it.packageName == pkg } }
                } else dock,
                menuPackage = prev.menuPackage?.takeIf { pkg -> visible.any { it.packageName == pkg } },
                reorderPackage = prev.reorderPackage?.takeIf { pkg -> visible.any { it.packageName == pkg } },
                heroes = slides,
                heroIndex = if (count == 0) 0 else prev.heroIndex.coerceIn(0, count - 1),
                focusToken = if (bumpFocus) prev.focusToken + 1 else prev.focusToken,
                hasCustomHero = userPrefs.customHero != null,
            )
        }
        if (_state.value.reorderPackage == null) reorderSnapshot = null
        publishCards()
    }

    fun changeInterval(minutes:Int) {
        if(minutes !in Wallpaper.minutes) return
        interval.value=minutes
        armHeroClock()
    }

    private fun persistWall() {
        savedIndex=_state.value.heroIndex
        wall.edit().putLong("since",since).putInt("minutes",interval.value)
            .putInt("index",savedIndex).apply()
    }

    private fun armHeroClock() {
        since=System.currentTimeMillis()
        persistWall()
    }

    private fun text(resId: Int): String = getApplication<Application>().getString(resId)
}
