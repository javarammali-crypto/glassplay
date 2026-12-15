package com.glassplay.app.ui.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.glassplay.app.Graph
import com.glassplay.app.data.CatalogDef
import com.glassplay.app.data.FRANCHISES
import com.glassplay.app.data.InstalledAddon
import com.glassplay.app.data.MetaPreview
import com.glassplay.app.data.StreamingServices
import com.glassplay.app.data.TYPE_MOVIE
import com.glassplay.app.data.TYPE_SERIES
import com.glassplay.app.ui.components.GlassButton
import com.glassplay.app.ui.components.GlassChip
import com.glassplay.app.ui.components.PageHeader
import com.glassplay.app.ui.components.Placeholder
import com.glassplay.app.ui.components.PosterCard
import com.glassplay.app.ui.components.PosterShape
import com.glassplay.app.ui.components.SweepLine
import com.glassplay.app.ui.components.TabStrip
import com.glassplay.app.ui.components.bounceClick
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Hairline
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.SheetColor
import com.glassplay.app.ui.theme.TextSecondary
import com.glassplay.app.ui.theme.TextTertiary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Pages through one catalog (optionally filtered by genre). */
class CatalogPager(
    private val addon: InstalledAddon,
    private val cat: CatalogDef,
    private val genre: String?,
) {
    val items = mutableStateListOf<MetaPreview>()
    var loading by mutableStateOf(false)
        private set
    var endReached by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private val seen = HashSet<String>()

    suspend fun loadMore() {
        if (loading || endReached) return
        loading = true
        error = null
        try {
            val extra = buildMap<String, String> {
                genre?.let { put("genre", it) }
                if (items.isNotEmpty()) put("skip", items.size.toString())
            }
            val page = Graph.client.catalog(addon, cat, extra)
            val fresh = page.filter { seen.add(it.type + ":" + it.id) }
            items.addAll(fresh)
            if (fresh.isEmpty() || !cat.supports("skip")) endReached = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Couldn't load"
        } finally {
            loading = false
        }
    }
}

class DiscoverViewModel : ViewModel() {
    var typeIndex by mutableStateOf(0)
    val catalogIndex = mutableStateMapOf<Int, Int>()
    val genreSel = mutableStateMapOf<String, String?>()
    private val pagers = HashMap<String, CatalogPager>()

    fun pager(key: String, create: () -> CatalogPager): CatalogPager = pagers.getOrPut(key, create)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(onOpen: (String, String) -> Unit, onOpenFranchise: (String) -> Unit) {
    val vm: DiscoverViewModel = viewModel()
    val addons by Graph.addons.installed.collectAsState()
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    var genrePicker by remember { mutableStateOf(false) }

    val showFranchises = vm.typeIndex == 2
    val type = if (vm.typeIndex == 0) TYPE_MOVIE else TYPE_SERIES
    val addonCatalogs = remember(addons, type) {
        addons.filter { it.manifest.id != StreamingServices.ADDON_ID }
            .flatMap { a -> a.manifest.catalogs.filter { it.type == type && it.isBrowsable }.map { a to it } }
    }
    val services = remember(type) { StreamingServices.forType(type) }
    val catalogs = remember(addonCatalogs, services, showFranchises) {
        if (showFranchises) emptyList() else addonCatalogs + services.map { StreamingServices.addon to it.second }
    }
    val multipleAddons = remember(addonCatalogs) { addonCatalogs.map { it.first.transportUrl }.distinct().size > 1 }

    val catIdx = (vm.catalogIndex[vm.typeIndex] ?: 0).coerceIn(0, (catalogs.size - 1).coerceAtLeast(0))
    val current = catalogs.getOrNull(catIdx)
    val catKey = current?.let { "${it.first.transportUrl}|${it.second.type}|${it.second.id}" }
    val genres = current?.second?.genres.orEmpty()
    val genreRequired = current?.second?.genreRequired == true
    val chosenGenre = catKey?.let { vm.genreSel[it] }
    val genre = chosenGenre ?: if (genreRequired) genres.firstOrNull() else null

    val pager = remember(catKey, genre) {
        current?.let { (a, c) -> vm.pager("$catKey|$genre") { CatalogPager(a, c, genre) } }
    }

    LaunchedEffect(pager) {
        if (pager != null && pager.items.isEmpty()) pager.loadMore()
    }
    LaunchedEffect(gridState, pager) {
        snapshotFlow {
            val info = gridState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) to info.totalItemsCount
        }.collect { (last, total) ->
            if (pager != null && total > 0 && last >= total - 12) pager.loadMore()
        }
    }

