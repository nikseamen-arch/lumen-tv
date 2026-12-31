package dev.lumen.tv.util

object DockOrder {
    const val MAX = 12

    fun move(order: List<String>, packageName: String, delta: Int): List<String> {
        val index = order.indexOf(packageName)
        if (index < 0) return order
        val target = index + delta
        if (target !in order.indices) return order
        val next = order.toMutableList()
        val swapped = next[index]
        next[index] = next[target]
        next[target] = swapped
        return next
    }
}
