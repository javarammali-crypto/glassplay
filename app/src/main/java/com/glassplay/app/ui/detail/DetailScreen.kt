package com.glassplay.app.ui.detail

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glassplay.app.Graph
import com.glassplay.app.data.DownloadState
import com.glassplay.app.data.MetaDetail
import com.glassplay.app.data.ResumePoint
import com.glassplay.app.data.Video
import com.glassplay.app.player.openLink
import com.glassplay.app.ui.components.ActionButton
import com.glassplay.app.ui.components.Artwork
import com.glassplay.app.ui.components.GlassButton
import com.glassplay.app.ui.components.GlassIconButton
import com.glassplay.app.ui.components.Loadable
import com.glassplay.app.ui.components.Placeholder
import com.glassplay.app.ui.components.ProgressLine
import com.glassplay.app.ui.components.bounceClick
import com.glassplay.app.ui.components.formatDuration
import com.glassplay.app.ui.components.noRippleClick
import com.glassplay.app.ui.theme.DarkPalette
import com.glassplay.app.ui.theme.ForceDark
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Hairline
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.Marquee
import com.glassplay.app.ui.theme.StarYellow
import com.glassplay.app.ui.theme.TextSecondary
import com.glassplay.app.ui.theme.TextTertiary
import com.glassplay.app.ui.theme.ambientColorOf
import com.glassplay.app.ui.theme.glassDark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class StreamTarget(val meta: MetaDetail, val video: Video?) {
    val videoId: String get() = video?.id ?: meta.id
}

/** Title pages are built around the artwork, so they stay dark in light mode too. */
@Composable
fun DetailScreen(type: String, id: String, autoPlay: Boolean, onBack: () -> Unit) {
    ForceDark { DetailPage(type, id, autoPlay, onBack) }
}

@Composable
private fun DetailPage(type: String, id: String, autoPlay: Boolean, onBack: () -> Unit) {
    val addons by Graph.addons.installed.collectAsState()
    var attempt by remember { mutableIntStateOf(0) }
    val meta by produceState<Loadable<MetaDetail>>(Loadable.Loading, type, id, addons.size, attempt) {
        value = try {
            Graph.addons.loadMeta(type, id)?.let { Loadable.Ready(it) }
                ?: Loadable.Error("None of your add-ons have details for this title.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Loadable.Error(e.message ?: "Couldn't load details")
        }
    }
    var streamTarget by remember { mutableStateOf<StreamTarget?>(null) }
    var autoTarget by remember { mutableStateOf<StreamTarget?>(null) }
    val autoPick by Graph.settings.autoPick.collectAsState()
    val play: (StreamTarget) -> Unit = { if (autoPick) autoTarget = it else streamTarget = it }

    // The page's light takes the colour of the artwork.
    var glow by remember { mutableStateOf(Color(0xFF2B3550)) }
    val glowAnimated by animateColorAsState(glow, tween(900), label = "detailGlow")

    Box(
        Modifier
            .fillMaxSize()
            .background(DarkPalette.background)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.radialGradient(
                    listOf(glowAnimated.copy(alpha = 0.38f), glowAnimated.copy(alpha = 0.1f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.55f),
                    radius = size.height * 0.7f,
                )
            )
        }
        when (val m = meta) {
            is Loadable.Loading -> DetailSkeleton()
            is Loadable.Error -> Column(
                Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("This title didn't open", style = GlassType.title1, color = Ink)
                Spacer(Modifier.height(8.dp))
                Text(m.message, style = GlassType.subhead, color = TextSecondary)
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton("Go back", onClick = onBack)
                    GlassButton("Try again", onClick = { attempt++ }, primary = true)
                }
            }
            is Loadable.Ready -> {
                val consumed = rememberSaveable(id) { mutableStateOf(false) }
                DetailContent(
                    m.data,
                    autoPick = autoPick,
                    onArtColor = { glow = it },
                    onPlay = play,
                    onChooseStream = { streamTarget = it },
                    onBack = onBack,
                    startPlaying = autoPlay && !consumed.value,
                    onStarted = { consumed.value = true },
                )
            }
        }
    }

    autoTarget?.let { target ->
        AutoPickDialog(
            target,
            onChooseMyself = {
                autoTarget = null
                streamTarget = target
            },
            onDismiss = { autoTarget = null },
        )
    }
    streamTarget?.let { target ->
        StreamSheet(target, onDismiss = { streamTarget = null })
    }
}

