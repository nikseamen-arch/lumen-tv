@file:Suppress("DEPRECATION")

package dev.lumen.tv.ui.components

import androidx.compose.foundation.background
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

@Composable
fun AppMenu(
    app: AppEntry,
    onMove: () -> Unit,
    onHide: () -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val first = remember { FocusRequester() }
    Scrim {
        Column(
            modifier = Modifier
                .width(360.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(LocalLumenStyle.current.panelFill)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LumenText(text = app.label, color = LocalLumenStyle.current.panelText, fontSize = 22.sp, maxLines = 1)
            MenuButton(stringResource(R.string.menu_move), first, onMove)
            MenuButton(stringResource(R.string.menu_hide), null, onHide)
            MenuButton(stringResource(R.string.menu_info), null, onInfo)
            MenuButton(stringResource(R.string.menu_uninstall), null, onUninstall)
        }
    }
    LaunchedEffect(app.packageName) {
        runCatching { first.requestFocus() }
    }
}

@Composable
fun HiddenManager(
    apps: List<AppEntry>,
    onShow: (String) -> Unit,
    onClose: () -> Unit,
) {
    val first = remember { FocusRequester() }
    Scrim {
        Column(
            modifier = Modifier
                .width(520.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(LocalLumenStyle.current.panelFill)
                .padding(18.dp),
        ) {
            LumenText(
                text = stringResource(R.string.hidden_title),
                color = LocalLumenStyle.current.panelText,
                fontSize = 22.sp,
            )
            if (apps.isEmpty()) {
                LumenText(
                    text = stringResource(R.string.hidden_empty),
                    color = LocalLumenStyle.current.panelText.copy(alpha = 0.7f),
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
                                color = LocalLumenStyle.current.panelText,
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
            containerColor = style.buttonFill,
            contentColor = style.panelText,
            focusedContainerColor = style.buttonFocusFill,
            focusedContentColor = style.buttonFocusText,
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
