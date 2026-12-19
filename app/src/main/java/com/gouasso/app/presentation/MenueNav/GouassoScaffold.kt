package com.gouasso.app.presentation.MenueNav

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import com.gouasso.app.presentation.navigation.Screen

sealed class BottomNavItem(
    val route: String,
    val title: String,
    val icon: ImageVector,
    val testTag: String
) {
    data object Home : BottomNavItem(Screen.Home.route, "Accueil", Icons.Default.Home, "nav_home")
    data object Encadreurs : BottomNavItem(Screen.Encadreurs.route, "Encadreurs", Icons.Default.School, "nav_encadreurs")
    data object Demandes : BottomNavItem(Screen.Demandes.route, "Demandes", Icons.Default.MailOutline, "nav_demandes")
    data object Planning : BottomNavItem(Screen.Planning.route, "Planning", Icons.Default.CalendarMonth, "nav_planning")
    data object Profile : BottomNavItem(Screen.Profile.route, "Profil", Icons.Default.Person, "nav_profile")
}

@Composable
fun GouassoScaffold(
    appState: GouassoAppState,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable (PaddingValues) -> Unit
) {
    val items = remember {
        listOf(
            BottomNavItem.Home,
            BottomNavItem.Encadreurs,
            BottomNavItem.Demandes,
            BottomNavItem.Planning,
            BottomNavItem.Profile
        )
    }

    val navBackStackEntry by appState.navController.currentBackStackEntryAsState()
    val currentDestinationRoute = navBackStackEntry?.destination?.route
    val showBottomBar = items.any { it.route == currentDestinationRoute }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    items.forEach { item ->
                        NavigationBarItem(
                            modifier = Modifier.testTag(item.testTag),
                            icon = { Icon(item.icon, contentDescription = item.title) },
                            label = {
                                Text(
                                    text = item.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            selected = currentDestinationRoute == item.route,
                            onClick = {
                                if (currentDestinationRoute != item.route) {
                                    appState.navController.navigate(item.route) {
                                        popUpTo(appState.navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        content(innerPadding)
    }
}
