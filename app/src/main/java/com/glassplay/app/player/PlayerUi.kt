package com.glassplay.app.player

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import coil3.compose.AsyncImage
import com.glassplay.app.Graph
import com.glassplay.app.data.RankedStream
import com.glassplay.app.data.StreamChoices
import com.glassplay.app.data.SubtitleBackground
import com.glassplay.app.data.SubtitleStyle
import com.glassplay.app.torrent.TorrentStatus
import com.glassplay.app.ui.components.GlassButton
import com.glassplay.app.ui.components.SweepLine
import com.glassplay.app.ui.components.bounceClick
import com.glassplay.app.ui.components.formatBytes
import com.glassplay.app.ui.components.formatClock
import com.glassplay.app.ui.components.formatRate
import com.glassplay.app.ui.components.noRippleClick
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Marquee
import com.glassplay.app.ui.theme.glassDark
import kotlinx.coroutines.delay

/** How the video fills the screen; pinch or the size button switches between them. */
private enum class VideoFit(val label: String, val mode: Int, val icon: ImageVector) {
    FIT("Fit to screen", AspectRatioFrameLayout.RESIZE_MODE_FIT, Icons.Rounded.FitScreen),
    ZOOM("Fill screen", AspectRatioFrameLayout.RESIZE_MODE_ZOOM, Icons.Rounded.ZoomOutMap),
    STRETCH("Stretch", AspectRatioFrameLayout.RESIZE_MODE_FILL, Icons.Rounded.AspectRatio),
}

private val White70 = Color.White.copy(alpha = 0.7f)
private val White50 = Color.White.copy(alpha = 0.5f)

