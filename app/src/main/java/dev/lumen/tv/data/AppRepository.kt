package dev.lumen.tv.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import dev.lumen.tv.model.AppEntry
import dev.lumen.tv.util.asComposeImage
import dev.lumen.tv.util.placeholderBitmap
import dev.lumen.tv.util.sampleAccent
import dev.lumen.tv.util.toSoftwareBitmap
import java.text.Collator
import java.util.Locale

class AppRepository(private val context: Context) {
    private val packageManager = context.packageManager

    private val cache = java.util.concurrent.ConcurrentHashMap<String,AppEntry>()
    private var locale = Locale.getDefault()

    @Synchronized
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
        if(locale!=Locale.getDefault()) { cache.clear(); locale=Locale.getDefault() }
        cache.keys.retainAll(chosen.keys)
        val collator = Collator.getInstance(Locale.getDefault())
        return chosen.values
            .mapNotNull { runCatching { cache.computeIfAbsent(it.activityInfo.packageName) { _ -> toEntry(it) } }.getOrNull() }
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
                cache.remove(packageName)
                onChange()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_CHANGED)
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
        // A launcher icon is preferable to a promotional TV banner.
        var tileColor:Int? = null
        val icon = runCatching {
            val drawable = info.loadIcon(packageManager)
            if (drawable == null || (Build.VERSION.SDK_INT >= 30 && packageManager.isDefaultApplicationIcon(drawable))) null
            else {
                val n=144
                val raw=drawable.toSoftwareBitmap(n,n)
                val pixels=IntArray(n*n)
                raw.getPixels(pixels,0,n,0,0,n,n)
                val cut=dev.lumen.tv.util.normalize(pixels,n)
                tileColor=cut.background
                raw.setPixels(pixels,0,n,0,0,n,n)
                android.graphics.Bitmap.createBitmap(raw,cut.left,cut.top,cut.width,cut.height)
            }
        }.getOrNull()
        val banner = if (icon != null) null else runCatching {
            (activity.loadBanner(packageManager) ?: appInfo.loadBanner(packageManager))
                ?.toSoftwareBitmap(320, 180)
        }.getOrNull()
        val art = icon ?: banner ?: placeholderBitmap(packageName, label)
        val accent = art.sampleAccent()
        art.prepareToDraw()
        val iconImage = if (banner == null) art.asComposeImage() else null
        val bannerImage = banner?.asComposeImage()
        return AppEntry(
            packageName = packageName,
            label = label,
            banner = bannerImage,
            icon = iconImage,
            accent = accent,
            tileColor = tileColor,
        )
    }
}