@Composable
private fun DetailContent(
    meta: MetaDetail,
    autoPick: Boolean,
    onArtColor: (Color) -> Unit,
    onPlay: (StreamTarget) -> Unit,
    onChooseStream: (StreamTarget) -> Unit,
    onBack: () -> Unit,
    startPlaying: Boolean,
    onStarted: () -> Unit,
) {
    val context = LocalContext.current
    val resume by Graph.resume.points.collectAsState()
    val downloads by Graph.downloads.items.collectAsState()
    val saved = remember(downloads, meta.id) {
        downloads.filter { it.metaId == meta.id && it.state == DownloadState.DONE }.map { it.videoId }.toSet()
    }
    val downloading = remember(downloads, meta.id) { downloads.any { it.metaId == meta.id && it.isActive } }

    val episodes = remember(meta) {
        meta.videos.sortedWith(compareBy<Video>({ if ((it.season ?: 0) == 0) Int.MAX_VALUE else it.season }, { it.episode ?: 0 }))
    }
    val seasons = remember(episodes) { episodes.map { it.season ?: 0 }.distinct() }
    val nextVideo = remember(meta, resume) { if (meta.isSeries) nextEpisode(episodes, resume) else null }
    var season by rememberSaveable(meta.id) { mutableIntStateOf(nextVideo?.season ?: seasons.firstOrNull() ?: 1) }
    var expanded by rememberSaveable(meta.id) { mutableStateOf(false) }

    LaunchedEffect(startPlaying) {
        if (startPlaying) {
            onStarted()
            onPlay(StreamTarget(meta, nextVideo))
        }
    }

    val list = rememberLazyListState()
    val density = LocalDensity.current
    val heroHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.62f).coerceIn(420.dp, 600.dp)
    val heroPx = with(density) { heroHeight.toPx() }
    val collapsed by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > heroPx * 0.7f } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 48.dp)) {
            item(key = "hero") {
                Hero(
                    meta,
                    height = heroHeight,
                    scrolledPx = { if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset else 0 },
                    onArtColor = onArtColor,
                )
            }

            item(key = "play") {
                val point = resume[nextVideo?.id ?: meta.id]
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                    GlassButton(
                        text = playLabel(nextVideo, point),
                        icon = Icons.Rounded.PlayArrow,
                        primary = true,
                        height = 54.dp,
                        onClick = { onPlay(StreamTarget(meta, nextVideo)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (point != null && point.durationMs > 0) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressLine(point.fraction, Modifier.weight(1f), height = 3.dp)
                            Spacer(Modifier.width(12.dp))
                            Text("${formatDuration(point.remainingMs)} left", style = GlassType.caption, color = TextSecondary)
                        }
                    }
                }
            }

            item(key = "actions") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ActionButton(
                        Icons.AutoMirrored.Rounded.FormatListBulleted,
                        if (autoPick) "Streams" else "All streams",
                        { onChooseStream(StreamTarget(meta, nextVideo)) },
                    )
                    ActionButton(
                        if (saved.isNotEmpty()) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                        when {
                            downloading -> "Saving"
                            saved.isNotEmpty() && !meta.isSeries -> "Saved"
                            else -> "Download"
                        },
                        { onChooseStream(StreamTarget(meta, nextVideo)) },
                        active = saved.isNotEmpty() || downloading,
                    )
                    meta.trailerYtId?.let { yt ->
                        ActionButton(Icons.Rounded.SmartDisplay, "Trailer", { openLink(context, "https://www.youtube.com/watch?v=$yt") })
                    }
                    if (meta.id.startsWith("tt")) {
                        ActionButton(Icons.Rounded.Share, "Share", {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "${meta.name}\nhttps://www.imdb.com/title/${meta.id}/")
                            }
                            context.startActivity(Intent.createChooser(send, "Share ${meta.name}"))
                        })
                    }
                }
            }

            meta.description?.let { desc ->
                item(key = "desc") {
                    Column(
                        Modifier
                            .padding(start = 20.dp, end = 20.dp, top = 22.dp)
                            .animateContentSize()
                            .noRippleClick { expanded = !expanded }
                    ) {
                        Text(
                            desc,
                            style = GlassType.body,
                            color = Ink.copy(alpha = 0.86f),
                            maxLines = if (expanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!expanded && desc.length > 140) {
                            Text("More", style = GlassType.callout, color = Marquee, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }

            if (meta.cast.isNotEmpty() || meta.directors.isNotEmpty()) {
                item(key = "credits") {
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (meta.cast.isNotEmpty()) Credit("Cast", meta.cast.take(6).joinToString(", "))
                        if (meta.directors.isNotEmpty()) Credit(if (meta.directors.size > 1) "Directors" else "Director", meta.directors.joinToString(", "))
                    }
                }
            }

            if (meta.isSeries) {
                item(key = "ep-title") {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 32.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text("Episodes", style = GlassType.title1, color = Ink, modifier = Modifier.weight(1f))
                        val count = episodes.count { (it.season ?: 0) == season }
                        Text("$count in ${seasonName(season).lowercase()}", style = GlassType.footnote, color = TextTertiary)
                    }
                }
                if (seasons.size > 1) {
                    item(key = "seasons") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(seasons, key = { it }) { s ->
                                SeasonTab(seasonName(s), selected = s == season, onClick = { season = s })
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
                val seasonEpisodes = episodes.filter { (it.season ?: 0) == season }
                items(seasonEpisodes, key = { "ep-" + it.id }) { v ->
                    EpisodeRow(
                        v,
                        resume = resume[v.id],
                        downloaded = v.id in saved,
                        isNext = v.id == nextVideo?.id,
                        modifier = Modifier.animateItem(),
                    ) { onPlay(StreamTarget(meta, v)) }
                }
            }
        }

        // A bar with the title fades in once the artwork has scrolled away.
        AnimatedVisibility(collapsed, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(DarkPalette.background.copy(alpha = 0.94f))
                    .statusBarsPadding()
                    .height(60.dp)
            ) {
                Text(
                    meta.name,
                    style = GlassType.headline,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 72.dp),
                )
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(0.5.dp).background(Hairline))
            }
        }
        GlassIconButton(
            Icons.AutoMirrored.Rounded.ArrowBack,
            "Back",
            onBack,
            modifier = Modifier.statusBarsPadding().padding(start = 14.dp, top = 8.dp),
        )
    }
}

