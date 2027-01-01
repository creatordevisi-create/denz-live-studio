package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.audio.NeuralTtsStatus
import com.example.model.LiveSettingField
import com.example.model.LiveStudioUiState
import com.example.model.WebSocketStatus
import com.example.ui.theme.ConnectedGreen
import com.example.ui.theme.GiftGold
import com.example.ui.theme.LiveRed
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan
import kotlin.math.roundToInt

private val HomeBgDark = Color(0xFF0E1117)
private val HomeCardBg = Color(0xFF181C26)
private val HomeCardBorder = Color(0xFF2A303E)
private val HomeTextPrimary = Color(0xFFFFFFFF)
private val HomeTextSecondary = Color(0xFF9CA3AF)
private val HomeHostPillBg = Color(0xFF1A1E29)
private val HomeHostGoldBorder = Color(0xFFD9A441)
private val HomeHostGoldText = Color(0xFFF5C451)
private val HomeWsCardBgTop = Color(0xFF19202D)
private val HomeWsCardBgBottom = Color(0xFF151923)
private val HomeWsCardBorder = Color(0xFF283344)
private val HomeBottomBarBg = Color(0xFF11151E)
private val HomeBottomDivider = Color(0xFF222736)
private val HomeActiveBlue = Color(0xFF3B82F6)

