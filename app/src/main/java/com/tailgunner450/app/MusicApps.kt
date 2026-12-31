package com.tailgunner450.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/** One launchable app the Quick Launch picker can offer. */
data class LaunchableApp(
    val packageName: String,
    val label: String
)

/**
 * Helpers for the liquid-glass Quick Launch row and its any-app picker. Spotify is the default;
 * any installed launcher app can be chosen instead. Never retains a Context.
 */
object QuickLaunchApps {
    const val DEFAULT_PACKAGE = "com.spotify.music"
    const val DEFAULT_LABEL = "Spotify"

    private val PACKAGE_PATTERN = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")

    fun validPackage(packageName: String): Boolean =
        packageName.isNotBlank() && packageName.length <= 255 && PACKAGE_PATTERN.matches(packageName)

    /**
     * Own-profile launcher activity for [packageName]. `resolveActivity` can collapse a work-profile
     * duplicate into the cross-profile chooser, so query the launcher activities and keep only the
     * concrete activity that belongs to this package in the current user.
     */
    private fun resolveActivityInfo(context: Context, packageName: String): ActivityInfo? {
        if (!validPackage(packageName)) return null
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setPackage(packageName)
        val fromQuery = runCatching {
            pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrDefault(emptyList())
        fromQuery.firstOrNull { it.activityInfo?.packageName == packageName }
            ?.activityInfo
            ?.let { return it }
        return runCatching {
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo
                ?.takeIf { it.packageName == packageName }
        }.getOrNull()
    }

    /** Flattened launcher component (`pkg/activity`) for the helper's explicit `am start -n`. */
    fun componentFor(context: Context, packageName: String): String? {
        val activity = resolveActivityInfo(context, packageName) ?: return null
        return ComponentName(activity.packageName, activity.name).flattenToString()
    }

    /**
     * Explicit launcher intent for [packageName]: a plain component start with no ACTION_MAIN /
     * CATEGORY_LAUNCHER, using the launcher activity resolved in this profile. Quick launch still
     * prefers the Shizuku helper (`am start -n`) over this intent: on phones with a Dual Apps or
     * work-profile copy of the app, Android's cross-profile resolver can show the Personal/Work
     * chooser even for an explicit start. This intent is the direct fallback and the source of
     * the resolved component and label.
     */
    fun intentFor(context: Context, packageName: String): Intent? {
        if (!validPackage(packageName)) return null
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        val activity = resolveActivityInfo(context, packageName)
        if (activity != null) {
            return Intent()
                .setComponent(ComponentName(activity.packageName, activity.name))
                .addFlags(flags)
        }
        return runCatching { context.packageManager.getLaunchIntentForPackage(packageName) }
            .getOrNull()
            ?.let { launch ->
                val component = launch.component
                if (component != null) Intent().setComponent(component).addFlags(flags)
                else launch.addFlags(flags)
            }
    }

    fun isInstalled(context: Context, packageName: String): Boolean =
        intentFor(context, packageName) != null

    /**
     * Resolved entry for [packageName], falling back to [fallbackLabel] when the package is
     * currently unavailable so the row can still show what was chosen and prompt to Change it.
     */
    fun resolve(context: Context, packageName: String, fallbackLabel: String): LaunchableApp? {
        val intent = intentFor(context, packageName) ?: return null
        val pm = context.packageManager
        val label = runCatching {
            val ri = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ri?.loadLabel(pm)?.toString()?.trim()
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: runCatching {
                val info = pm.getApplicationInfo(packageName, 0)
                pm.getApplicationLabel(info).toString().trim()
            }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: fallbackLabel
        return LaunchableApp(packageName, label)
    }

    /** Opens [packageName] from foreground UI; false when missing or refused. */
    fun open(context: Context, packageName: String): Boolean {
        val intent = intentFor(context, packageName) ?: return false
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /**
     * Every launchable app on the phone, alphabetically by label, excluding TailGunner.
     * Uses the MAIN/LAUNCHER query declared in the manifest so no broad storage/package
     * permission is needed. One entry per package.
     */
    fun launchables(context: Context): List<LaunchableApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching { pm.queryIntentActivities(intent, 0) }.getOrDefault(emptyList())
        val seen = HashSet<String>()
        val out = ArrayList<LaunchableApp>(resolved.size)
        for (ri in resolved) {
            val activity = ri.activityInfo ?: continue
            val pkg = activity.packageName ?: continue
            if (pkg == context.packageName) continue
            if (!validPackage(pkg)) continue
            if (!seen.add(pkg)) continue
            val label = runCatching { ri.loadLabel(pm).toString().trim() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() } ?: pkg
            out.add(LaunchableApp(pkg, label))
        }
        return out.sortedWith(compareBy<LaunchableApp> { it.label.lowercase() }.thenBy { it.packageName })
    }

    /** Launcher icon for [packageName] as a Compose bitmap, or null when unavailable. */
    fun icon(context: Context, packageName: String): ImageBitmap? {
        if (!validPackage(packageName)) return null
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawable.toBitmap(96, 96, Bitmap.Config.ARGB_8888).asImageBitmap()
        }.getOrNull()
    }
}
