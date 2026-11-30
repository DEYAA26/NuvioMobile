package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Real frames of the playing media for the timeline preview bubble.
 *
 * Only offered when a frame can be read without touching the network stream that is playing
 * (a second connection to a debrid or HTTP host can throttle or cut the playback), so in
 * practice this is downloaded/local media. Without it the bubble shows the time and chapter only.
 */
internal interface SeekPreviewFrames {
    /** The frame closest to [positionMs], or null when it cannot be decoded. */
    suspend fun frameAt(positionMs: Long): ImageBitmap?
}

/** Preview frames for [sourceUrl], or null when the platform cannot read them safely. */
@Composable
internal expect fun rememberSeekPreviewFrames(sourceUrl: String?): SeekPreviewFrames?

/** Positions are grouped so a slow drag does not decode one frame per pixel. */
internal const val SeekPreviewBucketMs = 2_000L

internal fun seekPreviewBucket(positionMs: Long): Long =
    (positionMs.coerceAtLeast(0L) / SeekPreviewBucketMs) * SeekPreviewBucketMs

internal fun isLocalPlaybackSource(sourceUrl: String?): Boolean {
    val url = sourceUrl?.trim().orEmpty()
    if (url.isEmpty()) return false
    return url.startsWith("file:", ignoreCase = true) ||
        url.startsWith("content:", ignoreCase = true) ||
        url.startsWith("/")
}
