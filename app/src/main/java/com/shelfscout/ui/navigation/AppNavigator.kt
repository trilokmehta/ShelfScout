package com.shelfscout.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import com.shelfscout.di.ServiceLocator
import com.shelfscout.music.MusicActions
import com.shelfscout.music.playback.MusicPlayer
import com.shelfscout.ui.discover.DiscoverScreen
import com.shelfscout.ui.found.FoundScreen
import com.shelfscout.ui.home.HomeScreen
import com.shelfscout.ui.music.MiniPlayer
import com.shelfscout.ui.music.MusicScreen
import com.shelfscout.ui.music.NowPlayingScreen
import com.shelfscout.ui.scan.ScanScreen
import com.shelfscout.ui.settings.SettingsScreen
import com.shelfscout.ui.trending.TrendingScreen
import com.shelfscout.ui.wishlist.WishlistScreen

object Screen {
    const val Home = "home"
    const val Discover = "discover"
    const val Trending = "trending"
    const val Wishlist = "wishlist"
    const val Music = "music"
    const val NowPlaying = "now_playing"
    const val Scan = "scan"
    const val Found = "found"
    const val Shelf = "shelf"
    const val Settings = "settings"
    const val FreeLibrary = "free_library"
    const val FreeCategory = "free_category/{category}"
    const val Reader = "reader/{key}"
}

/** Route for one free category, by enum name. */
fun freeCategoryRoute(name: String): String = "free_category/$name"

/** Route for the reader; the key is URL-encoded so it can never break the path. */
fun readerRoute(key: String): String = "reader/" + android.net.Uri.encode(key)

/** True on the screens that use the black and white Music theme. */
fun isMusicRoute(route: String?): Boolean = route == Screen.Music || route == Screen.NowPlaying

/** Barcode scanner icon: scan brackets around vertical bars. [bold] draws thicker bars for the selected state. */
private fun barcodeScanner(bold: Boolean): ImageVector = ImageVector.Builder(
    name = "BarcodeScanner", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f
).apply {
    val black = androidx.compose.ui.graphics.SolidColor(Color.Black)
    // corner brackets
    addPath(
        androidx.compose.ui.graphics.vector.PathData {
            moveTo(3f, 8f); verticalLineTo(5f); quadTo(3f, 3f, 5f, 3f); horizontalLineTo(8f)
            moveTo(16f, 3f); horizontalLineTo(19f); quadTo(21f, 3f, 21f, 5f); verticalLineTo(8f)
            moveTo(21f, 16f); verticalLineTo(19f); quadTo(21f, 21f, 19f, 21f); horizontalLineTo(16f)
            moveTo(8f, 21f); horizontalLineTo(5f); quadTo(3f, 21f, 3f, 19f); verticalLineTo(16f)
        },
        stroke = black, strokeLineWidth = 2f, strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round
    )
    // barcode bars
    val w = if (bold) 1.7f else 1.2f
    listOf(6.5f, 9f, 11f, 13.5f, 16f).forEachIndexed { i, x ->
        val bw = if (i % 2 == 0) w else w * 0.7f
        addPath(
            androidx.compose.ui.graphics.vector.PathData {
                moveTo(x, 7.5f); horizontalLineTo(x + bw); verticalLineTo(16.5f); horizontalLineTo(x); close()
            },
            fill = black
        )
    }
}.build()

private val BarcodeScannerIcon = barcodeScanner(false)
private val BarcodeScannerIconFilled = barcodeScanner(true)

