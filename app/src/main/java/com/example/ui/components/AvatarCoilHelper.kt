package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.util.LruCache
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.request.SuccessResult
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

const val TIKTOK_AVATAR_USER_AGENT: String =
    "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

private const val TIKTOK_REFERER: String = "https://www.tiktok.com/"
private const val IMAGE_ACCEPT_HEADER: String =
    "image/webp,image/apng,image/jpeg,image/png,image/*,*/*;q=0.8"

private val isGlobalImageLoaderInstalled = AtomicBoolean(false)

fun installTikTokAvatarImageLoader(context: Context) {
    if (!isGlobalImageLoaderInstalled.compareAndSet(false, true)) return
    val appContext = context.applicationContext
    val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            val original = chain.request()
            val builder = original.newBuilder()
            if (original.header("User-Agent").isNullOrBlank()) {
                builder.header("User-Agent", TIKTOK_AVATAR_USER_AGENT)
            }
            if (original.header("Accept").isNullOrBlank()) {
                builder.header("Accept", IMAGE_ACCEPT_HEADER)
            }
            val host = original.url.host.lowercase()
            if ((host.contains("tiktok") || host.contains("bytedance") || host.contains("ibytedtos")) &&
                original.header("Referer").isNullOrBlank()
            ) {
                builder.header("Referer", TIKTOK_REFERER)
            }
            chain.proceed(builder.build())
        }
        .build()

    val imageLoader = ImageLoader.Builder(appContext)
        .okHttpClient(okHttpClient)
        .memoryCache {
            MemoryCache.Builder(appContext)
                .maxSizePercent(0.16)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(appContext.cacheDir.resolve("tiktok_avatar_cache"))
                .maxSizeBytes(32L * 1024L * 1024L)
                .build()
        }
        .respectCacheHeaders(false)
        .crossfade(false)
        .build()

    Coil.setImageLoader(imageLoader)
}

fun buildAvatarImageRequest(
    context: Context,
    avatarUrl: String,
    sizePx: Int = 96,
    crossfade: Boolean = false
): ImageRequest {
    val normalized = normalizeAvatarRequestUrl(avatarUrl)
    val clampedSize = if (sizePx > 0) sizePx.coerceAtMost(96) else 96
    return ImageRequest.Builder(context)
        .data(normalized)
        .addHeader("User-Agent", TIKTOK_AVATAR_USER_AGENT)
        .addHeader("Accept", IMAGE_ACCEPT_HEADER)
        .apply {
            val lower = normalized.lowercase()
            if (lower.contains("tiktok") || lower.contains("bytedance") || lower.contains("ibytedtos")) {
                addHeader("Referer", TIKTOK_REFERER)
            }
            size(clampedSize, clampedSize)
        }
        .crossfade(false)
        .build()
}

fun normalizeAvatarRequestUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isBlank()) return ""
    return when {
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.startsWith("http://", ignoreCase = true) ->
            "https://" + trimmed.substring(7)
        else -> trimmed
    }
}

private const val OVERLAY_AVATAR_CACHE_MAX = 24
private val overlayAvatarCache = LruCache<String, Bitmap>(OVERLAY_AVATAR_CACHE_MAX)

/**
 * Loads a circular real-profile bitmap using the shared bounded Coil cache (8s timeout).
 * Returns null when blank, invalid, failed, or timed out so callers fall back to initials.
 */
suspend fun loadCachedCircularAvatarBitmap(
    context: Context,
    rawUrl: String,
    sizePx: Int = 96
): Bitmap? {
    val normalized = normalizeAvatarRequestUrl(rawUrl)
    if (normalized.isBlank() || normalized.contains("dicebear.com", ignoreCase = true)) {
        return null
    }
    overlayAvatarCache.get(normalized)?.takeIf { !it.isRecycled }?.let { return it }

    val targetSize = sizePx.coerceIn(48, 128)
    val result = runCatching {
        val loader = Coil.imageLoader(context.applicationContext)
        val req = buildAvatarImageRequest(
            context = context.applicationContext,
            avatarUrl = normalized,
            sizePx = targetSize,
            crossfade = false
        )
        val imageResult = loader.execute(req)
        val drawable = (imageResult as? SuccessResult)?.drawable ?: return@runCatching null
        val src = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val srcCanvas = Canvas(src)
        drawable.setBounds(0, 0, targetSize, targetSize)
        drawable.draw(srcCanvas)
        val circular = toCircularBitmap(src, targetSize)
        if (circular !== src) src.recycle()
        overlayAvatarCache.put(normalized, circular)
        circular
    }.getOrNull()
    return result
}

fun clearOverlayAvatarCache() {
    overlayAvatarCache.evictAll()
}

private fun toCircularBitmap(source: Bitmap, sizePx: Int): Bitmap {
    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }
    val radius = sizePx / 2f
    canvas.drawCircle(radius, radius, radius, paint)
    return output
}

fun createInitialAvatarBitmap(
    username: String,
    sizePx: Int = 72,
    bgColor: Int,
    textColor: Int
): Bitmap {
    val target = sizePx.coerceIn(36, 128)
    val bmp = Bitmap.createBitmap(target, target, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val r = target / 2f
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
    canvas.drawCircle(r, r, r, bgPaint)
    val initial = username.trim().removePrefix("@").firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = target * 0.44f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val baseline = r - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(initial, r, baseline, textPaint)
    return bmp
}
