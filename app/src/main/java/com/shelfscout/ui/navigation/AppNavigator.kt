package com.shelfscout.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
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
import com.shelfscout.ui.wishlist.WishlistScreen

object Screen {
    const val Home = "home"
    const val Discover = "discover"
    const val Wishlist = "wishlist"
    const val Scan = "scan"
    const val Found = "found"
    const val Settings = "settings"
}

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem(Screen.Home, "Home", Icons.Filled.Home),
    NavItem(Screen.Discover, "Discover", Icons.Filled.Search),
    NavItem(Screen.Wishlist, "Wishlist", Icons.Filled.Book),
    NavItem(Screen.Scan, "Scan", Icons.Filled.Camera)
)

@Composable
fun AppNavigator() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Screen.Home

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                navItems.forEach { item ->
                    NavigationBarItem(
                        selected = currentRoute == item.route,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(Screen.Home)
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        val pad = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        NavHost(navController = navController, startDestination = Screen.Home) {
            composable(Screen.Home) {
                HomeScreen(
                    onFoundSelected = { navController.navigate(Screen.Found) },
                    onSettingsSelected = { navController.navigate(Screen.Settings) },
                    onScan = { navController.navigate(Screen.Scan) { launchSingleTop = true } },
                    onDiscover = { navController.navigate(Screen.Discover) { launchSingleTop = true } },
                    modifier = pad
                )
            }
            composable(Screen.Discover) { DiscoverScreen(modifier = pad) }
            composable(Screen.Wishlist) { WishlistScreen(modifier = pad) }
            composable(Screen.Scan) { ScanScreen(modifier = pad) }
            composable(Screen.Found) { FoundScreen(modifier = pad) }
            composable(Screen.Settings) { SettingsScreen(modifier = pad) }
        }
    }
}
