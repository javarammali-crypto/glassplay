package com.glassplay.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import com.glassplay.app.ui.components.ProgressLine
import com.glassplay.app.ui.components.GlassDialog
import com.glassplay.app.ui.components.bounceClick
import com.glassplay.app.ui.components.formatDuration
import com.glassplay.app.ui.theme.glassDark
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import com.glassplay.app.Graph
import com.glassplay.app.data.CatalogDef
import com.glassplay.app.data.InstalledAddon
import com.glassplay.app.data.MAIN_TYPES
import com.glassplay.app.data.MetaPreview
import com.glassplay.app.data.TYPE_MOVIE
import com.glassplay.app.data.typeLabel
import com.glassplay.app.ui.components.Artwork
import com.glassplay.app.ui.components.GlassButton
import com.glassplay.app.ui.components.GlassIconButton
import com.glassplay.app.ui.components.Loadable
import com.glassplay.app.ui.components.MediaRow
import com.glassplay.app.ui.components.MediaRowPlaceholder
import com.glassplay.app.ui.components.Placeholder
import com.glassplay.app.ui.components.RowStyle
import com.glassplay.app.ui.components.SectionHeader
import com.glassplay.app.ui.components.Spinner
import com.glassplay.app.ui.components.noRippleClick
import com.glassplay.app.ui.theme.Background
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.LocalAmbient
import com.glassplay.app.ui.theme.LocalPalette
import com.glassplay.app.ui.theme.Marquee
import com.glassplay.app.ui.theme.MarqueeFamily
import com.glassplay.app.ui.theme.StarYellow
import com.glassplay.app.ui.theme.TextSecondary
import com.glassplay.app.ui.theme.TextTertiary
import com.glassplay.app.ui.theme.ambientColorOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Colours already worked out from hero artwork, so returning to Home doesn't redo them. */
private val heroColors = mutableStateMapOf<String, Color>()

@Composable
fun HomeScreen(
    onOpen: (String, String) -> Unit,
    onPlay: (String, String) -> Unit,
    onGoAddons: () -> Unit,
    onSearch: () -> Unit,
) {
    val addons by Graph.addons.installed.collectAsState()
    val ready by Graph.addons.ready.collectAsState()
    val list = rememberLazyListState()

    val rows = remember(addons) {
        addons.flatMap { a -> a.manifest.catalogs.filter { it.isHomeRow }.map { a to it } }
            .sortedBy { (_, cat) -> if (cat.type in MAIN_TYPES) 0 else 1 }
    }
    val multipleSources = remember(rows) { rows.map { it.first.transportUrl }.distinct().size > 1 }

    // How far the hero has scrolled away, 0 at rest to 1 once it's gone.
    val density = LocalDensity.current
    val heroHeightPx = with(density) { 520.dp.toPx() }
    val scrolled by remember {
        derivedStateOf {
            if (list.firstVisibleItemIndex > 0) 1f else (list.firstVisibleItemScrollOffset / heroHeightPx).coerceIn(0f, 1f)
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 130.dp)) {
            if (rows.isNotEmpty()) {
                item(key = "hero") {
                    val (addon, cat) = rows.first()
                    Hero(addon, cat, scrolledPx = { if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset else 0 }, onOpen, onPlay)
                }
                item(key = "continue") { ContinueWatching(onPlay, onOpen) }
                // The first catalog again as a ranked list, when it's a popularity list.
                val (firstAddon, firstCat) = rows.first()
                if (firstCat.id == "top") {
                    item(key = "ranked") {
                        CatalogRow(firstAddon, firstCat, "Top 10 ${typeLabel(firstCat.type).lowercase()} right now", RowStyle.RANKED, onOpen, limit = 10)
                    }
                }
                rows.drop(if (firstCat.id == "top") 1 else 0).forEachIndexed { index, (addon, cat) ->
                    item(key = "row-$index-${addon.manifest.id}-${cat.type}-${cat.id}") {
                        val title = buildString {
                            append(cat.name)
                            if (!cat.name.contains(typeLabel(cat.type), ignoreCase = true)) append(" ${typeLabel(cat.type).lowercase()}")
                            if (multipleSources) append(" from ${addon.manifest.name}")
                        }
                        CatalogRow(addon, cat, title, if (index % 3 == 1) RowStyle.LANDSCAPE else RowStyle.POSTER, onOpen)
                    }
                }
            } else {
                item(key = "empty") {
                    if (!ready) {
                        Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 200.dp), contentAlignment = Alignment.Center) { Spinner() }
                    } else {
                        EmptyHome(onGoAddons)
                    }
                }
            }
        }

        TopBar(scrolled, onSearch)
    }
}

