package dev.lumen.tv.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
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
import dev.lumen.tv.ui.theme.LumenStyles
import dev.lumen.tv.util.DockOrder
import dev.lumen.tv.util.SystemIntents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    private var appsLoaded = false
    private var prefsReady = false
    private var dockRequested = false
    private var appsJob: Job? = null
    private var refreshAgain = false
    private var heroJob: Job? = null
    private var heroRequested = false
    private var heroUri: String? = null
    private var pendingOpenUri: String? = null
    private var resumed = false
    private var nextAdvanceAt = SystemClock.elapsedRealtime() + HERO_PERIOD_MS
    private var unregister: (() -> Unit)? = null

    init {
        unregister = apps.listen { refreshApps() }
        viewModelScope.launch {
            prefs.flow.collect { snapshot ->
                userPrefs = snapshot
                prefsReady = true
                publish(bumpFocus = false)
                if (!heroRequested || snapshot.customHero != heroUri) loadHeroes(snapshot.customHero)
            }
        }
        refreshApps()
        viewModelScope.launch {
            while (isActive) {
                kotlinx.coroutines.delay(500)
                val now = SystemClock.elapsedRealtime()
                val current = _state.value
                val paused = !resumed ||
                    current.heroExpanded ||
                    current.reorderPackage != null ||
                    current.menuPackage != null ||
                    current.showHidden
                if (!paused && now >= nextAdvanceAt && slides.size > 1) {
                    _state.update { it.copy(heroIndex = (it.heroIndex + 1) % slides.size) }
                    nextAdvanceAt = now + HERO_PERIOD_MS
                }
            }
        }
    }

    fun refreshApps() {
        if (appsJob?.isActive == true) {
            refreshAgain = true
            return
        }
        appsJob = viewModelScope.launch {
            do {
                refreshAgain = false
                rawApps = withContext(Dispatchers.IO) { apps.loadApps() }
                appsLoaded = true
                publish(bumpFocus = _state.value.loading)
            } while (refreshAgain)
        }
    }

    /** Один владелец кадров: новый запрос отменяет прежний, устаревший результат не применяется. */
    private fun loadHeroes(uri: String?) {
        heroRequested = true
        heroUri = uri
        heroJob?.cancel()
        heroJob = viewModelScope.launch {
            slides = withContext(Dispatchers.IO) { heroes.load(uri) }
            publish(bumpFocus = false)
            if (uri != null && uri == pendingOpenUri) {
                pendingOpenUri = null
                _state.update {
                    it.copy(heroIndex = slides.lastIndex.coerceAtLeast(0), heroExpanded = true)
                }
                armHeroClock()
            }
        }
    }

    fun onHostResume() {
        resumed = true
        armHeroClock()
        refreshApps()
        _state.update { it.copy(focusToken = it.focusToken + 1) }
    }

    fun onHostPause() {
        resumed = false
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
        if (action == QuickAction.Theme) {
            if (_state.value.reorderPackage != null) return
            val next = LumenStyles.after(userPrefs.theme)
            userPrefs = userPrefs.copy(theme = next.id)
            _state.update { it.copy(theme = next.id) }
            viewModelScope.launch { prefs.setTheme(next.id) }
            fail(text(next.nameRes))
            return
        }
        val intent = when (action) {
            QuickAction.Settings -> SystemIntents.settings()
            QuickAction.Wifi -> SystemIntents.wifi()
            QuickAction.Inputs -> SystemIntents.inputs(getApplication<Application>().packageManager)
            QuickAction.Theme -> return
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
        if (packageName !in current && current.size >= DockOrder.MAX) {
            fail(text(R.string.reorder_full))
            _state.update { it.copy(menuPackage = null) }
            return
        }
        // Черновик порядка живёт только в памяти, на диск пишется один раз по OK.
        val next = if (packageName in current) current else current + packageName
        _state.update { it.copy(menuPackage = null, reorderPackage = packageName, dockOrder = next) }
    }

    fun nudge(delta: Int) {
        _state.update {
            val packageName = it.reorderPackage ?: return
            it.copy(dockOrder = DockOrder.move(it.dockOrder, packageName, delta))
        }
    }

    fun commitReorder() {
        if (_state.value.reorderPackage == null) return
        val order = _state.value.dockOrder
        userPrefs = userPrefs.copy(dockOrder = order, dockReady = true)
        _state.update { it.copy(reorderPackage = null, focusToken = it.focusToken + 1) }
        viewModelScope.launch { prefs.setDock(order) }
    }

    fun cancelReorder() {
        _state.update { it.copy(reorderPackage = null, focusToken = it.focusToken + 1) }
        publish(bumpFocus = false)
    }

    fun hide(packageName: String) {
        _state.update { it.copy(menuPackage = null) }
        viewModelScope.launch { prefs.hide(packageName) }
    }

    fun unhide(packageName: String) {
        viewModelScope.launch { prefs.unhide(packageName) }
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
        viewModelScope.launch {
            if (!withContext(Dispatchers.IO) { heroes.canDecode(uri) }) {
                if (uri != userPrefs.customHero) release(uri)
                fail(text(R.string.action_failed))
                return@launch
            }
            val old = userPrefs.customHero
            pendingOpenUri = uri
            if (uri == old) {
                loadHeroes(uri)
            } else {
                prefs.setCustomHero(uri)
                old?.let { release(it) }
            }
        }
    }

    fun clearCustomHero() {
        val old = userPrefs.customHero
        viewModelScope.launch {
            prefs.setCustomHero(null)
            old?.let { release(it) }
        }
        armHeroClock()
    }

    private fun release(uri: String) {
        runCatching {
            getApplication<Application>().contentResolver.releasePersistableUriPermission(
                Uri.parse(uri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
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
        val installed = visible.mapTo(HashSet()) { it.packageName }
        // Док заполняется впервые только после успешного чтения настроек.
        if (prefsReady && !userPrefs.dockReady && !dockRequested && visible.isNotEmpty()) {
            dockRequested = true
            val initial = visible.take(6).map { it.packageName }
            viewModelScope.launch { prefs.initDock(initial) }
        }
        val count = slides.size
        _state.update { prev ->
            val reorder = prev.reorderPackage?.takeIf { !appsLoaded || it in installed }
            val menu = prev.menuPackage?.takeIf { !appsLoaded || it in installed }
            val order = if (reorder != null) prev.dockOrder else userPrefs.dockOrder
            val lostMode = reorder != prev.reorderPackage || menu != prev.menuPackage
            prev.copy(
                loading = !appsLoaded,
                apps = rawApps,
                hiddenPackages = hidden,
                dockOrder = order.filter { it in installed }.distinct(),
                reorderPackage = reorder,
                menuPackage = menu,
                heroes = slides,
                heroIndex = if (count == 0) 0 else prev.heroIndex.coerceIn(0, count - 1),
                focusToken = if (bumpFocus || lostMode) prev.focusToken + 1 else prev.focusToken,
                hasCustomHero = userPrefs.customHero != null,
                theme = userPrefs.theme,
            )
        }
    }

    private fun armHeroClock() {
        nextAdvanceAt = SystemClock.elapsedRealtime() + HERO_PERIOD_MS
    }

    private fun text(resId: Int): String = getApplication<Application>().getString(resId)

    private companion object {
        const val HERO_PERIOD_MS = 8_000L
    }
}
