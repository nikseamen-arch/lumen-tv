package dev.lumen.tv.util

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings

object SystemIntents {
    private const val NEW_TASK = Intent.FLAG_ACTIVITY_NEW_TASK

    fun settings(): Intent = Intent(Settings.ACTION_SETTINGS).addFlags(NEW_TASK)

    fun wifi(): Intent = Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(NEW_TASK)

    fun appDetails(packageName: String): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(NEW_TASK)
        }

    fun uninstall(packageName: String): Intent =
        Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).addFlags(NEW_TASK)

    fun inputs(packageManager: PackageManager): Intent {
        val candidates = listOf(
            Intent("com.android.tv.action.VIEW_INPUTS").addFlags(NEW_TASK),
            Intent().setComponent(
                ComponentName(
                    "com.android.tv.settings",
                    "com.android.tv.settings.system.InputsActivity",
                ),
            ).addFlags(NEW_TASK),
            Intent().setComponent(
                ComponentName(
                    "com.android.tv.settings",
                    "com.android.tv.settings.connectivity.InputsActivity",
                ),
            ).addFlags(NEW_TASK),
            settings(),
        )
        return candidates.firstOrNull { candidate ->
            runCatching { packageManager.resolveActivity(candidate, 0)?.activityInfo?.exported == true }.getOrDefault(false)
        } ?: settings()
    }
}
