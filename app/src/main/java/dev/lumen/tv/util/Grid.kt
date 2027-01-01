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
    /** Сколько рядов держать, чтобы по кругу всегда хватало соседей сверху и снизу. */
    fun strips(rows:Int):Int = if(rows<=1) 1 else rows*((3+rows)/rows)
    /** Место ряда относительно верхнего видимого, с переходом по кругу: от -2 до strips-2. */
    fun place(strip:Int,position:Float,strips:Int):Float {
        if(strips<=1) return 0f
        val x=(strip-position+2f)%strips
        return (if(x<0f) x+strips else x)-2f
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
class FrameStats(rate:Float,private val screen:String="") {
    private val hz=if(rate in 20f..360f) rate else 60f
    private val budget=(1_000_000_000.0/hz).toLong()
    private val total=ArrayList<Long>()
    private val parts=List(4) { ArrayList<Long>() }
    private var late=0
    /** code — работа Lumen, output — передача команд, gpu — графика, idle — ожидание экрана. */
    @Synchronized fun record(ns:Long,deadline:Long=0L,code:Long=0L,output:Long=0L,gpu:Long=0L,idle:Long=0L) {
        if(ns<=0L || total.size>=10_000) return
        total+=ns
        listOf(code,output,gpu,idle).forEachIndexed { i,v -> if(v>0L) parts[i]+=v }
        if(ns>(if(deadline>0L) deadline else budget)) late++
    }
    private fun ms(list:List<Long>,part:Double):Long =
        if(list.isEmpty()) 0 else list.sorted()[((list.size-1)*part).toInt()].let { (it+500_000)/1_000_000 }
    @Synchronized fun summary():String = if(total.isEmpty()) "Нет данных о кадрах" else "Опоздали: $late из ${total.size} кадров"
    @Synchronized fun details():String = if(total.isEmpty()) "" else
        "Обычно ${ms(total,.5)}, медленные ${ms(total,.95)} мс · ${kotlin.math.round(hz).toInt()} Гц $screen".trim()
    @Synchronized fun stages():String = if(total.isEmpty()) "" else
        "Код ${ms(parts[0],.5)}, вывод ${ms(parts[1],.5)}, графика ${ms(parts[2],.5)}, ожидание ${ms(parts[3],.5)} мс"
}
