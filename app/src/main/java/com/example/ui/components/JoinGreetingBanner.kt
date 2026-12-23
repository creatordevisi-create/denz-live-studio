package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TikTokCyan

@Composable
fun JoinGreetingBanner(
    viewerName: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !viewerName.isNullOrBlank(),
        enter = slideInHorizontally(tween(240)) { -it } + fadeIn(tween(220)),
        exit = slideOutHorizontally(tween(240)) { -it } + fadeOut(tween(220)),
        modifier = modifier
    ) {
        Surface(
            color = StudioObsidian.copy(alpha = 0.78f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, TikTokCyan.copy(alpha = 0.75f)),
            modifier = Modifier.testTag("join_greeting_banner")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WavingHand,
                    contentDescription = stringResource(R.string.cd_join_greeting),
                    tint = TikTokCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Selamat datang, ${viewerName.orEmpty()}!",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
