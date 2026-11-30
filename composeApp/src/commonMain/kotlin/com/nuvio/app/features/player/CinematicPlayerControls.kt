package com.nuvio.app.features.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Toc
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.i18n.localizedEpisodeTitle
import com.nuvio.app.core.ui.AppIconResource
import com.nuvio.app.core.ui.NuvioBackButton
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.appIconPainter
import com.nuvio.app.core.ui.nuvioTypeScale
import com.nuvio.app.features.streams.StreamBadge
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Height reserved above the bottom inset by the cinematic timeline and action row. */
internal val CinematicBottomBarHeight = 104.dp

internal val CinematicPlaybackSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

private val ControlShadow = Shadow(Color.Black.copy(alpha = 0.55f), blurRadius = 12f)

/** Background of the selected row in the player's selection lists (audio, subtitles). */
internal val CinematicSelectedRowColor = Color.White.copy(alpha = 0.12f)

/** Text of the rows that are not selected in those lists. */
internal val CinematicUnselectedTextColor = Color.White.copy(alpha = 0.72f)

private enum class CinematicPanel { Speed, More }

/**
 * The default player controls: a cinematic layout with the title on top, playback buttons in the
 * middle, and the seek bar with labelled actions at the bottom, over a soft dark gradient.
 *
 * Playback values come in as providers. Only the small pieces that show them (time labels, the bar,
 * the play button) read them, so the 250ms engine snapshots never recompose the whole layout.
 */