    fun scrollTop() = scope.launch { gridState.animateScrollToItem(0) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(104.dp),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 130.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            Column {
                PageHeader("Browse", Modifier.padding(start = 0.dp))
                TabStrip(
                    options = listOf("Movies", "TV Shows", "Franchises"),
                    selected = vm.typeIndex,
                    onSelect = { vm.typeIndex = it; scrollTop() },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                )
                if (!showFranchises && catalogs.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                        itemsIndexed(catalogs, key = { i, it -> "$i-${it.first.transportUrl}-${it.second.id}" }) { i, (a, c) ->
                            val service = if (i >= addonCatalogs.size) services.getOrNull(i - addonCatalogs.size)?.first else null
                            GlassChip(
                                text = when {
                                    service != null -> service.name
                                    multipleAddons -> "${c.name} (${a.manifest.name})"
                                    else -> c.name
                                },
                                selected = i == catIdx,
                                onClick = {
                                    vm.catalogIndex[vm.typeIndex] = i
                                    scrollTop()
                                },
                                leading = if (service != null) {
                                    { Box(Modifier.size(9.dp).clip(CircleShape).background(Color(service.color))) }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
                if (!showFranchises && genres.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .bounceClick(0.95f) { genrePicker = true }
                            .clip(CircleShape)
                            .background(Ink.copy(alpha = 0.07f))
                            .padding(start = 15.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(genre ?: "All genres", style = GlassType.footnote, color = Ink)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.KeyboardArrowDown, "Choose genre", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
                if (showFranchises) {
                    Text(
                        "The big film series, every entry in release order.",
                        style = GlassType.subhead,
                        color = TextSecondary,
                        modifier = Modifier.padding(start = 4.dp, top = 14.dp),
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
        }

        if (showFranchises) {
            items(FRANCHISES, key = { "franchise-${it.id}" }, span = { GridItemSpan(if (maxLineSpan >= 6) maxLineSpan / 2 else maxLineSpan) }) { f ->
                FranchiseCard(f, onClick = { onOpenFranchise(f.id) })
            }
        } else if (current == null) {
            item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 4.dp)) {
                    Text("Nothing to browse here", style = GlassType.title1, color = Ink)
                    Spacer(Modifier.height(6.dp))
                    Text("None of your add-ons have a catalog for this. Add one from Settings.", style = GlassType.subhead, color = TextSecondary)
                }
            }
        } else if (pager != null) {
            if (pager.items.isEmpty() && pager.loading) {
                items(12, key = { "ph-$it" }) {
                    Placeholder(Modifier.fillMaxWidth().aspectRatio(2f / 3f), PosterShape)
                }
            }
            items(pager.items, key = { it.type + ":" + it.id }) { item ->
                PosterCard(item, onClick = { onOpen(item.type, item.id) }, modifier = Modifier.fillMaxWidth().animateItem())
            }
            if (pager.loading && pager.items.isNotEmpty()) {
                item(key = "loading", span = { GridItemSpan(maxLineSpan) }) {
                    SweepLine(Modifier.fillMaxWidth().padding(horizontal = 60.dp, vertical = 20.dp))
                }
            }
            pager.error?.let { msg ->
                item(key = "error", span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("This catalog didn't load: $msg", style = GlassType.footnote, color = TextTertiary)
                        Spacer(Modifier.height(10.dp))
                        GlassButton("Try again", onClick = { scope.launch { pager.loadMore() } })
                    }
                }
            }
            if (!pager.loading && pager.error == null && pager.items.isEmpty() && pager.endReached) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Text("No titles here.", style = GlassType.subhead, color = TextSecondary, modifier = Modifier.padding(24.dp))
                }
            }
        }
    }

    if (genrePicker && catKey != null) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { genrePicker = false },
            sheetState = sheet,
            containerColor = SheetColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { BottomSheetDefaults.DragHandle(color = Hairline) },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
            ) {
                Text("Genre", style = GlassType.title1, color = Ink)
                Spacer(Modifier.height(14.dp))
                GenreGrid(
                    options = (if (genreRequired) emptyList() else listOf<String?>(null)) + genres,
                    selected = genre,
                    onPick = {
                        vm.genreSel[catKey] = it
                        genrePicker = false
                        scrollTop()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenreGrid(options: List<String?>, selected: String?, onPick: (String?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { g ->
            GlassChip(g ?: "All genres", selected = g == selected, onClick = { onPick(g) })
        }
    }
}