private data class NavItem(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val navItems = listOf(
    NavItem(Screen.Home, "Home", Icons.Outlined.Home, Icons.Filled.Home),
    NavItem(Screen.Discover, "Discover", Icons.Outlined.Search, Icons.Filled.Search),
    NavItem(Screen.Scan, "Scan", BarcodeScannerIcon, BarcodeScannerIconFilled),
    NavItem(Screen.Trending, "Trending", Icons.Outlined.LocalFireDepartment, Icons.Filled.LocalFireDepartment),
    NavItem(Screen.Music, "Music", Icons.Outlined.MusicNote, Icons.Filled.MusicNote)
)

@Composable
fun AppNavigator(navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Screen.Home
    // Now Playing belongs to the Music tab, so that tab stays highlighted there.
    val tabRoute = if (currentRoute == Screen.NowPlaying) Screen.Music else currentRoute
    val context = LocalContext.current
    val playerState by MusicPlayer.state.collectAsStateWithLifecycle()
    val showMiniPlayer = playerState.hasTrack && currentRoute != Screen.NowPlaying

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { if (!currentRoute.startsWith("reader/")) {
            // standard full-width bar: content ends exactly where it begins, nothing overlaps
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp, shadowElevation = 8.dp) {
                Column {
                    if (showMiniPlayer) {
                        MiniPlayer(
                            state = playerState,
                            onOpen = { navController.navigate(Screen.NowPlaying) { launchSingleTop = true } },
                            onToggle = {
                                MusicActions.togglePlayback(context, playerState.isPlaying, ServiceLocator.settings.value.musicWifiOnly)
                            }
                        )
                    }
                    androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp, modifier = Modifier.padding(horizontal = 12.dp).height(86.dp)) {
                        navItems.forEach { item ->
                            val selected = tabRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(Screen.Home)
                                        launchSingleTop = true
                                    }
                                },
                                icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = item.label, modifier = Modifier.size(28.dp)) },
                                label = {
                                    Text(
                                        item.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        } }
    ) { innerPadding ->
        val pad = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        androidx.compose.runtime.CompositionLocalProvider(
            com.shelfscout.ui.common.LocalOpenSettings provides (if (currentRoute == Screen.Settings) null else ({ navController.navigate(Screen.Settings) { launchSingleTop = true } })),
            com.shelfscout.ui.common.LocalOpenWishlist provides (if (currentRoute == Screen.Wishlist || currentRoute == Screen.Found || currentRoute == Screen.Shelf) null else ({ navController.navigate(Screen.Wishlist) { launchSingleTop = true } })),
            com.shelfscout.ui.freebooks.LocalOpenReader provides { key -> navController.navigate(readerRoute(key)) { launchSingleTop = true } }
        ) {
        com.shelfscout.ui.common.BookDetailsHost {
        NavHost(
            navController = navController, startDestination = Screen.Home,
            enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(320, delayMillis = 60)) + androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(320, delayMillis = 60), initialScale = 0.97f) },
            exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)) },
            popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(320, delayMillis = 60)) + androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(320, delayMillis = 60), initialScale = 0.97f) },
            popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)) }
        ) {
            composable(Screen.Home) {
                HomeScreen(
                    onScan = { navController.navigate(Screen.Scan) { launchSingleTop = true } },
                    onDiscover = { navController.navigate(Screen.Discover) { launchSingleTop = true } },
                    onShelf = { navController.navigate(Screen.Shelf) { launchSingleTop = true } },
                    onMusic = { navController.navigate(Screen.Music) { launchSingleTop = true } },
                    onFreeBooks = { navController.navigate(Screen.FreeLibrary) { launchSingleTop = true } },
                    onContinueReading = { key -> navController.navigate(readerRoute(key)) { launchSingleTop = true } },
                    modifier = pad
                )
            }
            composable(Screen.Discover) { DiscoverScreen(modifier = pad) }
            composable(Screen.Trending) { TrendingScreen(modifier = pad) }
            composable(Screen.Wishlist) { WishlistScreen(modifier = pad) }
            composable(Screen.Music) { MusicScreen(modifier = pad) }
            composable(Screen.NowPlaying) { NowPlayingScreen(onBack = { navController.popBackStack() }, modifier = pad) }
            composable(Screen.Scan) { ScanScreen(modifier = pad) }
            composable(Screen.Found) { FoundScreen(modifier = pad) }
            composable(Screen.Shelf) { WishlistScreen(modifier = pad, initialSegment = 2) }
            composable(Screen.Settings) { SettingsScreen(modifier = pad) }
            composable(Screen.FreeLibrary) {
                com.shelfscout.ui.freebooks.FreeLibraryScreen(
                    onBack = { navController.popBackStack() },
                    onCategory = { navController.navigate(freeCategoryRoute(it.name)) },
                    onOpenBook = { key -> navController.navigate(readerRoute(key)) },
                    modifier = pad
                )
            }
            composable(
                Screen.FreeCategory,
                arguments = listOf(androidx.navigation.navArgument("category") { type = androidx.navigation.NavType.StringType })
            ) {
                com.shelfscout.ui.freebooks.FreeCategoryScreen(
                    onBack = { navController.popBackStack() },
                    onOpenBook = { key -> navController.navigate(readerRoute(key)) },
                    modifier = pad
                )
            }
            composable(
                Screen.Reader,
                arguments = listOf(androidx.navigation.navArgument("key") { type = androidx.navigation.NavType.StringType })
            ) {
                com.shelfscout.ui.freebooks.ReaderScreen(onBack = { navController.popBackStack() })
            }
        }
        }
        }
    }
}