@Composable
fun DenzHomeDashboard(
    uiState: LiveStudioUiState,
    onOpenLiveCamera: () -> Unit,
    onOpenWebGame: () -> Unit,
    onOpenOverlayGiftSheet: () -> Unit,
    onOpenAudioMixerSheet: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    onConnectWebSocket: (String, String) -> Unit,
    onDisconnectWebSocket: () -> Unit,
    onLiveSettingFieldChanged: (LiveSettingField, String) -> Unit,
    onSimulateComment: () -> Unit,
    onSimulateGift: () -> Unit,
    onSimulateLike: () -> Unit,
    onSimulateJoin: () -> Unit,
    onRefreshApkGames: () -> Unit = {},
    onLaunchApkGame: (com.example.apkgames.InstalledGameApp, Boolean) -> Unit = { _, _ -> },
    onToggleApkFavorite: (String) -> Unit = {},
    onToggleApkHidden: (String) -> Unit = {},
    onRestoreApkHidden: () -> Unit = {},
    onAddManualApkPackage: (String, String) -> Unit = { _, _ -> },
    onToggleApkShowNonGames: (Boolean) -> Unit = {},
    onToggleApkKeepForegroundTts: (Boolean) -> Unit = {},
    onToggleApkShareScreenHint: (Boolean) -> Unit = {},
    onStopBackgroundTts: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showWsDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(HomeBgDark)
            .testTag("home_dashboard_screen")
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Header Atas: Logo DENZ LIVE STUDIO (Kiri) & Pill Profil Host (Kanan)
            HomeTopHeaderBar(
                username = uiState.config.tiktokUsername,
                hostAvatarUrl = uiState.hostAvatarUrl
            )

            // 2. Kartu KONEKSI TIKTOK LIVE (Global)
            HomeTikTokConnectionCard(
                uiState = uiState,
                onManageConnection = { showWsDialog = true }
            )

            // 3. Kartu Utama MODE LIVE KAMERA
            HomeLiveCameraCard(
                isBroadcastActive = uiState.config.isLive,
                onOpenLiveCamera = onOpenLiveCamera
            )

            // 4. Bagian LIVE GAME WEB
            HomeSectionHeader(
                icon = Icons.Rounded.Language,
                iconTint = TikTokCyan,
                title = stringResource(R.string.home_section_web_game)
            )

            HomeWebGameCard(
                activeTitle = uiState.webGame.activeTitle,
                hasActiveUrl = !uiState.webGame.activeUrl.isNullOrBlank() || uiState.webGame.isBridgeTesterActive,
                savedCount = uiState.webGame.savedGames.size,
                onOpenWebGame = onOpenWebGame,
                modifier = Modifier.fillMaxWidth()
            )

            // 4b. Kartu Peluncur Aplikasi Game (APK terpasang)
            ApkGameLauncherCard(
                apkState = uiState.apkLauncher,
                onRefresh = onRefreshApkGames,
                onLaunchApp = onLaunchApkGame,
                onToggleFavorite = onToggleApkFavorite,
                onToggleHidden = onToggleApkHidden,
                onRestoreHidden = onRestoreApkHidden,
                onAddManualPackage = onAddManualApkPackage,
                onToggleShowNonGames = onToggleApkShowNonGames,
                onToggleKeepForegroundTts = onToggleApkKeepForegroundTts,
                onToggleShareScreenHint = onToggleApkShareScreenHint,
                onStopBackgroundTts = onStopBackgroundTts,
                modifier = Modifier.fillMaxWidth()
            )

            // 5. Bagian FITUR STUDIO & AUDIO
            HomeSectionHeader(
                icon = Icons.Rounded.MusicNote,
                iconTint = Color(0xFF818CF8),
                title = stringResource(R.string.home_section_studio_audio)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HomeOverlayGiftFeatureCard(
                    onClick = onOpenOverlayGiftSheet,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                HomeAudioFeatureCard(
                    onClick = onOpenAudioMixerSheet,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            // 6. Bagian ALAT TES & SIMULASI
            HomeSimulationToolsCard(
                onSimulateComment = onSimulateComment,
                onSimulateGift = onSimulateGift,
                onSimulateLike = onSimulateLike,
                onSimulateJoin = onSimulateJoin
            )
        }

        // 7. Bottom Navigation Bar (Fixed di bawah)
        HomeBottomNavigationBar(
            onOpenStudio = onOpenLiveCamera,
            onOpenAudio = onOpenAudioMixerSheet,
            onOpenSettings = onOpenSettingsSheet
        )
    }

    if (showWsDialog) {
        HomeTikTokConnectionDialog(
            uiState = uiState,
            onDismiss = { showWsDialog = false },
            onFieldChanged = onLiveSettingFieldChanged,
            onConnect = { wsUrl, username ->
                onConnectWebSocket(wsUrl, username)
                showWsDialog = false
            },
            onDisconnect = onDisconnectWebSocket,
            onOpenFullSettings = {
                showWsDialog = false
                onOpenSettingsSheet()
            }
        )
    }
}

@Composable
private fun HomeTopHeaderBar(
    username: String,
    hostAvatarUrl: String
) {
    val cleanHost = username.trim().removePrefix("@").ifBlank { "deni.ginanjar" }
    val context = LocalContext.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Ikon kotak logo 44.dp gradasi ungu-biru-pink dengan ikon kamera/LIVE
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF4F46E5),
                                Color(0xFF7C3AED),
                                Color(0xFFEC4899)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(12.dp)
                    )
            ) {
                Canvas(modifier = Modifier.size(28.dp)) {
                    val w = size.width
                    val h = size.height
                    // Badan kamera rounded putih outline + lensa samping segitiga
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(w * 0.06f, h * 0.22f),
                        size = Size(w * 0.64f, h * 0.56f),
                        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                        style = Stroke(width = 2.4f)
                    )
                    val cone = Path().apply {
                        moveTo(w * 0.72f, h * 0.40f)
                        lineTo(w * 0.94f, h * 0.27f)
                        lineTo(w * 0.94f, h * 0.73f)
                        lineTo(w * 0.72f, h * 0.60f)
                        close()
                    }
                    drawPath(
                        path = cone,
                        color = Color.White,
                        style = Stroke(width = 2.2f, join = StrokeJoin.Round)
                    )
                }
                Text(
                    text = "LIVE",
                    fontSize = 6.5.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    letterSpacing = 0.3.sp,
                    modifier = Modifier.offset(x = (-3).dp)
                )
            }

            Column {
                Text(
                    text = stringResource(R.string.home_brand_line1),
                    fontSize = 16.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = HomeTextPrimary,
                    letterSpacing = 0.4.sp
                )
                Text(
                    text = stringResource(R.string.home_brand_line2),
                    fontSize = 16.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = HomeTextPrimary,
                    letterSpacing = 0.4.sp
                )
            }
        }

        // Pill Badge Profil Host (Emas)
        Surface(
            shape = RoundedCornerShape(50),
            color = HomeHostPillBg,
            border = BorderStroke(1.dp, HomeHostGoldBorder.copy(alpha = 0.85f)),
            modifier = Modifier
                .widthIn(max = 178.dp)
                .testTag("home_host_profile_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 5.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
            ) {
                Box(modifier = Modifier.size(32.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color(0xFF2B3245))
                            .border(1.2.dp, HomeHostGoldBorder, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = HomeHostGoldText,
                            modifier = Modifier.size(18.dp)
                        )
                        if (hostAvatarUrl.isNotBlank()) {
                            val req = remember(hostAvatarUrl, context) {
                                buildAvatarImageRequest(
                                    context = context,
                                    avatarUrl = hostAvatarUrl,
                                    sizePx = 96,
                                    crossfade = true
                                )
                            }
                            AsyncImage(
                                model = req,
                                contentDescription = stringResource(R.string.cd_user_avatar),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }
                    }

                    // Mahkota emas kecil di sudut kanan bawah avatar Host
                    Canvas(
                        modifier = Modifier
                            .size(12.dp)
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 1.dp)
                    ) {
                        val cw = size.width
                        val ch = size.height
                        val crown = Path().apply {
                            moveTo(cw * 0.1f, ch * 0.9f)
                            lineTo(cw * 0.05f, ch * 0.25f)
                            lineTo(cw * 0.33f, ch * 0.56f)
                            lineTo(cw * 0.50f, ch * 0.10f)
                            lineTo(cw * 0.67f, ch * 0.56f)
                            lineTo(cw * 0.95f, ch * 0.25f)
                            lineTo(cw * 0.9f, ch * 0.9f)
                            close()
                        }
                        drawPath(path = crown, color = Color(0xFFFACC15))
                        drawPath(
                            path = crown,
                            color = Color(0xFF1F1600),
                            style = Stroke(width = 1.1f, join = StrokeJoin.Round)
                        )
                    }
                }

                Column {
                    Text(
                        text = stringResource(R.string.home_host_label),
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        color = HomeTextSecondary
                    )
                    Text(
                        text = "@$cleanHost",
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = HomeHostGoldText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeTikTokConnectionCard(
    uiState: LiveStudioUiState,
    onManageConnection: () -> Unit
) {
    val cleanUsername = uiState.wsConnectedUsername
        .trim()
        .removePrefix("@")
        .ifBlank { uiState.config.tiktokUsername.trim().removePrefix("@").ifBlank { "deni.ginanjar" } }

    val isConnected = uiState.wsStatus == WebSocketStatus.CONNECTED
    val isReconnecting = uiState.wsStatus == WebSocketStatus.RECONNECTING
    val isConnecting = uiState.wsStatus == WebSocketStatus.CONNECTING || isReconnecting

    val pillBg = when {
        isConnected -> Color(0xFF103224)
        isConnecting -> Color(0xFF2D220D)
        else -> Color(0xFF35141A)
    }
    val pillBorder = when {
        isConnected -> Color(0xFF22C55E)
        isConnecting -> Color(0xFFF59E0B)
        else -> Color(0xFFEF4444)
    }
    val pillTextColor = when {
        isConnected -> Color(0xFF4ADE80)
        isConnecting -> Color(0xFFFBBF24)
        else -> Color(0xFFF87171)
    }
    val statusText = when {
        isConnected -> stringResource(R.string.home_ws_status_connected)
        isReconnecting -> stringResource(R.string.home_ws_status_reconnecting)
        isConnecting -> stringResource(R.string.home_ws_status_connecting)
        else -> stringResource(R.string.home_ws_status_disconnected)
    }

    val wsUrl = uiState.config.wsUrl.trim()
    val bridgeLabel = when {
        wsUrl.contains("railway", ignoreCase = true) && isConnected ->
            stringResource(R.string.home_ws_bridge_railway)
        wsUrl.contains("railway", ignoreCase = true) ->
            stringResource(R.string.home_ws_bridge_ready)
        else -> stringResource(R.string.home_ws_bridge_custom)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(HomeWsCardBgTop, HomeWsCardBgBottom)
                )
            )
            .border(1.dp, HomeWsCardBorder, RoundedCornerShape(18.dp))
            .padding(16.dp)
            .testTag("home_tiktok_connection_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Baris atas: Ikon TikTok + KONEKSI TIKTOK LIVE
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Canvas(modifier = Modifier.size(19.dp)) {
                    val w = size.width
                    val h = size.height
                    // Efek layer TikTok cyan + pink + putih not musik
                    drawCircle(
                        color = Color(0xFF25F4EE),
                        radius = w * 0.22f,
                        center = Offset(w * 0.34f, h * 0.72f)
                    )
                    drawCircle(
                        color = Color(0xFFFE2C55),
                        radius = w * 0.22f,
                        center = Offset(w * 0.43f, h * 0.75f)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.20f,
                        center = Offset(w * 0.38f, h * 0.73f)
                    )
                    drawLine(
                        color = Color(0xFF25F4EE),
                        start = Offset(w * 0.50f, h * 0.72f),
                        end = Offset(w * 0.50f, h * 0.16f),
                        strokeWidth = w * 0.14f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(w * 0.53f, h * 0.72f),
                        end = Offset(w * 0.53f, h * 0.16f),
                        strokeWidth = w * 0.13f,
                        cap = StrokeCap.Round
                    )
                    drawArc(
                        color = Color(0xFFFE2C55),
                        startAngle = 180f,
                        sweepAngle = -90f,
                        useCenter = false,
                        topLeft = Offset(w * 0.53f, h * 0.04f),
                        size = Size(w * 0.44f, h * 0.34f),
                        style = Stroke(width = w * 0.13f, cap = StrokeCap.Round)
                    )
                }

                Text(
                    text = stringResource(R.string.home_ws_card_title),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = HomeTextPrimary,
                    letterSpacing = 0.4.sp
                )
            }

            // Baris tengah: Pill Status + Penonton real-time
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = pillBg,
                    border = BorderStroke(1.dp, pillBorder)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(pillTextColor)
                        )
                        Text(
                            text = statusText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = pillTextColor
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = Color(0xFFD1D5DB),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.home_ws_viewers_count, uiState.viewerCount),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HomeTextPrimary
                    )
                }
            }

            // Baris bawah: Live Room + Server Bridge + Tombol Atur Koneksi
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_ws_live_room_label),
                        fontSize = 10.5.sp,
                        color = HomeTextSecondary
                    )
                    Text(
                        text = "@$cleanUsername",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = HomeTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                VerticalDivider(
                    color = HomeCardBorder,
                    thickness = 1.dp,
                    modifier = Modifier.height(26.dp)
                )

                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .padding(start = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_ws_bridge_label),
                        fontSize = 10.5.sp,
                        color = HomeTextSecondary
                    )
                    Text(
                        text = bridgeLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = HomeTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    onClick = onManageConnection,
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1F2D42),
                    border = BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.55f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_manage_ws_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = Color(0xFF93C5FD),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_btn_manage_connection),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HomeTextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLiveCameraCard(
    isBroadcastActive: Boolean,
    onOpenLiveCamera: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 152.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF181D29),
                        Color(0xFF211C31),
                        Color(0xFF421C3A)
                    )
                )
            )
            .border(1.dp, Color(0xFF3A2D4A), RoundedCornerShape(18.dp))
            .clipToBounds()
            .clickable(onClick = onOpenLiveCamera)
            .testTag("home_live_camera_card")
    ) {
        // Ornamen vektor/Canvas lensa kamera kaca gelap & sinyal siaran di sisi kanan
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val lensCenter = Offset(w * 0.80f, h * 0.55f)
            val outerR = h * 0.48f

            // Aura cahaya merah-ungu di sekitar lensa
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFEC4899).copy(alpha = 0.24f),
                        Color(0xFF6366F1).copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = lensCenter,
                    radius = outerR * 1.45f
                ),
                radius = outerR * 1.45f,
                center = lensCenter
            )

            // Cincin luar lensa kamera
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF334155), Color(0xFF1E293B))
                ),
                radius = outerR,
                center = lensCenter
            )
            drawCircle(
                color = Color(0xFF64748B).copy(alpha = 0.45f),
                radius = outerR,
                center = lensCenter,
                style = Stroke(width = 2.5f)
            )
            drawCircle(
                color = Color(0xFF0F172A),
                radius = outerR * 0.78f,
                center = lensCenter
            )
            drawCircle(
                color = Color(0xFF475569).copy(alpha = 0.55f),
                radius = outerR * 0.62f,
                center = lensCenter,
                style = Stroke(width = 2f)
            )
            // Lensa kaca dalam dengan kilau cyan/ungu
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1E293B),
                        Color(0xFF090D16)
                    ),
                    center = lensCenter,
                    radius = outerR * 0.48f
                ),
                radius = outerR * 0.48f,
                center = lensCenter
            )
            drawCircle(
                color = Color(0xFF38BDF8).copy(alpha = 0.35f),
                radius = outerR * 0.34f,
                center = lensCenter,
                style = Stroke(width = 1.6f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.42f),
                radius = outerR * 0.09f,
                center = Offset(lensCenter.x - outerR * 0.14f, lensCenter.y - outerR * 0.14f)
            )
            drawCircle(
                color = Color(0xFFA855F7).copy(alpha = 0.45f),
                radius = outerR * 0.05f,
                center = Offset(lensCenter.x + outerR * 0.12f, lensCenter.y + outerR * 0.12f)
            )

            // Ikon gelombang sinyal ungu di kanan atas
            val signalOrigin = Offset(w * 0.89f, h * 0.25f)
            for (ring in 1..3) {
                val r = ring * h * 0.065f
                drawArc(
                    color = Color(0xFFA855F7).copy(alpha = 0.85f - ring * 0.15f),
                    startAngle = -140f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(signalOrigin.x - r, signalOrigin.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth(0.68f)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(R.string.home_camera_card_title),
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HomeTextPrimary,
                letterSpacing = 0.3.sp
            )
            Text(
                text = stringResource(R.string.home_camera_card_subtitle),
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = Color(0xFFC5CCD8)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFFF43F5E), Color(0xFFE11D48))
                        )
                    )
                    .clickable(onClick = onOpenLiveCamera)
                    .padding(horizontal = 16.dp, vertical = 11.dp)
                    .testTag("home_open_live_camera_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isBroadcastActive) {
                            "${stringResource(R.string.home_btn_open_live_camera)} • LIVE"
                        } else {
                            stringResource(R.string.home_btn_open_live_camera)
                        },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSectionHeader(
    icon: ImageVector,
    iconTint: Color,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = HomeTextPrimary,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun HomeWebGameCard(
    activeTitle: String,
    hasActiveUrl: Boolean,
    savedCount: Int,
    onOpenWebGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF102A3A),
                        Color(0xFF162032),
                        Color(0xFF1E1B3A)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            TikTokCyan.copy(alpha = 0.28f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.18f),
                        radius = size.width * 0.52f
                    ),
                    radius = size.width * 0.52f,
                    center = Offset(size.width * 0.88f, size.height * 0.18f)
                )
            }
            .border(
                width = 1.2.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(TikTokCyan.copy(alpha = 0.75f), Color(0xFF818CF8).copy(alpha = 0.7f))
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onOpenWebGame)
            .padding(16.dp)
            .testTag("home_web_game_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TikTokCyan.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.55f)),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = TikTokCyan,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_game_web_title),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HomeTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (hasActiveUrl && activeTitle.isNotBlank()) {
                            "Aktif: $activeTitle"
                        } else if (savedCount > 0) {
                            "$savedCount bookmark tersimpan • Siap disiarkan via RTMP"
                        } else {
                            stringResource(R.string.home_game_web_subtitle)
                        },
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = Color(0xFFD1D5DB),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = onOpenWebGame,
                shape = RoundedCornerShape(50),
                color = TikTokCyan.copy(alpha = 0.92f),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("home_open_web_game_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = Color(0xFF0A0F14),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_btn_open_web_game),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0A0F14)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeOverlayGiftFeatureCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = HomeCardBg,
        border = BorderStroke(1.dp, HomeCardBorder),
        modifier = modifier
            .heightIn(min = 114.dp)
            .testTag("home_overlay_gift_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Layers,
                contentDescription = null,
                tint = Color(0xFF60A5FA),
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = stringResource(R.string.home_feature_overlay_title),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HomeTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.home_feature_overlay_subtitle),
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = HomeTextSecondary
            )
        }
    }
}

