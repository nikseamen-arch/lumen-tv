package dev.lumen.tv.util

object Grid {
    const val columns = 6

    fun neighbor(keys:List<String>, hidden:String):String? {
        val i=keys.indexOf(hidden)
        if(i<0) return null
        val apps=keys.indices.filter { it!=i && !keys[it].startsWith("qa:") }
        val same=apps.filter { it/columns==i/columns }
        val next=same.firstOrNull { it>i } ?: same.lastOrNull()
            ?: apps.lastOrNull { it<i } ?: apps.firstOrNull()
        return next?.let { keys[it] }
    }
    val previews=listOf(15,25,50,75,100)
    fun previewHeight(row:Float,tile:Float,inset:Float,percent:Int):Float =
        if(percent==100) row else inset+tile*percent/100f
    fun move(index: Int, count: Int, dx: Int, dy: Int): Int {
        if (count < 1) return 0
        val i = index.coerceIn(0,count-1)
        val start = i - i % columns
        if (dy == 0) return (i+dx).coerceIn(start,minOf(start+5,count-1))
        if (start+dy*columns !in 0 until count) return i
        return minOf(i+dy*columns,count-1)
    }
    fun cycle(index:Int,count:Int,dy:Int):Int {
        if(count<=0) return 0
        val rows=(count+columns-1)/columns
        val row=Math.floorMod(index/columns+dy,rows)
        return minOf(row*columns+index%columns,count-1)
    }
}

object Wallpaper {
    val minutes=listOf(0,5,15,30,60,120,360,720,1440)
    fun elapsed(now:Long, since:Long, interval:Int):Long =
        if(interval<=0 || now<since) 0 else (now-since)/(interval*60000L)

}

// Only a new complete press may activate a dialog action.
class ConfirmKey {
    private var start: Long? = null
    fun accept(down:Boolean, repeat:Int, stamp:Long, cancelled:Boolean):Boolean {
        if (down) {
            if (repeat==0) start=stamp
            return false
        }
        val ok = !cancelled && start==stamp
        start=null
        return ok
    }
}

/**
 * Замер плавности. Кадр опоздал, если готов позже срока, который дала система (Android 12+).
 * Длиннее одного обновления экрана кадр бывает и без рывков: система готовит несколько кадров сразу.
 */
class FrameStats(rate:Float) {
    private val hz=if(rate in 20f..360f) rate else 60f
    private val budget=(1_000_000_000.0/hz).toLong()
    private val total=ArrayList<Long>()
    private val gpu=ArrayList<Long>()
    private var late=0
    @Synchronized fun record(ns:Long,deadline:Long=0L,gpuNs:Long=0L) {
        if(ns<=0L || total.size>=10_000) return
        total+=ns
        if(gpuNs>0L) gpu+=gpuNs
        if(ns>(if(deadline>0L) deadline else budget)) late++
    }
    private fun ms(list:List<Long>,part:Double):Long =
        list.sorted()[((list.size-1)*part).toInt()].let { (it+500_000)/1_000_000 }
    @Synchronized fun summary():String = if(total.isEmpty()) "Нет данных о кадрах" else "Опоздали: $late из ${total.size} кадров"
    @Synchronized fun details():String = if(total.isEmpty()) "" else
        "Обычно ${ms(total,.5)} мс, медленные ${ms(total,.95)} мс"+
            (if(gpu.isEmpty()) "" else ", графика ${ms(gpu,.5)} мс")+" · ${kotlin.math.round(hz).toInt()} Гц"
}
