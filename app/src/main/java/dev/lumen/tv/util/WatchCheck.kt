package dev.lumen.tv.util

/** Одна запись «Продолжить просмотр». Живёт только в памяти: в журнал и файлы названия и ссылки не пишутся. */
data class WatchRow(
    val pkg: String,
    val unfinished: Boolean,
    val duration: Long,
    val position: Long,
    val uri: String?,
    val id: Long = 0,
    val title: String = "",
    val episode: String = "",
    val engaged: Long = 0,
    /** Следующая серия: прежняя досмотрена. */
    val next: Boolean = false,
) {
    val link: Boolean get() = !uri.isNullOrBlank()

    /** Убранная карточка вернётся, если этот фильм снова смотрели. */
    val key: String get() = "$pkg|$id|$engaged"

    /** Сколько минут осталось, с округлением вверх. 0 — неизвестно. */
    val minutesLeft: Int get() = if (progress == null) 0 else ((duration - position + 59_999) / 60_000).toInt().coerceAtLeast(1)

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

private val FILM = Regex("([^/\\\\=&;?#]+)\\.(mkv|mp4|m4v|avi|ts|m2ts|mov|webm|iso|wmv|mpg)", RegexOption.IGNORE_CASE)

/** Название для карточки: первое непустое, иначе имя файла из ссылки. Пусто — на карточке будет имя приложения. */
fun filmTitle(names: List<String?>, link: String?): String {
    val name = names.firstOrNull { !it.isNullOrBlank() } ?: link?.let { FILM.findAll(it).lastOrNull()?.value }.orEmpty()
    return (FILM.matchEntire(name.trim())?.groupValues?.get(1) ?: name).replace('_', ' ').trim().take(120)
}

/** Что показать в ряду: недосмотренное и следующие серии, свежие первыми. */
fun watchRow(rows: List<WatchRow>, count: Int, installed: Set<String>, off: Set<String>, gone: Set<String>): List<WatchRow> =
    rows.filter { (it.unfinished || it.next) && it.pkg in installed && it.pkg !in off && it.key !in gone }
        .distinctBy { it.pkg to it.id }
        .sortedWith(compareByDescending<WatchRow> { it.engaged }.thenBy { it.id })
        .take(count)