@OptIn(UnstableApi::class)
@Composable
internal fun PlayerScreen(
    player: ExoPlayer,
    req: PlayRequest,
    isTorrent: Boolean,
    starting: Boolean,
    error: String?,
    rescue: RankedStream?,
    onSwitchStream: (RankedStream) -> Unit,
    onKeepStream: () -> Unit,
    onBack: () -> Unit,
) {
    var controls by remember { mutableStateOf(true) }
    var panel by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var started by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var fit by remember { mutableStateOf(VideoFit.FIT) }
    var hint by remember { mutableStateOf<String?>(null) }
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var buffered by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf<Long?>(null) }
    // Double-tap seeking: which side, and how far so far.
    var seekSide by remember { mutableIntStateOf(0) }
    var seekAmount by remember { mutableIntStateOf(0) }
    var tracksVersion by remember { mutableIntStateOf(0) }
    val torrentStatus by Graph.torrents.status.collectAsState()
    val status = req.torrent?.let { torrentStatus[it.infoHash] }
    val subtitleStyle by Graph.settings.subtitles.collectAsState()

    fun touch() {
        lastTouch = System.currentTimeMillis()
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE
                if (playbackState == Player.STATE_READY) started = true
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onTracksChanged(tracks: Tracks) {
                tracksVersion++
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    // The clock: read the player a few times a second.
    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition
            duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
            buffered = player.bufferedPosition
            delay(250)
        }
    }
    // Controls fade away while the film plays and nobody's touching anything.
    LaunchedEffect(controls, lastTouch, playing, panel, scrubbing) {
        if (controls && playing && !panel && scrubbing == null) {
            delay(3_500)
            controls = false
        }
    }
    LaunchedEffect(hint) {
        if (hint != null) {
            delay(1_100)
            hint = null
        }
    }
    LaunchedEffect(seekSide, seekAmount) {
        if (seekSide != 0) {
            delay(700)
            seekSide = 0
            seekAmount = 0
        }
    }
    val setFit: (VideoFit) -> Unit = {
        fit = it
        hint = it.label
    }
    fun seekBy(ms: Long) {
        val target = (player.currentPosition + ms).coerceIn(0L, if (duration > 0) duration else Long.MAX_VALUE)
        player.seekTo(target)
        position = target
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                }
            },
            update = {
                it.resizeMode = fit.mode
                applySubtitleStyle(it, subtitleStyle)
            },
        )

        // Gestures: tap shows or hides the controls, double-tap a side skips 10 seconds,
        // pinch fills or fits the screen.
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            controls = !controls
                            touch()
                        },
                        onDoubleTap = { offset ->
                            val forward = offset.x > size.width / 2
                            val side = if (forward) 1 else -1
                            seekAmount = if (seekSide == side) seekAmount + 10 else 10
                            seekSide = side
                            seekBy(if (forward) 10_000 else -10_000)
                        },
                    )
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var zoom = 1f
                        var pinched = false
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.size > 1) {
                                pinched = true
                                zoom *= event.calculateZoom()
                            }
                        } while (event.changes.any { it.pressed })
                        if (pinched) {
                            if (zoom > 1.12f) setFit(VideoFit.ZOOM) else if (zoom < 0.9f) setFit(VideoFit.FIT)
                        }
                    }
                }
        ) {
            // Double-tap feedback: a soft half-moon on that side with the seconds skipped.
            AnimatedVisibility(
                visible = seekSide != 0,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(300)),
                modifier = Modifier.align(if (seekSide >= 0) Alignment.CenterEnd else Alignment.CenterStart),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .width(maxWidth * 0.32f)
                        .background(
                            Brush.horizontalGradient(
                                if (seekSide > 0) listOf(Color.Transparent, Color.White.copy(alpha = 0.12f))
                                else listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(if (seekSide > 0) Icons.Rounded.Forward10 else Icons.Rounded.Replay10, null, tint = Color.White, modifier = Modifier.size(34.dp))
                        Text("${seekAmount}s", style = GlassType.callout, color = Color.White)
                    }
                }
            }
        }

        // ---------- Controls ----------
        val showControls = controls && started && error == null
        AnimatedVisibility(showControls, enter = fadeIn(tween(200)), exit = fadeOut(tween(300))) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.7f),
                        0.25f to Color.Transparent,
                        0.65f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.8f),
                    )
                )
            )
        }
        AnimatedVisibility(
            showControls,
            modifier = Modifier.align(Alignment.TopStart),
            enter = fadeIn() + slideInVertically { -it / 3 },
            exit = fadeOut() + slideOutVertically { -it / 3 },
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(req.name, style = GlassType.title3, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    req.subtitle?.let { Text(it, style = GlassType.footnote, color = White70, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                RoundButton(Icons.Rounded.ClosedCaption, "Subtitles and audio", {
                    panel = true
                    touch()
                })
                Spacer(Modifier.width(10.dp))
                RoundButton(fit.icon, "Video size: ${fit.label}", {
                    setFit(VideoFit.entries[(fit.ordinal + 1) % VideoFit.entries.size])
                    touch()
                })
            }
        }
        AnimatedVisibility(
            showControls,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(44.dp)) {
                RoundButton(Icons.Rounded.Replay10, "Back 10 seconds", {
                    seekBy(-10_000)
                    touch()
                }, size = 54)
                PlayPause(playing = playing, buffering = buffering && started) {
                    if (player.isPlaying) player.pause() else player.play()
                    touch()
                }
                RoundButton(Icons.Rounded.Forward10, "Forward 10 seconds", {
                    seekBy(10_000)
                    touch()
                }, size = 54)
            }
        }
        AnimatedVisibility(
            showControls,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it / 3 },
            exit = fadeOut() + slideOutVertically { it / 3 },
        ) {
            Column(Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, bottom = 20.dp)) {
                if (isTorrent && status != null && buffering) {
                    Text(
                        "Buffering   ${status.peers} peers   ${formatRate(status.downloadRate.toLong())}",
                        style = GlassType.caption,
                        color = White70,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                SeekBar(
                    position = scrubbing ?: position,
                    buffered = buffered,
                    duration = duration,
                    onScrub = {
                        scrubbing = it
                        touch()
                    },
                    onScrubEnd = {
                        scrubbing?.let { target ->
                            player.seekTo(target)
                            position = target
                        }
                        scrubbing = null
                        touch()
                    },
                )
                Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Text(formatClock(scrubbing ?: position), style = GlassType.caption, color = Color.White)
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (duration > 0) "-${formatClock(duration - (scrubbing ?: position))}" else "",
                        style = GlassType.caption,
                        color = White70,
                    )
                }
            }
        }

        // A spinner only when buffering with the controls hidden.
        if (started && buffering && !showControls && error == null) {
            BufferRing(Modifier.align(Alignment.Center))
        }

        AnimatedVisibility(hint != null, modifier = Modifier.align(Alignment.Center), enter = fadeIn(), exit = fadeOut()) {
            Text(
                hint.orEmpty(),
                style = GlassType.headline,
                color = Color.White,
                modifier = Modifier.glassDark(CircleShape).padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }

        // ---------- Subtitles, audio and speed ----------
        AnimatedVisibility(
            panel,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)).noRippleClick { panel = false })
        }
        AnimatedVisibility(
            panel,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(tween(320)) { it } + fadeIn(),
            exit = slideOutHorizontally(tween(260)) { it } + fadeOut(),
        ) {
            TracksPanel(player, tracksVersion, onClose = { panel = false })
        }

        // ---------- Loading, stall and error ----------
        AnimatedVisibility(
            visible = error == null && (starting || !started),
            enter = fadeIn(),
            exit = fadeOut(tween(700)),
        ) {
            LoadingScreen(req, isTorrent, status, onBack)
        }

        AnimatedVisibility(
            visible = rescue != null && error == null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            rescue?.let { next ->
                Card(Modifier.padding(bottom = 100.dp)) {
                    Text("This stream keeps stopping", style = GlassType.title3, color = Color.White)
                    Spacer(Modifier.height(4.dp))
                    Text("Switch to ${next.summary} and carry on from here?", style = GlassType.footnote, color = White70)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassButton("Keep this one", onClick = onKeepStream, contentColor = Color.White, fill = Color.White.copy(alpha = 0.12f), modifier = Modifier.weight(1f))
                        GlassButton("Switch", onClick = { onSwitchStream(next) }, primary = true, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        error?.let { msg ->
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                Card {
                    Text("This stream won't play", style = GlassType.title1, color = Color.White)
                    Spacer(Modifier.height(6.dp))
                    Text(msg, style = GlassType.subhead, color = White70)
                    Spacer(Modifier.height(18.dp))
                    val next = remember(msg) { StreamChoices.next(req.videoId) }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassButton("Choose another", onClick = onBack, contentColor = Color.White, fill = Color.White.copy(alpha = 0.12f), modifier = Modifier.weight(1f))
                        if (next != null) {
                            GlassButton("Try ${next.summary.substringBefore("  ").ifBlank { "the next" }}", onClick = { onSwitchStream(next) }, primary = true, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .widthIn(max = 460.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF141826).copy(alpha = 0.96f))
            .padding(22.dp)
    ) { content() }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit, size: Int = 46) {
    Box(
        Modifier
            .bounceClick(0.86f, onClick = onClick)
            .size(size.dp)
            .glassDark(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size((size * 0.5f).dp))
    }
}

/** The big round button; a ring turns around it while the video waits for data. */
@Composable
private fun PlayPause(playing: Boolean, buffering: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .bounceClick(0.88f, onClick = onClick)
            .size(78.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        if (buffering) BufferRing(Modifier.size(78.dp))
        Crossfade(playing, label = "playPause") { p ->
            Icon(if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (p) "Pause" else "Play", tint = Color.White, modifier = Modifier.size(40.dp))
        }
    }
}

@Composable
private fun BufferRing(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "ring")
    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1_000, easing = LinearEasing)), label = "ringAngle")
    Canvas(modifier.size(64.dp)) {
        drawArc(
            Brush.sweepGradient(listOf(Color.Transparent, Marquee)),
            startAngle = angle,
            sweepAngle = 300f,
            useCenter = false,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
    }
}

/** Played (amber), loaded (light) and the rest; the thumb grows while you drag it. */
@Composable
private fun SeekBar(position: Long, buffered: Long, duration: Long, onScrub: (Long) -> Unit, onScrubEnd: () -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    var widthPx by remember { mutableFloatStateOf(1f) }
    val thumb by animateDpAsState(if (dragging) 18.dp else 12.dp, label = "thumb")
    val track by animateDpAsState(if (dragging) 6.dp else 4.dp, label = "track")
    fun at(x: Float) = if (duration > 0) ((x / widthPx).coerceIn(0f, 1f) * duration).toLong() else 0L
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(duration) {
                widthPx = size.width.toFloat()
                detectTapGestures { o ->
                    onScrub(at(o.x))
                    onScrubEnd()
                }
            }
            .pointerInput(duration) {
                widthPx = size.width.toFloat()
                detectHorizontalDragGestures(
                    onDragStart = { o ->
                        dragging = true
                        onScrub(at(o.x))
                    },
                    onDragEnd = {
                        dragging = false
                        onScrubEnd()
                    },
                    onDragCancel = {
                        dragging = false
                        onScrubEnd()
                    },
                    onHorizontalDrag = { change, _ -> onScrub(at(change.position.x)) },
                )
            }
    ) {
        val h = track.toPx()
        val y = size.height / 2 - h / 2
        val r = CornerRadius(h / 2)
        fun frac(v: Long) = if (duration > 0) (v.toFloat() / duration).coerceIn(0f, 1f) else 0f
        drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(0f, y), Size(size.width, h), r)
        drawRoundRect(Color.White.copy(alpha = 0.4f), Offset(0f, y), Size(size.width * frac(buffered), h), r)
        val px = size.width * frac(position)
        drawRoundRect(Marquee, Offset(0f, y), Size(px, h), r)
        drawCircle(Color.White, thumb.toPx() / 2, Offset(px, size.height / 2))
    }
}