@Composable
internal fun CinematicPlayerControls(
    title: String,
    seasonNumber: Int?,
    episodeNumber: Int?,
    episodeTitle: String?,
    badges: List<StreamBadge>,
    snapshot: () -> PlayerPlaybackSnapshot,
    displayedPositionMs: () -> Long,
    metrics: PlayerLayoutMetrics,
    resizeMode: PlayerResizeMode,
    horizontalSafePadding: Dp,
    showPlaybackControls: Boolean,
    parentalWarnings: List<ParentalWarning>,
    showParentalGuide: Boolean,
    onParentalGuideAnimationComplete: () -> Unit,
    chapters: List<PlayerChapter>,
    previewFrames: SeekPreviewFrames?,
    onInteraction: () -> Unit,
    onAutoHidePausedChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onLockToggle: () -> Unit,
    onPartyClick: (() -> Unit)?,
    partyActive: Boolean,
    onSwitchEngineClick: (() -> Unit)?,
    onTogglePlayback: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onScrubChange: (Long) -> Unit,
    onScrubFinished: (Long) -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onSubtitleClick: () -> Unit,
    onAudioClick: () -> Unit,
    onEpisodesClick: (() -> Unit)?,
    onSourcesClick: (() -> Unit)?,
    onChaptersClick: (() -> Unit)?,
    onNextEpisodeClick: (() -> Unit)?,
    onResizeModeClick: () -> Unit,
    onOpenInExternalPlayer: (() -> Unit)?,
    onStreamInfoClick: () -> Unit,
    onVideoSettingsClick: (() -> Unit)?,
    onSubmitIntroClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var openPanel by remember { mutableStateOf<CinematicPanel?>(null) }
    val currentOnAutoHidePausedChange by rememberUpdatedState(onAutoHidePausedChange)
    LaunchedEffect(openPanel) { currentOnAutoHidePausedChange(openPanel != null) }
    DisposableEffect(Unit) {
        onDispose { currentOnAutoHidePausedChange(false) }
    }
    val closePanel = {
        openPanel = null
        onInteraction()
    }

    Box(modifier = modifier.fillMaxSize()) {
        CinematicScrim(showPlaybackControls = showPlaybackControls)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalSafePadding),
        ) {
            if (showPlaybackControls) {
                CinematicTopBar(
                    title = title,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    episodeTitle = episodeTitle,
                    badges = badges,
                    metrics = metrics,
                    onBack = onBack,
                    onPartyClick = onPartyClick,
                    partyActive = partyActive,
                    onSwitchEngineClick = onSwitchEngineClick,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeContent.only(WindowInsetsSides.Top))
                        .padding(horizontal = metrics.horizontalPadding / 2, vertical = 4.dp),
                )
            }
            ParentalGuideOverlay(
                warnings = parentalWarnings,
                isVisible = showParentalGuide,
                onAnimationComplete = onParentalGuideAnimationComplete,
                contentPadding = PaddingValues(horizontal = metrics.horizontalPadding, vertical = metrics.verticalPadding),
                modifier = Modifier.align(Alignment.TopStart),
            )

            if (showPlaybackControls) {
                CinematicCenterControls(
                    snapshot = snapshot,
                    metrics = metrics,
                    onSeekBack = {
                        onInteraction()
                        onSeekBack()
                    },
                    onSeekForward = {
                        onInteraction()
                        onSeekForward()
                    },
                    onTogglePlayback = {
                        onInteraction()
                        onTogglePlayback()
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = metrics.centerLift),
                )

                CinematicBottomBar(
                    snapshot = snapshot,
                    displayedPositionMs = displayedPositionMs,
                    metrics = metrics,
                    chapters = chapters,
                    previewFrames = previewFrames,
                    onScrubChange = onScrubChange,
                    onScrubFinished = {
                        onInteraction()
                        onScrubFinished(it)
                    },
                    actions = cinematicPrimaryActions(
                        snapshot = snapshot,
                        onSpeedClick = { openPanel = CinematicPanel.Speed },
                        onLockToggle = onLockToggle,
                        onEpisodesClick = onEpisodesClick,
                        onAudioClick = onAudioClick,
                        onSubtitleClick = onSubtitleClick,
                        onSourcesClick = onSourcesClick,
                        onNextEpisodeClick = onNextEpisodeClick,
                        onMoreClick = { openPanel = CinematicPanel.More },
                    ),
                    onInteraction = onInteraction,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(playerTimelineBottomInsets(metrics))
                        .padding(horizontal = metrics.horizontalPadding),
                )
            }
        }

        val moreActions = cinematicMoreActions(
            resizeMode = resizeMode,
            onChaptersClick = onChaptersClick,
            onResizeModeClick = onResizeModeClick,
            onOpenInExternalPlayer = onOpenInExternalPlayer,
            onStreamInfoClick = onStreamInfoClick,
            onVideoSettingsClick = onVideoSettingsClick,
            onSubmitIntroClick = onSubmitIntroClick,
        )
        CinematicSpeedPanel(
            visible = openPanel == CinematicPanel.Speed,
            currentSpeed = { snapshot().playbackSpeed },
            onSpeedSelected = { speed ->
                onSpeedSelected(speed)
                closePanel()
            },
            onDismiss = closePanel,
        )
        CinematicActionsPanel(
            visible = openPanel == CinematicPanel.More,
            actions = moreActions,
            onActionSelected = { action ->
                closePanel()
                action.onClick()
            },
            onDismiss = closePanel,
        )
    }
}

/** A light dim over the whole picture plus deeper gradients behind the top and bottom bars. */
@Composable
private fun CinematicScrim(showPlaybackControls: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val topHeight = minOf(size.height * 0.34f, 180.dp.toPx())
                val bottomHeight = minOf(size.height * 0.48f, 260.dp.toPx())
                val top = Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                    startY = 0f,
                    endY = topHeight,
                )
                val bottom = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                    startY = size.height - bottomHeight,
                    endY = size.height,
                )
                onDrawBehind {
                    if (showPlaybackControls) {
                        drawRect(Color.Black.copy(alpha = 0.22f))
                        drawRect(bottom, topLeft = Offset(0f, size.height - bottomHeight), size = Size(size.width, bottomHeight))
                    }
                    drawRect(top, size = Size(size.width, topHeight))
                }
            },
    )
}

