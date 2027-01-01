package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TikTokCyan

@Composable
fun JoinGreetingBanner(
    viewerName: String?,
    avatarUrl: String? = null,
    modifier: Modifier = Modifier
) {
    val cleanName = viewerName.orEmpty().trim()
    val initialChar = cleanName.removePrefix("@").firstOrNull()?.uppercaseChar()
    val context = LocalContext.current

    AnimatedVisibility(
        visible = cleanName.isNotBlank(),
        enter = slideInHorizontally(tween(240)) { -it } + fadeIn(tween(220)),
        exit = slideOutHorizontally(tween(240)) { -it } + fadeOut(tween(220)),
        modifier = modifier
    ) {
        Surface(
            color = StudioObsidian.copy(alpha = 0.82f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.78f)),
            modifier = Modifier.testTag("join_greeting_banner")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(StudioSurfaceElevated)
                        .border(1.dp, TikTokCyan, CircleShape)
                ) {
                    if (initialChar != null && initialChar.isLetterOrDigit()) {
                        Text(
                            text = initialChar.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = stringResource(R.string.cd_join_greeting),
                            tint = TikTokCyan,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (!avatarUrl.isNullOrBlank() && !avatarUrl.contains("dicebear.com", ignoreCase = true)) {
                        val req = remember(avatarUrl, context) {
                            buildAvatarImageRequest(
                                context = context,
                                avatarUrl = avatarUrl,
                                sizePx = 72,
                                crossfade = false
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
                Text(
                    text = "$cleanName bergabung",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
