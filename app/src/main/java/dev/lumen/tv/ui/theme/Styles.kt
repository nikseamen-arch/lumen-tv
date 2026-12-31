package dev.lumen.tv.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.lumen.tv.R

/** Цвета одной темы. Плитки приложений тема не перекрашивает. */
data class LumenStyle(
    val id: String,
    val nameRes: Int,
    val glass: Color,
    /** Нижняя граница плотности подложки, пока она не выключена (прозрачность 100%). */
    val minGlass: Float,
    val sheen: Float,
    val edge: Color,
    val glassText: Color,
    val frame: Color,
    val clockFill: Color,
    val clockBorder: Color,
    val clockText: Color,
    val screen: List<Color>,
    val screenText: Color,
    val rowFocus: Color,
    val rowFocusText: Color,
    val menu: List<Color>,
    val menuRow: Color,
)

object LumenStyles {
    private val Standard = LumenStyle(
        id = "standard",
        nameRes = R.string.theme_standard,
        glass = Color(0xFF171822),
        minGlass = 0f,
        sheen = 1f,
        edge = Color.White,
        glassText = Paper,
        frame = Color.White.copy(alpha = 0.88f),
        clockFill = Color.Black.copy(alpha = 0.46f),
        clockBorder = Color.White.copy(alpha = 0.18f),
        clockText = Paper,
        screen = listOf(Color(0xFF303766), Color(0xFF171629), Color(0xFF462550)),
        screenText = Color.White,
        rowFocus = Color.White,
        rowFocusText = Color(0xFF171627),
        menu = listOf(Color(0xFF343449), Color(0xFF191927)),
        menuRow = Color.White.copy(alpha = 0.045f),
    )

    private val Graphite = Standard.copy(
        id = "graphite",
        nameRes = R.string.theme_graphite,
        glass = Color(0xFF181A1E),
        minGlass = 0.6f,
        sheen = 0.25f,
        frame = Teal,
        clockFill = Color(0xF5181A1E),
        clockBorder = Color.White.copy(alpha = 0.12f),
        screen = listOf(Color(0xFF2A2D33), Color(0xFF181A1E), Color(0xFF101114)),
        menu = listOf(Color(0xFF2C2F36), Color(0xFF181A1E)),
    )

    private val Smoked = Standard.copy(
        id = "smoked",
        nameRes = R.string.theme_smoked,
        glass = Color(0xFF39414E),
        minGlass = 0.2f,
        sheen = 1.2f,
        frame = Teal,
        clockFill = Color(0x8C39414E),
        clockBorder = Color.White.copy(alpha = 0.3f),
        screen = listOf(Color(0xFF3A4250), Color(0xFF222833), Color(0xFF14181F)),
        menu = listOf(Color(0xF2465061), Color(0xF21E242E)),
    )

    private val Frost = Standard.copy(
        id = "frost",
        nameRes = R.string.theme_frost,
        glass = Color(0xFFF0F4F8),
        minGlass = 0.55f,
        glassText = Color(0xFF191C22),
        frame = Color(0xFF0F8F8A),
        clockFill = Color(0xD0F0F4F8),
        clockBorder = Color.White,
        clockText = Color(0xFF191C22),
        screen = listOf(Color(0xFFF4F7FA), Color(0xFFE3E9F0), Color(0xFFD5DEE8)),
        screenText = Color(0xFF191C22),
        rowFocus = Color(0xFF191C22),
        rowFocusText = Color.White,
        menu = listOf(Color(0xFFF4F7FA), Color(0xFFDDE4EC)),
        menuRow = Color.Black.copy(alpha = 0.05f),
    )

    private val all = listOf(Standard, Graphite, Smoked, Frost)

    fun byId(id: String): LumenStyle = all.firstOrNull { it.id == id } ?: Standard

    fun after(id: String): LumenStyle = all[(all.indexOf(byId(id)) + 1) % all.size]
}

val LocalLumenStyle = staticCompositionLocalOf { LumenStyles.byId("standard") }
