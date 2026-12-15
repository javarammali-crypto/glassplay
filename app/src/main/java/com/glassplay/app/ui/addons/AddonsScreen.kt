package com.glassplay.app.ui.addons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.glassplay.app.Graph
import com.glassplay.app.data.InstalledAddon
import com.glassplay.app.data.typeLabel
import com.glassplay.app.ui.components.GlassButton
import com.glassplay.app.ui.components.GlassDialog
import com.glassplay.app.ui.components.GlassIconButton
import com.glassplay.app.ui.components.GlassTextField
import com.glassplay.app.ui.components.SweepLine
import com.glassplay.app.ui.components.Tag
import com.glassplay.app.ui.components.noRippleClick
import com.glassplay.app.ui.theme.Background
import com.glassplay.app.ui.theme.Danger
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Hairline
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.LocalPalette
import com.glassplay.app.ui.theme.TextSecondary
import com.glassplay.app.ui.theme.TextTertiary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun AddonsScreen(onBack: () -> Unit) {
    val addons by Graph.addons.installed.collectAsState()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current

    var url by rememberSaveable { mutableStateOf("") }
    var installing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<InstalledAddon?>(null) }
    var removeTarget by remember { mutableStateOf<InstalledAddon?>(null) }

    fun fetch() {
        if (url.isBlank() || installing) return
        focus.clearFocus()
        installing = true
        error = null
        scope.launch {
            try {
                pending = Graph.client.fetchManifest(url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "That link didn't respond."
            } finally {
                installing = false
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize().background(Background), contentPadding = PaddingValues(bottom = 48.dp)) {
        item(key = "top") {
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 14.dp, end = 20.dp, top = 8.dp)) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, overArt = false)
                Spacer(Modifier.height(18.dp))
                Text("Add-ons", style = GlassType.display, color = Ink, modifier = Modifier.padding(start = 6.dp))
                Text(
                    "Add-ons supply the catalogs, details and streams. Ones built for Stremio work here too.",
                    style = GlassType.subhead,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                )
            }
        }

        item(key = "install") {
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassTextField(
                        value = url,
                        onValueChange = { url = it; error = null },
                        placeholder = "Paste a manifest link",
                        leading = Icons.Rounded.Link,
                        imeAction = ImeAction.Go,
                        keyboardType = KeyboardType.Uri,
                        onSubmit = { fetch() },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(10.dp))
                    GlassButton("Add", onClick = { fetch() }, primary = true, enabled = url.isNotBlank() && !installing, height = 52.dp)
                }
                if (installing) {
                    Spacer(Modifier.height(12.dp))
                    SweepLine(Modifier.fillMaxWidth())
                }
                error?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, style = GlassType.footnote, color = Danger)
                }
            }
        }

        item(key = "installed-title") {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
                Text("Installed", style = GlassType.title3, color = Ink, modifier = Modifier.weight(1f))
                Text("${addons.size}", style = GlassType.footnote, color = TextTertiary)
            }
            Text(
                "Details come from the first add-on that has them. Move the one you trust most to the top.",
                style = GlassType.footnote,
                color = TextTertiary,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(8.dp))
        }

        itemsIndexed(addons, key = { _, a -> a.transportUrl }) { index, addon ->
            AddonRow(
                addon = addon,
                position = index + 1,
                canMoveUp = index > 0,
                modifier = Modifier.animateItem(),
                onMoveUp = { Graph.addons.moveUp(addon.transportUrl) },
                onRemove = { removeTarget = addon },
            )
        }
    }

    pending?.let { a ->
        GlassDialog(onDismiss = { pending = null }) {
            AddonHeader(a)
            a.manifest.description?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, style = GlassType.subhead, color = TextSecondary, maxLines = 6, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(12.dp))
            Capabilities(a)
            Spacer(Modifier.height(20.dp))
            val alreadyInstalled = addons.any { it.manifest.id == a.manifest.id }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Cancel", onClick = { pending = null }, modifier = Modifier.weight(1f))
                GlassButton(
                    if (alreadyInstalled) "Update" else "Install",
                    onClick = {
                        Graph.addons.install(a)
                        pending = null
                        url = ""
                    },
                    primary = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    removeTarget?.let { a ->
        GlassDialog(onDismiss = { removeTarget = null }) {
            Text("Remove ${a.manifest.name}?", style = GlassType.title2, color = Ink)
            Spacer(Modifier.height(6.dp))
            Text("Its catalogs and streams will disappear. You can add it again any time.", style = GlassType.subhead, color = TextSecondary)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Keep", onClick = { removeTarget = null }, modifier = Modifier.weight(1f))
                GlassButton(
                    "Remove",
                    onClick = {
                        Graph.addons.remove(a.transportUrl)
                        removeTarget = null
                    },
                    fill = Danger,
                    contentColor = Color.White,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** What an add-on provides, as small tags. */
@Composable
private fun Capabilities(a: InstalledAddon) {
    val parts = buildList {
        val cats = a.manifest.catalogs.size
        if (cats > 0) add("$cats catalog${if (cats > 1) "s" else ""}")
        if (a.hasResource("meta")) add("Details")
        if (a.hasResource("stream")) add("Streams")
        if (a.hasResource("subtitles")) add("Subtitles")
    }
    val types = a.manifest.types.joinToString(", ") { typeLabel(it) }
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            parts.forEach { Tag(it, color = TextSecondary) }
        }
        if (types.isNotEmpty()) {
            Text("For $types", style = GlassType.caption, color = TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun AddonHeader(a: InstalledAddon) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AddonLogo(a, 52)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(a.manifest.name, style = GlassType.title2, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (a.manifest.version.isNotEmpty()) {
                Text("Version ${a.manifest.version}", style = GlassType.footnote, color = TextTertiary)
            }
        }
    }
}

@Composable
private fun AddonLogo(a: InstalledAddon, size: Int) {
    val shape = RoundedCornerShape((size * 0.26f).dp)
    val p = LocalPalette.current
    Box(
        Modifier.size(size.dp).clip(shape).background(p.surfaceHigh).border(0.5.dp, Hairline, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(a.manifest.name.take(1).uppercase(), style = GlassType.title2, color = Ink)
        if (a.manifest.logo != null) {
            AsyncImage(model = a.manifest.logo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun AddonRow(
    addon: InstalledAddon,
    position: Int,
    canMoveUp: Boolean,
    modifier: Modifier,
    onMoveUp: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$position", style = GlassType.title3.copy(fontFamily = com.glassplay.app.ui.theme.MarqueeFamily), color = TextTertiary, modifier = Modifier.width(24.dp))
        AddonLogo(addon, 46)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(addon.manifest.name, style = GlassType.headline, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            addon.manifest.description?.let {
                Text(it, style = GlassType.footnote, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(6.dp))
        if (canMoveUp) {
            SmallRoundButton(onMoveUp) { Icon(Icons.Rounded.KeyboardArrowUp, "Move up", tint = Ink, modifier = Modifier.size(20.dp)) }
        }
        SmallRoundButton(onRemove) { Icon(Icons.Rounded.Delete, "Remove", tint = TextTertiary, modifier = Modifier.size(19.dp)) }
    }
}

@Composable
private fun SmallRoundButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).noRippleClick(onClick), contentAlignment = Alignment.Center) { content() }
}
