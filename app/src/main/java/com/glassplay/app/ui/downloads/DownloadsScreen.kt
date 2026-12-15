package com.glassplay.app.ui.downloads

import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glassplay.app.Graph
import com.glassplay.app.data.DownloadGroup
import com.glassplay.app.data.DownloadItem
import com.glassplay.app.data.DownloadState
import com.glassplay.app.data.groupDownloads
import com.glassplay.app.player.playDownload
import com.glassplay.app.ui.components.Artwork
import com.glassplay.app.ui.components.GlassButton
import com.glassplay.app.ui.components.GlassDialog
import com.glassplay.app.ui.components.GlassIconButton
import com.glassplay.app.ui.components.PageHeader
import com.glassplay.app.ui.components.PosterShape
import com.glassplay.app.ui.components.ProgressLine
import com.glassplay.app.ui.components.bounceClick
import com.glassplay.app.ui.components.formatBytes
import com.glassplay.app.ui.components.formatRate
import com.glassplay.app.ui.components.noRippleClick
import com.glassplay.app.ui.theme.AccentInk
import com.glassplay.app.ui.theme.Background
import com.glassplay.app.ui.theme.Danger
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Hairline
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.Marquee
import com.glassplay.app.ui.theme.MarqueeFamily
import com.glassplay.app.ui.theme.TextSecondary
import com.glassplay.app.ui.theme.TextTertiary

/** Downloads, one entry per film or show; a show's episodes are inside it. */
@Composable
fun DownloadsScreen(onOpenTitle: (String) -> Unit) {
    val context = LocalContext.current
    val items by Graph.downloads.items.collectAsState()
    val groups = remember(items) { groupDownloads(items) }
    var confirm by remember { mutableStateOf<DownloadGroup?>(null) }
    val saved = items.filter { it.state == DownloadState.DONE }.sumOf { it.totalBytes }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 130.dp)) {
        item(key = "title") {
            PageHeader("Downloads", subtitle = if (saved > 0) "${formatBytes(saved)} on this phone" else null)
        }

        if (groups.isEmpty()) {
            item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 40.dp)) {
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(Marquee.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Download, null, tint = AccentInk, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Nothing saved yet", style = GlassType.title1, color = Ink)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Open a film or show, tap Download and pick a stream. It'll be here to watch without a connection.",
                        style = GlassType.body,
                        color = TextSecondary,
                    )
                }
            }
        }

        items(groups, key = { it.metaId }) { g ->
            GroupRow(
                group = g,
                modifier = Modifier.animateItem(),
                onClick = {
                    val only = g.items.singleOrNull()
                    if (!g.isShow && only != null) {
                        if (!playDownload(context, only)) {
                            Toast.makeText(context, "This can be played once it has finished downloading", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        onOpenTitle(g.metaId)
                    }
                },
                onDelete = { confirm = g },
            )
        }
    }

    confirm?.let { g ->
        ConfirmDelete(
            title = if (g.items.size > 1) "Delete ${g.items.size} downloads?" else "Delete this download?",
            body = "${g.name} will be removed from this phone.",
            onConfirm = {
                Graph.downloads.deleteTitle(g.metaId)
                confirm = null
            },
            onDismiss = { confirm = null },
        )
    }
}

