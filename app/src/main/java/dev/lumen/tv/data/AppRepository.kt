package dev.lumen.tv.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import androidx.compose.ui.graphics.Color
import dev.lumen.tv.model.AppEntry
import dev.lumen.tv.util.asComposeImage
import dev.lumen.tv.util.paletteFor
import dev.lumen.tv.util.placeholderBitmap
import dev.lumen.tv.util.sampleAccent
import dev.lumen.tv.util.toSoftwareBitmap
import java.text.Collator
import java.util.Locale

class AppRepository(private val context: Context) {
    private val packageManager = context.packageManager

    fun loadApps(): List<AppEntry> {
        val chosen = LinkedHashMap<String, ResolveInfo>()
        query(Intent.CATEGORY_LEANBACK_LAUNCHER).forEach { info ->
            val packageName = info.activityInfo?.packageName ?: return@forEach
            if (packageName != context.packageName) chosen[packageName] = info
        }
        query(Intent.CATEGORY_LAUNCHER).forEach { info ->
            val packageName = info.activityInfo?.packageName ?: return@forEach
            if (packageName != context.packageName && packageName !in chosen) {
                chosen[packageName] = info
            }
        }
        val collator = Collator.getInstance(Locale.getDefault())
        return chosen.values
            .mapNotNull { runCatching { toEntry(it) }.getOrNull() }
            .sortedWith { left, right -> collator.compare(left.label, right.label) }
    }

    fun launchIntent(packageName: String): Intent? {
        val leanback = packageManager.getLeanbackLaunchIntentForPackage(packageName)
        if (leanback != null) return leanback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return packageManager.getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun listen(onChange: () -> Unit): () -> Unit {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_PACKAGE_REMOVED &&
                    intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                ) {
                    return
                }
                val packageName = intent?.data?.schemeSpecificPart
                if (packageName == null || packageName == context.packageName) return
                onChange()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
        return {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    private fun query(category: String): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
    }

    private fun toEntry(info: ResolveInfo): AppEntry {
        val activity = info.activityInfo
        val appInfo = activity.applicationInfo
        val packageName = activity.packageName
        val label = info.loadLabel(packageManager)?.toString()?.ifBlank { packageName } ?: packageName
        val banner = runCatching {
            (appInfo.loadBanner(packageManager) ?: activity.loadBanner(packageManager))
                ?.toSoftwareBitmap(480, 270)
        }.getOrNull()
        val icon = runCatching {
            info.loadIcon(packageManager)?.toSoftwareBitmap(192, 192)
        }.getOrNull()
        val accentBitmap = banner ?: icon
        val accent = accentBitmap?.sampleAccent() ?: Color(paletteFor(packageName).first)
        val iconImage = icon?.asComposeImage()
        val bannerImage = banner?.asComposeImage()
            ?: if (iconImage == null) placeholderBitmap(packageName, label).asComposeImage() else null
        return AppEntry(
            packageName = packageName,
            label = label,
            banner = bannerImage,
            icon = iconImage,
            accent = accent,
        )
    }
}
