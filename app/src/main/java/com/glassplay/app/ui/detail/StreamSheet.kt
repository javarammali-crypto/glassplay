package com.glassplay.app.ui.detail

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.glassplay.app.Graph
import com.glassplay.app.data.RankedStream
import com.glassplay.app.data.StreamChoices
import com.glassplay.app.data.StreamFacts
import com.glassplay.app.data.StreamItem
import com.glassplay.app.data.StreamRanking
import com.glassplay.app.data.StreamResults
import com.glassplay.app.data.TorrentLink
import com.glassplay.app.player.openInExternalPlayer
import com.glassplay.app.player.openLink
import com.glassplay.app.player.playDownload
import com.glassplay.app.player.playStream
import com.glassplay.app.player.playbackContext
import com.glassplay.app.ui.components.GlassChip
import com.glassplay.app.ui.components.SweepLine
import com.glassplay.app.ui.components.Tag
import com.glassplay.app.ui.components.bounceClick
import com.glassplay.app.ui.components.noRippleClick
import com.glassplay.app.ui.theme.DarkPalette
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Hairline
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.Marquee
import com.glassplay.app.ui.theme.MarqueeFamily
import com.glassplay.app.ui.theme.TextSecondary
import com.glassplay.app.ui.theme.TextTertiary
import kotlinx.coroutines.CancellationException

private enum class QualityFilter(val label: String, val matches: (Int) -> Boolean) {
    ALL("All", { true }),
    UHD("4K", { it >= 2160 }),
    FHD("1080p", { it in 1080..1440 }),
    HD("720p", { it == 720 }),
    OTHER("Other", { it in 1..719 || it == 0 }),
}

/** Every stream your add-ons found, with what each one is and the best one marked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreamSheet(target: StreamTarget, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val downloads by Graph.downloads.items.collectAsState()
    val saved = remember(downloads, target) { Graph.downloads.completedFor(target.videoId) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val download: (StreamItem) -> Unit = { s ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val started = Graph.downloads.start(target.meta, target.video, s)
        Toast.makeText(
            context,
            if (started) "Downloading. You'll find it in Downloads." else "This stream is already in Downloads.",
            Toast.LENGTH_SHORT,
        ).show()
    }
    val results by produceState<StreamResults?>(null, target) {
        value = try {
            Graph.addons.loadStreams(target.meta.type, target.videoId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            StreamResults(emptyList(), 0, 0)
        }
    }
    val ranked = remember(results) {
        results?.let { r -> StreamRanking.rank(r.groups.flatMap { it.streams }, playbackContext(context, target.meta)) }.orEmpty()
    }
    val best = ranked.firstOrNull()?.takeIf { it.score > -20 }?.stream
    // Streams the player can't open itself (YouTube, outside links) go after the rest.
    val others = remember(results) {
        results?.groups?.flatMap { it.streams }?.filter { it.url == null && !it.isTorrent }.orEmpty()
    }
    var filter by remember { mutableStateOf(QualityFilter.ALL) }
    val available = remember(ranked) { QualityFilter.entries.filter { f -> f == QualityFilter.ALL || ranked.any { f.matches(it.facts.quality) } } }
    val shown = remember(ranked, filter) { ranked.filter { filter.matches(it.facts.quality) } }

    LaunchedEffect(target) {
        try {
            Graph.addons.loadSubtitles(target.meta.type, target.videoId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Subtitles are optional.
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DarkPalette.sheet,
        contentColor = Color.White,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.25f)) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    listOfNotNull(target.meta.name, target.video?.label).joinToString("  "),
                    style = GlassType.title1,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                target.video?.title?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = GlassType.subhead, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(14.dp))

            saved?.let { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .bounceClick(0.97f) {
                            onDismiss()
                            playDownload(context, item)
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .background(Marquee.copy(alpha = 0.12f))
                        .border(1.dp, Marquee.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.DownloadDone, null, tint = Marquee, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Play the downloaded copy", style = GlassType.callout, color = Ink)
                        Text("Saved on this phone, no internet needed", style = GlassType.caption, color = TextSecondary)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            val r = results
            when {
                r == null -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp)) {
                    Text("Asking your add-ons", style = GlassType.callout, color = TextSecondary)
                    Spacer(Modifier.height(12.dp))
                    SweepLine(Modifier.fillMaxWidth())
                }
                r.providers == 0 -> Message(
                    "No add-on offers streams",
                    "Install an add-on that provides streams from Settings, then come back here.",
                )
                ranked.isEmpty() && others.isEmpty() -> Message(
                    "No streams found",
                    r.groups.joinToString("\n") { g ->
                        when {
                            g.error != null -> "${g.addonName}: ${g.error}"
                            else -> "${g.addonName} had nothing for this. Some add-ons only return streams once they're configured."
                        }
                    }.ifEmpty { "Your add-ons didn't return anything for this title." },
                )
                else -> {
                    if (available.size > 2) {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(available) { f ->
                                val count = if (f == QualityFilter.ALL) ranked.size else ranked.count { f.matches(it.facts.quality) }
                                GlassChip("${f.label}  $count", selected = f == filter, onClick = { filter = f })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    LazyColumn(
                        Modifier.heightIn(max = 560.dp).nestedScroll(KeepScrollInList),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(shown) { rs ->
                            StreamRow(
                                ranked = rs,
                                recommended = rs.stream === best,
                                onPlay = {
                                    onDismiss()
                                    StreamChoices.remember(target.meta, target.video, ranked, rs.stream)
                                    playStream(context, target.meta, target.video, rs.stream)
                                },
                                onDownload = { download(rs.stream) },
                                onExternal = when {
                                    rs.stream.url != null -> { { openInExternalPlayer(context, rs.stream.url, target.meta.name) } }
                                    else -> TorrentLink.fromStream(rs.stream)?.let { link -> { openLink(context, link.toEngineUri()) } }
                                },
                            )
                        }
                        if (filter == QualityFilter.ALL && others.isNotEmpty()) {
                            items(others) { s ->
                                OtherRow(s) {
                                    onDismiss()
                                    playStream(context, target.meta, target.video, s)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(title, style = GlassType.title3, color = Ink)
        Spacer(Modifier.height(6.dp))
        Text(body, style = GlassType.subhead, color = TextSecondary)
    }
}

/** The quality as a big figure on the left: what most people pick a stream by. */
@Composable
private fun QualityBlock(facts: StreamFacts, highlight: Boolean) {
    val label = when {
        facts.quality >= 2160 -> "4K"
        facts.quality > 0 -> "${facts.quality}"
        else -> "SD"
    }
    Box(
        Modifier
            .size(width = 64.dp, height = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlight) Marquee else Color.White.copy(alpha = 0.07f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                label,
                style = GlassType.title1.copy(fontFamily = MarqueeFamily),
                color = if (highlight) Color(0xFF1B1300) else Ink,
            )
            if (facts.quality in 1..2159) {
                Text("p", style = GlassType.micro, color = if (highlight) Color(0xFF1B1300).copy(alpha = 0.7f) else TextTertiary)
            }
        }
    }
}

