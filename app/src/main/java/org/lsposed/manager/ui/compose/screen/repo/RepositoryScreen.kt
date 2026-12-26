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

package org.lsposed.manager.ui.compose.screen.repo

import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lsposed.manager.App
import org.lsposed.manager.R
import org.lsposed.manager.repo.RepoLoader
import org.lsposed.manager.repo.model.OnlineModule
import org.lsposed.manager.ui.compose.components.EmptyStateView
import org.lsposed.manager.ui.compose.components.LSPosedSmallTopAppBar
import org.lsposed.manager.ui.compose.components.LSPosedTopAppBar
import org.lsposed.manager.ui.compose.components.MiuixSearchField
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.components.rememberSafeBackdrop
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.navigation.Route
import org.lsposed.manager.ui.compose.theme.LocalAppBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import org.lsposed.manager.util.ModuleUtil
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.Collator
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val PREF_REPO_SORT = "repo_sort"
private const val PREF_REPO_SORT_ORDER = "repo_sort_order"
private const val PREF_UPGRADABLE_FIRST = "upgradable_first"
private const val PREF_REPO_UPGRADABLE_FIRST = "repo_upgradable_first"
private const val PREF_UPDATE_CHANNEL = "update_channel"

private const val SORT_BY_NAME = 0
private const val SORT_BY_UPDATE_TIME = 1

private enum class RepoChannel(val index: Int) {
    Stable(0),
    Beta(1),
    Snapshot(2),
}

private data class RepoModuleUiItem(
    val module: OnlineModule,
    val packageName: String,
    val displayName: String,
    val summary: String,
    val latestVersionName: String?,
    val channelBadge: RepoChannel?,
    val updatedInstant: Instant,
    val updatedText: String,
    val starCount: Int,
    val isInstalled: Boolean,
    val upgradableVersion: String?,
)

private fun readRepoSortOrder(prefs: SharedPreferences): Int {
    return if (prefs.contains(PREF_REPO_SORT_ORDER)) {
        prefs.getInt(PREF_REPO_SORT_ORDER, SORT_BY_NAME)
    } else {
        prefs.getInt(PREF_REPO_SORT, SORT_BY_NAME)
    }
}

private fun saveRepoSortOrder(prefs: SharedPreferences, order: Int) {
    prefs.edit()
        .putInt(PREF_REPO_SORT, order)
        .putInt(PREF_REPO_SORT_ORDER, order)
        .apply()
}

private fun readUpgradableFirst(prefs: SharedPreferences): Boolean {
    return if (prefs.contains(PREF_REPO_UPGRADABLE_FIRST)) {
        prefs.getBoolean(PREF_REPO_UPGRADABLE_FIRST, true)
    } else {
        prefs.getBoolean(PREF_UPGRADABLE_FIRST, true)
    }
}

private fun saveUpgradableFirst(prefs: SharedPreferences, enabled: Boolean) {
    prefs.edit()
        .putBoolean(PREF_UPGRADABLE_FIRST, enabled)
        .putBoolean(PREF_REPO_UPGRADABLE_FIRST, enabled)
        .apply()
}

private fun parseInstantSafe(raw: String?): Instant {
    if (raw.isNullOrEmpty()) return Instant.EPOCH
    return runCatching { Instant.parse(raw) }.getOrDefault(Instant.EPOCH)
}

private fun parseReleaseVersionName(rawRelease: String?): String? {
    if (rawRelease.isNullOrEmpty()) return null
    val parts = rawRelease.split("-", limit = 2)
    return if (parts.size == 2 && parts[1].isNotBlank()) parts[1] else rawRelease
}

private fun hasChannelRelease(module: OnlineModule, channel: RepoChannel): Boolean {
    return when (channel) {
        RepoChannel.Stable -> !module.latestRelease.isNullOrEmpty() ||
            !module.releases.isNullOrEmpty()
        RepoChannel.Beta -> !module.latestBetaRelease.isNullOrEmpty() ||
            !module.latestBetaReleaseTime.isNullOrEmpty() ||
            !module.betaReleases.isNullOrEmpty()
        RepoChannel.Snapshot -> !module.latestSnapshotRelease.isNullOrEmpty() ||
            !module.latestSnapshotReleaseTime.isNullOrEmpty() ||
            !module.snapshotReleases.isNullOrEmpty()
    }
}

