package com.example.apkgames

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import java.util.Locale

class InstalledGamesManager(private val context: Context) {

    fun queryLaunchableApps(
        favoritePackages: Set<String>,
        hiddenPackages: Set<String>,
        manualPackages: Map<String, String>
    ): List<InstalledGameApp> {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
        }.getOrDefault(emptyList())

        val appsByPackage = LinkedHashMap<String, InstalledGameApp>()

        for (info in resolved) {
            val activityInfo = info.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (pkg == selfPkg || appsByPackage.containsKey(pkg)) continue

            val appInfo = activityInfo.applicationInfo
            val label = runCatching { info.loadLabel(pm).toString() }
                .getOrDefault(pkg)
                .ifBlank { pkg }
            val likelyGame = isLikelyGameApp(appInfo, pkg, label)
            val isManual = manualPackages.containsKey(pkg)

            appsByPackage[pkg] = InstalledGameApp(
                packageName = pkg,
                label = label,
                isLikelyGame = likelyGame || isManual,
                isFavorite = pkg in favoritePackages,
                isHidden = pkg in hiddenPackages,
                isManual = isManual,
                isInstalled = true
            )
        }

        // Preserve manually added packages even if not returned by query (shows clear Not Installed status on launch)
        for ((pkg, customLabel) in manualPackages) {
            if (pkg == selfPkg || appsByPackage.containsKey(pkg)) continue
            val fallbackLabel = customLabel.ifBlank { pkg.substringAfterLast('.').ifBlank { pkg } }
            appsByPackage[pkg] = InstalledGameApp(
                packageName = pkg,
                label = fallbackLabel,
                isLikelyGame = true,
                isFavorite = pkg in favoritePackages,
                isHidden = pkg in hiddenPackages,
                isManual = true,
                isInstalled = isPackageInstalled(pm, pkg)
            )
        }

        return sortInstalledApps(appsByPackage.values.toList())
    }

    fun loadAppIcon(packageName: String): Drawable? = runCatching {
        context.packageManager.getApplicationIcon(packageName)
    }.getOrNull()

    fun launchApp(packageName: String): ApkLaunchResult {
        val cleanPkg = packageName.trim()
        if (!isValidPackageName(cleanPkg)) {
            return ApkLaunchResult.Failed("Nama paket tidak valid: $packageName")
        }
        val pm = context.packageManager
        val launchIntent = runCatching {
            pm.getLaunchIntentForPackage(cleanPkg)
        }.getOrNull() ?: return ApkLaunchResult.NotInstalled(cleanPkg)

        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        )
        return try {
            context.startActivity(launchIntent)
            ApkLaunchResult.Success
        } catch (_: ActivityNotFoundException) {
            ApkLaunchResult.NotInstalled(cleanPkg)
        } catch (e: SecurityException) {
            ApkLaunchResult.Failed("Tidak ada izin membuka aplikasi (${e.message ?: "SecurityException"})")
        } catch (e: Exception) {
            ApkLaunchResult.Failed(e.message ?: "Gagal membuka aplikasi")
        }
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
            }
            true
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun isLikelyGameApp(
        appInfo: ApplicationInfo?,
        packageName: String,
        label: String
    ): Boolean {
        if (appInfo != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                appInfo.category == ApplicationInfo.CATEGORY_GAME
            ) {
                return true
            }
            if ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
                return true
            }
        }
        return looksLikeGameByName(packageName, label)
    }

    companion object {
        private val PACKAGE_NAME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
        private val GAME_KEYWORDS = listOf(
            "game", "roblox", "minecraft", "pubg", "freefire", "dts.freefire",
            "mobile.legends", "mlbb", "genshin", "simulator", "bussid", "pjl",
            "kereta", "train", "racing", "clash", "supercell", "mojang", "gameloft",
            "stumble", "brawl", "codm", "callofduty", "amongus", "subway", "chess",
            "mahjong", "domino", "slot", "arcade", "efootball", "fc.mobile", "fifa",
            "honkai", "valorant", "pointblank", "ludo", "tug", "balap", "drift"
        )

        fun isValidPackageName(raw: String): Boolean = PACKAGE_NAME_REGEX.matches(raw.trim())

        fun looksLikeGameByName(packageName: String, label: String): Boolean {
            val haystack = "${packageName.lowercase(Locale.ROOT)} ${label.lowercase(Locale.ROOT)}"
            return GAME_KEYWORDS.any { keyword -> haystack.contains(keyword) }
        }

        fun sortInstalledApps(apps: List<InstalledGameApp>): List<InstalledGameApp> =
            apps.sortedWith(
                compareByDescending<InstalledGameApp> { it.isFavorite }
                    .thenByDescending { it.isManual }
                    .thenByDescending { it.isLikelyGame }
                    .thenByDescending { it.isInstalled }
                    .thenBy { it.label.lowercase(Locale.ROOT) }
            )

        fun filterVisibleApps(
            apps: List<InstalledGameApp>,
            showNonGames: Boolean,
            query: String = ""
        ): List<InstalledGameApp> {
            val cleanQuery = query.trim().lowercase(Locale.ROOT)
            return sortInstalledApps(
                apps.filter { app ->
                    if (app.isHidden) return@filter false
                    val passesCategory = showNonGames || app.isLikelyGame || app.isFavorite || app.isManual
                    if (!passesCategory) return@filter false
                    if (cleanQuery.isBlank()) return@filter true
                    app.label.lowercase(Locale.ROOT).contains(cleanQuery) ||
                        app.packageName.lowercase(Locale.ROOT).contains(cleanQuery)
                }
            )
        }
    }
}
