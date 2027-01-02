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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lsposed.manager.App
import org.lsposed.manager.R
import org.lsposed.manager.repo.RepoLoader
import org.lsposed.manager.repo.model.OnlineModule
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.components.rememberAppSnackbarController
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.navigation.Route
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.UiMode
import org.lsposed.manager.util.ModuleUtil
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

internal const val SORT_BY_NAME = 0
internal const val SORT_BY_UPDATE_TIME = 1

internal enum class RepoChannel(val index: Int) {
    Stable(0),
    Beta(1),
    Snapshot(2),
}

@Immutable
internal data class RepoModuleUiItem(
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

@Immutable
internal data class RepositoryUiState(
    val standalone: Boolean,
    val contentPadding: PaddingValues,
    val subtitle: String,
    val searchExpanded: Boolean,
    val searchQuery: String,
    val showSortMenu: Boolean,
    val sortOrder: Int,
    val upgradableFirst: Boolean,
    val activeChannelValue: String,
    val channelValues: List<String>,
    val channelLabels: List<String>,
    val selectedChannels: Set<RepoChannel>,
    val allItems: List<RepoModuleUiItem>,
    val filteredItems: List<RepoModuleUiItem>,
    val repoLoaded: Boolean,
    val isRefreshing: Boolean,
    val snackbarController: AppSnackbarController,
)

@Immutable
internal class RepositoryUiActions(
    val onBack: () -> Unit,
    val onToggleSearch: () -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onShowSortMenuChange: (Boolean) -> Unit,
    val onSelectSortOrder: (Int) -> Unit,
    val onToggleUpgradableFirst: () -> Unit,
    val onSelectActiveChannel: (String) -> Unit,
    val onToggleChannelFilter: (RepoChannel) -> Unit,
    val onRefresh: () -> Unit,
    val onOpenModule: (String) -> Unit,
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
    channelValues: List<String>,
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
    val coroutineScope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val prefs = remember { App.getPreferences() }
    val repoLoader = remember { RepoLoader.getInstance() }
    val moduleUtil = remember { ModuleUtil.getInstance() }
    val channelValues = stringArrayResource(R.array.update_channel_values).toList()
    val channelLabels = listOf(
        stringResource(R.string.update_channel_stable),
        stringResource(R.string.update_channel_bate),
        stringResource(R.string.update_channel_nightly),
    )

    val snackbarController = rememberAppSnackbarController()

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
                        snackbarController.show(
                            context.getString(R.string.repo_load_failed, errMsg),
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

    val subtitle = when {
        upgradableCount > 0 -> pluralStringResource(
            R.plurals.module_repo_upgradable,
            upgradableCount,
            upgradableCount,
        )
        upgradableCount == 0 && repoLoaded -> stringResource(R.string.module_repo_up_to_date)
        else -> stringResource(R.string.loading)
    }

    val uiState = RepositoryUiState(
        standalone = standalone,
        contentPadding = contentPadding,
        subtitle = subtitle,
        searchExpanded = searchExpanded,
        searchQuery = searchQuery,
        showSortMenu = showSortMenu,
        sortOrder = sortOrder,
        upgradableFirst = upgradableFirst,
        activeChannelValue = activeChannelValue,
        channelValues = channelValues,
        channelLabels = channelLabels,
        selectedChannels = selectedChannels,
        allItems = allItems,
        filteredItems = filteredItems,
        repoLoaded = repoLoaded,
        isRefreshing = isRefreshing,
        snackbarController = snackbarController,
    )

    val actions = remember(
        navController,
        prefs,
        repoLoader,
        coroutineScope,
    ) {
        RepositoryUiActions(
            onBack = { navController.pop() },
            onToggleSearch = {
                searchExpanded = !searchExpanded
                if (!searchExpanded) {
                    searchQuery = ""
                }
            },
            onSearchQueryChange = { searchQuery = it },
            onShowSortMenuChange = { showSortMenu = it },
            onSelectSortOrder = { order ->
                sortOrder = order
                saveRepoSortOrder(prefs, order)
                showSortMenu = false
            },
            onToggleUpgradableFirst = {
                val next = !upgradableFirst
                upgradableFirst = next
                saveUpgradableFirst(prefs, next)
                showSortMenu = false
            },
            onSelectActiveChannel = { value ->
                activeChannelValue = value
                prefs.edit().putString(PREF_UPDATE_CHANNEL, value).apply()
                repoLoader.updateLatestVersion(value)
                showSortMenu = false
                dataRevision++
            },
            onToggleChannelFilter = { channel ->
                val selected = channel in selectedChannels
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
            onRefresh = {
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
            },
            onOpenModule = { pkg ->
                navController.push(Route.RepositoryDetail(pkg))
            },
        )
    }

    when (themeState.uiMode) {
        UiMode.Miuix -> RepositoryMiuix(state = uiState, actions = actions)
        UiMode.Material -> RepositoryMaterial(state = uiState, actions = actions)
    }
}