@Composable
private fun CinematicTopBar(
    title: String,
    seasonNumber: Int?,
    episodeNumber: Int?,
    episodeTitle: String?,
    badges: List<StreamBadge>,
    metrics: PlayerLayoutMetrics,
    onBack: () -> Unit,
    onPartyClick: (() -> Unit)?,
    partyActive: Boolean,
    onSwitchEngineClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val typeScale = MaterialTheme.nuvioTypeScale
    val sideSlot = 56.dp * maxOf(1, listOfNotNull(onPartyClick, onSwitchEngineClick).size)
    Box(modifier = modifier.heightIn(min = 56.dp)) {
        NuvioBackButton(
            onClick = onBack,
            containerColor = Color.Transparent,
            contentColor = Color.White,
            buttonSize = 48.dp,
            iconSize = 26.dp,
            contentDescription = stringResource(Res.string.compose_player_close),
            modifier = Modifier.align(Alignment.CenterStart),
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = sideSlot),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val episodeLine = if (seasonNumber != null && episodeNumber != null) {
                val code = stringResource(Res.string.compose_player_episode_code_full, seasonNumber, episodeNumber)
                val displayTitle = localizedEpisodeTitle(episodeTitle, episodeNumber)
                if (displayTitle.isNullOrBlank()) code else "$code  •  $displayTitle"
            } else {
                null
            }
            Text(
                text = title,
                color = Color.White,
                style = typeScale.titleMd.copy(
                    fontSize = metrics.titleSize,
                    lineHeight = metrics.titleSize * 1.2f,
                    fontWeight = FontWeight.SemiBold,
                    shadow = ControlShadow,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (episodeLine != null) {
                Text(
                    text = episodeLine,
                    color = Color.White.copy(alpha = 0.82f),
                    style = typeScale.bodyMd.copy(fontSize = metrics.episodeInfoSize, shadow = ControlShadow),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            if (badges.isNotEmpty()) {
                PlayerBadges(badges = badges, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onSwitchEngineClick != null) {
                CinematicIconButton(
                    icon = Icons.Rounded.SwapHoriz,
                    contentDescription = stringResource(Res.string.cd_switch_player_engine),
                    onClick = onSwitchEngineClick,
                )
            }
            if (onPartyClick != null) {
                CinematicIconButton(
                    icon = Icons.Rounded.Groups,
                    contentDescription = stringResource(Res.string.party_title),
                    onClick = onPartyClick,
                    tint = if (partyActive) MaterialTheme.colorScheme.primary else Color.White,
                )
            }
        }
    }
}

@Composable
private fun CinematicCenterControls(
    snapshot: () -> PlayerPlaybackSnapshot,
    metrics: PlayerLayoutMetrics,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onTogglePlayback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentSnapshot by rememberUpdatedState(snapshot)
    // Only changes of these two flags recompose the buttons, not every position update.
    val isPlaying by remember { derivedStateOf { currentSnapshot().isPlaying } }
    val isBuffering by remember { derivedStateOf { currentSnapshot().isLoading } }
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val entrance by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "cinematicCenterEntrance",
    )
    val seekIconSize = metrics.playIconSize + 4.dp
    val playIconSize = metrics.playIconSize * 1.5f

    // Back stays on the left and forward on the right in every locale, like the timeline.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier.graphicsLayer {
                val scale = 0.9f + 0.1f * entrance
                scaleX = scale
                scaleY = scale
                alpha = entrance
            },
            horizontalArrangement = Arrangement.spacedBy(metrics.centerGap * 1.15f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CinematicSeekButton(
                icon = Icons.Rounded.Replay10,
                contentDescription = stringResource(Res.string.compose_player_seek_back_10),
                iconSize = seekIconSize,
                rotationDirection = -1f,
                onClick = onSeekBack,
            )
            CinematicPressable(
                onClick = onTogglePlayback,
                contentDescription = stringResource(
                    if (isPlaying) Res.string.compose_action_pause else Res.string.detail_btn_play,
                ),
                size = playIconSize + 28.dp,
            ) {
                if (isBuffering) {
                    NuvioLoadingIndicator(modifier = Modifier.size(playIconSize), size = playIconSize)
                } else {
                    Crossfade(targetState = isPlaying, animationSpec = tween(160), label = "cinematicPlayPause") { playing ->
                        Icon(
                            painter = appIconPainter(if (playing) AppIconResource.PlayerPause else AppIconResource.PlayerPlay),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(playIconSize),
                        )
                    }
                }
            }
            CinematicSeekButton(
                icon = Icons.Rounded.Forward10,
                contentDescription = stringResource(Res.string.compose_player_seek_forward_10),
                iconSize = seekIconSize,
                rotationDirection = 1f,
                onClick = onSeekForward,
            )
        }
    }
}

/** A seek button whose circular arrow turns briefly in its direction on every tap. */
@Composable
private fun CinematicSeekButton(
    icon: ImageVector,
    contentDescription: String,
    iconSize: Dp,
    rotationDirection: Float,
    onClick: () -> Unit,
) {
    val rotation = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    CinematicPressable(
        onClick = {
            onClick()
            scope.launch {
                rotation.snapTo(0f)
                rotation.animateTo(28f * rotationDirection, tween(durationMillis = 110))
                rotation.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
            }
        },
        contentDescription = contentDescription,
        size = iconSize + 24.dp,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer { rotationZ = rotation.value },
        )
    }
}

