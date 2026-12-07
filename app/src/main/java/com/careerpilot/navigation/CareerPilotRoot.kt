package com.careerpilot.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.careerpilot.ui.screens.automations.AutomationsScreen
import com.careerpilot.ui.screens.browser.BrowserScreen
import com.careerpilot.ui.screens.chat.ChatScreen
import com.careerpilot.ui.screens.home.HomeScreen
import com.careerpilot.ui.screens.jobs.JobsScreen
import com.careerpilot.ui.screens.memory.MemoryScreen
import com.careerpilot.ui.screens.settings.SettingsScreen
import com.careerpilot.ui.theme.Amber
import com.careerpilot.ui.theme.Mint
import com.careerpilot.ui.theme.Surface1

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Outlined.AutoAwesome),
    Tab("jobs", "Jobs", Icons.Outlined.WorkOutline),
    Tab("browser", "Browser", Icons.Outlined.Language),
    Tab("automations", "Flows", Icons.Outlined.Bolt),
    Tab("memory", "Memory", Icons.Outlined.Psychology)
)

@Composable
fun CareerPilotRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = tabs.any { it.route == currentRoute }

    Scaffold(
        containerColor = com.careerpilot.ui.theme.Ink,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = Surface1, tonalElevation = 0.dpForBar()) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Amber,
                                selectedTextColor = Amber,
                                indicatorColor = Surface1,
                                unselectedIconColor = Mint.copy(alpha = 0.45f),
                                unselectedTextColor = Mint.copy(alpha = 0.45f)
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            NavHost(navController = navController, startDestination = "home") {
                composable("home") {
                    HomeScreen(
                        onOpenChat = { navController.navigate("chat") },
                        onOpenSettings = { navController.navigate("settings") },
                        onOpenJobs = { navController.navigate("jobs") }
                    )
                }
                composable("chat") {
                    ChatScreen(onBack = { navController.popBackStack() })
                }
                composable("jobs") { JobsScreen() }
                composable("browser") { BrowserScreen() }
                composable("automations") { AutomationsScreen() }
                composable("memory") { MemoryScreen() }
                composable("settings") {
                    SettingsScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}

private fun Int.dpForBar() = androidx.compose.ui.unit.Dp(0f)