@Composable
private fun HomeAudioFeatureCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = HomeCardBg,
        border = BorderStroke(1.dp, HomeCardBorder),
        modifier = modifier
            .heightIn(min = 114.dp)
            .testTag("home_audio_feature_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(26.dp)
                )
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = Color(0xFFA78BFA),
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = stringResource(R.string.home_feature_audio_title),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HomeTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.home_feature_audio_subtitle),
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = HomeTextSecondary
            )
        }
    }
}

@Composable
private fun HomeSimulationToolsCard(
    onSimulateComment: () -> Unit,
    onSimulateGift: () -> Unit,
    onSimulateLike: () -> Unit,
    onSimulateJoin: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF161B26),
        border = BorderStroke(1.dp, HomeCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_simulation_tools_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.home_section_test_tools),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HomeTextPrimary,
                letterSpacing = 0.4.sp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomeSimulationPillButton(
                    label = stringResource(R.string.home_test_btn_comment),
                    testTag = "home_sim_comment_button",
                    onClick = onSimulateComment
                )
                HomeSimulationPillButton(
                    label = stringResource(R.string.home_test_btn_gift),
                    testTag = "home_sim_gift_button",
                    onClick = onSimulateGift
                )
                HomeSimulationPillButton(
                    label = stringResource(R.string.home_test_btn_like),
                    testTag = "home_sim_like_button",
                    onClick = onSimulateLike
                )
                HomeSimulationPillButton(
                    label = stringResource(R.string.home_test_btn_join),
                    testTag = "home_sim_join_button",
                    onClick = onSimulateJoin
                )
            }
        }
    }
}

