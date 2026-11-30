package com.nuvio.app.features.player

import androidx.compose.runtime.Composable

// MPVKit has no side decoder for thumbnails yet; the preview bubble shows time and chapter only.
@Composable
internal actual fun rememberSeekPreviewFrames(sourceUrl: String?): SeekPreviewFrames? = null
