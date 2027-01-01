import dev.lumen.tv.util.*

fun main() {
    val stats=FrameStats(60f)
    listOf(-1L,0L,16000000L,17000000L,34000000L).forEach { stats.record(it) }
    check(stats.summary()=="Опоздали: 2 из 3 кадров")
    // Срок системы важнее одного обновления экрана
    val deep=FrameStats(60f); repeat(95) { deep.record(30_000_000L,33_000_000L,5_000_000L,3_000_000L,8_000_000L,9_000_000L) }; repeat(5) { deep.record(50_000_000L,33_000_000L) }
    check(deep.summary()=="Опоздали: 5 из 100 кадров" && deep.details()=="Обычно 30, медленные 30 мс · 60 Гц")
    check(deep.stages()=="Код 5, вывод 3, графика 8, ожидание 9 мс")
    val fast=FrameStats(120f); fast.record(9000000L); check(fast.summary().contains("1 из 1") && FrameStats(60f).details().isEmpty())
    println("Frame counters: passed")
    val keys=(0..8).map { "app$it" }+listOf("qa:Inputs","qa:Wifi","qa:Settings")+listOf("a","b","c")
    for((hidden,neighbor) in listOf("app0" to "app1","app3" to "app4","app5" to "app4",
        "app6" to "app7","app8" to "app7","a" to "b","c" to "b")) check(Grid.neighbor(keys,hidden)==neighbor)
    check(Grid.neighbor(keys.dropLast(2),"a")=="app8")
    check(Grid.neighbor(listOf("one","qa:Settings"),"one")==null)
    for(percent in Grid.previews) {
        val visible=Grid.previewHeight(120f,80f,10f,percent)
        check(visible==if(percent==100)120f else 10f+80f*percent/100f)
    }
    println("Hide: 9 passed, preview: 5 passed")
    var count=0
    for(n in 1..160) for(i in 0 until n) {
        val rows=(n+5)/6
        for(d in listOf(-1,1)) {
            val j=Grid.cycle(i,n,d)
            val row=(i/6+d+rows)%rows
            check(j in 0 until n && j/6==row)
            check(j%6==minOf(i%6,n-row*6-1))
        }
        check(Grid.move(i,n,1,0)/6==i/6)
        check(Grid.move(i,n,-1,0)/6==i/6)
        count++
    }
    for(m in Wallpaper.minutes) {
        val duration=m*60000L
        if(m==0) check(Wallpaper.elapsed(1000000000L,0,m)==0L) else {
            check(Wallpaper.elapsed(duration-1,0,m)==0L)
            check(Wallpaper.elapsed(duration,0,m)==1L)
            check(Wallpaper.elapsed(duration*5+10,10,m)==5L)
        }
    }
    println("Wallpaper intervals: "+Wallpaper.minutes.size)
    println("Grid positions: $count")
    // Ряды по кругу: в каждом положении на экране все соседи, каждый ровно один раз
    for(rows in 1..30) { val n=Grid.strips(rows); check(n%rows==0 && (rows==1 || n>=4))
        if(rows>1) for(step in -400..400) { val at=step/4f
            val seen=(0 until n).map { it to Grid.place(it,at,n) }.filter { it.second>-1f && it.second<2f }
            val need=generateSequence(kotlin.math.floor(at).toInt()) { it+1 }.map { it to it-at }.takeWhile { it.second<2f }.filter { it.second>-1f }.toList()
            check(seen.map { it.first%rows to it.second }.toSet()==need.map { Math.floorMod(it.first,rows) to it.second }.toSet())
        }
    }
    println("Rows by circle: passed")
    val key=ConfirmKey()
    for(i in 1..40) check(!key.accept(true,i,1L,false))
    check(!key.accept(false,0,1L,false))
    check(!key.accept(true,0,2L,false))
    check(!key.accept(false,0,2L,true))
    check(!key.accept(true,0,3L,false))
    check(key.accept(false,0,3L,false))
    check(!key.accept(false,0,3L,false))
    println("Menu: repeats, first release, cancelled press, fresh press, double release passed")
    val n=192
    for(bg in listOf(0,-1,0xff122466.toInt(),0xff080808.toInt())) {
        val pixels=IntArray(n*n){bg}
        for(y in 56..135) for(x in 32..159) pixels[y*n+x]=0xffff5522.toInt()
        pixels[90*n+90]=bg
        val box=normalize(pixels,n)
        check(box.left==32 && box.top==56 && box.width==128 && box.height==80)
        check(pixels[90*n+90]==bg && pixels[0]==0)
        check(box.background==bg.takeIf{it!=0})
    }
    check(normalize(IntArray(n*n){-1},n).width==n)
    val padded=IntArray(n*n)
    for(y in 16..175) for(x in 16..175) padded[y*n+x]=-1
    for(y in 48..143) for(x in 48..143) padded[y*n+x]=0xff001122.toInt()
    check(normalize(padded,n)==Artwork(48,48,96,96,-1))
    println("Artwork: 6 passed")
    check(backStep(4,true)==BackStep.Start && backStep(6,false)==BackStep.Start)
    check(backStep(0,true)==BackStep.Clock && backStep(0,false)==BackStep.Nothing)
    val wake=WakeKeys()
    check(wake.take(23,true,0,false)==WakeKeys.Result.Pass)
    check(wake.take(4,false,0,true)==WakeKeys.Result.Eat)   // остаток «Назад», открывшего часы
    check(wake.take(4,true,3,true)==WakeKeys.Result.Eat)
    check(wake.take(23,true,0,true)==WakeKeys.Result.Close)
    check(wake.take(23,true,1,false)==WakeKeys.Result.Eat)
    check(wake.take(23,false,0,false)==WakeKeys.Result.Eat)
    check(wake.take(23,true,0,false)==WakeKeys.Result.Pass)
    wake.take(4,true,0,true)
    check(wake.take(4,true,0,false)==WakeKeys.Result.Pass)  // отпускание потерялось, новое нажатие живое
    println("Back and clock keys: passed")
    check(ClockRules.untilStep(0)==30000L && ClockRules.untilStep(29999)==1L && ClockRules.untilStep(-1)==1L)
    for((w,h) in listOf(1280f to 720f,1920f to 1080f,3840f to 2160f)) for(i in 0..40) {
        val tw=w*.34f; val th=h*.18f
        val (x,y)=ClockRules.place(i,w,h,tw,th)
        check(x>=w*.05f-1 && x+tw<=w*.95f+1 && y>=h*.05f-1 && y+th<=h*.95f+1)
        if(i==0) check(kotlin.math.abs(x-(w-tw)/2)<1 && kotlin.math.abs(y-(h-th)/2)<1)
    }
    check(ClockRules.place(3,100f,100f,99f,10f).first==.5f)
    println("Clock place: 123 passed")
    val a=WatchRow("a",true,100,25,"x"); val b=WatchRow("b",false,-1,-1,null)
    check(a.progress==.25f && b.progress==null && a.copy(position=101).progress==null && a.copy(position=0).progress==null)
    val report=WatchReport(true,listOf(a,a,b))
    check(report.useful && report.apps==listOf("a","b") && !WatchReport(true,listOf(b)).useful)
    val lines=report.lines { it.uppercase() }.toMap()
    check(lines["Приложения"]=="2: A, B" && lines["Не досмотрено"]=="2" && lines["Сообщают время"]=="1 из 2" && lines["Можно открыть сразу"]=="2 из 3")
    check(WatchReport(false,problem="X").lines { it }.size==2 && WatchReport(true).lines { it }.size==2)
    fun film(pkg:String,id:Long,time:Long,on:Boolean=true)=WatchRow(pkg,on,6_000_000,1_500_000,"x",id,"T$id","",time)
    val films=listOf(film("a",1,10),film("b",2,30),film("a",3,20),film("c",4,40),film("a",5,50,false),film("a",6,5).copy(title=" "),film("a",7,1).copy(unfinished=false,next=true))
    fun ids(count:Int=4,off:Set<String> = emptySet(),gone:Set<String> = emptySet())=watchRow(films,count,setOf("a","b"),off,gone).map { it.id }
    check(ids()==listOf(2L,3L,1L,6L) && ids(2)==listOf(2L,3L) && ids(off=setOf("a"))==listOf(2L))
    check(ids(gone=setOf(films[1].key))==listOf(3L,1L,6L,7L) && films[1].copy(engaged=31).key !in setOf(films[1].key))
    check(films[0].minutesLeft==75 && films[0].copy(position=5_999_999).minutesLeft==1 && films[0].copy(position=0).minutesLeft==0)
    check(filmTitle(listOf("03 серия_Ронин.mkv"),null)=="03 серия Ронин" && filmTitle(listOf(null," ","Фильм. Часть 2"),"x")=="Фильм. Часть 2")
    check(filmTitle(listOf(null,""),"player://open?path=/storage/usb/Кино/Тихая_гавань.avi&pos=5")=="Тихая гавань" && filmTitle(listOf(null),"player://x/15")=="" && filmTitle(listOf(null),null)=="")
    println("Watch check: passed")
}
