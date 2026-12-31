package dev.lumen.tv.model

import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

enum class QuickAction {
    Settings,
    Wifi,
    Inputs,
    ;

    val key: String get() = "qa:$name"
}

data class AppEntry(
    val packageName: String,
    val label: String,
    val banner: ImageBitmap?,
    val icon: ImageBitmap?,
    val accent: Color,
    val tileColor: Int? = null,
)

data class HeroSlide(
    val id: String,
    val titleRes: Int,
    val subtitleRes: Int,
    val image: ImageBitmap?,
    val accent: Color,
    val custom: Boolean,
)

data class HomeUiState(
    val loading: Boolean = true,
    val apps: List<AppEntry> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val dockOrder: List<String> = emptyList(),
    val heroes: List<HeroSlide> = emptyList(),
    val heroIndex: Int = 0,
    val heroExpanded: Boolean = false,
    val menuPackage: String? = null,
    val reorderPackage: String? = null,
    val showHidden: Boolean = false,
    val message: String? = null,
    val focusToken: Int = 0,
    val pendingFocusKey: String? = null,
    val hasCustomHero: Boolean = false,
)

sealed interface HomeEffect {
    data class OpenIntent(val intent: Intent) : HomeEffect
    data object PickImage : HomeEffect
}