@Composable
private fun Hero(meta: MetaDetail, height: androidx.compose.ui.unit.Dp, scrolledPx: () -> Int, onArtColor: (Color) -> Unit) {
    var logoFailed by remember(meta.logo) { mutableStateOf(false) }
    val bg = DarkPalette.background
    Box(Modifier.fillMaxWidth().height(height)) {
        Artwork(
            meta.background ?: meta.poster,
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val y = scrolledPx().toFloat()
                    translationY = y * 0.5f
                    alpha = (1f - y / size.height).coerceIn(0f, 1f)
                },
            contentDescription = meta.name,
            onLoaded = { bitmap ->
                if (bitmap != null) {
                    Graph.appScope.launch(Dispatchers.Default) {
                        val c = ambientColorOf(bitmap) ?: return@launch
                        withContext(Dispatchers.Main) { onArtColor(c) }
                    }
                }
            },
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.5f),
                    0.2f to Color.Transparent,
                    0.5f to Color.Transparent,
                    0.85f to bg.copy(alpha = 0.85f),
                    1f to bg,
                )
            )
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 22.dp)
        ) {
            if (meta.logo != null && !logoFailed) {
                AsyncImage(
                    model = meta.logo,
                    contentDescription = meta.name,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart,
                    onError = { logoFailed = true },
                    modifier = Modifier.fillMaxWidth(0.8f).heightIn(max = 120.dp).height(120.dp),
                )
            } else {
                Text(meta.name, style = GlassType.hero, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(14.dp))
            Facts(meta)
            if (meta.genres.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(meta.genres.take(3).joinToString("  /  "), style = GlassType.footnote, color = TextSecondary, maxLines = 1)
            }
        }
    }
}

/** Year, length, seasons and rating, spaced out rather than strung together. */
@Composable
private fun Facts(meta: MetaDetail) {
    val seasonsCount = meta.videos.mapNotNull { it.season }.filter { it > 0 }.distinct().size
    val facts = listOfNotNull(
        meta.releaseInfo,
        meta.runtime,
        if (meta.isSeries && seasonsCount > 0) "$seasonsCount season${if (seasonsCount > 1) "s" else ""}" else null,
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        meta.rating?.let { Text("★ $it", style = GlassType.callout, color = StarYellow) }
        facts.forEach { Text(it, style = GlassType.callout, color = Color.White.copy(alpha = 0.85f), maxLines = 1) }
    }
}