@Composable
private fun StreamRow(
    ranked: RankedStream,
    recommended: Boolean,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onExternal: (() -> Unit)?,
) {
    val s = ranked.stream
    val f = ranked.facts
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .bounceClick(0.98f, onClick = onPlay)
            .clip(shape)
            .background(Color.White.copy(alpha = if (recommended) 0.08f else 0.04f))
            .border(if (recommended) 1.dp else 0.5.dp, if (recommended) Marquee.copy(alpha = 0.6f) else Hairline, shape)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QualityBlock(f, recommended)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (recommended) {
                Text("Best for your connection", style = GlassType.caption, color = Marquee)
            }
            Text(
                s.addonName,
                style = GlassType.callout,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (f.sizeBytes > 0) Text(StreamRanking.formatSize(f.sizeBytes), style = GlassType.caption, color = TextSecondary)
                when {
                    f.instant -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bolt, null, tint = TextSecondary, modifier = Modifier.size(13.dp))
                        Text("Instant", style = GlassType.caption, color = TextSecondary)
                    }
                    f.seeders >= 0 -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.People, null, tint = TextSecondary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(StreamRanking.compact(f.seeders), style = GlassType.caption, color = TextSecondary)
                    }
                }
                if (f.dolbyVision) Tag("DV", color = TextSecondary) else if (f.hdr) Tag("HDR", color = TextSecondary)
                if (f.hindi) Tag("Hindi", color = TextSecondary)
            }
            (s.title ?: s.name)?.let {
                Text(
                    it.replace('\n', ' '),
                    style = GlassType.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(400)),
                    color = TextTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RoundAction(Icons.Rounded.Download, "Download", onDownload)
            if (onExternal != null) RoundAction(Icons.AutoMirrored.Rounded.OpenInNew, "Open in another app", onExternal)
        }
    }
}

@Composable
private fun OtherRow(s: StreamItem, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .bounceClick(0.98f, onClick = onOpen)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (s.ytId != null) Icons.Rounded.PlayArrow else Icons.AutoMirrored.Rounded.OpenInNew, null, tint = Ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.name?.replace('\n', ' ') ?: s.addonName, style = GlassType.callout, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (s.ytId != null) "Opens in YouTube" else "Opens outside GlassPlay", style = GlassType.caption, color = TextTertiary)
        }
    }
}

@Composable
private fun RoundAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .noRippleClick(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = Ink, modifier = Modifier.size(18.dp))
    }
}

/**
 * Stops a scroll that reaches the top of the stream list from carrying on into the sheet
 * and dragging it closed. The sheet still closes from its handle or by tapping outside.
 */
private object KeepScrollInList : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}
