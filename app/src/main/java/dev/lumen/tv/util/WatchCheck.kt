package dev.lumen.tv.util

/** Одна запись «Продолжить просмотр». Названия и ссылки сюда не попадают. */
data class WatchRow(val pkg: String, val unfinished: Boolean, val duration: Long, val position: Long, val link: Boolean) {
    /** Доля просмотренного или null, если приложение не сообщило время. */
    val progress: Float? get() = if (duration > 0 && position in 1..duration) position.toFloat() / duration else null
}

data class WatchReport(
    val allowed: Boolean,
    val rows: List<WatchRow> = emptyList(),
    /** Почему не удалось прочитать, иначе null. */
    val problem: String? = null,
) {
    val apps: List<String> get() = rows.map { it.pkg }.distinct()
    val useful: Boolean get() = rows.any { it.unfinished }

    fun lines(label: (String) -> String): List<Pair<String, String>> = buildList {
        add("Разрешение" to if (allowed) "Есть" else "Нет")
        if (problem != null) {
            add("Ошибка" to problem)
            return@buildList
        }
        add("Записей других приложений" to rows.size.toString())
        if (rows.isEmpty()) return@buildList
        add("Приложения" to "${apps.size}: " + apps.take(4).joinToString(", ", transform = label) + if (apps.size > 4) "…" else "")
        add("Не досмотрено" to rows.count { it.unfinished }.toString())
        add("Сообщают время" to "${rows.filter { it.progress != null }.map { it.pkg }.distinct().size} из ${apps.size}")
        add("Можно открыть сразу" to "${rows.count { it.link }} из ${rows.size}")
    }

    fun verdict(): String = when {
        !allowed -> "Без разрешения чужие записи не видны. Если Android больше не спрашивает, включите его в разрешениях Lumen."
        problem != null -> "Прочитать данные не удалось. Запомните текст ошибки."
        useful -> "Данные есть, ряд можно делать."
        rows.isNotEmpty() -> "Записи есть, но недосмотренных среди них нет. Посмотрите что-нибудь пару минут, выйдите и проверьте снова."
        else -> "Записей нет. Посмотрите что-нибудь пару минут в двух-трёх приложениях, выйдите и проверьте снова."
    }
}
