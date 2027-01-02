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

import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon as MaterialIcon
import androidx.compose.material3.IconButton as MaterialIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold as MaterialScaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost as MaterialSnackbarHost
import androidx.compose.material3.SnackbarHostState as MaterialSnackbarHostState
import androidx.compose.material3.Text as MaterialText
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import org.lsposed.manager.repo.RepoLoader
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.components.expressiveSurfaceColor
import org.lsposed.manager.ui.compose.components.rememberAppSnackbarController
import org.lsposed.manager.ui.compose.components.rememberSafeBackdrop
import org.lsposed.manager.ui.compose.screen.home.HomeScreen
import org.lsposed.manager.ui.compose.screen.modules.ModulesScreen
import org.lsposed.manager.ui.compose.screen.repo.RepositoryScreen
import org.lsposed.manager.ui.compose.screen.settings.SettingsScreen
import org.lsposed.manager.ui.compose.theme.AppThemeManager
import org.lsposed.manager.ui.compose.theme.LocalAppBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.UiMode
import org.lsposed.manager.util.ModuleUtil
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

val LocalMainSnackbarController = staticCompositionLocalOf<AppSnackbarController> {
    error("LocalMainSnackbarController not provided")
}

private val EmptyTabRequest = MutableStateFlow<MainTab?>(null)

