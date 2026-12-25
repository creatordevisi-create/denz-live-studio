package com.example.ui.components

import android.content.Context
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest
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
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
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
