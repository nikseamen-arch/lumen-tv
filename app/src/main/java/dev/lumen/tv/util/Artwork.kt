package dev.lumen.tv.util

import kotlin.math.*

data class Artwork(val left:Int,val top:Int,val width:Int,val height:Int,val background:Int?)

// Inspect a small ARGB raster. Only erase uniform background connected to an edge.
fun normalize(p:IntArray,n:Int): Artwork {
    val sample=mutableListOf<Int>()
    var inset=0
    while (inset<n/5) {
        var occupied=0
        for(i in 0 until n) {
            if(p[inset*n+i] ushr 24>220) occupied++
            if(p[i*n+inset] ushr 24>220) occupied++
        }
        if(occupied>n/2) break
        inset++
    }
    if(inset>=n/5) inset=0
    for(i in 0 until n) for(d in intArrayOf(inset,inset+n/24)) {
        for(j in intArrayOf(d*n+i,(n-1-d)*n+i,i*n+d,i*n+n-1-d))
            if(p[j] ushr 24>220) sample.add(p[j])
    }
    fun channel(c:Int,s:Int)=c ushr s and 255
    fun median(s:Int)=sample.map{channel(it,s)}.sorted()[sample.size/2]
    var bg:Int?=null
    if(sample.size>n*2) {
        val c=(255 shl 24) or (median(16) shl 16) or (median(8) shl 8) or median(0)
        fun diff(a:Int)=maxOf(abs(channel(a,16)-channel(c,16)),abs(channel(a,8)-channel(c,8)),abs(channel(a,0)-channel(c,0)))
        if(sample.count{diff(it)<30}*10>=sample.size*7) {
            val queue=IntArray(p.size)
            val seen=BooleanArray(p.size)
            var end=0
            fun add(j:Int) {
                if(!seen[j] && (p[j] ushr 24 < 28 || diff(p[j])<32)) {
                    queue[end++]=j
                    seen[j]=true
                }
            }
            for(i in 0 until n) {add(i); add(n*n-i-1);add(i*n);add(i*n+n-1)}
            var head=0
            while(head<end) {
                val j=queue[head++]
                if(j>=n)add(j-n)
                if(j<p.size-n)add(j+n)
                if(j%n>0)add(j-1)
                if(j%n<n-1)add(j+1)
            }
            if(end in p.size/8..p.size*97/100) {
                for(i in 0 until end)p[queue[i]]=0
                bg=c
            }
        }
    }
    var l=n; var t=n; var r=-1;var b=-1
    for(i in p.indices) if(p[i] ushr 24>48) {
        l=min(l,i%n);t=min(t,i/n);r=max(r,i%n);b=max(b,i/n)
    }
    return if(l>r) Artwork(0,0,n,n,null) else Artwork(l,t,r-l+1,b-t+1,bg)
}
