package dev.lumen.tv.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import dev.lumen.tv.R
import dev.lumen.tv.util.ClockRules
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Часы на чёрном фоне для кнопки «Назад» и для системной заставки. Работают, только пока видны. */
class ClockView(context: Context) : View(context) {
    private val format = DateTimeFormatter.ofPattern("HH:mm")
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(0xD6, 0xDC, 0xE4)
        typeface = runCatching { resources.getFont(R.font.inter) }.getOrNull()
        fontVariationSettings = "'wght' 300"
    }
    private var text = ""
    private var step = 0
    private var running = false

    private val tick = Runnable {
        step++
        refresh()
    }
    private val changed = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    init {
        setBackgroundColor(Color.BLACK)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        start()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    fun start() {
        if (running) return
        running = true
        step = 0
        context.registerReceiver(changed, IntentFilter(Intent.ACTION_TIME_CHANGED).apply {
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
        refresh()
    }

    fun stop() {
        if (!running) return
        running = false
        removeCallbacks(tick)
        context.unregisterReceiver(changed)
    }

    private fun refresh() {
        if (!running) return
        text = LocalTime.now().format(format)
        contentDescription = text
        invalidate()
        removeCallbacks(tick)
        // Небольшой запас, чтобы не проснуться за миг до новой минуты
        postDelayed(tick, ClockRules.untilStep(System.currentTimeMillis()) + 20)
    }

    override fun onDraw(canvas: Canvas) {
        paint.textSize = height * .24f
        val limit = width * .8f
        val natural = paint.measureText(text)
        if (natural > limit) paint.textSize *= limit / natural
        // Высота цифр, а не строки: так надпись стоит ровно по центру
        val digits = paint.textSize * .73f
        val (x, y) = ClockRules.place(step, width.toFloat(), height.toFloat(), paint.measureText(text), digits)
        canvas.drawText(text, x, y + digits, paint)
    }
}