private fun resolveDisplayChannelAndVersion(
    module: OnlineModule,
    activeChannelValue: String,
    channelValues: Array<String>,
    selectedChannels: Set<RepoChannel>,
    repoLoader: RepoLoader,
): Pair<RepoChannel?, String?> {
    val pkg = module.name ?: return null to null
    val preferred = when {
        activeChannelValue == channelValues.getOrNull(2) -> RepoChannel.Snapshot
        activeChannelValue == channelValues.getOrNull(1) -> RepoChannel.Beta
        else -> RepoChannel.Stable
    }
    // 优先展示当前偏好频道（若它在已选筛选集合内），否则按 Stable -> Beta -> Snapshot 回退。
    val candidates = buildList {
        if (preferred in selectedChannels) add(preferred)
        if (RepoChannel.Stable in selectedChannels) add(RepoChannel.Stable)
        if (RepoChannel.Beta in selectedChannels) add(RepoChannel.Beta)
        if (RepoChannel.Snapshot in selectedChannels) add(RepoChannel.Snapshot)
    }.distinct()

    for (ch in candidates) {
        if (hasChannelRelease(module, ch)) {
            val rawVer = when (ch) {
                RepoChannel.Stable -> module.latestRelease
                RepoChannel.Beta -> module.latestBetaRelease
                RepoChannel.Snapshot -> module.latestSnapshotRelease
            }
            val verName = parseReleaseVersionName(rawVer)
                ?: if (ch == preferred) repoLoader.getModuleLatestVersion(pkg)?.versionName else null
            return ch to verName
        }
    }
    return null to repoLoader.getModuleLatestVersion(pkg)?.versionName
}

private fun countUpgradableModules(moduleUtil: ModuleUtil, repoLoader: RepoLoader): Int {
    val modules = moduleUtil.modules ?: return -1
    if (!repoLoader.isRepoLoaded) return -1
    val seen = HashSet<String>()
    var count = 0
    for ((key, installed) in modules) {
        if (seen.add(key.first)) {
            val ver = repoLoader.getModuleLatestVersion(key.first)
            if (ver != null && ver.upgradable(installed.versionCode, installed.versionName)) {
                count++
            }
        }
    }
    return count
}

