package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CinematicPlayerLogicTest {
    @Test
    fun spreadingTheFingersZoomsToFill() {
        assertEquals(PlayerResizeMode.Zoom, pinchZoomTarget(1.3f, PlayerResizeMode.Fit))
        assertEquals(PlayerResizeMode.Zoom, pinchZoomTarget(1.3f, PlayerResizeMode.Fill))
    }

    @Test
    fun pinchingTheFingersShowsTheWholeFrame() {
        assertEquals(PlayerResizeMode.Fit, pinchZoomTarget(0.7f, PlayerResizeMode.Zoom))
        assertEquals(PlayerResizeMode.Fit, pinchZoomTarget(0.7f, PlayerResizeMode.Fill))
    }

    @Test
    fun smallOrRedundantPinchesChangeNothing() {
        assertNull(pinchZoomTarget(1.05f, PlayerResizeMode.Fit))
        assertNull(pinchZoomTarget(0.95f, PlayerResizeMode.Zoom))
        assertNull(pinchZoomTarget(1.5f, PlayerResizeMode.Zoom))
        assertNull(pinchZoomTarget(0.5f, PlayerResizeMode.Fit))
    }

    @Test
    fun remainingTimeCountsDownWithAMinusSign() {
        assertEquals("-09:10", formatRemainingPlaybackTime(positionMs = 50_000L, durationMs = 600_000L))
        assertEquals("-1:00:00", formatRemainingPlaybackTime(positionMs = 0L, durationMs = 3_600_000L))
        assertEquals("-00:00", formatRemainingPlaybackTime(positionMs = 700_000L, durationMs = 600_000L))
    }

    @Test
    fun remainingTimeIsUnknownWithoutADuration() {
        assertEquals("--:--", formatRemainingPlaybackTime(positionMs = 10_000L, durationMs = 0L))
    }

    @Test
    fun previewPositionsShareFramesWithinABucket() {
        assertEquals(0L, seekPreviewBucket(1_999L))
        assertEquals(2_000L, seekPreviewBucket(2_000L))
        assertEquals(2_000L, seekPreviewBucket(3_999L))
        assertEquals(0L, seekPreviewBucket(-500L))
    }

    @Test
    fun previewFramesAreOnlyReadFromLocalMedia() {
        assertTrue(isLocalPlaybackSource("file:///storage/emulated/0/Movies/a.mkv"))
        assertTrue(isLocalPlaybackSource("content://com.android.providers.downloads/document/12"))
        assertTrue(isLocalPlaybackSource("/data/user/0/app/files/a.mp4"))
        assertFalse(isLocalPlaybackSource("https://cdn.example.com/stream.m3u8"))
        assertFalse(isLocalPlaybackSource("http://127.0.0.1:11470/abc/0"))
        assertFalse(isLocalPlaybackSource(null))
        assertFalse(isLocalPlaybackSource(" "))
    }

    @Test
    fun speedPickerIncludesNormalSpeedAndTheHoldSpeed() {
        assertTrue(1f in CinematicPlaybackSpeeds)
        assertTrue(2f in CinematicPlaybackSpeeds)
        assertEquals(CinematicPlaybackSpeeds.sorted(), CinematicPlaybackSpeeds)
    }
}