/** A round touch target that shrinks slightly and shows a soft halo while pressed. */
@Composable
private fun CinematicPressable(
    onClick: () -> Unit,
    contentDescription: String,
    size: Dp,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(durationMillis = if (pressed) 70 else 160),
        label = "cinematicPress",
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                val scale = 1f - 0.1f * press
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .drawWithCache {
                onDrawBehind {
                    if (press > 0f) drawCircle(Color.White.copy(alpha = 0.14f * press))
                }
            }
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun CinematicBottomBar(
    snapshot: () -> PlayerPlaybackSnapshot,
    displayedPositionMs: () -> Long,
    metrics: PlayerLayoutMetrics,
    chapters: List<PlayerChapter>,
    previewFrames: SeekPreviewFrames?,
    onScrubChange: (Long) -> Unit,
    onScrubFinished: (Long) -> Unit,
    actions: List<CinematicAction>,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        if (chapters.isNotEmpty()) {
            CinematicChapterTitle(chapters = chapters, positionMs = displayedPositionMs)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CinematicTimeLabel(
                text = { formatPlaybackTime(displayedPositionMs()) },
                fontSize = metrics.timeSize,
            )
            CinematicTimeline(
                durationMs = { snapshot().durationMs },
                positionMs = displayedPositionMs,
                bufferedPositionMs = { snapshot().bufferedPositionMs },
                onScrubChange = onScrubChange,
                onScrubFinished = onScrubFinished,
                chapters = chapters,
                previewFrames = previewFrames,
                modifier = Modifier.weight(1f),
            )
            CinematicTimeLabel(
                text = { formatRemainingPlaybackTime(displayedPositionMs(), snapshot().durationMs) },
                fontSize = metrics.timeSize,
            )
        }
        CinematicActionRow(actions = actions, onInteraction = onInteraction)
    }
}

@Composable
private fun CinematicChapterTitle(
    chapters: List<PlayerChapter>,
    positionMs: () -> Long,
) {
    val currentPosition by rememberUpdatedState(positionMs)
    // Recomposes only when playback crosses into another chapter.
    val index by remember(chapters) { derivedStateOf { PlayerChapters.indexAt(chapters, currentPosition()) } }
    PlayerChapterTitle(
        chapters = chapters,
        positionMs = chapters.getOrNull(index)?.startMs ?: -1L,
        modifier = Modifier.padding(start = 52.dp),
    )
}

