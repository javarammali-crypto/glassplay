package com.glassplay.app.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.glassplay.app.CrashLog
import com.glassplay.app.Graph
import com.glassplay.app.data.UpdateState
import com.glassplay.app.ui.account.AuthScreen
import com.glassplay.app.ui.addons.AddonsScreen
import com.glassplay.app.ui.components.GlassButton
import com.glassplay.app.ui.components.GlassDialog
import com.glassplay.app.ui.components.GlassTabBar
import com.glassplay.app.ui.components.ProgressLine
import com.glassplay.app.ui.components.Spinner
import com.glassplay.app.ui.components.TabItem
import com.glassplay.app.ui.components.formatBytes
import com.glassplay.app.ui.components.frostedBackdrop
import com.glassplay.app.ui.detail.DetailScreen
import com.glassplay.app.ui.discover.DiscoverScreen
import com.glassplay.app.ui.discover.FranchiseScreen
import com.glassplay.app.ui.downloads.DownloadedTitleScreen
import com.glassplay.app.ui.downloads.DownloadsScreen
import com.glassplay.app.ui.home.HomeScreen
import com.glassplay.app.ui.search.SearchScreen
import com.glassplay.app.ui.settings.SettingsScreen
import com.glassplay.app.ui.theme.AmbientBackground
import com.glassplay.app.ui.theme.Danger
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.TextSecondary
import com.glassplay.app.ui.theme.TextTertiary
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

/** Decelerates hard, like a card coming to rest. */
private val Settle = CubicBezierEasing(0.2f, 0.9f, 0.1f, 1f)

private val TabRoutes = listOf("home", "discover", "search", "downloads", "settings")

@Composable
fun AppRoot() {
    val accounts = Graph.accounts
    val ready by accounts.ready.collectAsState()
    val user by accounts.user.collectAsState()
    when {
        !ready -> Box(Modifier.fillMaxSize()) {
            AmbientBackground()
            Spinner(Modifier.align(Alignment.Center))
        }
        accounts.enabled && user == null -> AuthScreen()
        else -> MainApp()
    }
    CrashReportDialog()
    UpdateDialog()
}

