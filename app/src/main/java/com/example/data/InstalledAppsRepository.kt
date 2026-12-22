package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class InstalledAppsRepository(private val context: Context) {

    suspend fun loadLaunchableApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val myPkg = context.packageName
        val seen = HashSet<String>()
        val result = ArrayList<InstalledAppInfo>(resolveInfos.size)

        for (ri in resolveInfos) {
            val activityInfo = ri.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (pkg == myPkg || !seen.add(pkg)) continue

            val appInfo = activityInfo.applicationInfo
            val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(pkg)
            val icon = runCatching { ri.loadIcon(pm) }.getOrNull()
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

            // Inspect public resizeability hints (no hidden API calls)
            val isResizeable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                appInfo.targetSdkVersion >= Build.VERSION_CODES.N
            } else {
                false
            }

            result.add(
                InstalledAppInfo(
                    packageName = pkg,
                    label = label.trim().ifEmpty { pkg },
                    isSystemApp = isSystem,
                    isResizeable = isResizeable,
                    targetSdkVersion = appInfo.targetSdkVersion,
                    icon = icon
                )
            )
        }

        result.sortWith(
            compareBy<InstalledAppInfo> { it.isSystemApp }
                .thenBy { it.label.lowercase() }
        )
        result
    }

    fun getAppInfoQuick(packageName: String): InstalledAppInfo? {
        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(packageName) ?: return null
        val ri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(launchIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(launchIntent, 0)
        } ?: return null

        val appInfo = ri.activityInfo.applicationInfo
        return InstalledAppInfo(
            packageName = packageName,
            label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(packageName),
            isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            isResizeable = appInfo.targetSdkVersion >= Build.VERSION_CODES.N,
            targetSdkVersion = appInfo.targetSdkVersion,
            icon = runCatching { ri.loadIcon(pm) }.getOrNull()
        )
    }
}