internal data class CinematicAction(
    val label: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val painter: Painter? = null,
    val emphasized: Boolean = false,
)

@Composable
private fun cinematicPrimaryActions(
    snapshot: () -> PlayerPlaybackSnapshot,
    onSpeedClick: () -> Unit,
    onLockToggle: () -> Unit,
    onEpisodesClick: (() -> Unit)?,
    onAudioClick: () -> Unit,
    onSubtitleClick: () -> Unit,
    onSourcesClick: (() -> Unit)?,
    onNextEpisodeClick: (() -> Unit)?,
    onMoreClick: () -> Unit,
): List<CinematicAction> {
    val currentSnapshot by rememberUpdatedState(snapshot)
    val speed by remember { derivedStateOf { currentSnapshot().playbackSpeed } }
    return listOfNotNull(
        CinematicAction(
            label = stringResource(Res.string.cinematic_speed_label, formatPlaybackSpeedLabel(speed)),
            onClick = onSpeedClick,
            icon = Icons.Rounded.Speed,
        ),
        CinematicAction(stringResource(Res.string.cinematic_lock), onLockToggle, icon = Icons.Rounded.Lock),
        onEpisodesClick?.let {
            CinematicAction(
                stringResource(Res.string.compose_player_episodes), it,
                painter = appIconPainter(AppIconResource.PlayerEpisodes),
            )
        },
        CinematicAction(
            stringResource(Res.string.compose_player_audio), onAudioClick,
            painter = appIconPainter(AppIconResource.PlayerAudioFilled),
        ),
        CinematicAction(
            stringResource(Res.string.compose_player_subtitles), onSubtitleClick,
            painter = appIconPainter(AppIconResource.PlayerSubtitles),
        ),
        onSourcesClick?.let {
            CinematicAction(
                stringResource(Res.string.compose_player_sources), it,
                painter = appIconPainter(AppIconResource.PlayerSource),
            )
        },
        onNextEpisodeClick?.let {
            CinematicAction(
                stringResource(Res.string.cinematic_next_episode_short), it,
                icon = Icons.Rounded.SkipNext,
                emphasized = true,
            )
        },
        CinematicAction(stringResource(Res.string.cinematic_more), onMoreClick, icon = Icons.Rounded.MoreHoriz),
    )
}

@Composable
private fun cinematicMoreActions(
    resizeMode: PlayerResizeMode,
    onChaptersClick: (() -> Unit)?,
    onResizeModeClick: () -> Unit,
    onOpenInExternalPlayer: (() -> Unit)?,
    onStreamInfoClick: () -> Unit,
    onVideoSettingsClick: (() -> Unit)?,
    onSubmitIntroClick: (() -> Unit)?,
): List<CinematicAction> = listOfNotNull(
    onChaptersClick?.let {
        CinematicAction(stringResource(Res.string.compose_player_chapters), it, icon = Icons.AutoMirrored.Rounded.Toc)
    },
    CinematicAction(
        stringResource(resizeMode.labelRes), onResizeModeClick,
        painter = appIconPainter(AppIconResource.PlayerAspectRatio),
    ),
    onOpenInExternalPlayer?.let {
        CinematicAction(stringResource(Res.string.streams_open_external_player), it, icon = Icons.AutoMirrored.Rounded.OpenInNew)
    },
    CinematicAction(stringResource(Res.string.cd_stream_info), onStreamInfoClick, icon = Icons.Rounded.Info),
    onVideoSettingsClick?.let {
        CinematicAction(stringResource(Res.string.player_action_video_settings), it, icon = Icons.Rounded.Build)
    },
    onSubmitIntroClick?.let {
        CinematicAction(stringResource(Res.string.submit_intro_action), it, icon = Icons.Rounded.Flag)
    },
)

/**
 * The labelled action row. Wide screens spread the actions evenly with their labels; narrow
 * (portrait) screens show icons only and scroll if they still do not fit.
 */