/** A page pushed on top: slides in from the right while the page below drifts back. */
private fun NavGraphBuilder.pushed(
    route: String,
    arguments: List<androidx.navigation.NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(
    route = route,
    arguments = arguments,
    enterTransition = { slideInHorizontally(tween(460, easing = Settle)) { it } },
    exitTransition = { slideOutHorizontally(tween(460, easing = Settle)) { -it / 4 } + fadeOut(tween(460), targetAlpha = 0.4f) },
    popEnterTransition = { slideInHorizontally(tween(420, easing = Settle)) { -it / 4 } + fadeIn(tween(420), initialAlpha = 0.4f) },
    popExitTransition = { slideOutHorizontally(tween(420, easing = Settle)) { it } },
) { content(it) }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
    initialState.destination.route in TabRoutes && targetState.destination.route in TabRoutes

@Composable
private fun MainApp() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val downloads by Graph.downloads.items.collectAsState()
    val downloading = downloads.any { it.isActive }

    val tabs = listOf(
        TabItem("home", "Home", Icons.Rounded.Home),
        TabItem("discover", "Browse", Icons.Rounded.GridView),
        TabItem("search", "Search", Icons.Rounded.Search),
        TabItem("downloads", "Downloads", Icons.Rounded.Download, badge = downloading),
        TabItem("settings", "Settings", Icons.Rounded.Tune),
    )
    val tabIndex = tabs.indexOfFirst { it.route == route }

    fun selectTab(target: String) {
        nav.navigate(target) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openDetail: (String, String) -> Unit = { type, id ->
        nav.navigate("detail/${Uri.encode(type)}/${Uri.encode(id)}")
    }
    // Opens the title and starts it straight away.
    val playTitle: (String, String) -> Unit = { type, id ->
        nav.navigate("detail/${Uri.encode(type)}/${Uri.encode(id)}?play=true")
    }

    val haze = remember { HazeState() }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            AmbientBackground()

            NavHost(
                modifier = Modifier.fillMaxSize(),
                navController = nav,
                startDestination = "home",
                // Tabs cross-fade in place, with the new one settling up from slightly smaller.
                enterTransition = {
                    if (isTabSwitch()) fadeIn(tween(260, delayMillis = 60)) + scaleIn(tween(360, easing = Settle), initialScale = 0.985f)
                    else EnterTransition.None
                },
                exitTransition = { if (isTabSwitch()) fadeOut(tween(140)) else ExitTransition.None },
                popEnterTransition = { fadeIn(tween(260)) },
                popExitTransition = { fadeOut(tween(160)) },
            ) {
                composable("home") {
                    HomeScreen(onOpen = openDetail, onPlay = playTitle, onGoAddons = { nav.navigate("addons") }, onSearch = { selectTab("search") })
                }
                composable("discover") {
                    DiscoverScreen(onOpen = openDetail, onOpenFranchise = { nav.navigate("franchise/${Uri.encode(it)}") })
                }
                composable("search") { SearchScreen(onOpen = openDetail) }
                composable("downloads") {
                    DownloadsScreen(onOpenTitle = { nav.navigate("downloaded/${Uri.encode(it)}") })
                }
                composable("settings") { SettingsScreen(onOpenAddons = { nav.navigate("addons") }) }

                pushed("addons") { AddonsScreen(onBack = { nav.popBackStack() }) }
                pushed("franchise/{id}", listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                    FranchiseScreen(
                        id = entry.arguments?.getString("id").orEmpty(),
                        onBack = { nav.popBackStack() },
                        onOpen = openDetail,
                    )
                }
                pushed("downloaded/{metaId}", listOf(navArgument("metaId") { type = NavType.StringType })) { entry ->
                    DownloadedTitleScreen(
                        metaId = entry.arguments?.getString("metaId").orEmpty(),
                        onBack = { nav.popBackStack() },
                        onOpenDetails = openDetail,
                    )
                }
                pushed(
                    "detail/{type}/{id}?play={play}",
                    listOf(
                        navArgument("type") { type = NavType.StringType },
                        navArgument("id") { type = NavType.StringType },
                        navArgument("play") { type = NavType.BoolType; defaultValue = false },
                    ),
                ) { entry ->
                    DetailScreen(
                        type = entry.arguments?.getString("type").orEmpty(),
                        id = entry.arguments?.getString("id").orEmpty(),
                        autoPlay = entry.arguments?.getBoolean("play") == true,
                        onBack = { nav.popBackStack() },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = tabIndex >= 0,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(420, easing = Settle)) { it } + fadeIn(),
            exit = slideOutVertically(tween(260)) { it } + fadeOut(tween(200)),
        ) {
            GlassTabBar(tabs, tabIndex.coerceAtLeast(0), onSelect = { i -> selectTab(tabs[i].route) }, backdrop = Modifier.frostedBackdrop(haze))
        }
    }
}

/** Offers a newer GlassPlay release, downloads it and hands it to Android's installer. */
@Composable
private fun UpdateDialog() {
    val state by Graph.updater.state.collectAsState()
    val s = state
    val release = when (s) {
        is UpdateState.Available -> s.release
        is UpdateState.Downloading -> s.release
        is UpdateState.ReadyToInstall -> s.release
        is UpdateState.Failed -> s.release
        else -> null
    } ?: return
    GlassDialog(onDismiss = { if (s !is UpdateState.Downloading) Graph.updater.dismiss() }) {
        Text("${release.name} is ready", style = GlassType.title2, color = Ink)
        Text("You have ${Graph.updater.currentName}.", style = GlassType.subhead, color = TextSecondary)
        if (release.notes.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                release.notes,
                style = GlassType.footnote,
                color = TextSecondary,
                modifier = Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState()),
            )
        }
        Spacer(Modifier.height(18.dp))
        when (s) {
            is UpdateState.Downloading -> {
                ProgressLine(s.progress, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                val speed = if (s.bytesPerSecond > 0) "  ${formatBytes(s.bytesPerSecond)}/s" else ""
                Text("Downloading ${(s.progress * 100).toInt()}%$speed", style = GlassType.footnote, color = TextSecondary)
            }
            is UpdateState.ReadyToInstall -> {
                Text(
                    "If Android asks, allow GlassPlay to install apps, then come back and tap Install again.",
                    style = GlassType.footnote,
                    color = TextTertiary,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton("Later", onClick = { Graph.updater.dismiss() }, modifier = Modifier.weight(1f))
                    GlassButton("Install", primary = true, onClick = { Graph.updater.install(s.file) }, modifier = Modifier.weight(1f))
                }
            }
            else -> {
                if (s is UpdateState.Failed) {
                    Text(s.message, style = GlassType.footnote, color = Danger)
                    Spacer(Modifier.height(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton("Later", onClick = { Graph.updater.dismiss() }, modifier = Modifier.weight(1f))
                    GlassButton("Update", primary = true, onClick = { Graph.updater.download(release) }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** After a crash, shows what went wrong so it can be copied and reported. */
@Composable
private fun CrashReportDialog() {
    val context = LocalContext.current
    var report by remember { mutableStateOf(CrashLog.pending(context)) }
    val clipboard = LocalClipboardManager.current
    val text = report ?: return
    val dismiss = {
        CrashLog.clear()
        report = null
    }
    GlassDialog(onDismiss = dismiss) {
        Column {
            Text("GlassPlay closed unexpectedly", style = GlassType.title2, color = Ink)
            Spacer(Modifier.height(6.dp))
            Text("Copy the details and send them along so the problem can be fixed.", style = GlassType.subhead, color = TextSecondary)
            Spacer(Modifier.height(12.dp))
            Text(
                text,
                fontSize = 10.sp,
                color = TextTertiary,
                modifier = Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Close", onClick = dismiss, modifier = Modifier.weight(1f))
                GlassButton(
                    "Copy details",
                    onClick = {
                        clipboard.setText(AnnotatedString(text))
                        dismiss()
                    },
                    primary = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
