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
    val custom: Boolean,
    /** Файл в assets или адрес своего фото. */
    val source: String,
    /** Загружена только у показанных обоев. */
    val image: ImageBitmap? = null,
)

data class HomeUiState(
    val loading: Boolean = true,
    val apps: List<AppEntry> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val dockOrder: List<String> = emptyList(),
    val heroes: List<HeroSlide> = emptyList(),
    val heroIndex: Int = 0,
    val hero: HeroSlide? = null,
    val heroExpanded: Boolean = false,
    val menuPackage: String? = null,
    val reorderPackage: String? = null,
    val showHidden: Boolean = false,
    val message: String? = null,
    val focusToken: Int = 0,
    /** Растёт при «Назад» на рабочем столе. */
    val backToken: Int = 0,
    val hasCustomHero: Boolean = false,
)

sealed interface HomeEffect {
    data class OpenIntent(val intent: Intent) : HomeEffect
    data object PickImage : HomeEffect
    data object AskWatchNext : HomeEffect
}
