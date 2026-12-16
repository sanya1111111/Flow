package io.github.aedev.flow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryAddCheck
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryAddCheck
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.aedev.flow.player.PlaybackKind
import io.github.aedev.flow.ui.FlowViewModel
import io.github.aedev.flow.ui.components.PersistentMiniPlayer
import io.github.aedev.flow.ui.screens.ChannelScreen
import io.github.aedev.flow.ui.screens.FlowRecapScreen
import io.github.aedev.flow.ui.screens.HomeScreen
import io.github.aedev.flow.ui.screens.LibraryCollectionKind
import io.github.aedev.flow.ui.screens.LibraryCollectionScreen
import io.github.aedev.flow.ui.screens.LibraryScreen
import io.github.aedev.flow.ui.screens.MusicPlayerScreen
import io.github.aedev.flow.ui.screens.MusicScreen
import io.github.aedev.flow.ui.screens.SearchScreen
import io.github.aedev.flow.ui.screens.SettingsScreen
import io.github.aedev.flow.ui.screens.ShortsScreen
import io.github.aedev.flow.ui.screens.SubscriptionsScreen
import io.github.aedev.flow.ui.screens.VideoPlayerScreen
import io.github.aedev.flow.ui.screens.YourTasteScreen
import io.github.aedev.flow.ui.theme.FlowTheme
import kotlinx.serialization.Serializable

@Serializable object RouteHome
@Serializable object RouteShorts
@Serializable object RouteMusic
@Serializable object RouteSubs
@Serializable object RouteLibrary
@Serializable object RouteSearch
@Serializable object RouteVideoPlayer
@Serializable object RouteMusicPlayer
@Serializable object RouteYourTaste
@Serializable object RouteFlowRecap
@Serializable object RouteSettings
@Serializable data class RouteChannel(val id: String, val name: String, val thumb: String)
@Serializable data class RouteCollection(val kindName: String)

