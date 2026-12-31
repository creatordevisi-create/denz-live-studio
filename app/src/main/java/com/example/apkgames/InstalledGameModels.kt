package com.example.apkgames

data class InstalledGameApp(
    val packageName: String,
    val label: String,
    val isLikelyGame: Boolean,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isManual: Boolean = false,
    val isInstalled: Boolean = true
)

data class ApkLauncherState(
    val apps: List<InstalledGameApp> = emptyList(),
    val isLoading: Boolean = false,
    val favoritePackages: Set<String> = emptySet(),
    val hiddenPackages: Set<String> = emptySet(),
    val manualPackages: Map<String, String> = emptyMap(),
    val showNonGames: Boolean = false,
    val keepForegroundTtsEnabled: Boolean = true,
    val showShareScreenHint: Boolean = true,
    val activeExternalGameName: String? = null,
    val activeExternalPackageName: String? = null,
    val isForegroundTtsServiceActive: Boolean = false
)

sealed interface ApkLaunchResult {
    data object Success : ApkLaunchResult
    data class NotInstalled(val packageName: String) : ApkLaunchResult
    data class Failed(val reason: String) : ApkLaunchResult
}
