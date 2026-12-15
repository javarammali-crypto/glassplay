package com.glassplay.app.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassplay.app.Graph
import com.glassplay.app.account.AccountException
import com.glassplay.app.account.UserProfile
import com.glassplay.app.data.SubtitleBackground
import com.glassplay.app.data.SubtitleColor
import com.glassplay.app.data.SubtitleSize
import com.glassplay.app.data.SubtitleStyle
import com.glassplay.app.data.UpdateState
import com.glassplay.app.ui.components.GlassButton
import com.glassplay.app.ui.components.GlassDialog
import com.glassplay.app.ui.components.GlassSegmented
import com.glassplay.app.ui.components.GlassTextField
import com.glassplay.app.ui.components.PageHeader
import com.glassplay.app.ui.components.bounceClick
import com.glassplay.app.ui.theme.Danger
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Hairline
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.LocalPalette
import com.glassplay.app.ui.theme.Marquee
import com.glassplay.app.ui.theme.TextSecondary
import com.glassplay.app.ui.theme.TextTertiary
import com.glassplay.app.ui.theme.ThemeMode
import com.glassplay.app.ui.theme.UiFamily as Ui
import kotlinx.coroutines.launch

/** Initials on amber, for the signed-in person. */
@Composable
fun Avatar(profile: UserProfile?, size: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size.dp).clip(CircleShape).background(Marquee),
        contentAlignment = Alignment.Center,
    ) {
        Text(profile?.initials ?: "", style = if (size >= 60) GlassType.title2 else GlassType.callout, color = Color(0xFF1B1300))
    }
}

