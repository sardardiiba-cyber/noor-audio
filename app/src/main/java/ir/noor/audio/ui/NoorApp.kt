package ir.noor.audio.ui

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import ir.noor.audio.MainActivity
import ir.noor.audio.ui.theme.Noor

fun NavHostController.openContent(id: String) = navigate("content/${Uri.encode(id)}") { launchSingleTop = true }

@Composable
fun NoorApp(viewModel: NoorViewModel, openRequest: String?, onRequestHandled: () -> Unit) {
    val nav = rememberNavController()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(openRequest) {
        when (openRequest) {
            MainActivity.EXTRA_OPEN_PLAYER -> nav.navigate("now") { launchSingleTop = true }
            MainActivity.EXTRA_OPEN_DOWNLOADS -> {
                tab = 2
                nav.popBackStack("home", false)
            }
        }
        if (openRequest != null) onRequestHandled()
    }

    Box(Modifier.fillMaxSize().background(Noor.colors.night)) {
        NavHost(
            navController = nav,
            startDestination = "home",
            enterTransition = { fadeIn(tween(220)) },
            exitTransition = { fadeOut(tween(160)) }
        ) {
            composable("home") {
                Home(viewModel, nav, tab) { tab = it }
            }
            composable(
                "now",
                enterTransition = { slideInVertically(tween(320)) { it } },
                popExitTransition = { slideOutVertically(tween(280)) { it } }
            ) { NowPlayingScreen(viewModel, onClose = { nav.popBackStack() }) }
            composable("content/{id}") { entry ->
                ContentScreen(viewModel, nav, entry.arguments?.getString("id").orEmpty())
            }
            composable("pdf/{id}") { entry ->
                PdfScreen(viewModel, entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
            }
            composable("settings") { SettingsScreen(viewModel, onBack = { nav.popBackStack() }) }
        }
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 156.dp)
        )
    }
}

@Composable
private fun Home(viewModel: NoorViewModel, nav: NavHostController, tab: Int, onTab: (Int) -> Unit) {
    val c = Noor.colors
    val tabs = listOf(
        "پلیر گوشی" to Icons.Rounded.LibraryMusic,
        "دنیای نور" to Icons.Rounded.AutoStories,
        "دانلودها" to Icons.Rounded.DownloadForOffline
    )
    Scaffold(
        containerColor = c.night,
        bottomBar = {
            Column {
                MiniPlayer(viewModel) { nav.navigate("now") { launchSingleTop = true } }
                NavigationBar(containerColor = c.deep) {
                    tabs.forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { onTab(i) },
                            icon = { Icon(icon, null) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = c.onGold,
                                selectedTextColor = c.gold,
                                indicatorColor = c.gold,
                                unselectedIconColor = c.textMuted,
                                unselectedTextColor = c.textMuted
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> PlayerTab(viewModel, onSettings = { nav.navigate("settings") })
                1 -> WorldTab(viewModel, onOpen = { nav.openContent(it) })
                else -> DownloadsTab(viewModel, onReadPdf = { nav.navigate("pdf/$it") })
            }
        }
    }
}

@Composable
fun MiniPlayer(viewModel: NoorViewModel, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val state by viewModel.player.state.collectAsStateWithLifecycle()
    val item = state.current ?: return
    val c = Noor.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(shape)
            .background(c.surfaceHigh)
            .border(1.dp, c.gold.copy(alpha = .35f), shape)
            .clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(item.artworkUri, Icons.Rounded.MusicNote, 44.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    state.error ?: item.artist.ifBlank { if (state.buffering) "در حال دریافت…" else "نور" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.error != null) c.danger else c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Transport controls keep their universal left-to-right order.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row {
                    IconButton(onClick = viewModel.player::togglePlayPause) {
                        Icon(
                            if (state.showPause) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            if (state.showPause) "توقف" else "پخش",
                            tint = c.gold
                        )
                    }
                    IconButton(onClick = viewModel.player::next) { Icon(Icons.Rounded.SkipNext, "بعدی", tint = c.gold) }
                }
            }
        }
        MiniProgress(viewModel)
    }
}

@Composable
private fun MiniProgress(viewModel: NoorViewModel) {
    val progress by viewModel.player.progress.collectAsStateWithLifecycle()
    val fraction = if (progress.durationMs > 0) progress.positionMs.toFloat() / progress.durationMs else 0f
    LinearProgressIndicator(
        progress = { fraction.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth(),
        color = Noor.colors.gold,
        trackColor = Noor.colors.outline
    )
}