private data class TabMeta(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val AllTabMetas = listOf(
    TabMeta(MainTab.Home, R.string.nav_overview, Icons.Rounded.Home, Icons.Outlined.Home),
    TabMeta(MainTab.Modules, R.string.nav_modules, Icons.Rounded.Extension, Icons.Outlined.Extension),
    TabMeta(MainTab.Repository, R.string.nav_repository, Icons.Rounded.CloudDownload, Icons.Outlined.CloudDownload),
    TabMeta(MainTab.Settings, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
)

private fun computeVisibleTabs(binderAlive: Boolean, magiskInstalled: Boolean): List<TabMeta> =
    AllTabMetas.filter { meta ->
        when (meta.tab) {
            MainTab.Home, MainTab.Settings -> true
            MainTab.Modules -> binderAlive
            MainTab.Repository -> binderAlive || magiskInstalled
        }
    }

private fun countUpgradableModules(moduleUtil: ModuleUtil, repoLoader: RepoLoader): Int {
    val modules = moduleUtil.modules ?: return 0
    val seen = HashSet<String>()
    var count = 0
    for ((key, installed) in modules) {
        if (seen.add(key.first)) {
            val latest = repoLoader.getModuleLatestVersion(key.first)
            if (latest != null && latest.upgradable(installed.versionCode, installed.versionName)) {
                count++
            }
        }
    }
    return count
}

@Composable
fun MainScreen(
    initialTab: MainTab = MainTab.Home,
    externalTabRequest: StateFlow<MainTab?> = EmptyTabRequest,
    onConsumeExternalTab: () -> Unit = {},
) {
    val themeState = LocalAppThemeState.current
    val navController = LocalNavController.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val materialSnackbarHostState = remember { MaterialSnackbarHostState() }
    val snackbarController = rememberAppSnackbarController(
        miuixHostState = snackbarHostState,
        materialHostState = materialSnackbarHostState,
    )

    val moduleUtil = remember { ModuleUtil.getInstance() }
    val repoLoader = remember { RepoLoader.getInstance() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var binderAlive by remember { mutableStateOf(ConfigManager.isBinderAlive()) }
    var magiskInstalled by remember { mutableStateOf(ConfigManager.isMagiskInstalled()) }
    var enabledModuleCount by remember { mutableIntStateOf(0) }
    var repoUpdateCount by remember { mutableIntStateOf(0) }

    val visibleTabs = remember(binderAlive, magiskInstalled) {
        computeVisibleTabs(binderAlive, magiskInstalled)
    }

    val initialIndex = remember(initialTab, visibleTabs) {
        visibleTabs.indexOfFirst { it.tab == initialTab }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { visibleTabs.size },
    )

    // 响应外部 Intent/Shortcut 的 Tab 切换请求
    val requestedTab by externalTabRequest.collectAsState()
    LaunchedEffect(requestedTab, visibleTabs) {
        val target = requestedTab ?: return@LaunchedEffect
        val index = visibleTabs.indexOfFirst { it.tab == target }
        if (index >= 0 && pagerState.currentPage != index) {
            pagerState.animateScrollToPage(index)
        }
        onConsumeExternalTab()
    }

    // 保持可见页数缩小后索引不越界
    LaunchedEffect(visibleTabs.size) {
        if (pagerState.currentPage >= visibleTabs.size) {
            pagerState.scrollToPage((visibleTabs.size - 1).coerceAtLeast(0))
        }
    }

    // 刷新环境与角标计数
    val refreshCounters = remember(moduleUtil, repoLoader) {
        {
            val alive = ConfigManager.isBinderAlive()
            val magisk = ConfigManager.isMagiskInstalled()
            val enabled = if (alive) moduleUtil.enabledModulesCount.coerceAtLeast(0) else 0
            val updates = countUpgradableModules(moduleUtil, repoLoader)
            mainHandler.post {
                binderAlive = alive
                magiskInstalled = magisk
                enabledModuleCount = enabled
                repoUpdateCount = updates
            }
            Unit
        }
    }

    DisposableEffect(lifecycleOwner, moduleUtil, repoLoader) {
        val moduleListener = object : ModuleUtil.ModuleListener {
            override fun onModulesReloaded() {
                refreshCounters()
            }

            override fun onSingleModuleReloaded(module: ModuleUtil.InstalledModule?) {
                refreshCounters()
            }
        }
        val repoListener = object : RepoLoader.RepoListener {
            override fun onRepoLoaded() {
                val updates = countUpgradableModules(moduleUtil, repoLoader)
                mainHandler.post { repoUpdateCount = updates }
            }

            override fun onThrowable(t: Throwable?) {
                mainHandler.post { repoUpdateCount = 0 }
            }
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshCounters()
            }
        }
        moduleUtil.addListener(moduleListener)
        repoLoader.addListener(repoListener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        refreshCounters()
        onDispose {
            moduleUtil.removeListener(moduleListener)
            repoLoader.removeListener(repoListener)
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    // 非首页按下返回键时优先回到概览页
    val currentTab = visibleTabs.getOrNull(pagerState.currentPage)?.tab ?: MainTab.Home
    BackHandler(enabled = currentTab != MainTab.Home && navController.backStack.size <= 1) {
        val homeIndex = visibleTabs.indexOfFirst { it.tab == MainTab.Home }.coerceAtLeast(0)
        coroutineScope.launch {
            pagerState.animateScrollToPage(homeIndex)
        }
    }

    fun badgeCountFor(tab: MainTab): Int = when (tab) {
        MainTab.Modules -> if (themeState.enableNavigationBadge) enabledModuleCount else 0
        MainTab.Repository -> if (themeState.enableNavigationBadge) repoUpdateCount else 0
        MainTab.Home, MainTab.Settings -> 0
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 840.dp

        when (themeState.uiMode) {
            UiMode.Miuix -> {
                if (isWideScreen) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        NavigationRail(
                            expanded = themeState.navRailExpanded,
                            header = {
                                IconButton(
                                    onClick = {
                                        AppThemeManager.setNavRailExpanded(!themeState.navRailExpanded)
                                    },
                                    modifier = Modifier.padding(vertical = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Menu,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                            },
                        ) {
                            visibleTabs.forEachIndexed { index, meta ->
                                val selected = pagerState.currentPage == index
                                val count = badgeCountFor(meta.tab)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                        }
                                    },
                                    icon = if (selected) meta.selectedIcon else meta.unselectedIcon,
                                    label = stringResource(meta.labelRes),
                                    badge = if (count > 0) {
                                        { NavigationCountBadge(count) }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }

                        Scaffold(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                        ) { innerPadding ->
                            CompositionLocalProvider(
                                LocalMainSnackbarController provides snackbarController,
                                LocalAppBackdrop provides null,
                            ) {
                                MainPagerContent(
                                    pagerState = pagerState,
                                    visibleTabs = visibleTabs,
                                    contentPadding = innerPadding,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                } else {
                    val needBarBackdrop = (themeState.glassBottomBar || themeState.enableBlur)
                    val bottomBarBackdrop = rememberSafeBackdrop(enabled = needBarBackdrop)

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (themeState.glassBottomBar) {
                                val items = visibleTabs.mapIndexed { index, meta ->
                                    val selected = pagerState.currentPage == index
                                    val label = stringResource(meta.labelRes)
                                    val count = badgeCountFor(meta.tab)
                                    GlassNavigationItem(
                                        icon = if (selected) meta.selectedIcon else meta.unselectedIcon,
                                        label = label,
                                        contentDescription = label,
                                        badge = if (count > 0) {
                                            { NavigationCountBadge(count) }
                                        } else {
                                            null
                                        },
                                    )
                                }
                                GlassNavigationBar(
                                    items = items,
                                    selectedIndex = pagerState.currentPage.coerceIn(0, (items.size - 1).coerceAtLeast(0)),
                                    onSelect = { index ->
                                        if (index != pagerState.currentPage) {
                                            coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                        }
                                    },
                                    backdrop = bottomBarBackdrop,
                                )
                            } else {
                                val barModifier = if (themeState.enableBlur && bottomBarBackdrop != null) {
                                    Modifier.textureBlur(
                                        backdrop = bottomBarBackdrop,
                                        shape = RectangleShape,
                                        enabled = true,
                                    )
                                } else {
                                    Modifier
                                }
                                NavigationBar(
                                    modifier = barModifier,
                                    color = if (themeState.enableBlur && bottomBarBackdrop != null) {
                                        Color.Transparent
                                    } else {
                                        MiuixTheme.colorScheme.surface
                                    },
                                ) {
                                    visibleTabs.forEachIndexed { index, meta ->
                                        val selected = pagerState.currentPage == index
                                        val count = badgeCountFor(meta.tab)
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                if (!selected) {
                                                    coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                                }
                                            },
                                            icon = if (selected) meta.selectedIcon else meta.unselectedIcon,
                                            label = stringResource(meta.labelRes),
                                            badge = if (count > 0) {
                                                { NavigationCountBadge(count) }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        val pagerModifier = if (bottomBarBackdrop != null) {
                            Modifier
                                .fillMaxSize()
                                .layerBackdrop(bottomBarBackdrop)
                        } else {
                            Modifier.fillMaxSize()
                        }
                        // 不向下透传底栏 backdrop，防止子页 TopAppBar 与底栏共用同一 LayerBackdrop 引发递归绘制。
                        CompositionLocalProvider(
                            LocalMainSnackbarController provides snackbarController,
                            LocalAppBackdrop provides null,
                        ) {
                            MainPagerContent(
                                pagerState = pagerState,
                                visibleTabs = visibleTabs,
                                contentPadding = innerPadding,
                                modifier = pagerModifier,
                            )
                        }
                    }
                }
            }

            UiMode.Material -> {
                if (isWideScreen) {
                    val railState = rememberWideNavigationRailState(
                        initialValue = if (themeState.navRailExpanded) {
                            WideNavigationRailValue.Expanded
                        } else {
                            WideNavigationRailValue.Collapsed
                        },
                    )
                    LaunchedEffect(themeState.navRailExpanded) {
                        if (themeState.navRailExpanded) {
                            railState.expand()
                        } else {
                            railState.collapse()
                        }
                    }
                    val railExpanded = railState.targetValue == WideNavigationRailValue.Expanded

                    Row(modifier = Modifier.fillMaxSize()) {
                        WideNavigationRail(
                            state = railState,
                            contentPadding = PaddingValues(top = 20.dp, bottom = 20.dp),
                            header = {
                                MaterialIconButton(
                                    onClick = {
                                        AppThemeManager.setNavRailExpanded(!themeState.navRailExpanded)
                                    },
                                    modifier = Modifier.padding(start = 16.dp),
                                ) {
                                    MaterialIcon(
                                        imageVector = if (railExpanded) {
                                            Icons.AutoMirrored.Filled.MenuOpen
                                        } else {
                                            Icons.Filled.Menu
                                        },
                                        contentDescription = null,
                                    )
                                }
                            },
                        ) {
                            visibleTabs.forEachIndexed { index, meta ->
                                val selected = pagerState.currentPage == index
                                val label = stringResource(meta.labelRes)
                                val count = badgeCountFor(meta.tab)
                                WideNavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                        }
                                    },
                                    icon = {
                                        MaterialNavBadgedIcon(
                                            icon = if (selected) meta.selectedIcon else meta.unselectedIcon,
                                            contentDescription = label,
                                            count = count,
                                        )
                                    },
                                    label = {
                                        MaterialText(
                                            text = label,
                                            maxLines = 1,
                                        )
                                    },
                                    railExpanded = railExpanded,
                                )
                            }
                        }

                        MaterialScaffold(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            containerColor = expressiveSurfaceColor(),
                            snackbarHost = { MaterialSnackbarHost(materialSnackbarHostState) },
                        ) { innerPadding ->
                            CompositionLocalProvider(
                                LocalMainSnackbarController provides snackbarController,
                                LocalAppBackdrop provides null,
                            ) {
                                MainPagerContent(
                                    pagerState = pagerState,
                                    visibleTabs = visibleTabs,
                                    contentPadding = innerPadding,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                } else {
                    MaterialScaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = expressiveSurfaceColor(),
                        snackbarHost = { MaterialSnackbarHost(materialSnackbarHostState) },
                        bottomBar = {
                            ShortNavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                visibleTabs.forEachIndexed { index, meta ->
                                    val selected = pagerState.currentPage == index
                                    val label = stringResource(meta.labelRes)
                                    val count = badgeCountFor(meta.tab)
                                    ShortNavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (!selected) {
                                                coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                            }
                                        },
                                        icon = {
                                            MaterialNavBadgedIcon(
                                                icon = if (selected) meta.selectedIcon else meta.unselectedIcon,
                                                contentDescription = label,
                                                count = count,
                                            )
                                        },
                                        label = {
                                            MaterialText(
                                                text = label,
                                                maxLines = 1,
                                            )
                                        },
                                    )
                                }
                            }
                        },
                    ) { innerPadding ->
                        CompositionLocalProvider(
                            LocalMainSnackbarController provides snackbarController,
                            LocalAppBackdrop provides null,
                        ) {
                            MainPagerContent(
                                pagerState = pagerState,
                                visibleTabs = visibleTabs,
                                contentPadding = innerPadding,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainPagerContent(
    pagerState: androidx.compose.foundation.pager.PagerState,
    visibleTabs: List<TabMeta>,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    HorizontalPager(
        state = pagerState,
        modifier = modifier,
        key = { index -> visibleTabs.getOrNull(index)?.tab?.name ?: index },
    ) { pageIndex ->
        when (visibleTabs.getOrNull(pageIndex)?.tab) {
            MainTab.Home -> HomeScreen(contentPadding = contentPadding)
            MainTab.Modules -> ModulesScreen(contentPadding = contentPadding)
            MainTab.Repository -> RepositoryScreen(contentPadding = contentPadding)
            MainTab.Settings -> SettingsScreen(contentPadding = contentPadding)
            null -> Unit
        }
    }
}

@Composable
private fun MaterialNavBadgedIcon(
    icon: ImageVector,
    contentDescription: String,
    count: Int,
) {
    BadgedBox(
        badge = {
            if (count > 0) {
                Badge {
                    MaterialText(
                        text = if (count > 99) "99+" else count.toString(),
                        maxLines = 1,
                    )
                }
            }
        },
    ) {
        MaterialIcon(
            imageVector = icon,
            contentDescription = contentDescription,
        )
    }
}

@Composable
private fun NavigationCountBadge(count: Int) {
    val text = if (count > 99) "99+" else count.toString()
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 16.dp, minHeight = 16.dp)
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.primary)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = MiuixTheme.colorScheme.onPrimary,
            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
        )
    }
}
