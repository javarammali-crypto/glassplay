package com.glassplay.app.ui.discover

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.glassplay.app.Graph
import com.glassplay.app.data.FRANCHISES
import com.glassplay.app.data.Franchise
import com.glassplay.app.data.MetaPreview
import com.glassplay.app.ui.components.Artwork
import com.glassplay.app.ui.components.GlassButton
import com.glassplay.app.ui.components.GlassIconButton
import com.glassplay.app.ui.components.Placeholder
import com.glassplay.app.ui.components.PosterCard
import com.glassplay.app.ui.components.PosterShape
import com.glassplay.app.ui.components.bounceClick
import com.glassplay.app.ui.theme.Background
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.MarqueeFamily
import com.glassplay.app.ui.theme.TextSecondary
import com.glassplay.app.ui.theme.TextTertiary
import kotlinx.coroutines.CancellationException

private fun Franchise.brush() = Brush.linearGradient(listOf(Color(colors.first), Color(colors.second)))

/** A franchise in Browse: its colours, name, and a fan of its posters. */
@Composable
fun FranchiseCard(franchise: Franchise, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val known = remember(franchise.id) { Graph.franchises.cached(franchise) }
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .bounceClick(0.97f, onClick = onClick)
            .fillMaxWidth()
            .height(128.dp)
            .clip(shape)
            .background(franchise.brush())
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), shape)
    ) {
        known.firstOrNull { it.background != null }?.let { first ->
            Artwork(first.background, Modifier.fillMaxSize().alpha(0.3f))
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.6f), 0.75f to Color.Transparent)))
        Column(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = 18.dp, end = 130.dp)
        ) {
            Text(franchise.name, style = GlassType.title1, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                "${franchise.movies.size} films, ${franchise.movies.minOf { it.year }}–${franchise.movies.maxOf { it.year }}",
                style = GlassType.footnote,
                color = Color.White.copy(alpha = 0.7f),
                maxLines = 1,
            )
        }
        val posters = known.mapNotNull { it.poster }.take(3)
        Box(Modifier.align(Alignment.CenterEnd).padding(end = 16.dp)) {
            posters.forEachIndexed { i, url ->
                Artwork(
                    url,
                    Modifier
                        .zIndex((3 - i).toFloat())
                        .offset(x = (-i * 24).dp)
                        .graphicsLayer { rotationZ = i * -4f }
                        .width(60.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(8.dp))
                        .border(0.5.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                )
            }
        }
    }
}

/** All the films of one franchise, in release order and numbered as such. */
@Composable
fun FranchiseScreen(id: String, onBack: () -> Unit, onOpen: (String, String) -> Unit) {
    val franchise = remember(id) { Graph.franchises.find(id) ?: FRANCHISES.first() }
    var attempt by remember { mutableIntStateOf(0) }
    val state by produceState(Pair(Graph.franchises.cached(franchise), true), franchise, attempt) {
        value = try {
            Graph.franchises.movies(franchise) to false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            value.first to false
        }
    }
    val (movies, loading) = state

    LazyVerticalGrid(
        columns = GridCells.Adaptive(104.dp),
        modifier = Modifier.fillMaxSize().background(Background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            FranchiseHeader(franchise, movies, onBack)
        }
        // Release order is the point here, so each film carries its number in the series.
        itemsIndexed(movies, key = { _, it -> it.id }) { i, item ->
            Column {
                Text("${i + 1}", style = GlassType.title3.copy(fontFamily = MarqueeFamily), color = TextTertiary)
                PosterCard(item, onClick = { onOpen(item.type, item.id) }, modifier = Modifier.fillMaxWidth())
            }
        }
        if (loading && movies.isEmpty()) {
            items(9) { Placeholder(Modifier.fillMaxWidth().aspectRatio(2f / 3f), PosterShape) }
        } else if (!loading && movies.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("These films didn't load. Check your connection and try again.", style = GlassType.subhead, color = TextSecondary)
                    Spacer(Modifier.height(12.dp))
                    GlassButton("Try again", onClick = { attempt++ })
                }
            }
        }
    }
}

@Composable
private fun FranchiseHeader(franchise: Franchise, movies: List<MetaPreview>, onBack: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(franchise.brush())
    ) {
        movies.firstOrNull { it.background != null }?.let {
            Artwork(it.background, Modifier.matchParentSize().alpha(0.42f))
        }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.3f), 1f to Color.Black.copy(alpha = 0.75f))))
        Column(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
            Spacer(Modifier.height(56.dp))
            Text(franchise.name, style = GlassType.hero, color = Color.White)
            Text(franchise.tagline, style = GlassType.subhead, color = Color.White.copy(alpha = 0.75f))
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("${franchise.movies.size} films", style = GlassType.callout, color = Color.White)
                val years = franchise.movies.map { it.year }
                Text("${years.min()}–${years.max()}", style = GlassType.callout, color = Color.White.copy(alpha = 0.75f))
            }
        }
    }
}
