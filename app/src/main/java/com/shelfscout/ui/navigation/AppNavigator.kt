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
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shelfscout.ui.discover.DiscoverScreen
import com.shelfscout.ui.found.FoundScreen
import com.shelfscout.ui.home.HomeScreen
import com.shelfscout.ui.scan.ScanScreen
import com.shelfscout.ui.settings.SettingsScreen
import com.shelfscout.ui.trending.TrendingScreen
import com.shelfscout.ui.wishlist.WishlistScreen

object Screen {
    const val Home = "home"
    const val Discover = "discover"
    const val Trending = "trending"
    const val Wishlist = "wishlist"
    const val Scan = "scan"
    const val Found = "found"
    const val Settings = "settings"
}

private data class NavItem(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val navItems = listOf(
    NavItem(Screen.Home, "Home", Icons.Outlined.Home, Icons.Filled.Home),
    NavItem(Screen.Discover, "Discover", Icons.Outlined.Search, Icons.Filled.Search),
    NavItem(Screen.Scan, "Scan", Icons.Outlined.CameraAlt, Icons.Filled.CameraAlt),
    NavItem(Screen.Trending, "Trending", Icons.Outlined.LocalFireDepartment, Icons.Filled.LocalFireDepartment),
    NavItem(Screen.Wishlist, "Wishlist", Icons.Outlined.BookmarkBorder, Icons.Filled.Bookmark)
)

@Composable
fun AppNavigator() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Screen.Home

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // standard full-width bar: content ends exactly where it begins, nothing overlaps
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp, shadowElevation = 8.dp) {
                Column {
                    androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp, modifier = Modifier.padding(horizontal = 8.dp)) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route || (item.route == Screen.Wishlist && currentRoute == Screen.Found)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(Screen.Home)
                                        launchSingleTop = true
                                    }
                                },
                                icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = item.label, modifier = Modifier.size(24.dp)) },
                                label = {
                                    Text(
                                        item.label,
                                        style = MaterialTheme.typography.labelSmall,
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
        }
    ) { innerPadding ->
        val pad = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        androidx.compose.runtime.CompositionLocalProvider(
            com.shelfscout.ui.common.LocalOpenSettings provides (if (currentRoute == Screen.Settings) null else ({ navController.navigate(Screen.Settings) { launchSingleTop = true } }))
        ) {
        com.shelfscout.ui.common.BookDetailsHost {
        NavHost(navController = navController, startDestination = Screen.Home) {
            composable(Screen.Home) {
                HomeScreen(
                    onFoundSelected = { navController.navigate(Screen.Wishlist) { launchSingleTop = true } },
                    onSettingsSelected = { navController.navigate(Screen.Settings) },
                    onScan = { navController.navigate(Screen.Scan) { launchSingleTop = true } },
                    onDiscover = { navController.navigate(Screen.Discover) { launchSingleTop = true } },
                    modifier = pad
                )
            }
            composable(Screen.Discover) { DiscoverScreen(modifier = pad) }
            composable(Screen.Trending) { TrendingScreen(modifier = pad) }
            composable(Screen.Wishlist) { WishlistScreen(modifier = pad) }
            composable(Screen.Scan) { ScanScreen(modifier = pad) }
            composable(Screen.Found) { FoundScreen(modifier = pad) }
            composable(Screen.Settings) { SettingsScreen(modifier = pad) }
        }
        }
        }
    }
}