@Composable
private fun HomeSimulationPillButton(
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = Color(0xFF232938),
        border = BorderStroke(1.dp, Color(0xFF384155)),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = HomeTextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HomeBottomNavigationBar(
    onOpenStudio: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        color = HomeBottomBarBg,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_bottom_nav_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = HomeBottomDivider, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeBottomNavItem(
                    icon = Icons.Rounded.Home,
                    label = stringResource(R.string.home_nav_home),
                    selected = true,
                    testTag = "nav_home_tab",
                    onClick = {},
                    modifier = Modifier.weight(1f)
                )
                HomeBottomNavItem(
                    icon = Icons.Rounded.Movie,
                    label = stringResource(R.string.home_nav_studio),
                    selected = false,
                    testTag = "nav_studio_tab",
                    onClick = onOpenStudio,
                    modifier = Modifier.weight(1f)
                )
                HomeBottomNavItem(
                    icon = Icons.Rounded.VolumeUp,
                    label = stringResource(R.string.home_nav_audio),
                    selected = false,
                    testTag = "nav_audio_tab",
                    onClick = onOpenAudio,
                    modifier = Modifier.weight(1f)
                )
                HomeBottomNavItem(
                    icon = Icons.Rounded.Settings,
                    label = stringResource(R.string.home_nav_settings),
                    selected = false,
                    testTag = "nav_settings_tab",
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HomeBottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) HomeActiveBlue else HomeTextSecondary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeTikTokConnectionDialog(
    uiState: LiveStudioUiState,
    onDismiss: () -> Unit,
    onFieldChanged: (LiveSettingField, String) -> Unit,
    onConnect: (String, String) -> Unit,
    onDisconnect: () -> Unit,
    onOpenFullSettings: () -> Unit
) {
    var username by rememberSaveable(uiState.config.tiktokUsername) {
        mutableStateOf(uiState.config.tiktokUsername)
    }
    var wsUrl by rememberSaveable(uiState.config.wsUrl) {
        mutableStateOf(uiState.config.wsUrl)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = TikTokCyan,
        unfocusedBorderColor = StudioOutline,
        focusedLabelColor = TikTokCyan,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = TikTokCyan
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioCharcoal,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(
                text = stringResource(R.string.home_ws_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.home_ws_dialog_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        onFieldChanged(LiveSettingField.TIKTOK_USERNAME, it)
                    },
                    label = { Text(stringResource(R.string.label_tiktok_username)) },
                    placeholder = { Text(stringResource(R.string.placeholder_tiktok_username)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AlternateEmail,
                            contentDescription = null,
                            tint = TikTokCyan
                        )
                    },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_ws_dialog_username_input")
                )
                OutlinedTextField(
                    value = wsUrl,
                    onValueChange = {
                        wsUrl = it
                        onFieldChanged(LiveSettingField.WS_URL, it)
                    },
                    label = { Text(stringResource(R.string.label_ws_url)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_ws_dialog_url_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        border = BorderStroke(1.dp, StudioOutline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LinkOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(stringResource(R.string.btn_disconnect_ws), fontSize = 12.sp)
                    }
                    TextButton(
                        onClick = onOpenFullSettings,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_nav_settings),
                            color = TikTokCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConnect(wsUrl, username) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = HomeActiveBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.btn_connect_ws))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.webgame_btn_cancel), color = TextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioMixerAndTtsSheet(
    initialMuted: Boolean,
    initialBgmVolume: Float,
    initialSfxVolume: Float,
    initialTtsVolume: Float,
    isTtsGreetingEnabled: Boolean,
    isTtsGiftEnabled: Boolean,
    neuralTtsStatus: NeuralTtsStatus,
    onDismiss: () -> Unit,
    onUpdateAudioMixer: (Float, Float, Float, Boolean) -> Unit,
    onToggleTtsGreeting: (Boolean) -> Unit,
    onToggleTtsGift: (Boolean) -> Unit,
    isTtsChatReplyEnabled: Boolean = true,
    onToggleTtsChatReply: (Boolean) -> Unit = {},
    isTtsReadCommentEnabled: Boolean = true,
    onToggleTtsReadComment: (Boolean) -> Unit = {},
    isTtsCtaEnabled: Boolean = true,
    onToggleTtsCta: (Boolean) -> Unit = {},
    onTestCtaVoice: () -> Unit = {},
    onToggleNeuralTts: (Boolean) -> Unit,
    onDownloadNeuralModel: () -> Unit,
    onRedownloadNeuralModel: () -> Unit,
    onCancelNeuralDownload: () -> Unit,
    onDeleteNeuralModel: () -> Unit,
    onTestNeuralTts: (Float) -> Unit,
    onNeuralTtsVolumeChange: (Float) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isSoundMuted by rememberSaveable(initialMuted) {
        mutableStateOf(initialMuted)
    }
    var bgmVolume by rememberSaveable(initialBgmVolume) {
        mutableFloatStateOf(initialBgmVolume)
    }
    var sfxVolume by rememberSaveable(initialSfxVolume) {
        mutableFloatStateOf(initialSfxVolume)
    }
    var ttsVolume by rememberSaveable(initialTtsVolume) {
        mutableFloatStateOf(initialTtsVolume)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioCharcoal,
        contentColor = TextPrimary,
        modifier = Modifier.testTag("home_audio_mixer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_audio_sheet_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.home_audio_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_settings),
                        tint = TextSecondary
                    )
                }
            }

            // Kartu Audio Mixer (BGM, SFX, TTS Volume, Mute & Auto-Greeting)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, HomeActiveBlue.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.tts_label_mute_audio),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = isSoundMuted,
                            onCheckedChange = { muted ->
                                isSoundMuted = muted
                                onUpdateAudioMixer(bgmVolume, sfxVolume, ttsVolume, muted)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioCharcoal,
                                checkedTrackColor = LiveRed
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.label_tts_greeting),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = isTtsGreetingEnabled,
                            onCheckedChange = onToggleTtsGreeting,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioCharcoal,
                                checkedTrackColor = ConnectedGreen
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.webgame_tts_gift_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = isTtsGiftEnabled,
                            onCheckedChange = onToggleTtsGift,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioCharcoal,
                                checkedTrackColor = GiftGold
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.webgame_tts_chat_reply_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = isTtsChatReplyEnabled,
                            onCheckedChange = onToggleTtsChatReply,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioCharcoal,
                                checkedTrackColor = TikTokCyan
                            ),
                            modifier = Modifier.testTag("audio_sheet_tts_chat_reply_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.webgame_tts_read_comment_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = isTtsReadCommentEnabled,
                            onCheckedChange = onToggleTtsReadComment,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioCharcoal,
                                checkedTrackColor = TikTokCyan
                            ),
                            modifier = Modifier.testTag("audio_sheet_tts_read_comment_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = stringResource(R.string.webgame_tts_cta_label),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(R.string.webgame_tts_cta_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = isTtsCtaEnabled,
                            onCheckedChange = onToggleTtsCta,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioCharcoal,
                                checkedTrackColor = GiftGold
                            ),
                            modifier = Modifier.testTag("audio_sheet_tts_cta_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.webgame_tts_priority_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        OutlinedButton(
                            onClick = onTestCtaVoice,
                            border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("audio_sheet_tts_test_cta_button")
                        ) {
                            Text(
                                text = stringResource(R.string.webgame_tts_btn_test_cta),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = GiftGold
                            )
                        }
                    }

                    HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))

                    Text(
                        text = stringResource(R.string.tts_label_bgm_volume, (bgmVolume * 100f).roundToInt()),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSoundMuted) TextSecondary else TextPrimary
                    )
                    Slider(
                        value = bgmVolume,
                        onValueChange = {
                            bgmVolume = it
                            onUpdateAudioMixer(it, sfxVolume, ttsVolume, isSoundMuted)
                        },
                        enabled = !isSoundMuted,
                        colors = SliderDefaults.colors(
                            thumbColor = TikTokCyan,
                            activeTrackColor = TikTokCyan
                        )
                    )

                    Text(
                        text = stringResource(R.string.tts_label_sfx_volume, (sfxVolume * 100f).roundToInt()),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSoundMuted) TextSecondary else TextPrimary
                    )
                    Slider(
                        value = sfxVolume,
                        onValueChange = {
                            sfxVolume = it
                            onUpdateAudioMixer(bgmVolume, it, ttsVolume, isSoundMuted)
                        },
                        enabled = !isSoundMuted,
                        colors = SliderDefaults.colors(
                            thumbColor = GiftGold,
                            activeTrackColor = GiftGold
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.tts_label_volume, (ttsVolume * 100f).roundToInt()),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSoundMuted) TextSecondary else TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { onTestNeuralTts(ttsVolume) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ConnectedGreen.copy(alpha = 0.85f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = ConnectedGreen.copy(alpha = 0.14f),
                                contentColor = ConnectedGreen
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.tts_btn_test_voice),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Slider(
                        value = ttsVolume,
                        onValueChange = {
                            ttsVolume = it
                            onNeuralTtsVolumeChange(it)
                            onUpdateAudioMixer(bgmVolume, sfxVolume, it, isSoundMuted)
                        },
                        enabled = !isSoundMuted,
                        colors = SliderDefaults.colors(
                            thumbColor = ConnectedGreen,
                            activeTrackColor = ConnectedGreen
                        )
                    )
                }
            }

            // Panel Suara AI Natural (Offline) tetap utuh
            NeuralTtsSettingsCard(
                neuralTtsStatus = neuralTtsStatus,
                onToggleNeuralTts = onToggleNeuralTts,
                onDownloadNeuralModel = onDownloadNeuralModel,
                onRedownloadNeuralModel = onRedownloadNeuralModel,
                onCancelNeuralDownload = onCancelNeuralDownload,
                onDeleteNeuralModel = onDeleteNeuralModel
            )
        }
    }
}
