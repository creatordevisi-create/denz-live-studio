package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CameraEffect
import com.example.ui.theme.ConnectingAmber
import com.example.ui.theme.GiftAmber
import com.example.ui.theme.GiftGold
import com.example.ui.theme.StudioCharcoal
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.TikTokRose

private data class CameraEffectVisual(
    val effect: CameraEffect,
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector,
    val accent: Color
)

private val cameraEffectVisuals = listOf(
    CameraEffectVisual(
        effect = CameraEffect.NORMAL,
        titleRes = R.string.effect_normal_title,
        descRes = R.string.effect_normal_desc,
        icon = Icons.Rounded.FilterNone,
        accent = TextSecondary
    ),
    CameraEffectVisual(
        effect = CameraEffect.BEAUTY,
        titleRes = R.string.effect_beauty_title,
        descRes = R.string.effect_beauty_desc,
        icon = Icons.Rounded.AutoFixHigh,
        accent = TikTokCyan
    ),
    CameraEffectVisual(
        effect = CameraEffect.HORROR_DARK,
        titleRes = R.string.effect_horror_dark_title,
        descRes = R.string.effect_horror_dark_desc,
        icon = Icons.Rounded.NightsStay,
        accent = TikTokRose
    ),
    CameraEffectVisual(
        effect = CameraEffect.SEPIA,
        titleRes = R.string.effect_sepia_title,
        descRes = R.string.effect_sepia_desc,
        icon = Icons.Rounded.FilterVintage,
        accent = GiftGold
    ),
    CameraEffectVisual(
        effect = CameraEffect.BLACK_WHITE,
        titleRes = R.string.effect_black_white_title,
        descRes = R.string.effect_black_white_desc,
        icon = Icons.Rounded.Contrast,
        accent = TextPrimary
    ),
    CameraEffectVisual(
        effect = CameraEffect.GLITCH_NOISE,
        titleRes = R.string.effect_glitch_noise_title,
        descRes = R.string.effect_glitch_noise_desc,
        icon = Icons.Rounded.BrokenImage,
        accent = GiftAmber
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraEffectsSheet(
    activeEffect: CameraEffect,
    isGameMode: Boolean,
    onSelectEffect: (CameraEffect) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioCharcoal.copy(alpha = 0.96f),
        contentColor = TextPrimary,
        scrimColor = Color.Black.copy(alpha = 0.22f),
        modifier = Modifier.testTag("camera_effects_sheet")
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.camera_effects_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.camera_effects_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_camera_effects_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_settings),
                        tint = TextSecondary
                    )
                }
            }

            if (isGameMode) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ConnectingAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ConnectingAmber.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("camera_effects_game_mode_notice")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = ConnectingAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.camera_effects_game_mode_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = ConnectingAmber
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                cameraEffectVisuals.forEach { item ->
                    val isSelected = item.effect == activeEffect
                    CameraEffectOptionCard(
                        item = item,
                        isSelected = isSelected,
                        onClick = { onSelectEffect(item.effect) }
                    )
                }
            }

            if (activeEffect != CameraEffect.NORMAL) {
                OutlinedButton(
                    onClick = { onSelectEffect(CameraEffect.NORMAL) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = StudioSurfaceElevated,
                        contentColor = TikTokCyan
                    ),
                    border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("reset_camera_effect_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.btn_reset_camera_effect),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraEffectOptionCard(
    item: CameraEffectVisual,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isSelected) item.accent else StudioOutline
    val containerColor = if (isSelected) {
        item.accent.copy(alpha = 0.14f)
    } else {
        StudioSurfaceElevated
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .testTag("camera_effect_${item.effect.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(item.accent.copy(alpha = if (isSelected) 0.24f else 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = item.accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(item.titleRes),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isSelected) item.accent else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(item.descRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = item.accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
