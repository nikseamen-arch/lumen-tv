package dev.lumen.tv.util

/** Расписание и место часов. Один шаг на :00 и :30 каждой минуты: время и сдвиг меняются вместе. */
object ClockRules {
    const val STEP = 30_000L
    private val spots = listOf(.5f to .5f, .2f to .28f, .8f to .68f, .34f to .8f, .7f to .2f,
        .12f to .55f, .6f to .9f, .9f to .4f, .42f to .1f)

    fun untilStep(now: Long): Long = STEP - Math.floorMod(now, STEP)

    /** Положение надписи: шаг 0 — центр, поля держат её внутри экрана. Если места нет, остаётся по центру. */
    fun place(step: Int, width: Float, height: Float, textWidth: Float, textHeight: Float): Pair<Float, Float> {
        val (x, y) = spots[Math.floorMod(step, spots.size)]
        return line(width, textWidth, x) to line(height, textHeight, y)
    }

    private fun line(room: Float, size: Float, part: Float): Float {
        val edge = room * .05f
        val free = room - size - edge * 2
        return if (free <= 0f) (room - size) / 2f else edge + free * part
    }
}

/** Что делает «Назад» на рабочем столе. */
enum class BackStep { Start, Clock, Nothing }

fun backStep(index: Int, clockEnabled: Boolean): BackStep = when {
    index != 0 -> BackStep.Start
    clockEnabled -> BackStep.Clock
    else -> BackStep.Nothing
}

/** Кнопка, закрывшая часы, больше ничего не делает: забираем и её повторы, и отпускание. */
class WakeKeys {
    enum class Result { Pass, Eat, Close }

    private var held: Int? = null

    fun take(code: Int, down: Boolean, repeat: Int, clockShown: Boolean): Result {
        if (held == code) {
            if (down && repeat > 0) return Result.Eat
            held = null
            if (!down) return Result.Eat
        }
        if (!clockShown) return Result.Pass
        // Остаток нажатия, которым часы открыли
        if (!down || repeat > 0) return Result.Eat
        held = code
        return Result.Close
    }

    fun reset() {
        held = null
    }
}