@Composable
fun RepositoryScreen(
    contentPadding: PaddingValues,
    standalone: Boolean = false,
) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val themeState = LocalAppThemeState.current
    val semanticColors = LocalSemanticColors.current
    val coroutineScope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val prefs = remember { App.getPreferences() }
    val repoLoader = remember { RepoLoader.getInstance() }
    val moduleUtil = remember { ModuleUtil.getInstance() }
    val channelValues = stringArrayResource(R.array.update_channel_values)
    val channelLabels = listOf(
        stringResource(R.string.update_channel_stable),
        stringResource(R.string.update_channel_bate),
        stringResource(R.string.update_channel_nightly),
    )

    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val pullToRefreshState = rememberPullToRefreshState()
    val localBackdrop = rememberSafeBackdrop(enabled = themeState.enableBlur)

    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }

    var sortOrder by remember { mutableIntStateOf(readRepoSortOrder(prefs)) }
    var upgradableFirst by remember { mutableStateOf(readUpgradableFirst(prefs)) }
    var activeChannelValue by remember {
        mutableStateOf(prefs.getString(PREF_UPDATE_CHANNEL, channelValues[0]) ?: channelValues[0])
    }
    // 频道多选过滤：默认全选（展示所有有发布版本的模块）。
    var selectedChannels by remember {
        mutableStateOf(setOf(RepoChannel.Stable, RepoChannel.Beta, RepoChannel.Snapshot))
    }

    var allItems by remember { mutableStateOf<List<RepoModuleUiItem>>(emptyList()) }
    var repoLoaded by remember { mutableStateOf(repoLoader.isRepoLoaded) }
    var isRefreshing by remember { mutableStateOf(false) }
    var upgradableCount by remember { mutableIntStateOf(-1) }
    var dataRevision by remember { mutableIntStateOf(0) }
    var loadGeneration by remember { mutableIntStateOf(0) }

    val dateFormatter = remember {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
            .withLocale(App.getLocale())
            .withZone(ZoneId.systemDefault())
    }
    val updatedFormat = stringResource(R.string.module_repo_updated_time)
    val labelComparator = remember { Collator.getInstance(App.getLocale()) }

    // 异步构建展示列表：刷新过程中保留旧数据，不闪空。
    LaunchedEffect(
        dataRevision,
        sortOrder,
        upgradableFirst,
        activeChannelValue,
        selectedChannels,
    ) {
        val currentGen = ++loadGeneration
        val built = withContext(Dispatchers.Default) {
            val loaded = repoLoader.isRepoLoaded
            val count = countUpgradableModules(moduleUtil, repoLoader)
            val onlineModules = repoLoader.onlineModules
            if (onlineModules == null) {
                return@withContext Triple(loaded, count, null as List<RepoModuleUiItem>?)
            }
            val effectiveChannels = selectedChannels.ifEmpty {
                setOf(RepoChannel.Stable, RepoChannel.Beta, RepoChannel.Snapshot)
            }
            val items = onlineModules.asSequence()
                .filter { module ->
                    !module.name.isNullOrEmpty() &&
                        module.isHide != true &&
                        repoLoader.hasRelease(module) &&
                        effectiveChannels.any { ch -> hasChannelRelease(module, ch) }
                }
                .map { module ->
                    val pkg = module.name.orEmpty()
                    val installed = moduleUtil.getModule(pkg)
                    val latestVer = if (installed != null) {
                        repoLoader.getModuleLatestVersion(pkg)
                    } else {
                        null
                    }
                    val upgradableVer = if (installed != null && latestVer != null &&
                        latestVer.upgradable(installed.versionCode, installed.versionName)
                    ) {
                        latestVer.versionName
                    } else {
                        null
                    }
                    val (chBadge, versionName) = resolveDisplayChannelAndVersion(
                        module = module,
                        activeChannelValue = activeChannelValue,
                        channelValues = channelValues,
                        selectedChannels = effectiveChannels,
                        repoLoader = repoLoader,
                    )
                    val rawTime = repoLoader.getLatestReleaseTime(pkg, activeChannelValue)
                        ?: module.latestReleaseTime
                        ?: module.updatedAt
                    val instant = parseInstantSafe(rawTime)
                    val formattedTime = if (instant != Instant.EPOCH) {
                        String.format(updatedFormat, dateFormatter.format(instant))
                    } else {
                        ""
                    }
                    RepoModuleUiItem(
                        module = module,
                        packageName = pkg,
                        displayName = module.description?.takeIf { it.isNotBlank() } ?: pkg,
                        summary = module.summary.orEmpty(),
                        latestVersionName = versionName,
                        channelBadge = chBadge,
                        updatedInstant = instant,
                        updatedText = formattedTime,
                        starCount = module.stargazerCount ?: 0,
                        isInstalled = installed != null,
                        upgradableVersion = upgradableVer,
                    )
                }
                .sortedWith { a, b ->
                    if (upgradableFirst) {
                        val aUp = a.upgradableVersion != null
                        val bUp = b.upgradableVersion != null
                        if (aUp && !bUp) return@sortedWith -1
                        if (!aUp && bUp) return@sortedWith 1
                    }
                    if (sortOrder == SORT_BY_NAME) {
                        labelComparator.compare(a.displayName, b.displayName)
                    } else {
                        b.updatedInstant.compareTo(a.updatedInstant)
                    }
                }
                .toList()
            Triple(loaded, count, items)
        }
        if (currentGen == loadGeneration) {
            repoLoaded = built.first
            upgradableCount = built.second
            val newItems = built.third
            if (newItems != null) {
                allItems = newItems
            }
        }
    }

    val filteredItems = remember(allItems, searchQuery) {
        val query = searchQuery.trim().lowercase()
        if (query.isEmpty()) {
            allItems
        } else {
            allItems.filter { item ->
                item.displayName.lowercase().contains(query) ||
                    item.packageName.lowercase().contains(query) ||
                    item.summary.lowercase().contains(query)
            }
        }
    }

    // 订阅 RepoLoader 与 ModuleUtil 监听器（工作线程回调切回主线程）。
    DisposableEffect(repoLoader, moduleUtil) {
        val repoListener = object : RepoLoader.RepoListener {
            override fun onRepoLoaded() {
                mainHandler.post {
                    repoLoaded = repoLoader.isRepoLoaded
                    isRefreshing = false
                    dataRevision++
                }
            }

            override fun onThrowable(t: Throwable?) {
                val errMsg = t?.localizedMessage ?: t?.message ?: ""
                mainHandler.post {
                    isRefreshing = false
                    dataRevision++
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            message = context.getString(R.string.repo_load_failed, errMsg),
                            duration = SnackbarDuration.Short,
                        )
                    }
                }
            }
        }
        val moduleListener = object : ModuleUtil.ModuleListener {
            override fun onModulesReloaded() {
                mainHandler.post { dataRevision++ }
            }

            override fun onSingleModuleReloaded(module: ModuleUtil.InstalledModule?) {
                mainHandler.post { dataRevision++ }
            }
        }
        repoLoader.addListener(repoListener)
        moduleUtil.addListener(moduleListener)
        dataRevision++
        onDispose {
            repoLoader.removeListener(repoListener)
            moduleUtil.removeListener(moduleListener)
        }
    }

    val triggerRemoteRefresh: () -> Unit = {
        if (!isRefreshing) {
            isRefreshing = true
            coroutineScope.launch(Dispatchers.IO) {
                repoLoader.loadRemoteData()
                withContext(Dispatchers.Main) {
                    isRefreshing = false
                    dataRevision++
                }
            }
        }
    }

    val subtitle = when {
        upgradableCount > 0 -> pluralStringResource(
            R.plurals.module_repo_upgradable,
            upgradableCount,
            upgradableCount,
        )
        upgradableCount == 0 && repoLoaded -> stringResource(R.string.module_repo_up_to_date)
        else -> stringResource(R.string.loading)
    }

    val topBarActions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        IconButton(
            onClick = {
                searchExpanded = !searchExpanded
                if (!searchExpanded) {
                    searchQuery = ""
                }
            },
        ) {
            Icon(
                imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                contentDescription = stringResource(R.string.module_repo),
                tint = MiuixTheme.colorScheme.onSurface,
            )
        }

        Box {
            IconButton(onClick = { showSortMenu = true }) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = stringResource(R.string.menu_sort),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
            OverlayListPopup(
                show = showSortMenu,
                alignment = PopupPositionProvider.Align.End,
                onDismissRequest = { showSortMenu = false },
            ) {
                ListPopupColumn {
                    RepoPopupMenuItem(
                        title = stringResource(R.string.sort_by_name),
                        selected = sortOrder == SORT_BY_NAME,
                        onClick = {
                            sortOrder = SORT_BY_NAME
                            saveRepoSortOrder(prefs, SORT_BY_NAME)
                            showSortMenu = false
                        },
                    )
                    RepoPopupMenuItem(
                        title = stringResource(R.string.sort_by_update_time),
                        selected = sortOrder == SORT_BY_UPDATE_TIME,
                        onClick = {
                            sortOrder = SORT_BY_UPDATE_TIME
                            saveRepoSortOrder(prefs, SORT_BY_UPDATE_TIME)
                            showSortMenu = false
                        },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    RepoPopupMenuItem(
                        title = stringResource(R.string.sort_upgradable_first),
                        selected = upgradableFirst,
                        onClick = {
                            val next = !upgradableFirst
                            upgradableFirst = next
                            saveUpgradableFirst(prefs, next)
                            showSortMenu = false
                        },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    channelValues.forEachIndexed { idx, value ->
                        val label = channelLabels.getOrElse(idx) { value }
                        RepoPopupMenuItem(
                            title = label,
                            selected = activeChannelValue == value,
                            onClick = {
                                activeChannelValue = value
                                prefs.edit().putString(PREF_UPDATE_CHANNEL, value).apply()
                                repoLoader.updateLatestVersion(value)
                                showSortMenu = false
                                dataRevision++
                            },
                        )
                    }
                }
            }
        }
    }

    val topBarBottomContent: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            AnimatedVisibility(visible = searchExpanded) {
                MiuixSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = stringResource(R.string.module_repo),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.FilterList,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(16.dp),
                )
                RepoChannel.entries.forEach { channel ->
                    val selected = channel in selectedChannels
                    val label = channelLabels.getOrElse(channel.index) { channel.name }
                    ChannelFilterChip(
                        label = label,
                        selected = selected,
                        onClick = {
                            val next = if (selected) {
                                // 至少保留一个频道，避免列表被清空。
                                if (selectedChannels.size > 1) {
                                    selectedChannels - channel
                                } else {
                                    selectedChannels
                                }
                            } else {
                                selectedChannels + channel
                            }
                            selectedChannels = next
                        },
                    )
                }
            }
        }
    }

    CompositionLocalProvider(LocalAppBackdrop provides localBackdrop) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = if (standalone) {
                WindowInsets.systemBars.union(WindowInsets.displayCutout)
            } else {
                WindowInsets(0, 0, 0, 0)
            },
            topBar = {
                if (standalone) {
                    LSPosedSmallTopAppBar(
                        title = stringResource(R.string.module_repo),
                        subtitle = subtitle,
                        onBack = { navController.pop() },
                        actions = topBarActions,
                        scrollBehavior = scrollBehavior,
                        progressiveBlur = true,
                        bottomContent = topBarBottomContent,
                    )
                } else {
                    LSPosedTopAppBar(
                        title = stringResource(R.string.module_repo),
                        subtitle = subtitle,
                        actions = topBarActions,
                        scrollBehavior = scrollBehavior,
                        progressiveBlur = true,
                        bottomContent = topBarBottomContent,
                    )
                }
            },
        ) { innerPadding ->
            val bottomSpace = if (standalone) {
                innerPadding.calculateBottomPadding() + 16.dp
            } else {
                contentPadding.calculateBottomPadding() + 16.dp
            }
            val listTopPadding = innerPadding.calculateTopPadding() + 8.dp
            val backdropModifier = if (localBackdrop != null) {
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(localBackdrop)
            } else {
                Modifier.fillMaxSize()
            }

            PullToRefresh(
                isRefreshing = isRefreshing,
                onRefresh = triggerRemoteRefresh,
                pullToRefreshState = pullToRefreshState,
                contentPadding = PaddingValues(top = innerPadding.calculateTopPadding()),
                topAppBarScrollBehavior = scrollBehavior,
                modifier = backdropModifier,
            ) {
                val showInitialLoading = allItems.isEmpty() && (!repoLoaded || isRefreshing)
                when {
                    showInitialLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = innerPadding.calculateTopPadding(), bottom = bottomSpace),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                InfiniteProgressIndicator()
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.loading),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }

                    filteredItems.isEmpty() -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                top = listTopPadding,
                                bottom = bottomSpace,
                                start = 12.dp,
                                end = 12.dp,
                            ),
                        ) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Rounded.CloudDownload,
                                    title = stringResource(R.string.list_empty),
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                top = listTopPadding,
                                bottom = bottomSpace,
                                start = 12.dp,
                                end = 12.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = filteredItems,
                                key = { it.packageName },
                            ) { item ->
                                RepoModuleCard(
                                    item = item,
                                    channelLabels = channelLabels,
                                    noticeBg = semanticColors.noticeCardBg,
                                    noticeContent = semanticColors.noticeCardContent,
                                    successBg = semanticColors.successCardBg,
                                    successContent = semanticColors.successCardContent,
                                    onClick = {
                                        navController.push(Route.RepositoryDetail(item.packageName))
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoModuleCard(
    item: RepoModuleUiItem,
    channelLabels: List<String>,
    noticeBg: androidx.compose.ui.graphics.Color,
    noticeContent: androidx.compose.ui.graphics.Color,
    successBg: androidx.compose.ui.graphics.Color,
    successContent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
        showIndication = true,
        onClick = onClick,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = item.displayName,
                    style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (item.channelBadge != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    val chLabel = channelLabels.getOrElse(item.channelBadge.index) {
                        item.channelBadge.name
                    }
                    val (chBg, chFg) = when (item.channelBadge) {
                        RepoChannel.Stable -> MiuixTheme.colorScheme.surfaceContainerHigh to MiuixTheme.colorScheme.onSurfaceVariantSummary
                        RepoChannel.Beta -> MiuixTheme.colorScheme.secondaryContainer to MiuixTheme.colorScheme.onSecondaryContainer
                        RepoChannel.Snapshot -> MiuixTheme.colorScheme.tertiaryContainer to MiuixTheme.colorScheme.onTertiaryContainer
                    }
                    StatusBadge(
                        text = chLabel,
                        containerColor = chBg,
                        contentColor = chFg,
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.packageName,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (item.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.summary,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (item.upgradableVersion != null || item.isInstalled || !item.latestVersionName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.upgradableVersion != null) {
                        StatusBadge(
                            text = stringResource(R.string.update_available, item.upgradableVersion),
                            containerColor = noticeBg,
                            contentColor = noticeContent,
                        )
                    } else if (item.isInstalled) {
                        StatusBadge(
                            text = stringResource(R.string.installed),
                            containerColor = successBg,
                            contentColor = successContent,
                        )
                    }
                    if (!item.latestVersionName.isNullOrBlank()) {
                        StatusBadge(
                            text = item.latestVersionName,
                            containerColor = MiuixTheme.colorScheme.primaryContainer,
                            contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            if (item.updatedText.isNotEmpty() || item.starCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.updatedText,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (item.starCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = item.starCount.toString(),
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = if (selected) {
        MiuixTheme.colorScheme.primaryContainer
    } else {
        MiuixTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = if (selected) {
        MiuixTheme.colorScheme.onPrimaryContainer
    } else {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = fgColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun RepoPopupMenuItem(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.body1.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (selected) {
                MiuixTheme.colorScheme.primary
            } else {
                MiuixTheme.colorScheme.onSurface
            },
            maxLines = 1,
        )
        if (selected) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
