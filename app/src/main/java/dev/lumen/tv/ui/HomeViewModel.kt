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
import dev.lumen.tv.model.AppEntry
import dev.lumen.tv.model.HeroSlide
import dev.lumen.tv.model.HomeEffect
import dev.lumen.tv.model.HomeUiState
import dev.lumen.tv.model.QuickAction
import dev.lumen.tv.util.DockOrder
import dev.lumen.tv.util.SystemIntents
import kotlinx.coroutines.Dispatchers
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
                    slides = withContext(Dispatchers.IO) { heroes.load(snapshot.customHero) }
                    savedIndex = savedIndex.coerceIn(0,slides.lastIndex.coerceAtLeast(0))
                    _state.update { it.copy(heroIndex=savedIndex) }
                    if(since<=0 || since>System.currentTimeMillis()) armHeroClock()
                }
                publish(bumpFocus = false)
                if (openedCustom && slides.lastOrNull()?.custom == true) {
                    _state.update {
                        it.copy(
                            heroIndex = slides.lastIndex.coerceAtLeast(0),
                            heroExpanded = true,
                        )
                    }
                    armHeroClock()
                }
            }
        }
        refreshApps()
        viewModelScope.launch {
            while (isActive) {
                val current = _state.value
                val elapsed=Wallpaper.elapsed(System.currentTimeMillis(),since,interval.value)
                if (elapsed>0 && slides.size>1 && !current.heroExpanded) {
                    val idx=((current.heroIndex+elapsed)%slides.size).toInt()
                    _state.update { it.copy(heroIndex=idx) }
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
    }

    fun onBack() {
        val current = _state.value
        when {
            current.menuPackage != null ->
                _state.update { it.copy(menuPackage = null, focusToken = it.focusToken + 1) }
            current.showHidden ->
                _state.update { it.copy(showHidden = false, focusToken = it.focusToken + 1) }
            current.reorderPackage != null -> cancelReorder()
            current.heroExpanded ->
                _state.update { it.copy(heroExpanded = false, focusToken = it.focusToken + 1) }
            else -> _state.update { it.copy(pendingFocusKey = QuickAction.Settings.key) }
        }
    }

    fun expandHero() {
        if (_state.value.heroes.isEmpty()) return
        _state.update { it.copy(heroExpanded = true) }
    }

    fun stepHero(delta: Int) {
        if (slides.isEmpty()) return
        _state.update { it.copy(heroIndex = Math.floorMod(it.heroIndex + delta, slides.size)) }
        armHeroClock()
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
        _state.update { it.copy(menuPackage = null, hiddenPackages = it.hiddenPackages + packageName,
            pendingFocusKey = null) }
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

    fun consumePendingFocus() {
        _state.update { it.copy(pendingFocusKey = null) }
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
