package com.nuvio.app.features.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayerPinchZoomGestureTest {
    @get:Rule
    val compose = createComposeRule()

    private val pinchScales = mutableListOf<Float>()
    private var seekPreviews = 0
    private var seekCommits = 0
    private var taps = 0

    private fun setContent() {
        compose.setContent {
            val noop = rememberUpdatedState<() -> Unit>({})
            Box(
                Modifier.size(320.dp, 180.dp)
                    .testTag("surface")
                    .playerSurfaceTapGestures(
                        layoutSize = IntSize(320, 180),
                        playbackGesturesEnabled = true,
                        playerControlsLockedState = rememberUpdatedState(false),
                        onSurfaceTap = rememberUpdatedState { _: Offset -> taps++ },
                        onSurfaceDoubleTap = rememberUpdatedState { _: Offset -> },
                        activateHoldToSpeedState = noop,
                        deactivateHoldToSpeedState = noop,
                        revealLockedOverlayState = noop,
                    )
                    .playerSurfaceDragGestures(
                        gestureController = null,
                        layoutSize = IntSize(320, 180),
                        playbackGesturesEnabled = true,
                        sideGestureSystemEdgeExclusionPx = 0f,
                        playerControlsLockedState = rememberUpdatedState(false),
                        touchGesturesEnabledState = rememberUpdatedState(true),
                        isHoldToSpeedGestureActiveState = rememberUpdatedState(false),
                        currentPositionMsState = rememberUpdatedState(30_000L),
                        currentDurationMsState = rememberUpdatedState(120_000L),
                        deactivateHoldToSpeedState = noop,
                        showHorizontalSeekPreviewState = rememberUpdatedState { _: Long, _: Long -> seekPreviews++ },
                        showBrightnessFeedbackState = rememberUpdatedState { _: Float -> },
                        showVolumeFeedbackState = rememberUpdatedState { _: PlayerAudioLevel -> },
                        clearLiveGestureFeedbackState = noop,
                        revealLockedOverlayState = noop,
                        commitHorizontalSeekState = rememberUpdatedState { _: Long -> seekCommits++ },
                        pinchZoomState = rememberUpdatedState { scale: Float -> pinchScales += scale },
                    ),
            )
        }
    }

    @Test
    fun spreadingTwoFingersReportsOneZoomInAndNoSeek() {
        setContent()
        compose.onNodeWithTag("surface").performTouchInput {
            down(0, Offset(centerX - 20f, centerY))
            down(1, Offset(centerX + 20f, centerY))
            moveTo(0, Offset(centerX - 60f, centerY))
            moveTo(1, Offset(centerX + 60f, centerY))
            up(1)
            up(0)
        }
        compose.runOnIdle {
            assertEquals(1, pinchScales.size)
            assertTrue(pinchScales.single() > PlayerPinchZoomInThreshold)
            assertEquals(0, seekCommits)
            assertEquals(0, taps)
        }
    }

    @Test
    fun pinchingTwoFingersReportsOneZoomOut() {
        setContent()
        compose.onNodeWithTag("surface").performTouchInput {
            down(0, Offset(centerX - 80f, centerY))
            down(1, Offset(centerX + 80f, centerY))
            moveTo(0, Offset(centerX - 30f, centerY))
            moveTo(1, Offset(centerX + 30f, centerY))
            up(0)
            up(1)
        }
        compose.runOnIdle {
            assertEquals(1, pinchScales.size)
            assertTrue(pinchScales.single() < PlayerPinchZoomOutThreshold)
            assertEquals(0, seekCommits)
        }
    }

    @Test
    fun oneFingerSwipeStillSeeks() {
        setContent()
        compose.onNodeWithTag("surface").performTouchInput {
            down(center)
            moveTo(Offset(width * 0.85f, centerY))
            up()
        }
        compose.runOnIdle {
            assertTrue(pinchScales.isEmpty())
            assertTrue(seekPreviews > 0)
            assertEquals(1, seekCommits)
        }
    }
}
