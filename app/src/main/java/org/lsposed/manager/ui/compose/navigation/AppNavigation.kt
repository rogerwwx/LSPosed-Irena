/*
 * This file is part of LSPosed.
 *
 * LSPosed is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * LSPosed is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with LSPosed.  If not, see <https://www.gnu.org/licenses/>.
 */

package org.lsposed.manager.ui.compose.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.lsposed.manager.ui.compose.screen.home.HomeScreen
import org.lsposed.manager.ui.compose.screen.logs.LogsScreen
import org.lsposed.manager.ui.compose.screen.modules.InlineHookAppsScreen
import org.lsposed.manager.ui.compose.screen.modules.ModuleDetailScreen
import org.lsposed.manager.ui.compose.screen.modules.ModulesScreen
import org.lsposed.manager.ui.compose.screen.repo.RepositoryDetailScreen
import org.lsposed.manager.ui.compose.screen.repo.RepositoryScreen
import org.lsposed.manager.ui.compose.screen.settings.AboutScreen
import org.lsposed.manager.ui.compose.screen.settings.SettingsScreen
import org.lsposed.manager.ui.compose.screen.settings.ThemeSettingsScreen
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import top.yukonga.miuix.kmp.nav.core.NavController
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions

val LocalNavController = staticCompositionLocalOf<NavController> {
    error("LocalNavController not provided")
}

private val EmptyPendingRoute = MutableStateFlow<Route?>(null)

@Composable
fun AppNavigation(
    initialRoute: Route = Route.Main(),
    pendingRouteFlow: StateFlow<Route?> = EmptyPendingRoute,
    onConsumePendingRoute: () -> Unit = {},
) {
    val themeState = LocalAppThemeState.current
    val initialMain = initialRoute as? Route.Main ?: Route.Main()
    val backStack = remember {
        if (initialRoute is Route.Main) {
            navBackStackOf(initialRoute)
        } else {
            navBackStackOf(initialMain, initialRoute)
        }
    }
    val navController = remember(backStack) { NavController(backStack) }

    val externalTabFlow = remember { MutableStateFlow<MainTab?>(null) }

    val pendingRoute by pendingRouteFlow.collectAsState()
    LaunchedEffect(pendingRoute) {
        val target = pendingRoute ?: return@LaunchedEffect
        when (target) {
            is Route.Main -> {
                navController.popUntil { it is Route.Main }
                externalTabFlow.value = target.initialTab
            }

            else -> {
                if (navController.backStack.lastOrNull() != target) {
                    navController.push(target)
                }
            }
        }
        onConsumePendingRoute()
    }

    val secondarySwipe = if (themeState.enableSwipeDismiss) {
        NavSwipeDirection.LeftToRight
    } else {
        NavSwipeDirection.None
    }

    CompositionLocalProvider(LocalNavController provides navController) {
        NavDisplay(
            navController = navController,
            transition = NavTransitions.MiuixDefault,
            effects = NavDisplayEffects(
                enableCornerClip = true,
                dimAmount = 0.45f,
            ),
        ) {
            entry<Route.Main> { route ->
                MainScreen(
                    initialTab = route.initialTab,
                    externalTabRequest = externalTabFlow,
                    onConsumeExternalTab = { externalTabFlow.value = null },
                )
            }
            entry<Route.Repository>(swipeDismiss = secondarySwipe) {
                RepositoryScreen(
                    contentPadding = PaddingValues(0.dp),
                    standalone = true,
                )
            }
            entry<Route.ModuleDetail>(swipeDismiss = secondarySwipe) { route ->
                ModuleDetailScreen(
                    packageName = route.packageName,
                    userId = route.userId,
                )
            }
            entry<Route.RepositoryDetail>(swipeDismiss = secondarySwipe) { route ->
                RepositoryDetailScreen(
                    packageName = route.packageName,
                )
            }
            entry<Route.Logs>(swipeDismiss = secondarySwipe) {
                LogsScreen()
            }
            entry<Route.About>(swipeDismiss = secondarySwipe) {
                AboutScreen()
            }
            entry<Route.ThemeSettings>(swipeDismiss = secondarySwipe) {
                ThemeSettingsScreen()
            }
            entry<Route.InlineHookApps>(swipeDismiss = secondarySwipe) {
                InlineHookAppsScreen()
            }
        }
    }
}
