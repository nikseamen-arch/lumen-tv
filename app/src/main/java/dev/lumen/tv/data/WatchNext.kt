package dev.lumen.tv.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.media.tv.TvContract.WatchNextPrograms
import android.net.Uri
import android.os.CancellationSignal
import dev.lumen.tv.util.WatchReport
import dev.lumen.tv.util.WatchRow
import dev.lumen.tv.util.filmTitle

/** Чтение системного списка «Продолжить просмотр». Без сети и без записи. */
class WatchNext(private val context: Context) {
    val allowed: Boolean get() = context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun check(signal: CancellationSignal): WatchReport {
        val granted = allowed
        return try {
            WatchReport(granted, read(FULL, signal))
        } catch (_: IllegalArgumentException) {
            // Прошивка не знает одну из колонок
            runCatching { WatchReport(granted, read(SHORT, signal)) }
                .getOrElse { WatchReport(granted, problem = it.javaClass.simpleName) }
        } catch (e: Exception) {
            WatchReport(granted, problem = e.javaClass.simpleName)
        }
    }

    /** Видеоплееры, которые даже не запрашивают право писать в системный список. */
    fun silentPlayers(installed: List<String>): List<String> {
        val pm = context.packageManager
        val video = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("http://localhost/film.mkv"), "video/x-matroska")
        val players = pm.queryIntentActivities(video, 0).map { it.activityInfo.packageName }.toSet()
        return installed.filter { pkg ->
            pkg in players && runCatching {
                pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().none { it == WRITE }
            }.getOrDefault(false)
        }
    }

    private fun read(columns: Array<String>, signal: CancellationSignal): List<WatchRow> {
        // Условие и сортировку от обычного приложения система отклоняет, поэтому отбираем сами
        val cursor = context.contentResolver.query(WatchNextPrograms.CONTENT_URI, columns, null, null, null, signal)
            ?: throw NoProviderException()
        return cursor.use {
            val rows = ArrayList<WatchRow>()
            var seen = 0
            while (seen++ < LIMIT && it.moveToNext()) {
                val pkg = it.text(WatchNextPrograms.COLUMN_PACKAGE_NAME) ?: continue
                val type = it.number(WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE)
                if (pkg == context.packageName) continue
                rows += WatchRow(
                    pkg = pkg,
                    unfinished = type == WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE.toLong(),
                    next = type == WatchNextPrograms.WATCH_NEXT_TYPE_NEXT.toLong(),
                    duration = it.number(WatchNextPrograms.COLUMN_DURATION_MILLIS),
                    position = it.number(WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS),
                    uri = it.text(WatchNextPrograms.COLUMN_INTENT_URI),
                    id = it.number(WatchNextPrograms._ID),
                    title = filmTitle(listOf(it.text(WatchNextPrograms.COLUMN_TITLE), it.text(WatchNextPrograms.COLUMN_EPISODE_TITLE),
                        it.text(WatchNextPrograms.COLUMN_SHORT_DESCRIPTION)), it.text(WatchNextPrograms.COLUMN_INTENT_URI)?.let(Uri::decode)),
                    episode = it.text(WatchNextPrograms.COLUMN_EPISODE_DISPLAY_NUMBER).orEmpty().trim().take(12),
                    engaged = it.number(WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS),
                )
            }
            rows
        }
    }

    /**
     * Ссылку написало другое приложение, поэтому ей не доверяем: открывается только общедоступный экран
     * самого владельца записи, без чужих флагов и прав. null — открыть приложение обычным способом.
     */
    fun intent(row: WatchRow): Intent? {
        val uri = row.uri?.takeIf { it.isNotBlank() } ?: return null
        val parsed = runCatching { Intent.parseUri(uri, Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return null
        if (parsed.component != null && parsed.component?.packageName != row.pkg) return null
        parsed.selector = null
        parsed.clipData = null
        parsed.setPackage(row.pkg)
        parsed.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        val match = if (parsed.component == null) PackageManager.MATCH_DEFAULT_ONLY else 0
        val target = context.packageManager.queryIntentActivities(parsed, match).map { it.activityInfo }.firstOrNull {
            it.packageName == row.pkg && it.exported &&
                (it.permission == null || context.checkSelfPermission(it.permission) == PackageManager.PERMISSION_GRANTED)
        } ?: return null
        return parsed.setClassName(target.packageName, target.name)
    }

    private fun Cursor.text(name: String): String? = getColumnIndex(name).let { if (it < 0) null else getString(it) }

    private fun Cursor.number(name: String): Long =
        getColumnIndex(name).let { if (it < 0 || isNull(it)) -1L else getLong(it) }

    class NoProviderException : Exception()

    companion object {
        /**
         * VLC начинает показ из своей службы. Если его главный экран закрыт, он включает только звук,
         * поэтому сначала открываем VLC, а ссылку отдаём, когда он уже на экране.
         */
        val OPEN_FIRST = setOf("org.videolan.vlc")
        private const val WRITE = "com.android.providers.tv.permission.WRITE_EPG_DATA"
        const val PERMISSION = "android.permission.READ_TV_LISTINGS"
        private const val LIMIT = 100
        private val SHORT = arrayOf(WatchNextPrograms.COLUMN_PACKAGE_NAME, WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE)
        private val FULL = SHORT + arrayOf(WatchNextPrograms.COLUMN_DURATION_MILLIS,
            WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS, WatchNextPrograms.COLUMN_INTENT_URI,
            WatchNextPrograms._ID, WatchNextPrograms.COLUMN_TITLE, WatchNextPrograms.COLUMN_EPISODE_DISPLAY_NUMBER,
            WatchNextPrograms.COLUMN_EPISODE_TITLE, WatchNextPrograms.COLUMN_SHORT_DESCRIPTION,
            WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS)
    }
}
