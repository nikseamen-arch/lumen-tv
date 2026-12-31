package dev.lumen.tv

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

/** Сохраняет текст падения и показывает его при следующем запуске вместо чёрного экрана. */
object CrashScreen {
    private fun file(context: Context) = File(context.filesDir, "crash.txt")
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val version = app.packageManager.getPackageInfo(app.packageName, 0).versionName
                file(app).writeText(
                    "Lumen $version, ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n\n" +
                        Log.getStackTraceString(error).take(6000),
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** true, если вместо обычного экрана показан отчёт. */
    fun showIfCrashed(activity: Activity): Boolean {
        val report = runCatching { file(activity).takeIf { it.exists() }?.readText() }.getOrNull()
            ?: return false
        // Отчёт от прошлой версии после обновления не показываем.
        val version = activity.packageManager.getPackageInfo(activity.packageName, 0).versionName
        if (!report.startsWith("Lumen $version,")) {
            file(activity).delete()
            return false
        }
        val retry = Button(activity).apply {
            text = "Запустить снова"
            setOnClickListener {
                file(activity).delete()
                activity.recreate()
            }
        }
        // Выход из тупика, если Lumen назначен домашним экраном.
        val settings = Button(activity).apply {
            text = "Настройки телевизора"
            setOnClickListener {
                runCatching { activity.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }
        }
        val column = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 32)
            addView(retry)
            addView(settings)
            addView(TextView(activity).apply { text = report; textSize = 14f })
        }
        activity.setContentView(ScrollView(activity).apply { addView(column) })
        retry.requestFocus()
        return true
    }
}
