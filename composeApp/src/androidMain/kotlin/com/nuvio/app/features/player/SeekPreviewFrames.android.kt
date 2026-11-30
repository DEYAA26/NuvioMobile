package com.nuvio.app.features.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberSeekPreviewFrames(sourceUrl: String?): SeekPreviewFrames? {
    val context = LocalContext.current.applicationContext
    val frames = remember(sourceUrl) {
        sourceUrl?.takeIf(::isLocalPlaybackSource)?.let { AndroidSeekPreviewFrames(context, it) }
    }
    DisposableEffect(frames) {
        onDispose { frames?.release() }
    }
    return frames
}

/**
 * Reads preview frames from a local file with a separate [MediaMetadataRetriever], so the
 * playing decoder, its surface and its color pipeline are never touched. One retriever call
 * runs at a time; the timeline cancels requests it no longer needs.
 */
private class AndroidSeekPreviewFrames(
    private val context: Context,
    private val sourceUrl: String,
) : SeekPreviewFrames {
    private val mutex = Mutex()
    private var retriever: MediaMetadataRetriever? = null
    private var failed = false
    private var released = false
    private val cache = LinkedHashMap<Long, ImageBitmap>(CacheSize, 0.75f, true)

    override suspend fun frameAt(positionMs: Long): ImageBitmap? {
        val bucket = seekPreviewBucket(positionMs)
        return mutex.withLock {
            if (released || failed) return@withLock null
            cache[bucket]?.let { return@withLock it }
            val frame = withContext(Dispatchers.IO) { decode(bucket) } ?: return@withLock null
            cache[bucket] = frame
            if (cache.size > CacheSize) {
                cache.keys.firstOrNull()?.let(cache::remove)
            }
            frame
        }
    }

    private fun decode(positionMs: Long): ImageBitmap? = try {
        val source = retriever ?: MediaMetadataRetriever().also { created ->
            if (sourceUrl.startsWith("content:", ignoreCase = true) || sourceUrl.startsWith("file:", ignoreCase = true)) {
                created.setDataSource(context, Uri.parse(sourceUrl))
            } else {
                created.setDataSource(sourceUrl)
            }
            retriever = created
        }
        val timeUs = positionMs * 1_000L
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            source.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                FrameWidthPx,
                FrameHeightPx,
            )
        } else {
            source.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let(::scaleDown)
        }
        bitmap?.asImageBitmap()
    } catch (error: Exception) {
        // Some containers or codecs cannot be read by the platform retriever; stop trying.
        Log.w(TAG, "Seek preview unavailable for this source", error)
        failed = true
        null
    }

    private fun scaleDown(bitmap: Bitmap): Bitmap {
        if (bitmap.width <= FrameWidthPx) return bitmap
        val height = (bitmap.height * FrameWidthPx.toFloat() / bitmap.width).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, FrameWidthPx, height, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }

    fun release() {
        // A decode may still be running on the IO dispatcher; release after it under the same lock.
        releaseScope.launch {
            mutex.withLock {
                released = true
                cache.clear()
                runCatching { retriever?.release() }
                retriever = null
            }
        }
    }

    private companion object {
        const val TAG = "SeekPreviewFrames"
        const val CacheSize = 24
        const val FrameWidthPx = 320
        const val FrameHeightPx = 180
        val releaseScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
