package com.glassplay.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glassplay.app.data.MetaPreview
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Hairline
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.LocalPalette
import com.glassplay.app.ui.theme.StarYellow
import com.glassplay.app.ui.theme.TextSecondary
import com.glassplay.app.ui.theme.TextTertiary

val PosterShape = RoundedCornerShape(10.dp)
val LandscapeShape = RoundedCornerShape(14.dp)

/** Artwork that develops in, like a print: it fades up and settles from a slight zoom. */
@Composable
fun Artwork(
    url: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    fallbackText: String? = null,
    onLoaded: ((android.graphics.Bitmap?) -> Unit)? = null,
) {
    var loaded by remember(url) { mutableStateOf(false) }
    val reveal by animateFloatAsState(if (loaded) 1f else 0f, tween(520), label = "art")
    val p = LocalPalette.current
    Box(modifier.background(p.surface)) {
        if (url == null && fallbackText != null) {
            Text(
                fallbackText,
                style = GlassType.footnote,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(10.dp),
            )
        }
        AsyncImage(
            model = url,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            onSuccess = { state ->
                loaded = true
                onLoaded?.invoke(runCatching { (state.result.image as? coil3.BitmapImage)?.bitmap }.getOrNull())
            },
            modifier = Modifier.fillMaxSize().graphicsLayer {
                alpha = reveal
                val s = 1.05f - 0.05f * reveal
                scaleX = s
                scaleY = s
            },
        )
    }
}

@Composable
fun PosterCard(item: MetaPreview, onClick: () -> Unit, modifier: Modifier = Modifier.width(118.dp), showTitle: Boolean = true) {
    Column(modifier.bounceClick(onClick = onClick)) {
        Artwork(
            item.poster,
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(PosterShape)
                .border(0.5.dp, Hairline, PosterShape),
            contentDescription = item.name,
            fallbackText = item.name,
        )
        if (showTitle) {
            Spacer(Modifier.height(8.dp))
            Text(item.name, style = GlassType.footnote, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            MetaLine(item.releaseInfo, item.rating)
        }
    }
}

/** "2024  ★ 7.8" under a poster. */
@Composable
fun MetaLine(year: String?, rating: String?, modifier: Modifier = Modifier) {
    if (year == null && rating == null) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        year?.let { Text(it, style = GlassType.caption, color = TextTertiary, maxLines = 1) }
        if (rating != null) {
            if (year != null) Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.Star, null, tint = StarYellow, modifier = Modifier.size(11.dp))
            Spacer(Modifier.width(2.dp))
            Text(rating, style = GlassType.caption, color = TextSecondary, maxLines = 1)
        }
    }
}

/** A ranked title: a tall outlined numeral with the poster tucked over it. */
@Composable
fun RankedCard(rank: Int, item: MetaPreview, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.width(if (rank >= 10) 196.dp else 168.dp).height(176.dp).bounceClick(onClick = onClick)) {
        Text(
            "$rank",
            style = GlassType.numeral.copy(
                drawStyle = Stroke(width = 5f),
            ),
            color = p.ink.copy(alpha = 0.55f),
            modifier = Modifier.align(Alignment.BottomStart).offset(x = (-4).dp, y = 14.dp),
        )
        Artwork(
            item.poster,
            Modifier
                .align(Alignment.BottomEnd)
                .width(116.dp)
                .aspectRatio(2f / 3f)
                .clip(PosterShape)
                .border(0.5.dp, Hairline, PosterShape),
            contentDescription = item.name,
            fallbackText = item.name,
        )
    }
}

/** Wide backdrop card with the title laid over its lower edge. */
@Composable
fun LandscapeCard(item: MetaPreview, onClick: () -> Unit, modifier: Modifier = Modifier.width(260.dp)) {
    Box(
        modifier
            .bounceClick(onClick = onClick)
            .aspectRatio(16f / 9f)
            .clip(LandscapeShape)
            .border(0.5.dp, Hairline, LandscapeShape)
    ) {
        Artwork(item.background ?: item.poster, Modifier.fillMaxSize(), contentDescription = item.name)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.82f))))
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text(item.name, style = GlassType.headline, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            item.releaseInfo?.let { Text(it, style = GlassType.caption, color = Color.White.copy(alpha = 0.7f)) }
        }
    }
}

enum class RowStyle { POSTER, RANKED, LANDSCAPE }

@Composable
fun MediaRow(items: List<MetaPreview>, style: RowStyle = RowStyle.POSTER, onOpen: (MetaPreview) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(if (style == RowStyle.RANKED) 4.dp else 12.dp),
    ) {
        itemsIndexed(items, key = { _, it -> it.type + ":" + it.id }) { i, item ->
            when (style) {
                RowStyle.POSTER -> PosterCard(item, onClick = { onOpen(item) })
                RowStyle.RANKED -> RankedCard(i + 1, item, onClick = { onOpen(item) })
                RowStyle.LANDSCAPE -> LandscapeCard(item, onClick = { onOpen(item) })
            }
        }
    }
}

@Composable
fun PosterRow(items: List<MetaPreview>, onOpen: (MetaPreview) -> Unit) = MediaRow(items, RowStyle.POSTER, onOpen)

@Composable
fun MediaRowPlaceholder(style: RowStyle = RowStyle.POSTER) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
    ) {
        items(6) {
            when (style) {
                RowStyle.LANDSCAPE -> Placeholder(Modifier.width(260.dp).aspectRatio(16f / 9f), LandscapeShape)
                else -> Column(Modifier.width(118.dp)) {
                    Placeholder(Modifier.fillMaxWidth().aspectRatio(2f / 3f), PosterShape)
                    Spacer(Modifier.height(8.dp))
                    Placeholder(Modifier.width(84.dp).height(10.dp), RoundedCornerShape(5.dp))
                }
            }
        }
    }
}

@Composable
fun PosterRowPlaceholder() = MediaRowPlaceholder(RowStyle.POSTER)

/** A thin bordered tag, for facts like "4K" or "HDR". */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier, color: Color = Ink, shape: Shape = RoundedCornerShape(5.dp)) {
    Text(
        text,
        style = GlassType.micro,
        color = color,
        maxLines = 1,
        modifier = modifier
            .border(1.dp, color.copy(alpha = 0.45f), shape)
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
}
