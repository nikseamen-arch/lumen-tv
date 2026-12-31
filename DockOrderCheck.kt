import dev.lumen.tv.util.DockOrder
import dev.lumen.tv.util.brandBackground

fun main() {
    var count = 0
    for (n in 1..DockOrder.MAX) {
        val order = List(n) { it.toString() }
        for (i in order.indices) for (d in listOf(-1, 1)) {
            val next = DockOrder.move(order, order[i], d)
            check(next.indexOf(order[i]) == (i + d).coerceIn(0, n - 1))
            check(next.toSet() == order.toSet() && next.size == n)
            check(DockOrder.move(order, "absent", d) == order)
            check(order[i] == i.toString())
            count++
        }
    }
    println("Dock order: $count passed")
    val packages = listOf("com.google.android.youtube.tv", "com.google.android.youtube",
        "com.android.vending", "com.netflix.ninja", "com.netflix.mediaclient",
        "com.plexapp.android", "org.xbmc.kodi", "ru.kinopoisk", "org.videolan.vlc")
    packages.forEach { check(brandBackground(it)!! in 0..0xFFFFFF) }
    check(brandBackground("org.example.viewer") == null)
    check(brandBackground("com.netflix.ninja.clone") == null)
    println("Brand mapping: 11 passed")
}