@Composable
private fun CinematicActionRow(
    actions: List<CinematicAction>,
    onInteraction: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val showLabels = maxWidth >= 600.dp
        if (showLabels) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.forEach { action ->
                    CinematicActionButton(action = action, showLabel = true, onInteraction = onInteraction)
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.forEach { action ->
                    CinematicActionButton(action = action, showLabel = false, onInteraction = onInteraction)
                }
            }
        }
    }
}

@Composable
private fun CinematicActionButton(
    action: CinematicAction,
    showLabel: Boolean,
    onInteraction: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(durationMillis = if (pressed) 60 else 150),
        label = "cinematicActionPress",
    )
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .graphicsLayer {
                val scale = 1f - 0.06f * press
                scaleX = scale
                scaleY = scale
                alpha = 1f - 0.25f * press
            }
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = action.label,
            ) {
                onInteraction()
                action.onClick()
            }
            .then(
                if (action.emphasized && showLabel) {
                    Modifier
                        .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                } else {
                    Modifier
                },
            )
            .padding(horizontal = if (showLabel) 10.dp else 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val iconModifier = Modifier.size(22.dp)
        val description = if (showLabel) null else action.label
        when {
            action.painter != null -> Icon(action.painter, description, tint = Color.White, modifier = iconModifier)
            action.icon != null -> Icon(action.icon, description, tint = Color.White, modifier = iconModifier)
        }
        if (showLabel) {
            Text(
                text = action.label,
                color = Color.White,
                style = MaterialTheme.nuvioTypeScale.labelSm.copy(
                    fontSize = 13.sp,
                    fontWeight = if (action.emphasized) FontWeight.Bold else FontWeight.SemiBold,
                    shadow = ControlShadow,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun CinematicIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    CinematicPressable(onClick = onClick, contentDescription = contentDescription, size = 48.dp) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
    }
}

/** Full-screen speed picker: a title and one large choice per speed, current one checked. */
@Composable
private fun CinematicSpeedPanel(
    visible: Boolean,
    currentSpeed: () -> Float,
    onSpeedSelected: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    PlayerOverlayScaffold(visible = visible, onDismiss = onDismiss) {
        val selected = currentSpeed()
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                text = stringResource(Res.string.compose_player_speed),
                color = Color.White,
                style = MaterialTheme.nuvioTypeScale.titleLg.copy(fontWeight = FontWeight.Bold),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CinematicPlaybackSpeeds.forEach { speed ->
                    val isSelected = kotlin.math.abs(speed - selected) < 0.01f
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) Color.White else Color.White.copy(alpha = 0.08f))
                            .clickable(role = Role.RadioButton) { onSpeedSelected(speed) }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = formatPlaybackSpeedLabel(speed),
                            color = if (isSelected) Color.Black else Color.White,
                            style = MaterialTheme.nuvioTypeScale.titleSm.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }
    }
}

/** Full-screen list of the less used actions. */
@Composable
private fun CinematicActionsPanel(
    visible: Boolean,
    actions: List<CinematicAction>,
    onActionSelected: (CinematicAction) -> Unit,
    onDismiss: () -> Unit,
) {
    PlayerOverlayScaffold(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(Res.string.cinematic_more),
                color = Color.White,
                style = MaterialTheme.nuvioTypeScale.titleLg.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(bottom = 12.dp),
            )
            actions.forEach { action ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onActionSelected(action) }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val iconModifier = Modifier.size(24.dp)
                    when {
                        action.painter != null -> Icon(action.painter, null, tint = Color.White, modifier = iconModifier)
                        action.icon != null -> Icon(action.icon, null, tint = Color.White, modifier = iconModifier)
                        else -> Spacer(iconModifier)
                    }
                    Text(
                        text = action.label,
                        color = Color.White,
                        style = MaterialTheme.nuvioTypeScale.bodyLg.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
