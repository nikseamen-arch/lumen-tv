package dev.lumen.tv.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.lumen.tv.R

/** Цвета одной темы. tileFill = null: плитка окрашивается в цвет приложения. */
data class LumenStyle(
    val id: String,
    val nameRes: Int,
    val dockFill: Color,
    val dockBorder: Color,
    val dockText: Color,
    val tileFill: Color?,
    val tileContent: Color,
    val focusBorder: Color,
    val clockFill: Color,
    val clockBorder: Color,
    val clockText: Color,
    val panelFill: Color,
    val panelText: Color,
    val buttonFill: Color,
    val buttonFocusFill: Color,
    val buttonFocusText: Color,
    val veil: Float,
    val accentGlow: Float,
)

object LumenStyles {
    private val Standard = LumenStyle(
        id = "standard",
        nameRes = R.string.theme_standard,
        dockFill = Color.White.copy(alpha = 0.08f),
        dockBorder = Color.White.copy(alpha = 0.16f),
        dockText = Paper,
        tileFill = null,
        tileContent = Color.White,
        focusBorder = Color.White.copy(alpha = 0.9f),
        clockFill = Color.Black.copy(alpha = 0.46f),
        clockBorder = Color.White.copy(alpha = 0.18f),
        clockText = Paper,
        panelFill = Color(0xF21A1C22),
        panelText = Paper,
        buttonFill = Color.White.copy(alpha = 0.06f),
        buttonFocusFill = Paper,
        buttonFocusText = Ink,
        veil = 0.5f,
        accentGlow = 0.30f,
    )

    private val Graphite = Standard.copy(
        id = "graphite",
        nameRes = R.string.theme_graphite,
        dockFill = Color(0xF5181A1E),
        dockBorder = Color.White.copy(alpha = 0.12f),
        tileFill = Color(0xFF343840),
        focusBorder = Teal,
        clockFill = Color(0xF5181A1E),
        clockBorder = Color.White.copy(alpha = 0.12f),
        panelFill = Color(0xFA181A1E),
        veil = 0.68f,
        accentGlow = 0.08f,
    )

    private val Smoked = Standard.copy(
        id = "smoked",
        nameRes = R.string.theme_smoked,
        dockFill = Color(0x8C14181F),
        dockBorder = Color.White.copy(alpha = 0.28f),
        tileFill = Color.White.copy(alpha = 0.15f),
        focusBorder = Teal,
        clockFill = Color(0x8C14181F),
        clockBorder = Color.White.copy(alpha = 0.28f),
        panelFill = Color(0xE614181F),
        veil = 0.42f,
        accentGlow = 0.22f,
    )

    private val Frost = Standard.copy(
        id = "frost",
        nameRes = R.string.theme_frost,
        dockFill = Color(0xAAF0F4F8),
        dockBorder = Color.White.copy(alpha = 0.9f),
        dockText = Color(0xFF191C22),
        tileFill = Color.White.copy(alpha = 0.67f),
        tileContent = Color(0xFF191C22),
        focusBorder = Color(0xFF0F8F8A),
        clockFill = Color(0xC8F0F4F8),
        clockBorder = Color.White,
        clockText = Color(0xFF191C22),
        panelFill = Color(0xF2EEF2F6),
        panelText = Color(0xFF191C22),
        buttonFill = Color.Black.copy(alpha = 0.06f),
        buttonFocusFill = Color(0xFF191C22),
        buttonFocusText = Paper,
        veil = 0.35f,
        accentGlow = 0.15f,
    )

    private val all = listOf(Standard, Graphite, Smoked, Frost)

    fun byId(id: String): LumenStyle = all.firstOrNull { it.id == id } ?: Standard

    fun after(id: String): LumenStyle = all[(all.indexOf(byId(id)) + 1) % all.size]
}

val LocalLumenStyle = staticCompositionLocalOf { LumenStyles.byId("standard") }
