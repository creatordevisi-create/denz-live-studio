package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.apkgames.ApkLauncherState
import com.example.apkgames.InstalledGameApp
import com.example.apkgames.InstalledGamesManager
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.LiveRed
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApkGameLauncherCard(
    apkState: ApkLauncherState,
    onRefresh: () -> Unit,
    onLaunchApp: (InstalledGameApp, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onRestoreHidden: () -> Unit,
    onAddManualPackage: (String, String) -> Unit,
    onToggleShowNonGames: (Boolean) -> Unit,
    onToggleKeepForegroundTts: (Boolean) -> Unit,
    onToggleShareScreenHint: (Boolean) -> Unit,
    onStopBackgroundTts: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPickerOpen by rememberSaveable { mutableStateOf(false) }
    var isManualDialogOpen by rememberSaveable { mutableStateOf(false) }

    val visibleApps = remember(apkState.apps, apkState.showNonGames) {
        InstalledGamesManager.filterVisibleApps(
            apps = apkState.apps,
            showNonGames = apkState.showNonGames
        )
    }
    val previewApps = remember(visibleApps) { visibleApps.take(4) }

    Surface(
        color = StudioCharcoal.copy(alpha = 0.94f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (apkState.isForegroundTtsServiceActive) ConnectedGreen.copy(alpha = 0.65f) else StudioOutline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("apk_launcher_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GiftGold.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsEsports,
                        contentDescription = null,
                        tint = GiftGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.apk_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.apk_section_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("apk_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.apk_cd_refresh),
                        tint = TikTokCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Active Background TTS Service Banner
            if (apkState.isForegroundTtsServiceActive) {
                Surface(
                    color = ConnectedGreen.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ConnectedGreen.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = ConnectedGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(
                                    R.string.apk_badge_active_bg,
                                    apkState.activeExternalGameName ?: "Game APK"
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ConnectedGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onStopBackgroundTts,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, LiveRed.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LiveRed),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("apk_stop_bg_tts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.apk_btn_stop_bg_tts),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            // Live Mode Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.apk_toggle_foreground_tts),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = apkState.keepForegroundTtsEnabled,
                    onCheckedChange = onToggleKeepForegroundTts,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioObsidian,
                        checkedTrackColor = ConnectedGreen
                    ),
                    modifier = Modifier.testTag("apk_foreground_tts_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.apk_toggle_share_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = apkState.showShareScreenHint,
                    onCheckedChange = onToggleShareScreenHint,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioObsidian,
                        checkedTrackColor = TikTokCyan
                    ),
                    modifier = Modifier.testTag("apk_share_hint_switch")
                )
            }

            // Filter chips + restore hidden
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = !apkState.showNonGames,
                    onClick = { onToggleShowNonGames(false) },
                    label = { Text(stringResource(R.string.apk_filter_games_only)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioObsidian,
                        labelColor = TextPrimary,
                        selectedContainerColor = GiftGold.copy(alpha = 0.22f),
                        selectedLabelColor = GiftGold,
                        selectedLeadingIconColor = GiftGold
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("apk_filter_games_chip")
                )
                FilterChip(
                    selected = apkState.showNonGames,
                    onClick = { onToggleShowNonGames(true) },
                    label = { Text(stringResource(R.string.apk_filter_show_non_games)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioObsidian,
                        labelColor = TextPrimary,
                        selectedContainerColor = TikTokCyan.copy(alpha = 0.22f),
                        selectedLabelColor = TikTokCyan,
                        selectedLeadingIconColor = TikTokCyan
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("apk_filter_all_chip")
                )
                if (apkState.hiddenPackages.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onRestoreHidden,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StudioOutline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("apk_restore_hidden_button")
                    ) {
                        Text(
                            text = stringResource(R.string.apk_btn_restore_hidden, apkState.hiddenPackages.size),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))

            // Installed apps preview list
            if (apkState.isLoading && previewApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = TikTokCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else if (previewApps.isEmpty()) {
                Text(
                    text = stringResource(R.string.apk_empty_games),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    previewApps.forEach { app ->
                        ApkGameAppRow(
                            app = app,
                            isActive = apkState.activeExternalPackageName == app.packageName &&
                                apkState.isForegroundTtsServiceActive,
                            onLaunchLive = { onLaunchApp(app, true) },
                            onToggleFavorite = { onToggleFavorite(app.packageName) },
                            onToggleHidden = { onToggleHidden(app.packageName) }
                        )
                    }
                }
            }

            // Action buttons row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { isPickerOpen = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GiftGold,
                        contentColor = StudioObsidian
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("apk_browse_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.apk_btn_browse_all, visibleApps.size),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { isManualDialogOpen = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TikTokCyan),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("apk_add_manual_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.apk_btn_add_manual),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            // Required honest disclaimer note
            Surface(
                color = StudioObsidian.copy(alpha = 0.72f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = TikTokCyan,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.apk_disclaimer_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }

    if (isPickerOpen) {
        ApkGamePickerSheet(
            apkState = apkState,
            onDismiss = { isPickerOpen = false },
            onLaunchApp = { app, liveMode ->
                isPickerOpen = false
                onLaunchApp(app, liveMode)
            },
            onToggleFavorite = onToggleFavorite,
            onToggleHidden = onToggleHidden,
            onToggleShowNonGames = onToggleShowNonGames,
            onOpenManualDialog = { isManualDialogOpen = true }
        )
    }

    if (isManualDialogOpen) {
        ManualApkPackageDialog(
            onDismiss = { isManualDialogOpen = false },
            onConfirm = { pkg, label ->
                onAddManualPackage(pkg, label)
                isManualDialogOpen = false
            }
        )
    }
}

@Composable
private fun ApkGameAppRow(
    app: InstalledGameApp,
    isActive: Boolean,
    onLaunchLive: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit
) {
    val context = LocalContext.current
    var iconBitmap by remember(app.packageName) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(app.packageName, app.isInstalled) {
        if (app.isInstalled) {
            iconBitmap = withContext(Dispatchers.IO) {
                val drawable = runCatching {
                    context.packageManager.getApplicationIcon(app.packageName)
                }.getOrNull()
                drawable?.toSafeBitmap()
            }
        }
    }

    Surface(
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (isActive) ConnectedGreen.copy(alpha = 0.7f) else StudioOutline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onLaunchLive() }
            .testTag("apk_item_${app.packageName}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioObsidian),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = iconBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = app.label,
                            modifier = Modifier.size(36.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = GiftGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!app.isInstalled) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = LiveRed.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = stringResource(R.string.apk_badge_not_installed),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LiveRed,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else if (app.isManual) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ConnectingAmber.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = stringResource(R.string.apk_badge_manual),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ConnectingAmber,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (app.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = stringResource(R.string.apk_cd_favorite),
                        tint = if (app.isFavorite) GiftGold else TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(onClick = onToggleHidden) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = stringResource(R.string.apk_cd_hide),
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Button(
                onClick = onLaunchLive,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isActive) ConnectedGreen else TikTokCyan,
                    contentColor = StudioObsidian
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = if (isActive) Icons.AutoMirrored.Rounded.OpenInNew else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.apk_btn_launch_live),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApkGamePickerSheet(
    apkState: ApkLauncherState,
    onDismiss: () -> Unit,
    onLaunchApp: (InstalledGameApp, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onToggleShowNonGames: (Boolean) -> Unit,
    onOpenManualDialog: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filtered = remember(apkState.apps, apkState.showNonGames, searchQuery) {
        InstalledGamesManager.filterVisibleApps(
            apps = apkState.apps,
            showNonGames = apkState.showNonGames,
            query = searchQuery
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioCharcoal,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.apk_picker_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_settings),
                        tint = TextSecondary
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.apk_search_placeholder)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = TikTokCyan
                    )
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TikTokCyan,
                    unfocusedBorderColor = StudioOutline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apk_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !apkState.showNonGames,
                    onClick = { onToggleShowNonGames(false) },
                    label = { Text(stringResource(R.string.apk_filter_games_only)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = apkState.showNonGames,
                    onClick = { onToggleShowNonGames(true) },
                    label = { Text(stringResource(R.string.apk_filter_show_non_games)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onOpenManualDialog) {
                    Text(
                        text = "+ Manual",
                        color = TikTokCyan
                    )
                }
            }

            if (filtered.isEmpty()) {
                Text(
                    text = stringResource(R.string.apk_empty_games),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        ApkGameAppRow(
                            app = app,
                            isActive = apkState.activeExternalPackageName == app.packageName &&
                                apkState.isForegroundTtsServiceActive,
                            onLaunchLive = { onLaunchApp(app, true) },
                            onToggleFavorite = { onToggleFavorite(app.packageName) },
                            onToggleHidden = { onToggleHidden(app.packageName) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualApkPackageDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var packageName by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioCharcoal,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text(stringResource(R.string.apk_manual_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = { Text(stringResource(R.string.apk_manual_package_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apk_manual_package_input")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text(stringResource(R.string.apk_manual_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apk_manual_name_input")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.webgame_btn_cancel), color = TextSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(packageName, displayName) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TikTokCyan,
                    contentColor = StudioObsidian
                ),
                modifier = Modifier.testTag("apk_manual_save_button")
            ) {
                Text(stringResource(R.string.webgame_btn_save))
            }
        }
    )
}

private fun Drawable.toSafeBitmap(targetSizePx: Int = 96): Bitmap? {
    if (this is BitmapDrawable && bitmap != null && !bitmap.isRecycled) {
        return bitmap
    }
    return runCatching {
        val width = if (intrinsicWidth > 0) intrinsicWidth.coerceAtMost(targetSizePx) else targetSizePx
        val height = if (intrinsicHeight > 0) intrinsicHeight.coerceAtMost(targetSizePx) else targetSizePx
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        bmp
    }.getOrNull()
}