/** Wordmark and search over the hero; it gains a backdrop once the hero scrolls away. */
@Composable
private fun TopBar(scrolled: Float, onSearch: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to p.background.copy(alpha = 0.55f + 0.4f * scrolled),
                    1f to p.background.copy(alpha = 0.9f * scrolled),
                )
            )
            .statusBarsPadding()
            .padding(start = 20.dp, end = 14.dp, top = 6.dp, bottom = 8.dp)
    ) {
        Text(
            "GlassPlay",
            style = GlassType.title1.copy(fontFamily = MarqueeFamily),
            color = if (scrolled > 0.5f) Ink else Color.White,
            modifier = Modifier.align(Alignment.CenterStart),
        )
        GlassIconButton(
            Icons.Rounded.Search,
            "Search",
            onSearch,
            size = 42,
            overArt = scrolled < 0.5f,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
private fun rememberCatalog(addon: InstalledAddon, cat: CatalogDef): Loadable<List<MetaPreview>> {
    val state by produceState<Loadable<List<MetaPreview>>>(Loadable.Loading, addon.transportUrl, cat.type, cat.id) {
        value = try {
            Loadable.Ready(Graph.client.catalog(addon, cat))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Loadable.Error(e.message ?: "Couldn't load")
        }
    }
    return state
}

@Composable
private fun CatalogRow(
    addon: InstalledAddon,
    cat: CatalogDef,
    title: String,
    style: RowStyle,
    onOpen: (String, String) -> Unit,
    limit: Int = 30,
) {
    val state = rememberCatalog(addon, cat)
    Column {
        SectionHeader(title)
        when (state) {
            is Loadable.Loading -> MediaRowPlaceholder(style)
            is Loadable.Error -> Text(
                "This row didn't load. ${state.message}",
                style = GlassType.footnote,
                color = TextTertiary,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            is Loadable.Ready -> if (state.data.isEmpty()) {
                Text("Nothing here yet.", style = GlassType.footnote, color = TextTertiary, modifier = Modifier.padding(horizontal = 20.dp))
            } else {
                MediaRow(state.data.take(limit), style) { onOpen(it.type, it.id) }
            }
        }
    }
}

/**
 * Full-bleed featured titles. The artwork runs under the status bar, the page's light takes
 * its colour, and thin bars at the bottom fill as each title waits its turn.
 */
@Composable
private fun Hero(
    addon: InstalledAddon,
    cat: CatalogDef,
    scrolledPx: () -> Int,
    onOpen: (String, String) -> Unit,
    onPlay: (String, String) -> Unit,
) {
    val state = rememberCatalog(addon, cat)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val heroHeight = (screenHeight * 0.72f).coerceIn(480.dp, 640.dp)
    when (state) {
        is Loadable.Loading -> Placeholder(Modifier.fillMaxWidth().height(heroHeight), RoundedCornerShape(0.dp))
        is Loadable.Error -> Spacer(Modifier.statusBarsPadding().height(64.dp))
        is Loadable.Ready -> {
            val items = remember(state.data) { state.data.filter { it.poster != null || it.background != null }.take(6) }
            if (items.isEmpty()) {
                Spacer(Modifier.statusBarsPadding().height(64.dp))
                return
            }
            val pager = rememberPagerState { items.size }
            val ambient = LocalAmbient.current
            val current = items[pager.currentPage.coerceIn(0, items.lastIndex)]
            LaunchedEffect(current.id, heroColors[current.id]) {
                heroColors[current.id]?.let { ambient.set(it) }
            }

            // Each title stays for a few seconds; dragging restarts the clock.
            val timer = remember { Animatable(0f) }
            val dragging by pager.interactionSource.collectIsDraggedAsState()
            LaunchedEffect(pager.currentPage, dragging) {
                timer.snapTo(0f)
                if (dragging) return@LaunchedEffect
                timer.animateTo(1f, tween(7_000, easing = LinearEasing))
                pager.animateScrollToPage((pager.currentPage + 1) % items.size, animationSpec = tween(700))
            }

            // The banner stays put as the page scrolls; only its picture drifts, inside it.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .clip(RoundedCornerShape(0.dp))
            ) {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
                    val item = items[page]
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(0.dp))) {
                        Artwork(
                            item.background ?: item.poster,
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    // The picture moves slower than the page, for depth.
                                    translationY = scrolledPx() * 0.4f
                                },
                            contentDescription = item.name,
                            onLoaded = { bitmap ->
                                if (bitmap != null && heroColors[item.id] == null) {
                                    Graph.appScope.launch(Dispatchers.Default) {
                                        val c = ambientColorOf(bitmap) ?: return@launch
                                        withContext(Dispatchers.Main) { heroColors[item.id] = c }
                                    }
                                }
                            },
                        )
                    }
                }
                val bg = Background
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.45f),
                            0.22f to Color.Transparent,
                            0.55f to Color.Transparent,
                            0.82f to bg.copy(alpha = 0.75f),
                            1f to bg,
                        )
                    )
                )

                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 18.dp)
                ) {
                    AnimatedContent(
                        targetState = current,
                        transitionSpec = {
                            (fadeIn(tween(420, delayMillis = 120)) + slideInVertically(tween(520)) { it / 6 }) togetherWith fadeOut(tween(160))
                        },
                        contentKey = { it.id },
                        label = "heroText",
                    ) { item ->
                        HeroText(item)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassButton(
                            "Play",
                            icon = Icons.Rounded.PlayArrow,
                            primary = true,
                            onClick = { onPlay(current.type, current.id) },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(10.dp))
                        GlassButton(
                            "Details",
                            icon = Icons.Rounded.Info,
                            onClick = { onOpen(current.type, current.id) },
                            contentColor = Color.White,
                            fill = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    // One bar per title; the current one fills while it's on screen.
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        items.indices.forEach { i ->
                            val fill = when {
                                i < pager.currentPage -> 1f
                                i == pager.currentPage -> timer.value
                                else -> 0f
                            }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f))
                            ) {
                                Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(Color.White.copy(alpha = 0.9f)))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroText(item: MetaPreview) {
    var logoFailed by remember(item.logo) { mutableStateOf(false) }
    Column {
        if (item.logo != null && !logoFailed) {
            AsyncImage(
                model = item.logo,
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomStart,
                onError = { logoFailed = true },
                modifier = Modifier.fillMaxWidth(0.78f).heightIn(max = 110.dp).height(110.dp),
            )
        } else {
            Text(item.name, style = GlassType.hero, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(typeLabel(item.type).removeSuffix("s").let { if (item.type == TYPE_MOVIE) "Film" else it }, style = GlassType.footnote, color = Marquee)
            item.releaseInfo?.let {
                Spacer(Modifier.width(12.dp))
                Text(it, style = GlassType.footnote, color = Color.White.copy(alpha = 0.8f))
            }
            item.rating?.let {
                Spacer(Modifier.width(12.dp))
                Text("★ $it", style = GlassType.footnote, color = StarYellow)
            }
        }
        item.description?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = GlassType.subhead, color = Color.White.copy(alpha = 0.72f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EmptyHome(onGoAddons: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 120.dp),
    ) {
        Icon(Icons.Rounded.Extension, null, tint = Marquee, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(16.dp))
        Text("Add a catalog to get started", style = GlassType.title1, color = Ink)
        Spacer(Modifier.height(8.dp))
        Text(
            "Home fills with rows from your add-ons. Install one that has catalogs, such as Cinemeta.",
            style = GlassType.body,
            color = TextSecondary,
        )
        Spacer(Modifier.height(20.dp))
        GlassButton("Open add-ons", onClick = onGoAddons, primary = true)
    }
}

/** Titles stopped part-way, newest first; tap to carry on, hold to take one off. */
@Composable
private fun ContinueWatching(onPlay: (String, String) -> Unit, onOpen: (String, String) -> Unit) {
    val points by Graph.resume.points.collectAsState()
    val entries = remember(points) { Graph.resume.continueWatching(points).take(20) }
    var menuFor by remember { mutableStateOf<com.glassplay.app.data.ResumeTitle?>(null) }
    if (entries.isEmpty()) return
    Column {
        SectionHeader("Continue watching")
        androidx.compose.foundation.lazy.LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(entries.size, key = { entries[it].second.title!!.metaId }) { i ->
                val point = entries[i].second
                val t = point.title!!
                Column(
                    Modifier
                        .width(250.dp)
                        .bounceClick(onLongClick = { menuFor = t }) { onPlay(t.type, t.metaId) }
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        Artwork(t.background ?: t.poster, Modifier.fillMaxSize(), contentDescription = t.name)
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))))
                        Box(
                            Modifier.align(Alignment.Center).size(44.dp).glassDark(CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, "Resume", tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        ProgressLine(
                            point.fraction,
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
                            height = 3.dp,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(t.name, style = GlassType.callout, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(t.episodeLabel, point.durationMs.takeIf { it > 0 }?.let { "${formatDuration(point.remainingMs)} left" })
                            .joinToString("   "),
                        style = GlassType.caption,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
    menuFor?.let { t ->
        GlassDialog(onDismiss = { menuFor = null }) {
            Text(t.name, style = GlassType.title2, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(18.dp))
            GlassButton("Resume", primary = true, icon = Icons.Rounded.PlayArrow, onClick = { menuFor = null; onPlay(t.type, t.metaId) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            GlassButton("Details", icon = Icons.Rounded.Info, onClick = { menuFor = null; onOpen(t.type, t.metaId) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            GlassButton(
                "Remove from Continue watching",
                onClick = { menuFor = null; Graph.resume.removeTitle(t.metaId) },
                contentColor = com.glassplay.app.ui.theme.Danger,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
