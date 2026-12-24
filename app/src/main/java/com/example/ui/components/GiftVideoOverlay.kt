package com.example.ui.components

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.QueuedGiftVideo
import com.example.ui.theme.GiftGold
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TikTokRose
import kotlinx.coroutines.delay

@Composable
fun GiftVideoOverlay(
    currentVideo: QueuedGiftVideo?,
    remainingQueueCount: Int,
    onVideoFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnFinished by rememberUpdatedState(onVideoFinished)

    AnimatedVisibility(
        visible = currentVideo != null,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(260)),
        modifier = modifier.fillMaxSize()
    ) {
        currentVideo?.let { video ->
            key(video.id) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("gift_video_overlay")
                ) {
                    if (!video.videoUri.isNullOrBlank()) {
                        LocalVideoPlayerLayer(
                            videoUriString = video.videoUri,
                            onCompleted = { latestOnFinished() }
                        )
                    } else {
                        DefaultGhostRoseEffectLayer(
                            giftName = video.giftName,
                            username = video.username,
                            onCompleted = { latestOnFinished() }
                        )
                    }

                    // Indikator antrean kecil di sudut kanan atas jika ada antrean berikutnya
                    if (remainingQueueCount > 0) {
                        Surface(
                            color = StudioObsidian.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, GiftGold.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 80.dp, end = 16.dp)
                        ) {
                            Text(
                                text = "Antrean Gift: +$remainingQueueCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = GiftGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalVideoPlayerLayer(
    videoUriString: String,
    onCompleted: () -> Unit
) {
    val context = LocalContext.current
    val mediaPlayerHolder = androidx.compose.runtime.remember { arrayOfNulls<MediaPlayer>(1) }
    val surfaceHolder = androidx.compose.runtime.remember { arrayOfNulls<Surface>(1) }

    DisposableEffect(videoUriString) {
        onDispose {
            try {
                mediaPlayerHolder[0]?.stop()
                mediaPlayerHolder[0]?.release()
            } catch (_: Exception) {
            }
            mediaPlayerHolder[0] = null
            try {
                surfaceHolder[0]?.release()
            } catch (_: Exception) {
            }
            surfaceHolder[0] = null
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        try {
                            surfaceHolder[0]?.release()
                            val surface = Surface(surfaceTexture)
                            surfaceHolder[0] = surface
                            val player = MediaPlayer().apply {
                                setDataSource(context, Uri.parse(videoUriString))
                                setSurface(surface)
                                isLooping = false
                                setOnPreparedListener { it.start() }
                                setOnCompletionListener { onCompleted() }
                                setOnErrorListener { _, _, _ ->
                                    onCompleted()
                                    true
                                }
                                prepareAsync()
                            }
                            mediaPlayerHolder[0] = player
                        } catch (_: Exception) {
                            onCompleted()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) = Unit

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        try {
                            mediaPlayerHolder[0]?.stop()
                            mediaPlayerHolder[0]?.release()
                        } catch (_: Exception) {
                        }
                        mediaPlayerHolder[0] = null
                        try {
                            surfaceHolder[0]?.release()
                        } catch (_: Exception) {
                        }
                        surfaceHolder[0] = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
    )
}

@Composable
private fun DefaultGhostRoseEffectLayer(
    giftName: String,
    username: String,
    onCompleted: () -> Unit
) {
    LaunchedEffect(Unit) {
        delay(4000L)
        onCompleted()
    }

    val transition = rememberInfiniteTransition(label = "ghost_rose_anim")
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ghost_pulse"
    )
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ghost_drift"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        TikTokRose.copy(alpha = 0.36f * pulse.coerceAtMost(1f)),
                        Color(0xFF1A0612).copy(alpha = 0.62f),
                        Color.Black.copy(alpha = 0.45f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = TikTokRose.copy(alpha = 0.22f),
                radius = size.minDimension * 0.34f * pulse,
                center = center.copy(y = center.y - 30f * drift)
            )
            drawCircle(
                color = GiftGold.copy(alpha = 0.14f),
                radius = size.minDimension * 0.46f * (1.15f - 0.15f * drift),
                center = center
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFlorist,
                contentDescription = null,
                tint = TikTokRose,
                modifier = Modifier.size(96.dp)
            )
            Surface(
                color = StudioObsidian.copy(alpha = 0.8f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, GiftGold)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = GiftGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "$giftName • @$username",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
            Text(
                text = "Pilih file .mp4 / .webm di menu Video Gift untuk video hantu kustom",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.82f)
            )
        }
    }
}