private data class TopTab(
    val labelRes: Int,
    val route: Any,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as FlowApplication).container
        setContent {
            val viewModel: FlowViewModel = viewModel(factory = FlowViewModel.Factory(container))
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            FlowTheme(themeMode = settings.themeMode) {
                FlowAppShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun FlowAppShell(viewModel: FlowViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    val topTabs = remember {
        listOf(
            TopTab(R.string.nav_home, RouteHome, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            TopTab(R.string.nav_shorts, RouteShorts, Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle, "nav_shorts"),
            TopTab(R.string.nav_music, RouteMusic, Icons.Filled.MusicNote, Icons.Outlined.MusicNote, "nav_music"),
            TopTab(R.string.nav_subs, RouteSubs, Icons.Filled.Subscriptions, Icons.Outlined.Subscriptions, "nav_subs"),
            TopTab(R.string.nav_library, RouteLibrary, Icons.Filled.LibraryAddCheck, Icons.Outlined.LibraryAddCheck, "nav_library"),
        )
    }

    val isFullPlayer =
        destination?.hasRoute(RouteVideoPlayer::class) == true ||
            destination?.hasRoute(RouteMusicPlayer::class) == true

    val openVideo: (io.github.aedev.flow.data.model.Video) -> Unit = { video ->
        viewModel.openVideo(video)
        navController.navigate(RouteVideoPlayer) { launchSingleTop = true }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!isFullPlayer) {
                Column {
                    PersistentMiniPlayer(
                        playerState = playerState,
                        onOpenPlayer = {
                            if (playerState.kind == PlaybackKind.MUSIC) {
                                navController.navigate(RouteMusicPlayer) { launchSingleTop = true }
                            } else if (playerState.kind == PlaybackKind.VIDEO) {
                                navController.navigate(RouteVideoPlayer) { launchSingleTop = true }
                            }
                        },
                        onTogglePlay = { viewModel.playerManager.togglePlayPause() },
                        onNext = { viewModel.skipNextTrack() },
                        onDismiss = { viewModel.playerManager.stopPlayback() },
                    )
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        topTabs.forEach { tab ->
                            val selected =
                                when (tab.route) {
                                    is RouteHome -> destination?.hasRoute(RouteHome::class) == true
                                    is RouteShorts -> destination?.hasRoute(RouteShorts::class) == true
                                    is RouteMusic -> destination?.hasRoute(RouteMusic::class) == true
                                    is RouteSubs -> destination?.hasRoute(RouteSubs::class) == true
                                    is RouteLibrary -> destination?.hasRoute(RouteLibrary::class) == true
                                    else -> false
                                }
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = RouteHome,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            composable<RouteHome> {
                HomeScreen(
                    viewModel = viewModel,
                    onOpenSearch = { navController.navigate(RouteSearch) },
                    onOpenTaste = { navController.navigate(RouteYourTaste) },
                    onOpenSettings = { navController.navigate(RouteSettings) },
                    onOpenVideo = openVideo,
                    onOpenChannel = { id, name, thumb -> navController.navigate(RouteChannel(id, name, thumb)) },
                    onOpenHistory = { navController.navigate(RouteCollection(LibraryCollectionKind.HISTORY.name)) },
                )
            }
            composable<RouteShorts> {
                ShortsScreen(
                    viewModel = viewModel,
                    onOpenVideo = openVideo,
                    onOpenChannel = { id, name, thumb -> navController.navigate(RouteChannel(id, name, thumb)) },
                )
            }
            composable<RouteMusic> {
                MusicScreen(
                    viewModel = viewModel,
                    onOpenSearch = { navController.navigate(RouteSearch) },
                    onOpenTaste = { navController.navigate(RouteYourTaste) },
                    onOpenSettings = { navController.navigate(RouteSettings) },
                    onOpenMusicPlayer = { navController.navigate(RouteMusicPlayer) { launchSingleTop = true } },
                    onOpenChannel = { id, name, thumb -> navController.navigate(RouteChannel(id, name, thumb)) },
                )
            }
            composable<RouteSubs> {
                SubscriptionsScreen(
                    viewModel = viewModel,
                    onOpenSearch = { navController.navigate(RouteSearch) },
                    onOpenTaste = { navController.navigate(RouteYourTaste) },
                    onOpenSettings = { navController.navigate(RouteSettings) },
                    onOpenVideo = openVideo,
                    onOpenChannel = { id, name, thumb -> navController.navigate(RouteChannel(id, name, thumb)) },
                )
            }
            composable<RouteLibrary> {
                LibraryScreen(
                    viewModel = viewModel,
                    onOpenTaste = { navController.navigate(RouteYourTaste) },
                    onOpenSettings = { navController.navigate(RouteSettings) },
                    onOpenRecap = { navController.navigate(RouteFlowRecap) },
                    onOpenCollection = { kind -> navController.navigate(RouteCollection(kind.name)) },
                )
            }
            composable<RouteSearch> {
                SearchScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenVideo = openVideo,
                    onPlayMusic = { track, queue ->
                        viewModel.playMusicTrack(track, queue)
                        navController.navigate(RouteMusicPlayer) { launchSingleTop = true }
                    },
                    onOpenChannel = { id, name, thumb -> navController.navigate(RouteChannel(id, name, thumb)) },
                )
            }
            composable<RouteVideoPlayer> {
                VideoPlayerScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenChannel = { id, name, thumb -> navController.navigate(RouteChannel(id, name, thumb)) },
                )
            }
            composable<RouteMusicPlayer> {
                MusicPlayerScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            composable<RouteYourTaste> {
                YourTasteScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            composable<RouteFlowRecap> {
                FlowRecapScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            composable<RouteSettings> {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenTaste = { navController.navigate(RouteYourTaste) },
                )
            }
            composable<RouteChannel> { entry ->
                val args = entry.toRoute<RouteChannel>()
                ChannelScreen(
                    viewModel = viewModel,
                    channelId = args.id,
                    initialName = args.name,
                    initialThumb = args.thumb,
                    onBack = { navController.popBackStack() },
                    onOpenVideo = openVideo,
                )
            }
            composable<RouteCollection> { entry ->
                val args = entry.toRoute<RouteCollection>()
                val kind = LibraryCollectionKind.entries.firstOrNull { it.name == args.kindName } ?: LibraryCollectionKind.HISTORY
                LibraryCollectionScreen(
                    kind = kind,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenVideo = openVideo,
                    onPlayMusic = { track, queue ->
                        viewModel.playMusicTrack(track, queue)
                        navController.navigate(RouteMusicPlayer) { launchSingleTop = true }
                    },
                )
            }
        }
    }
}
