package com.glassplay.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.glassplay.app.Graph
import com.glassplay.app.data.MetaPreview
import com.glassplay.app.data.TYPE_MOVIE
import com.glassplay.app.data.TYPE_SERIES
import com.glassplay.app.ui.components.GlassChip
import com.glassplay.app.ui.components.GlassTextField
import com.glassplay.app.ui.components.PageHeader
import com.glassplay.app.ui.components.Placeholder
import com.glassplay.app.ui.components.PosterCard
import com.glassplay.app.ui.components.PosterShape
import com.glassplay.app.ui.components.bounceClick
import com.glassplay.app.ui.components.noRippleClick
import com.glassplay.app.ui.theme.AccentInk
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.TextSecondary
import com.glassplay.app.ui.theme.TextTertiary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

private sealed interface SearchState {
    data object Idle : SearchState
    data object Searching : SearchState
    data class Done(val query: String, val results: List<MetaPreview>) : SearchState
}

private enum class Kind(val label: String) { ALL("All"), MOVIES("Movies"), SHOWS("TV Shows"), OTHER("Other") }

/** Search every add-on at once; results come back as one grid, best matches first. */
@Composable
fun SearchScreen(onOpen: (String, String) -> Unit) {
    val addons by Graph.addons.installed.collectAsState()
    val recents by Graph.recents.items.collectAsState()
    val focus = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    var query by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(Kind.ALL) }
    var state by remember { mutableStateOf<SearchState>(SearchState.Idle) }

    val searchCatalogs = remember(addons) {
        addons.flatMap { a -> a.manifest.catalogs.filter { it.supportsSearch }.map { a to it } }
    }

    LaunchedEffect(Unit) { if (query.isEmpty()) focusRequester.requestFocus() }

    LaunchedEffect(query, searchCatalogs) {
        val q = query.trim()
        if (q.length < 2) {
            state = SearchState.Idle
            return@LaunchedEffect
        }
        delay(350)
        state = SearchState.Searching
        val lists = coroutineScope {
            searchCatalogs.map { (a, c) ->
                async {
                    try {
                        Graph.client.catalog(a, c, mapOf("search" to q))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        emptyList()
                    }
                }
            }.awaitAll()
        }
        // Interleave the add-ons' lists so each one's best match comes near the top.
        val merged = LinkedHashMap<String, MetaPreview>()
        val longest = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until longest) lists.forEach { l -> l.getOrNull(i)?.let { merged.putIfAbsent(it.type + ":" + it.id, it) } }
        state = SearchState.Done(q, merged.values.toList())
    }

    val open: (MetaPreview) -> Unit = { item ->
        Graph.recents.add(query)
        focus.clearFocus()
        onOpen(item.type, item.id)
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(104.dp),
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 130.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            Column {
                PageHeader("Search")
                GlassTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Films, shows, people",
                    leading = Icons.Rounded.Search,
                    imeAction = ImeAction.Search,
                    onSubmit = {
                        Graph.recents.add(query)
                        focus.clearFocus()
                    },
                    height = 54.dp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).focusRequester(focusRequester),
                )
                val s = state
                if (s is SearchState.Done && s.results.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Kind.entries.filter { k -> k == Kind.ALL || s.results.any { matches(k, it) } }.forEach { k ->
                            GlassChip(k.label, selected = k == kind, onClick = { kind = k })
                        }
                    }
                }
            }
        }

        when (val s = state) {
            SearchState.Idle -> {
                item(key = "idle", span = { GridItemSpan(maxLineSpan) }) {
                    Idle(
                        hasSearch = searchCatalogs.isNotEmpty(),
                        recents = recents,
                        onPick = { query = it },
                        onRemove = { Graph.recents.remove(it) },
                        onClear = { Graph.recents.clear() },
                    )
                }
            }
            SearchState.Searching -> items(9, key = { "ph-$it" }) {
                Placeholder(Modifier.fillMaxWidth().aspectRatio(2f / 3f), PosterShape)
            }
            is SearchState.Done -> {
                val shown = s.results.filter { matches(kind, it) }
                if (shown.isEmpty()) {
                    item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.padding(horizontal = 4.dp, vertical = 28.dp)) {
                            Text("No matches for \"${s.query}\"", style = GlassType.title3, color = Ink)
                            Spacer(Modifier.height(4.dp))
                            Text("Check the spelling, or try the original title.", style = GlassType.subhead, color = TextSecondary)
                        }
                    }
                }
                items(shown, key = { it.type + ":" + it.id }) { item ->
                    PosterCard(item, onClick = { open(item) }, modifier = Modifier.fillMaxWidth().animateItem())
                }
            }
        }
    }
}

private fun matches(kind: Kind, item: MetaPreview): Boolean = when (kind) {
    Kind.ALL -> true
    Kind.MOVIES -> item.type == TYPE_MOVIE
    Kind.SHOWS -> item.type == TYPE_SERIES
    Kind.OTHER -> item.type != TYPE_MOVIE && item.type != TYPE_SERIES
}

@Composable
private fun Idle(
    hasSearch: Boolean,
    recents: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
        if (!hasSearch) {
            Text(
                "None of your add-ons can search. Install one that can from Settings.",
                style = GlassType.subhead,
                color = TextSecondary,
                modifier = Modifier.padding(top = 12.dp),
            )
            return@Column
        }
        if (recents.isEmpty()) return@Column
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent", style = GlassType.title3, color = Ink, modifier = Modifier.weight(1f))
            Text("Clear", style = GlassType.callout, color = AccentInk, modifier = Modifier.noRippleClick(onClear).padding(8.dp))
        }
        recents.forEach { r ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .bounceClick(0.98f) { onPick(r) }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.History, null, tint = TextTertiary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(14.dp))
                Text(r, style = GlassType.body, color = Ink, modifier = Modifier.weight(1f))
                Icon(
                    Icons.Rounded.Close,
                    "Remove",
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp).noRippleClick { onRemove(r) },
                )
            }
        }
    }
}