/** Subtitles, audio tracks and playback speed, in a panel from the right. */
@OptIn(UnstableApi::class)
@Composable
private fun TracksPanel(player: ExoPlayer, version: Int, onClose: () -> Unit) {
    var refresh by remember { mutableIntStateOf(0) }
    val tracks = remember(version, refresh) { player.currentTracks }
    val params = remember(version, refresh) { player.trackSelectionParameters }
    val textOff = params.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
    val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
    val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    val anyTextSelected = textGroups.any { it.isSelected }

    fun choose(group: Tracks.Group, index: Int) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(group.type, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
            .build()
        refresh++
    }

    Column(
        Modifier
            .fillMaxHeight()
            .width(340.dp)
            .background(Color(0xFF111420).copy(alpha = 0.97f))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 22.dp)
            .noRippleClick { },
    ) {
        PanelHeading("Subtitles")
        Option("Off", selected = textOff || !anyTextSelected) {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            refresh++
        }
        textGroups.forEach { g ->
            for (i in 0 until g.length) {
                val f = g.getTrackFormat(i)
                Option(f.label ?: f.language?.let { PlayerActivity.languageName(it) } ?: "Subtitles ${i + 1}", selected = !textOff && g.isTrackSelected(i)) { choose(g, i) }
            }
        }
        if (textGroups.isEmpty()) Text("No subtitles found for this video.", style = GlassType.footnote, color = White50, modifier = Modifier.padding(vertical = 8.dp))

        if (audioGroups.sumOf { it.length } > 1) {
            Spacer(Modifier.height(18.dp))
            PanelHeading("Audio")
            audioGroups.forEach { g ->
                for (i in 0 until g.length) {
                    val f = g.getTrackFormat(i)
                    val name = listOfNotNull(
                        f.label ?: f.language?.let { PlayerActivity.languageName(it) },
                        f.channelCount.takeIf { it > 2 }?.let { if (it >= 6) "5.1" else "$it ch" },
                    ).joinToString("  ").ifBlank { "Track ${i + 1}" }
                    Option(name, selected = g.isTrackSelected(i)) { choose(g, i) }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        PanelHeading("Speed")
        val speed = remember(refresh) { player.playbackParameters.speed }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                val selected = kotlin.math.abs(speed - s) < 0.01f
                Text(
                    if (s == 1f) "1×" else "${s}×".replace(".0×", "×"),
                    style = GlassType.footnote,
                    color = if (selected) Color(0xFF1B1300) else Color.White,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) Marquee else Color.White.copy(alpha = 0.1f))
                        .noRippleClick {
                            player.setPlaybackSpeed(s)
                            refresh++
                        }
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        GlassButton("Done", onClick = onClose, contentColor = Color.White, fill = Color.White.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun PanelHeading(text: String) {
    Text(text, style = GlassType.title3, color = Color.White, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
private fun Option(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).noRippleClick(onClick).padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = GlassType.callout, color = if (selected) Marquee else Color.White, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (selected) Icon(Icons.Rounded.Check, null, tint = Marquee, modifier = Modifier.size(20.dp))
    }
}

/** Subtitles follow the viewer's settings rather than the file's own styling. */
@OptIn(UnstableApi::class)
private fun applySubtitleStyle(view: PlayerView, style: SubtitleStyle) {
    val subtitles = view.subtitleView ?: return
    subtitles.setApplyEmbeddedStyles(false)
    subtitles.setApplyEmbeddedFontSizes(false)
    val boxed = style.background != SubtitleBackground.SHADOW
    subtitles.setStyle(
        CaptionStyleCompat(
            style.textColor.argb,
            style.background.argb,
            android.graphics.Color.TRANSPARENT,
            if (boxed) CaptionStyleCompat.EDGE_TYPE_NONE else CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
            android.graphics.Color.BLACK,
            null,
        )
    )
    subtitles.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * style.size.scale)
}

/**
 * While the stream gets ready: the title's artwork, dimmed and slowly drifting, with the
 * name set large like an opening title card, and what's happening underneath.
 */
@Composable
private fun LoadingScreen(req: PlayRequest, isTorrent: Boolean, status: TorrentStatus?, onBack: () -> Unit) {
    val t = rememberInfiniteTransition(label = "loading")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")
    val stage = when {
        req.url.startsWith("file:") -> "Opening your download"
        !isTorrent -> "Connecting to the stream"
        status == null || status.peers == 0 -> "Looking for people sharing this"
        !status.hasMetadata -> "Getting the file list"
        else -> "Loading the first few minutes"
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            model = req.background ?: req.poster,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1.08f + 0.08f * drift
                    scaleX = s
                    scaleY = s
                    translationX = (drift - 0.5f) * size.width * 0.04f
                    alpha = 0.55f
                }
                .blur(6.dp),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.9f), 0.65f to Color.Black.copy(alpha = 0.45f), 1f to Color.Black.copy(alpha = 0.2f))
            )
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))))

        Box(Modifier.align(Alignment.TopStart).padding(horizontal = 28.dp, vertical = 18.dp)) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
        }

        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 48.dp, end = 48.dp, bottom = 40.dp)
                .widthIn(max = 620.dp)
        ) {
            req.subtitle?.let {
                Text(it, style = GlassType.callout, color = Marquee, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
            }
            Text(req.name, style = GlassType.hero, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(22.dp))
            SweepLine(Modifier.width(320.dp))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text(stage, style = GlassType.callout, color = Color.White)
                if (isTorrent && status != null && status.peers > 0) {
                    Text("${status.peers} peer${if (status.peers == 1) "" else "s"}", style = GlassType.footnote, color = White70)
                    Text(formatRate(status.downloadRate.toLong()), style = GlassType.footnote, color = White70)
                    if (status.downloaded > 0) Text(formatBytes(status.downloaded), style = GlassType.footnote, color = White70)
                }
            }
            req.streamTitle?.let {
                Spacer(Modifier.height(6.dp))
                Text(it.replace('\n', ' '), style = GlassType.caption, color = White50, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
