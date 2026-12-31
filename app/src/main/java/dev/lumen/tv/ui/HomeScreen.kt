@file:Suppress("DEPRECATION")

package dev.lumen.tv.ui

import android.os.Build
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
import dev.lumen.tv.ui.components.HeroFullscreen
import dev.lumen.tv.ui.components.HeroPane
import dev.lumen.tv.ui.components.HiddenManager
import dev.lumen.tv.ui.theme.Ink
import dev.lumen.tv.ui.theme.LumenText
import dev.lumen.tv.ui.theme.Paper
import dev.lumen.tv.ui.theme.Teal

@Composable
fun HomeScreen(viewModel: HomeViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val requesters = remember { mutableStateMapOf<String, FocusRequester>() }
    var focusedKey by remember { mutableStateOf<String?>(null) }
    fun requester(key: String) = requesters.getOrPut(key) { FocusRequester() }

    val shown = state.apps.filter { it.packageName !in state.hiddenPackages }
    val dockApps = state.dockOrder.mapNotNull { pkg -> shown.find { it.packageName == pkg } }
    val rest = shown.filter { it.packageName !in state.dockOrder }
    val rows = rest.chunked(6)
    val dockKeys = buildSet {
        QuickAction.entries.forEach { add(it.key) }
        dockApps.forEach { add(it.packageName) }
    }
    val focusedAccent = shown.find { it.packageName == focusedKey }?.accent
        ?: state.heroes.getOrNull(state.heroIndex)?.accent
        ?: Teal
    val accent by animateColorAsState(focusedAccent, tween(450), label = "accent")

    LaunchedEffect(state.focusToken, state.loading) {
        if (state.loading || state.heroExpanded || state.menuPackage != null || state.showHidden) return@LaunchedEffect
        val key = focusedKey ?: QuickAction.Settings.key
        androidx.compose.runtime.withFrameNanos { }
        runCatching { requesters[key]?.requestFocus() }
    }
    LaunchedEffect(state.pendingFocusKey) {
        val key = state.pendingFocusKey ?: return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        runCatching { requesters[key]?.requestFocus() }
        viewModel.consumePendingFocus()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (state.heroExpanded || state.menuPackage != null || state.showHidden) {
                    return@onPreviewKeyEvent false
                }
                if (state.reorderPackage != null) {
                    when (event.key) {
                        Key.DirectionLeft -> {
                            viewModel.nudge(-1)
                            return@onPreviewKeyEvent true
                        }
                        Key.DirectionRight -> {
                            viewModel.nudge(1)
                            return@onPreviewKeyEvent true
                        }
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            viewModel.commitReorder()
                            return@onPreviewKeyEvent true
                        }
                    }
                }
                if (event.key == Key.DirectionUp && focusedKey != null && focusedKey in dockKeys) {
                    viewModel.expandHero()
                    return@onPreviewKeyEvent true
                }
                false
            },
    ) {
        val heroHeight = maxHeight * 0.60f
        BlurredBackdrop(
            image = state.heroes.getOrNull(state.heroIndex)?.image,
            accent = accent,
        )
        Column(Modifier.fillMaxSize()) {
            HeroPane(
                heroes = state.heroes,
                index = state.heroIndex,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight),
            )
            TvLazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 48.dp, end = 48.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                pivotOffsets = PivotOffsets(parentFraction = 0.08f),
            ) {
                item(key = "dock") {
                    DockPanel(
                        dockApps = dockApps,
                        reorderPackage = state.reorderPackage,
                        dimmed = focusedKey != null,
                        requester = ::requester,
                        onFocus = { focusedKey = it },
                        onOpenApp = viewModel::openApp,
                        onOpenAction = viewModel::openAction,
                        onMenu = viewModel::openMenu,
                        onHidden = viewModel::openHidden,
                    )
                }
                if (rows.isEmpty() && dockApps.isEmpty() && !state.loading) {
                    item(key = "empty") {
                        LumenText(
                            text = stringResource(R.string.empty_apps),
                            color = Paper.copy(alpha = 0.75f),
                            fontSize = 18.sp,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
                items(rows.size, key = { "row-$it" }) { rowIndex ->
                    AppRow(
                        apps = rows[rowIndex],
                        reorderPackage = state.reorderPackage,
                        dimmed = focusedKey != null,
                        requester = ::requester,
                        onFocus = { focusedKey = it },
                        onOpen = viewModel::openApp,
                        onMenu = viewModel::openMenu,
                    )
                }
            }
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
        if (state.heroExpanded) {
            HeroFullscreen(
                heroes = state.heroes,
                index = state.heroIndex,
                custom = state.hasCustomHero,
                onStep = viewModel::stepHero,
                onPick = viewModel::pickImage,
                onClear = viewModel::clearCustomHero,
                onClose = viewModel::onBack,
            )
        }
        state.menuPackage?.let { pkg ->
            state.apps.find { it.packageName == pkg }?.let { app ->
                AppMenu(
                    app = app,
                    onMove = { viewModel.beginMove(pkg) },
                    onHide = { viewModel.hide(pkg) },
                    onInfo = { viewModel.appInfo(pkg) },
                    onUninstall = { viewModel.uninstall(pkg) },
                )
            }
        }
        if (state.showHidden) {
            HiddenManager(
                apps = state.apps.filter { it.packageName in state.hiddenPackages },
                onShow = viewModel::unhide,
            )
        }
    }
}

@Composable
private fun DockPanel(
    dockApps: List<AppEntry>,
    reorderPackage: String?,
    dimmed: Boolean,
    requester: (String) -> FocusRequester,
    onFocus: (String) -> Unit,
    onOpenApp: (String) -> Unit,
    onOpenAction: (QuickAction) -> Unit,
    onMenu: (String) -> Unit,
    onHidden: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        TvLazyRow(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            pivotOffsets = PivotOffsets(parentFraction = 0.12f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        ) {
            items(QuickAction.entries.toList(), key = { it.key }) { action ->
                AppTile(
                    label = action.label(),
                    banner = null,
                    icon = null,
                    accent = Teal,
                    iconRes = action.icon(),
                    focusRequester = requester(action.key),
                    dimmed = dimmed,
                    marked = false,
                    onFocused = { onFocus(action.key) },
                    onClick = { onOpenAction(action) },
                    onLongClick = if (action == QuickAction.Settings) onHidden else null,
                )
            }
            items(dockApps, key = { it.packageName }) { app ->
                AppTile(
                    label = app.label,
                    banner = app.banner,
                    icon = app.icon,
                    accent = app.accent,
                    focusRequester = requester(app.packageName),
                    dimmed = dimmed,
                    marked = reorderPackage == app.packageName,
                    onFocused = { onFocus(app.packageName) },
                    onClick = { onOpenApp(app.packageName) },
                    onLongClick = { onMenu(app.packageName) },
                )
            }
        }
    }
}

@Composable
private fun AppRow(
    apps: List<AppEntry>,
    reorderPackage: String?,
    dimmed: Boolean,
    requester: (String) -> FocusRequester,
    onFocus: (String) -> Unit,
    onOpen: (String) -> Unit,
    onMenu: (String) -> Unit,
) {
    TvLazyRow(
        modifier = Modifier.height(168.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        pivotOffsets = PivotOffsets(parentFraction = 0.12f),
    ) {
        items(apps, key = { it.packageName }) { app ->
            AppTile(
                label = app.label,
                banner = app.banner,
                icon = app.icon,
                accent = app.accent,
                focusRequester = requester(app.packageName),
                dimmed = dimmed,
                marked = reorderPackage == app.packageName,
                onFocused = { onFocus(app.packageName) },
                onClick = { onOpen(app.packageName) },
                onLongClick = { onMenu(app.packageName) },
            )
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