@Composable
private fun GroupRow(group: DownloadGroup, modifier: Modifier, onClick: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .bounceClick(0.98f, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Artwork(
                group.poster ?: group.background,
                Modifier
                    .width(76.dp)
                    .aspectRatio(2f / 3f)
                    .clip(PosterShape)
                    .border(0.5.dp, Hairline, PosterShape),
                contentDescription = group.name,
            )
            // Shows carry a count of their episodes, like a stack.
            if (group.isShow) {
                Text(
                    "${group.items.size}",
                    style = GlassType.caption,
                    color = Color(0xFF1B1300),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(Marquee)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(group.name, style = GlassType.headline, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            val active = group.active
            val single = group.items.singleOrNull()
            when {
                active.isNotEmpty() -> {
                    val left = if (group.isShow) "${active.size} of ${group.items.size} downloading" else "Downloading"
                    Text(
                        listOfNotNull(left, "${(group.activeProgress * 100).toInt()}%", group.bytesPerSecond.takeIf { it > 0 }?.let(::formatRate))
                            .joinToString("   "),
                        style = GlassType.footnote,
                        color = TextSecondary,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(8.dp))
                    ProgressLine(group.activeProgress, Modifier.fillMaxWidth(), height = 3.dp)
                }
                single?.state == DownloadState.FAILED -> Text(single.error ?: "The download stopped", style = GlassType.footnote, color = Danger, maxLines = 2)
                else -> {
                    val what = if (group.isShow) "${group.done} episode${if (group.done == 1) "" else "s"}" else "Film"
                    Text("$what   ${formatBytes(group.savedBytes)}", style = GlassType.footnote, color = TextSecondary)
                    if (group.failed > 0) Text("${group.failed} failed", style = GlassType.caption, color = Danger)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        if (group.isShow || group.items.size > 1) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Open", tint = TextTertiary)
        } else {
            Box(
                Modifier.size(40.dp).clip(CircleShape).noRippleClick(onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Delete, "Delete", tint = TextTertiary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** One show's (or film's) downloads, by season. */
@Composable
fun DownloadedTitleScreen(metaId: String, onBack: () -> Unit, onOpenDetails: (String, String) -> Unit) {
    val context = LocalContext.current
    val items by Graph.downloads.items.collectAsState()
    val group = remember(items, metaId) { groupDownloads(items).firstOrNull { it.metaId == metaId } }
    var confirmItem by remember { mutableStateOf<DownloadItem?>(null) }
    var confirmAll by remember { mutableStateOf(false) }

    // Everything was deleted: nothing left to show here.
    if (group == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onBack() }
        Box(Modifier.fillMaxSize().background(Background))
        return
    }

    LazyColumn(Modifier.fillMaxSize().background(Background), contentPadding = PaddingValues(bottom = 48.dp)) {
        item(key = "head") {
            Box(Modifier.fillMaxWidth().height(280.dp)) {
                Artwork(group.background ?: group.poster, Modifier.fillMaxSize())
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.5f), 0.35f to Color.Transparent, 1f to Background)
                    )
                )
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassIconButton(Icons.Rounded.Info, "Details", { onOpenDetails(group.type, group.metaId) })
                        GlassIconButton(Icons.Rounded.DeleteSweep, "Delete all", { confirmAll = true })
                    }
                }
                Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text(group.name, style = GlassType.hero, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val count = group.items.size
                    Text(
                        "${if (group.isShow) "$count episode${if (count == 1) "" else "s"}" else "$count cop${if (count == 1) "y" else "ies"}"}   ${formatBytes(group.savedBytes)} saved",
                        style = GlassType.subhead,
                        color = TextSecondary,
                    )
                }
            }
        }

        group.seasons.forEach { (season, episodes) ->
            if (group.isShow) {
                item(key = "s-$season") {
                    Text(
                        if (season == 0) "Specials" else "Season $season",
                        style = GlassType.title3,
                        color = Ink,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 6.dp),
                    )
                }
            }
            items(episodes, key = { it.id }) { item ->
                EpisodeDownloadRow(
                    item,
                    modifier = Modifier.animateItem(),
                    onPlay = {
                        if (!playDownload(context, item)) {
                            Toast.makeText(context, "This can be played once it has finished downloading", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRetry = { Graph.downloads.retry(item.id) },
                    onDelete = { confirmItem = item },
                )
            }
        }
    }

    confirmItem?.let { item ->
        ConfirmDelete(
            title = if (item.state == DownloadState.DONE) "Delete this download?" else "Stop this download?",
            body = "${listOfNotNull(item.name, item.episodeLabel).joinToString(" ")} will be removed from this phone.",
            onConfirm = {
                Graph.downloads.delete(item.id)
                confirmItem = null
            },
            onDismiss = { confirmItem = null },
        )
    }
    if (confirmAll) {
        ConfirmDelete(
            title = "Delete all of ${group.name}?",
            body = "Every downloaded ${if (group.isShow) "episode" else "copy"} of it will be removed from this phone.",
            onConfirm = {
                confirmAll = false
                Graph.downloads.deleteTitle(group.metaId)
            },
            onDismiss = { confirmAll = false },
        )
    }
}

@Composable
private fun EpisodeDownloadRow(item: DownloadItem, modifier: Modifier, onPlay: () -> Unit, onRetry: () -> Unit, onDelete: () -> Unit) {
    val canPlay = item.state == DownloadState.DONE || (item.isTorrent && item.state == DownloadState.DOWNLOADING)
    Row(
        modifier
            .fillMaxWidth()
            .bounceClick(0.98f, onClick = { if (item.state == DownloadState.FAILED) onRetry() else onPlay() })
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            item.episode?.toString() ?: "•",
            style = GlassType.title1.copy(fontFamily = MarqueeFamily),
            color = TextTertiary,
            modifier = Modifier.width(36.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                item.episodeTitle?.takeIf { it.isNotBlank() } ?: item.episodeLabel ?: item.name,
                style = GlassType.callout,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            when (item.state) {
                DownloadState.PREPARING -> Text(if (item.isTorrent) "Finding the torrent" else "Starting", style = GlassType.caption, color = TextSecondary)
                DownloadState.DOWNLOADING -> {
                    val parts = mutableListOf("${(item.progress * 100).toInt()}%")
                    if (item.totalBytes > 0) parts += "${formatBytes(item.doneBytes)} of ${formatBytes(item.totalBytes)}"
                    if (item.bytesPerSecond > 0) parts += formatRate(item.bytesPerSecond)
                    if (item.isTorrent) parts += "${item.peers} peer${if (item.peers == 1) "" else "s"}"
                    Text(parts.joinToString("   "), style = GlassType.caption, color = TextSecondary, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    ProgressLine(item.progress, Modifier.fillMaxWidth(), height = 3.dp)
                }
                DownloadState.DONE -> Text(
                    listOfNotNull(formatBytes(item.totalBytes), item.streamTitle?.take(40)).joinToString("   "),
                    style = GlassType.caption,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                DownloadState.FAILED -> Text(
                    "${item.error ?: "The download stopped"}. Tap to try again.",
                    style = GlassType.caption,
                    color = Danger,
                    maxLines = 2,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (canPlay) Marquee else Ink.copy(alpha = 0.08f))
                .noRippleClick(if (item.state == DownloadState.FAILED) onRetry else onPlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (item.state == DownloadState.FAILED) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                if (item.state == DownloadState.FAILED) "Try again" else "Play",
                tint = if (canPlay) Color(0xFF1B1300) else TextTertiary,
                modifier = Modifier.size(22.dp),
            )
        }
        Box(Modifier.size(40.dp).clip(CircleShape).noRippleClick(onDelete), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Delete, "Delete", tint = TextTertiary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun ConfirmDelete(title: String, body: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    GlassDialog(onDismiss = onDismiss) {
        Text(title, style = GlassType.title2, color = Ink)
        Spacer(Modifier.height(6.dp))
        Text(body, style = GlassType.subhead, color = TextSecondary)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton("Keep", onClick = onDismiss, modifier = Modifier.weight(1f))
            GlassButton("Delete", onClick = onConfirm, contentColor = Color.White, fill = Danger, modifier = Modifier.weight(1f))
        }
    }
}
