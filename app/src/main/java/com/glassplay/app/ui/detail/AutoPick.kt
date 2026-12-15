package com.glassplay.app.ui.detail

import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glassplay.app.Graph
import com.glassplay.app.data.StreamChoices
import com.glassplay.app.data.StreamRanking
import com.glassplay.app.player.playStream
import com.glassplay.app.player.playbackContext
import com.glassplay.app.ui.components.GlassButton
import com.glassplay.app.ui.components.GlassDialog
import com.glassplay.app.ui.components.SweepLine
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.TextSecondary
import kotlinx.coroutines.CancellationException

/**
 * Asks the add-ons for streams, ranks them for this phone and connection, and plays the
 * best. If nothing suitable turns up, the full list opens instead.
 */
@Composable
fun AutoPickDialog(target: StreamTarget, onChooseMyself: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(target) {
        try {
            Graph.addons.loadSubtitles(target.meta.type, target.videoId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Subtitles are optional.
        }
    }
    LaunchedEffect(target) {
        val streams = try {
            Graph.addons.loadStreams(target.meta.type, target.videoId).groups.flatMap { it.streams }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
        val ranked = StreamRanking.rank(streams, playbackContext(context, target.meta))
        val best = ranked.firstOrNull()?.takeIf { it.score > -20 }
        if (best == null) {
            onChooseMyself()
            return@LaunchedEffect
        }
        StreamChoices.remember(target.meta, target.video, ranked, best.stream)
        onDismiss()
        Toast.makeText(context, "Playing ${best.summary}", Toast.LENGTH_SHORT).show()
        playStream(context, target.meta, target.video, best.stream)
    }

    GlassDialog(onDismiss = onDismiss) {
        Text(
            listOfNotNull(target.meta.name, target.video?.label).joinToString("  "),
            style = GlassType.title1,
            color = Ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Finding the stream that will play smoothest on your connection.",
            style = GlassType.subhead,
            color = TextSecondary,
        )
        Spacer(Modifier.height(20.dp))
        SweepLine(Modifier.fillMaxWidth())
        Spacer(Modifier.height(20.dp))
        GlassButton("Choose a stream myself", onClick = onChooseMyself, modifier = Modifier.fillMaxWidth())
    }
}