@Composable
private fun Credit(label: String, value: String) {
    Row {
        Text(label, style = GlassType.footnote, color = TextTertiary, modifier = Modifier.width(76.dp))
        Text(value, style = GlassType.footnote, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SeasonTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val fill by animateColorAsState(if (selected) Color.White else Color.White.copy(alpha = 0.08f), tween(200), label = "season")
    val fg by animateColorAsState(if (selected) DarkPalette.background else Color.White, tween(200), label = "seasonText")
    Text(
        label,
        style = GlassType.callout,
        color = fg,
        modifier = Modifier
            .bounceClick(0.93f, onClick = onClick)
            .clip(CircleShape)
            .background(fill)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

@Composable
private fun EpisodeRow(
    video: Video,
    resume: ResumePoint?,
    downloaded: Boolean,
    isNext: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .bounceClick(0.98f, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        val thumbShape = RoundedCornerShape(10.dp)
        Box(
            Modifier
                .width(140.dp)
                .aspectRatio(16f / 9f)
                .clip(thumbShape)
                .border(if (isNext) 1.5.dp else 0.5.dp, if (isNext) Marquee else Hairline, thumbShape)
        ) {
            Artwork(video.thumbnail, Modifier.fillMaxSize(), contentDescription = video.title)
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
                    .glassDark(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            if (resume != null && resume.fraction > 0f) {
                ProgressLine(
                    resume.fraction,
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    height = 3.dp,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${video.episode ?: ""}".ifBlank { "•" },
                    style = GlassType.title3.copy(fontFamily = com.glassplay.app.ui.theme.MarqueeFamily),
                    color = if (isNext) Marquee else TextTertiary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    video.title.ifBlank { "Episode ${video.episode ?: ""}".trim() },
                    style = GlassType.callout,
                    color = Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (downloaded) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Rounded.DownloadDone, "Downloaded", tint = TextSecondary, modifier = Modifier.size(16.dp))
                }
            }
            val sub = when {
                isNext && resume != null -> "Resume, ${formatDuration(resume.remainingMs)} left"
                isNext -> "Up next"
                else -> video.released?.take(10)?.let(::friendlyDate)
            }
            sub?.let {
                Text(it, style = GlassType.caption, color = if (isNext) Marquee else TextTertiary, modifier = Modifier.padding(top = 2.dp))
            }
            video.overview?.let {
                Text(
                    it,
                    style = GlassType.footnote,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun DetailSkeleton() {
    Column(Modifier.fillMaxSize()) {
        Placeholder(Modifier.fillMaxWidth().height(460.dp), RoundedCornerShape(0.dp))
        Spacer(Modifier.height(20.dp))
        Placeholder(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(54.dp), CircleShape)
        Spacer(Modifier.height(24.dp))
        repeat(3) {
            Placeholder(Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth(if (it == 2) 0.6f else 1f).height(14.dp), RoundedCornerShape(7.dp))
        }
    }
}

private fun seasonName(s: Int) = if (s == 0) "Specials" else "Season $s"

/** "2024-03-08" → "8 Mar 2024". */
private fun friendlyDate(iso: String): String = try {
    val d = java.time.LocalDate.parse(iso)
    "${d.dayOfMonth} ${d.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())} ${d.year}"
} catch (e: Exception) {
    iso
}

/** For a show: the episode last stopped part-way, otherwise the first episode. */
private fun nextEpisode(episodes: List<Video>, resume: Map<String, ResumePoint>): Video? {
    val ordered = episodes.filter { (it.season ?: 0) != 0 }.ifEmpty { episodes }
    if (ordered.isEmpty()) return null
    val started = ordered.filter { resume.containsKey(it.id) }.maxByOrNull { resume[it.id]!!.updatedAt }
    return started ?: ordered.first()
}

private fun playLabel(next: Video?, point: ResumePoint?): String {
    val ep = next?.label
    return when {
        point != null -> if (ep != null) "Resume $ep" else "Resume"
        ep != null -> "Play $ep"
        else -> "Play"
    }
}