@Composable
fun SettingsScreen(onOpenAddons: () -> Unit) {
    val theme by Graph.settings.theme.collectAsState()
    val subtitles by Graph.settings.subtitles.collectAsState()
    val profile by Graph.accounts.profile.collectAsState()
    val update by Graph.updater.state.collectAsState()
    val autoPick by Graph.settings.autoPick.collectAsState()
    val addons by Graph.addons.installed.collectAsState()
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    fun setSubs(style: SubtitleStyle) = Graph.settings.setSubtitles(style)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 130.dp)) {
        item(key = "title") { PageHeader("Settings") }

        if (Graph.accounts.enabled) {
            item(key = "account") {
                Group {
                    Row(
                        Modifier.fillMaxWidth().bounceClick(0.98f) { editing = true }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(profile, 52)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(profile?.fullName?.ifBlank { null } ?: "Your account", style = GlassType.headline, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(profile?.email.orEmpty(), style = GlassType.footnote, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("Edit", style = GlassType.callout, color = com.glassplay.app.ui.theme.AccentInk)
                    }
                    Divider()
                    NavRow(Icons.AutoMirrored.Rounded.Logout, "Sign out", color = Danger) { confirmSignOut = true }
                }
            }
        }

        item(key = "lib") {
            Label("Library")
            Group {
                NavRow(Icons.Rounded.Extension, "Add-ons", value = "${addons.size} installed", onClick = onOpenAddons)
            }
        }

        item(key = "playback") {
            Label("Playback")
            Group {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Pick the best stream for me", style = GlassType.callout, color = Ink)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (autoPick) "Play starts the stream most likely to play smoothly. The full list is under Streams."
                            else "Play shows every stream so you can choose.",
                            style = GlassType.footnote,
                            color = TextSecondary,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = autoPick,
                        onCheckedChange = { Graph.settings.setAutoPick(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF1B1300),
                            checkedTrackColor = Marquee,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = TextTertiary,
                            uncheckedBorderColor = Color.Transparent,
                        ),
                    )
                }
            }
        }

        item(key = "appearance") {
            Label("Appearance")
            Group {
                Column(Modifier.padding(16.dp)) {
                    GlassSegmented(
                        options = ThemeMode.entries.map { it.label },
                        selected = theme.ordinal,
                        onSelect = { Graph.settings.setTheme(ThemeMode.entries[it]) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Title pages and the player stay dark either way.", style = GlassType.footnote, color = TextTertiary)
                }
            }
        }

        item(key = "subs") {
            Label("Subtitles")
            Group {
                Column(Modifier.padding(16.dp)) {
                    SubtitlePreview(subtitles)
                    Spacer(Modifier.height(18.dp))
                    Text("Colour", style = GlassType.callout, color = Ink)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SubtitleColor.entries.forEach { c ->
                            ColorSwatch(Color(c.argb), selected = c == subtitles.textColor) { setSubs(subtitles.copy(textColor = c)) }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Background", style = GlassType.callout, color = Ink)
                    Spacer(Modifier.height(10.dp))
                    GlassSegmented(
                        options = SubtitleBackground.entries.map { it.label },
                        selected = subtitles.background.ordinal,
                        onSelect = { setSubs(subtitles.copy(background = SubtitleBackground.entries[it])) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(18.dp))
                    Text("Size", style = GlassType.callout, color = Ink)
                    Spacer(Modifier.height(10.dp))
                    GlassSegmented(
                        options = SubtitleSize.entries.map { if (it == SubtitleSize.HUGE) "Largest" else it.label },
                        selected = subtitles.size.ordinal,
                        onSelect = { setSubs(subtitles.copy(size = SubtitleSize.entries[it])) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item(key = "about") {
            Label("About")
            Group {
                val status = when (val u = update) {
                    UpdateState.Checking -> "Checking…"
                    UpdateState.UpToDate -> "Up to date"
                    is UpdateState.Failed -> u.message
                    else -> null
                }
                NavRow(
                    Icons.Rounded.SystemUpdate,
                    "Check for updates",
                    value = status ?: Graph.updater.currentName,
                    onClick = { Graph.updater.check(manual = true) },
                )
            }
            Text(
                "GlassPlay ${Graph.updater.currentName}",
                style = GlassType.caption,
                color = TextTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
            )
        }
    }

    if (editing) EditNameDialog(profile, onDismiss = { editing = false })
    if (confirmSignOut) {
        GlassDialog(onDismiss = { confirmSignOut = false }) {
            Text("Sign out?", style = GlassType.title2, color = Ink)
            Spacer(Modifier.height(6.dp))
            Text("Your add-ons and downloads stay on this phone.", style = GlassType.subhead, color = TextSecondary)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Cancel", onClick = { confirmSignOut = false }, modifier = Modifier.weight(1f))
                GlassButton(
                    "Sign out",
                    onClick = {
                        confirmSignOut = false
                        scope.launch { Graph.accounts.signOut() }
                    },
                    fill = Danger,
                    contentColor = Color.White,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = GlassType.title3, color = Ink, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 10.dp))
}

/** Rows that belong together, on one lifted surface. */
@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (p.isDark) Color.White.copy(alpha = 0.05f) else Color.White)
            .border(0.5.dp, Hairline, RoundedCornerShape(20.dp)),
        content = content,
    )
}

@Composable
private fun Divider() {
    Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(Hairline))
}

@Composable
private fun NavRow(icon: ImageVector, title: String, value: String? = null, color: Color? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().bounceClick(0.98f, onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color ?: Ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, style = GlassType.callout, color = color ?: Ink, modifier = Modifier.weight(1f))
        value?.let { Text(it, style = GlassType.footnote, color = TextSecondary, maxLines = 1) }
        if (color == null) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = TextTertiary)
    }
}

/** A frame from a film with a line of subtitles in the chosen style. */
@Composable
private fun SubtitlePreview(style: SubtitleStyle) {
    val shape = RoundedCornerShape(14.dp)
    val boxed = style.background != SubtitleBackground.SHADOW
    val textColor by animateColorAsState(Color(style.textColor.argb), label = "subColor")
    val boxColor by animateColorAsState(Color(style.background.argb), label = "subBox")
    val scale by animateFloatAsState(style.size.scale, label = "subSize")
    Box(
        Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF233A5E), Color(0xFF3B2B4F), Color(0xFF7A4A24))))
            .border(0.5.dp, Hairline, shape),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Text(
            "Where are we going?\nSomewhere we've never been.",
            textAlign = TextAlign.Center,
            style = TextStyle(
                fontFamily = Ui,
                fontSize = (15 * scale).sp,
                fontWeight = FontWeight.Medium,
                lineHeight = (20 * scale).sp,
                shadow = if (boxed) null else Shadow(Color.Black, blurRadius = 6f),
            ),
            color = textColor,
            modifier = Modifier
                .padding(bottom = 14.dp, start = 12.dp, end = 12.dp)
                .background(boxColor, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ColorSwatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    val grow by animateFloatAsState(if (selected) 1.1f else 1f, label = "swatch")
    Box(
        Modifier
            .scale(grow)
            .size(38.dp)
            .clip(CircleShape)
            .background(color)
            .border(if (selected) 3.dp else 1.dp, if (selected) Marquee else Hairline, CircleShape)
            .bounceClick(0.85f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun EditNameDialog(profile: UserProfile?, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var first by remember { mutableStateOf(profile?.firstName.orEmpty()) }
    var last by remember { mutableStateOf(profile?.lastName.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    GlassDialog(onDismiss = onDismiss) {
        Text("Your name", style = GlassType.title2, color = Ink)
        Spacer(Modifier.height(14.dp))
        GlassTextField(first, { first = it }, "First name", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        GlassTextField(last, { last = it }, "Last name", modifier = Modifier.fillMaxWidth())
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = GlassType.footnote, color = Danger)
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
            GlassButton(
                "Save",
                primary = true,
                onClick = {
                    if (first.isBlank()) {
                        error = "Enter your first name."
                    } else {
                        scope.launch {
                            try {
                                Graph.accounts.updateName(first, last)
                                onDismiss()
                            } catch (e: AccountException) {
                                error = e.message
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
