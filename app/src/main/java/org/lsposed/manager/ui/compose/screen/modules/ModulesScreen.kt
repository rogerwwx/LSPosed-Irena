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

package org.lsposed.manager.ui.compose.screen.modules

import android.content.Intent
import android.content.pm.PackageInfo
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lsposed.lspd.models.UserInfo
import org.lsposed.manager.App
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import org.lsposed.manager.adapters.AppHelper
import org.lsposed.manager.receivers.LSPManagerServiceHolder
import org.lsposed.manager.repo.RepoLoader
import org.lsposed.manager.ui.compose.components.AppIconImage
import org.lsposed.manager.ui.compose.components.EmptyStateView
import org.lsposed.manager.ui.compose.components.LSPosedConfirmDialog
import org.lsposed.manager.ui.compose.components.LSPosedTopAppBar
import org.lsposed.manager.ui.compose.components.MiuixSearchField
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalMainSnackbarHostState
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.navigation.Route
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import org.lsposed.manager.util.ModuleUtil
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Comparator

private const val PREF_MODULES_SORT = "modules_list_sort"

internal fun isZhConfiguration(language: String): Boolean = language.startsWith("zh")

@Composable
internal fun localizedText(zh: String, en: String): String {
    val config = LocalConfiguration.current
    val lang = config.locales.get(0)?.language.orEmpty()
    return if (isZhConfiguration(lang)) zh else en
}

private data class ModuleListItem(
    val module: ModuleUtil.InstalledModule,
    val appName: String,
    val description: String,
    val enabled: Boolean,
    val updatableVersion: String?,
    val warningText: String?,
    val hasOnlineRepo: Boolean,
)

private data class ModulesSnapshotUi(
    val isLoaded: Boolean = false,
    val enabledCount: Int = -1,
    val xposedApiVersion: Int = -1,
    val users: List<UserInfo> = emptyList(),
    val allModules: List<ModuleListItem> = emptyList(),
)

private sealed interface CompileUiState {
    data object Running : CompileUiState
    data object Success : CompileUiState
    data class Failed(val detail: String?) : CompileUiState
}

internal data class CompileDialogTarget(
    val packageName: String,
    val appName: String,
)

private data class InstallToUserTarget(
    val module: ModuleUtil.InstalledModule,
    val appName: String,
    val user: UserInfo,
)

/**
 * 复用型 dexopt `speed` 编译对话框（原 `CompileDialogFragment`）。
 * 执行 `LSPManagerServiceHolder.getService().optimizePackage(pkg)`，展示进度与结果。
 */
@Composable
internal fun CompileSpeedDialog(
    target: CompileDialogTarget?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<CompileUiState>(CompileUiState.Running) }
    var lastTarget by remember { mutableStateOf<CompileDialogTarget?>(null) }
    if (target != null) lastTarget = target

    LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        state = CompileUiState.Running
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val service = LSPManagerServiceHolder.getService()
                    ?: throw IllegalStateException("Manager service unavailable")
                service.optimizePackage(target.packageName)
            }
        }
        state = result.fold(
            onSuccess = { ok ->
                if (ok) CompileUiState.Success else CompileUiState.Failed(null)
            },
            onFailure = { err ->
                CompileUiState.Failed(err.toString())
            },
        )
    }

    OverlayDialog(
        show = target != null,
        title = lastTarget?.appName ?: stringResource(R.string.compile_speed),
        summary = lastTarget?.packageName,
        onDismissRequest = {
            if (state !is CompileUiState.Running) {
                onDismiss()
            }
        },
    ) {
        when (val current = state) {
            CompileUiState.Running -> {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    InfiniteProgressIndicator()
                    Text(
                        text = stringResource(R.string.compile_speed_msg),
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            CompileUiState.Success -> {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = LocalSemanticColors.current.successCardContent,
                    )
                    Text(
                        text = stringResource(R.string.compile_done),
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(
                    text = stringResource(android.R.string.ok),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }

            is CompileUiState.Failed -> {
                val message = if (current.detail == null) {
                    context.getString(R.string.compile_failed)
                } else {
                    context.getString(R.string.compile_failed_with_info) + current.detail
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.error,
                    )
                    Text(
                        text = message,
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(
                    text = stringResource(android.R.string.ok),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

private fun resolveModuleWarning(
    context: android.content.Context,
    item: ModuleUtil.InstalledModule,
    installXposedVersion: Int,
): String? = when {
    item.minVersion == 0 -> context.getString(R.string.no_min_version_specified)
    installXposedVersion > 0 && item.minVersion > installXposedVersion ->
        context.getString(R.string.warning_xposed_min_version, item.minVersion)
    installXposedVersion > 0 && item.targetVersion > installXposedVersion ->
        context.getString(R.string.warning_target_version_higher, item.targetVersion)
    !item.legacy &&
        installXposedVersion > 0 &&
        item.targetVersion >= ModuleUtil.MIN_OUTDATED_MODERN_MODULE_API &&
        item.targetVersion < installXposedVersion ->
        context.getString(R.string.warning_min_version_too_low, item.minVersion, installXposedVersion)
    item.minVersion < ModuleUtil.MIN_MODULE_VERSION ->
        context.getString(R.string.warning_min_version_too_low, item.minVersion, ModuleUtil.MIN_MODULE_VERSION)
    item.isInstalledOnExternalStorage() ->
        context.getString(R.string.warning_installed_on_external_storage)
    else -> null
}

private fun sortModules(
    items: List<ModuleListItem>,
    sortMode: Int,
    pm: android.content.pm.PackageManager,
): List<ModuleListItem> {
    val pkgCmp: Comparator<PackageInfo> = AppHelper.getAppListComparator(sortMode, pm)
    return items.sortedWith { a, b ->
        val enabledCmp = b.enabled.compareTo(a.enabled)
        if (enabledCmp != 0) return@sortedWith enabledCmp
        val c = pkgCmp.compare(a.module.pkg, b.module.pkg)
        if (c != 0) c else a.module.userId.compareTo(b.module.userId)
    }
}

/**
 * 模块列表页：支持多用户切换、搜索、排序、全部禁用、下拉刷新、上下文菜单及 dexopt 编译。
 */
@Composable
fun ModulesScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val activityActions = LocalActivityActions.current
    val snackbarHostState = LocalMainSnackbarHostState.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()

    val prefs = remember { App.getPreferences() }
    val pm = remember(context) { context.packageManager }
    val moduleUtil = remember { ModuleUtil.getInstance() }
    val repoLoader = remember { RepoLoader.getInstance() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var snapshot by remember { mutableStateOf(ModulesSnapshotUi()) }
    var isRefreshing by remember { mutableStateOf(false) }
    var selectedUserIndex by remember { mutableIntStateOf(0) }

    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableIntStateOf(prefs.getInt(PREF_MODULES_SORT, 0)) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    var pendingUninstall by remember { mutableStateOf<ModuleListItem?>(null) }
    var pendingDisableAll by remember { mutableStateOf(false) }
    var compileTarget by remember { mutableStateOf<CompileDialogTarget?>(null) }
    var pendingInstallToUser by remember { mutableStateOf<InstallToUserTarget?>(null) }
    var showPickUserModuleDialog by remember { mutableStateOf(false) }

    fun showSnack(message: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    val rebuildSnapshot: (Boolean) -> Unit = remember(moduleUtil, repoLoader, context) {
        { fromFullReload: Boolean ->
            coroutineScope.launch {
                val built = withContext(Dispatchers.IO) {
                    val modulesMap = moduleUtil.modules
                    val loaded = moduleUtil.isModulesLoaded
                    if (modulesMap == null) {
                        return@withContext ModulesSnapshotUi(
                            isLoaded = loaded,
                            enabledCount = moduleUtil.enabledModulesCount,
                        )
                    }
                    val apiVersion = ConfigManager.getXposedApiVersion()
                    val users = moduleUtil.users ?: emptyList()
                    val list = modulesMap.values.map { installed ->
                        val latest = repoLoader.getModuleLatestVersion(installed.packageName)
                        val updatable = if (latest != null && latest.upgradable(installed.versionCode, installed.versionName)) {
                            latest.versionName
                        } else {
                            null
                        }
                        ModuleListItem(
                            module = installed,
                            appName = installed.appName,
                            description = installed.description,
                            enabled = moduleUtil.isModuleEnabled(installed.packageName, installed.userId),
                            updatableVersion = updatable,
                            warningText = resolveModuleWarning(context, installed, apiVersion),
                            hasOnlineRepo = repoLoader.getOnlineModule(installed.packageName) != null,
                        )
                    }
                    ModulesSnapshotUi(
                        isLoaded = loaded,
                        enabledCount = moduleUtil.enabledModulesCount,
                        xposedApiVersion = apiVersion,
                        users = users,
                        allModules = list,
                    )
                }
                snapshot = built
                if (fromFullReload || built.isLoaded) {
                    isRefreshing = false
                }
            }
        }
    }

    val triggerFullRefresh: () -> Unit = {
        if (!isRefreshing) {
            isRefreshing = true
            coroutineScope.launch {
                withContext(Dispatchers.IO) {
                    moduleUtil.reloadInstalledModules()
                }
                rebuildSnapshot(true)
            }
        }
    }

    DisposableEffect(lifecycleOwner, moduleUtil, repoLoader) {
        val moduleListener = object : ModuleUtil.ModuleListener {
            override fun onModulesReloaded() {
                mainHandler.post { rebuildSnapshot(true) }
            }

            override fun onSingleModuleReloaded(module: ModuleUtil.InstalledModule?) {
                mainHandler.post { rebuildSnapshot(false) }
            }
        }
        val repoListener = object : RepoLoader.RepoListener {
            override fun onRepoLoaded() {
                mainHandler.post { rebuildSnapshot(false) }
            }
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                rebuildSnapshot(false)
            }
        }
        moduleUtil.addListener(moduleListener)
        repoLoader.addListener(repoListener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        rebuildSnapshot(false)
        onDispose {
            moduleUtil.removeListener(moduleListener)
            repoLoader.removeListener(repoListener)
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    val users = snapshot.users
    val showUserTabs = users.size > 1
    LaunchedEffect(users.size) {
        if (users.isEmpty()) {
            selectedUserIndex = 0
        } else if (selectedUserIndex >= users.size) {
            selectedUserIndex = (users.size - 1).coerceAtLeast(0)
        }
    }
    val activeUser = users.getOrNull(selectedUserIndex)

    val displayModules = remember(snapshot.allModules, activeUser, showUserTabs, searchQuery, sortMode) {
        val userFiltered = if (showUserTabs && activeUser != null) {
            snapshot.allModules.filter { it.module.userId == activeUser.id }
        } else {
            snapshot.allModules
        }
        val query = searchQuery.trim().lowercase()
        val searched = if (query.isEmpty()) {
            userFiltered
        } else {
            userFiltered.filter { item ->
                item.appName.lowercase().contains(query) ||
                    item.module.packageName.lowercase().contains(query) ||
                    item.description.lowercase().contains(query)
            }
        }
        sortModules(searched, sortMode, pm)
    }

    val pickableModulesForActiveUser = remember(snapshot.allModules, activeUser) {
        if (activeUser == null) {
            emptyList()
        } else {
            val installedInTarget = snapshot.allModules
                .filter { it.module.userId == activeUser.id }
                .map { it.module.packageName }
                .toSet()
            val seen = HashSet<String>()
            snapshot.allModules
                .filter { it.module.userId != activeUser.id && it.module.packageName !in installedInTarget && seen.add(it.module.packageName) }
                .sortedBy { it.appName.lowercase() }
        }
    }

    val subtitle = if (snapshot.enabledCount < 0) {
        stringResource(R.string.loading)
    } else {
        pluralStringResource(R.plurals.modules_enabled_count, snapshot.enabledCount, snapshot.enabledCount)
    }

    val disableAllLabel = localizedText("禁用全部模块", "Disable all modules")
    val disableAllTitle = localizedText("禁用全部模块？", "Disable all modules?")
    val disableAllSummary = localizedText(
        "将停用当前已启用的所有模块，不会删除它们的作用域配置。",
        "All currently enabled modules will be turned off. Their scope lists will be preserved.",
    )
    val disableAllDoneMsg = localizedText("已禁用 %d 个模块", "Disabled %d modules")
    val disableAllNoneMsg = localizedText("当前没有已启用的模块", "No enabled modules")
    val sortFieldLabels = listOf(
        stringResource(R.string.sort_by_name),
        stringResource(R.string.sort_by_package_name),
        stringResource(R.string.sort_by_install_time),
        stringResource(R.string.sort_by_update_time),
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            LSPosedTopAppBar(
                title = stringResource(R.string.Modules),
                subtitle = subtitle,
                scrollBehavior = scrollBehavior,
                actions = {
                    IconButton(onClick = {
                        searchExpanded = !searchExpanded
                        if (!searchExpanded) searchQuery = ""
                    }) {
                        Icon(
                            imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }

                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Sort,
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
                                val currentField = (sortMode / 2).coerceIn(0, 3)
                                val isReversed = sortMode % 2 != 0
                                sortFieldLabels.forEachIndexed { index, label ->
                                    DropdownImpl(
                                        text = label,
                                        optionSize = sortFieldLabels.size + 1,
                                        isSelected = currentField == index,
                                        index = index,
                                        onSelectedIndexChange = {
                                            val next = index * 2 + if (isReversed) 1 else 0
                                            sortMode = next
                                            prefs.edit().putInt(PREF_MODULES_SORT, next).apply()
                                            showSortMenu = false
                                        },
                                    )
                                }
                                DropdownImpl(
                                    text = stringResource(R.string.sort_reverse),
                                    optionSize = sortFieldLabels.size + 1,
                                    isSelected = isReversed,
                                    index = sortFieldLabels.size,
                                    onSelectedIndexChange = {
                                        val next = if (sortMode % 2 == 0) sortMode + 1 else sortMode - 1
                                        sortMode = next
                                        prefs.edit().putInt(PREF_MODULES_SORT, next).apply()
                                        showSortMenu = false
                                    },
                                )
                            }
                        }
                    }

                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                        OverlayListPopup(
                            show = showMoreMenu,
                            alignment = PopupPositionProvider.Align.End,
                            onDismissRequest = { showMoreMenu = false },
                        ) {
                            ListPopupColumn {
                                DropdownImpl(
                                    text = stringResource(R.string.menuReload),
                                    optionSize = 2,
                                    isSelected = false,
                                    index = 0,
                                    onSelectedIndexChange = {
                                        showMoreMenu = false
                                        triggerFullRefresh()
                                    },
                                )
                                DropdownImpl(
                                    text = disableAllLabel,
                                    optionSize = 2,
                                    isSelected = false,
                                    index = 1,
                                    onSelectedIndexChange = {
                                        showMoreMenu = false
                                        pendingDisableAll = true
                                    },
                                )
                            }
                        }
                    }
                },
                bottomContent = {
                    if (searchExpanded || showUserTabs) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (searchExpanded) {
                                MiuixSearchField(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    placeholder = stringResource(R.string.Modules),
                                )
                            }
                            if (showUserTabs) {
                                TabRow(
                                    tabs = users.map { it.name ?: "User ${it.id}" },
                                    selectedTabIndex = selectedUserIndex.coerceIn(0, (users.size - 1).coerceAtLeast(0)),
                                    onTabSelected = { index ->
                                        selectedUserIndex = index
                                    },
                                )
                            }
                        }
                    }
                },
            )

            PullToRefresh(
                isRefreshing = isRefreshing || !snapshot.isLoaded,
                onRefresh = triggerFullRefresh,
                topAppBarScrollBehavior = scrollBehavior,
                modifier = Modifier.weight(1f),
            ) {
                val bottomPad = contentPadding.calculateBottomPadding() + 16.dp + if (showUserTabs) 72.dp else 0.dp
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 8.dp,
                        bottom = bottomPad,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (snapshot.isLoaded && displayModules.isEmpty()) {
                        item(key = "empty") {
                            EmptyStateView(
                                icon = Icons.Rounded.Extension,
                                title = stringResource(R.string.list_empty),
                            )
                        }
                    } else {
                        items(
                            items = displayModules,
                            key = { "${it.module.packageName}!${it.module.userId}" },
                        ) { item ->
                            ModuleCard(
                                item = item,
                                users = users,
                                showUserBadge = showUserTabs || item.module.userId != 0,
                                onOpenDetail = {
                                    navController.push(Route.ModuleDetail(item.module.packageName, item.module.userId))
                                },
                                onToggleEnabled = { checked ->
                                    val prevSnapshot = snapshot
                                    val updatedList = prevSnapshot.allModules.map { existing ->
                                        if (existing.module.packageName == item.module.packageName &&
                                            existing.module.userId == item.module.userId
                                        ) {
                                            existing.copy(enabled = checked)
                                        } else {
                                            existing
                                        }
                                    }
                                    snapshot = prevSnapshot.copy(
                                        allModules = updatedList,
                                        enabledCount = updatedList.count { it.enabled },
                                    )
                                    coroutineScope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            moduleUtil.setModuleEnabled(item.module.packageName, item.module.userId, checked)
                                        }
                                        if (!ok) {
                                            snapshot = prevSnapshot
                                            showSnack(context.getString(R.string.failed_to_save_scope_list))
                                        }
                                    }
                                },
                                onLaunch = {
                                    coroutineScope.launch {
                                        val intent = withContext(Dispatchers.IO) {
                                            AppHelper.getSettingsIntent(item.module.packageName, item.module.userId)
                                        }
                                        if (intent != null) {
                                            withContext(Dispatchers.IO) {
                                                ConfigManager.startActivityAsUserWithFeature(intent, item.module.userId)
                                            }
                                        }
                                    }
                                },
                                onOtherApp = {
                                    val intent = Intent(Intent.ACTION_SHOW_APP_INFO).apply {
                                        putExtra(Intent.EXTRA_PACKAGE_NAME, item.module.packageName)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    coroutineScope.launch(Dispatchers.IO) {
                                        ConfigManager.startActivityAsUserWithFeature(intent, item.module.userId)
                                    }
                                },
                                onAppInfo = {
                                    if (item.module.userId == 0) {
                                        activityActions.openAppInfo(item.module.packageName)
                                    } else {
                                        val intent = Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", item.module.packageName, null),
                                        )
                                        coroutineScope.launch(Dispatchers.IO) {
                                            ConfigManager.startActivityAsUserWithFeature(intent, item.module.userId)
                                        }
                                    }
                                },
                                onViewInRepo = {
                                    navController.push(Route.RepositoryDetail(item.module.packageName))
                                },
                                onCompileSpeed = {
                                    compileTarget = CompileDialogTarget(item.module.packageName, item.appName)
                                },
                                onResetScopeRequest = {
                                    coroutineScope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            ConfigManager.removeBlockedScopeRequest(item.module.packageName, item.module.userId)
                                        }
                                        showSnack(
                                            context.getString(
                                                if (ok) R.string.scope_request_setting_reset else R.string.scope_request_setting_reset_failed,
                                            ),
                                        )
                                    }
                                },
                                onRequestInstallToUser = { user ->
                                    pendingInstallToUser = InstallToUserTarget(item.module, item.appName, user)
                                },
                                onRequestUninstall = {
                                    pendingUninstall = item
                                },
                                canInstallToUser = { user ->
                                    item.module.userId == 0 &&
                                        snapshot.allModules.none {
                                            it.module.packageName == item.module.packageName && it.module.userId == user.id
                                        }
                                },
                            )
                        }
                    }
                }
            }
        }

        if (showUserTabs && activeUser != null) {
            FloatingActionButton(
                onClick = { showPickUserModuleDialog = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.add_module_to_user),
                    tint = MiuixTheme.colorScheme.onPrimary,
                )
            }
        }
    }

    // 卸载确认弹窗
    val uninstallTarget = pendingUninstall
    LSPosedConfirmDialog(
        show = uninstallTarget != null,
        title = uninstallTarget?.appName.orEmpty(),
        summary = stringResource(R.string.module_uninstall_message),
        confirmText = stringResource(R.string.module_uninstall),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = {
            val target = uninstallTarget ?: return@LSPosedConfirmDialog
            pendingUninstall = null
            coroutineScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    val uninstalled = ConfigManager.uninstallPackage(target.module.packageName, target.module.userId)
                    if (uninstalled) {
                        moduleUtil.reloadSingleModule(target.module.packageName, target.module.userId, true)
                    }
                    uninstalled
                }
                val msg = if (ok) {
                    context.getString(R.string.module_uninstalled, target.appName)
                } else {
                    context.getString(R.string.module_uninstall_failed)
                }
                showSnack(msg)
                if (ok) rebuildSnapshot(false)
            }
        },
        onDismiss = { pendingUninstall = null },
    )

    // 全部禁用确认弹窗
    LSPosedConfirmDialog(
        show = pendingDisableAll,
        title = disableAllTitle,
        summary = disableAllSummary,
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = {
            pendingDisableAll = false
            val targets = snapshot.allModules.filter { it.enabled }
            if (targets.isEmpty()) {
                showSnack(disableAllNoneMsg)
                return@LSPosedConfirmDialog
            }
            coroutineScope.launch {
                val disabledCount = withContext(Dispatchers.IO) {
                    var count = 0
                    for (t in targets) {
                        if (moduleUtil.setModuleEnabled(t.module.packageName, t.module.userId, false)) {
                            count++
                        }
                    }
                    count
                }
                rebuildSnapshot(false)
                showSnack(String.format(disableAllDoneMsg, disabledCount))
            }
        },
        onDismiss = { pendingDisableAll = false },
    )

    // 安装到其他用户确认弹窗
    val installTarget = pendingInstallToUser
    LSPosedConfirmDialog(
        show = installTarget != null,
        title = installTarget?.let { stringResource(R.string.install_to_user, it.user.name ?: "User ${it.user.id}") }.orEmpty(),
        summary = installTarget?.let {
            stringResource(R.string.install_to_user_message, it.appName, it.user.name ?: "User ${it.user.id}")
        },
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        onConfirm = {
            val target = installTarget ?: return@LSPosedConfirmDialog
            pendingInstallToUser = null
            coroutineScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    val installed = ConfigManager.installExistingPackageAsUser(target.module.packageName, target.user.id)
                    if (installed) {
                        moduleUtil.reloadSingleModule(target.module.packageName, target.user.id)
                    }
                    installed
                }
                val msg = if (ok) {
                    context.getString(R.string.module_installed, target.appName, target.user.name ?: "User ${target.user.id}")
                } else {
                    context.getString(R.string.module_install_failed)
                }
                showSnack(msg)
                if (ok) rebuildSnapshot(false)
            }
        },
        onDismiss = { pendingInstallToUser = null },
    )

    // 多用户场景 FAB 选择安装到当前用户弹窗（替代 RecyclerViewDialogFragment）
    OverlayDialog(
        show = showPickUserModuleDialog && activeUser != null,
        title = activeUser?.let { stringResource(R.string.install_to_user, it.name ?: "User ${it.id}") }.orEmpty(),
        onDismissRequest = { showPickUserModuleDialog = false },
    ) {
        if (pickableModulesForActiveUser.isEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.list_empty),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(modifier = Modifier.height(12.dp))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(
                    items = pickableModulesForActiveUser,
                    key = { "${it.module.packageName}!${it.module.userId}" },
                ) { candidate ->
                    Card(
                        onClick = {
                            val targetUser = activeUser ?: return@Card
                            showPickUserModuleDialog = false
                            pendingInstallToUser = InstallToUserTarget(candidate.module, candidate.appName, targetUser)
                        },
                        showIndication = true,
                        insideMargin = PaddingValues(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AppIconImage(
                                packageInfo = candidate.module.pkg,
                                packageName = candidate.module.packageName,
                                modifier = Modifier.size(36.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = candidate.appName,
                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = candidate.module.packageName,
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        TextButton(
            text = stringResource(android.R.string.cancel),
            onClick = { showPickUserModuleDialog = false },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.textButtonColors(),
        )
    }

    // dexopt speed 编译对话框
    CompileSpeedDialog(
        target = compileTarget,
        onDismiss = { compileTarget = null },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleCard(
    item: ModuleListItem,
    users: List<UserInfo>,
    showUserBadge: Boolean,
    onOpenDetail: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onLaunch: () -> Unit,
    onOtherApp: () -> Unit,
    onAppInfo: () -> Unit,
    onViewInRepo: () -> Unit,
    onCompileSpeed: () -> Unit,
    onResetScopeRequest: () -> Unit,
    onRequestInstallToUser: (UserInfo) -> Unit,
    onRequestUninstall: () -> Unit,
    canInstallToUser: (UserInfo) -> Boolean,
) {
    val semantic = LocalSemanticColors.current
    var showMenu by remember { mutableStateOf(false) }
    var hasLaunchIntent by remember { mutableStateOf(false) }
    var installableUsers by remember { mutableStateOf<List<UserInfo>>(emptyList()) }

    val openMenu: () -> Unit = {
        showMenu = true
    }

    LaunchedEffect(showMenu, item.module.packageName, item.module.userId, users) {
        if (!showMenu) return@LaunchedEffect
        val (launchable, targets) = withContext(Dispatchers.IO) {
            val intent = AppHelper.getSettingsIntent(item.module.packageName, item.module.userId)
            val availableUsers = if (item.module.userId == 0) {
                (ConfigManager.getUsers() ?: users).filter { canInstallToUser(it) }
            } else {
                emptyList()
            }
            (intent != null) to availableUsers
        }
        hasLaunchIntent = launchable
        installableUsers = targets
    }

    val module = item.module
    val titleText = if (module.userId != 0) "${item.appName} (${module.userId})" else item.appName
    val versionPart = "${module.versionName ?: ""} (${module.versionCode})".trim()
    val moduleApi = if (module.targetVersion > 0) module.targetVersion else module.minVersion
    val contentAlpha = if (item.enabled) 1f else 0.62f

    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        showIndication = true,
        onClick = onOpenDetail,
        onLongPress = openMenu,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIconImage(
                    packageInfo = module.pkg,
                    packageName = module.packageName,
                    modifier = Modifier
                        .size(44.dp)
                        .alpha(contentAlpha),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .alpha(contentAlpha),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = titleText,
                        style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${module.packageName} · $versionPart",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        if (moduleApi > 0) {
                            StatusBadge(
                                text = "API $moduleApi",
                                containerColor = MiuixTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (showUserBadge) {
                            val userName = users.firstOrNull { it.id == module.userId }?.name ?: "User ${module.userId}"
                            StatusBadge(
                                text = userName,
                                containerColor = MiuixTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
                            )
                        }
                        if (item.updatableVersion != null) {
                            StatusBadge(
                                text = stringResource(R.string.update_available, item.updatableVersion),
                                containerColor = MiuixTheme.colorScheme.primaryContainer,
                                contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Switch(
                    checked = item.enabled,
                    onCheckedChange = onToggleEnabled,
                )
                Box {
                    IconButton(onClick = openMenu) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        )
                    }
                    OverlayListPopup(
                        show = showMenu,
                        alignment = PopupPositionProvider.Align.End,
                        onDismissRequest = { showMenu = false },
                    ) {
                        val entries = buildList<Pair<String, () -> Unit>> {
                            if (hasLaunchIntent) {
                                add(stringResource(R.string.app_launch) to onLaunch)
                            }
                            add(stringResource(R.string.modules_other_app) to onOtherApp)
                            add(stringResource(R.string.module_app_info) to onAppInfo)
                            if (item.hasOnlineRepo) {
                                add(stringResource(R.string.view_in_repo) to onViewInRepo)
                            }
                            add(stringResource(R.string.compile_speed) to onCompileSpeed)
                            if (!module.legacy) {
                                add(stringResource(R.string.reset_scope_request_setting) to onResetScopeRequest)
                            }
                            for (u in installableUsers) {
                                add(stringResource(R.string.install_to_user, u.name ?: "User ${u.id}") to {
                                    onRequestInstallToUser(u)
                                })
                            }
                            add(stringResource(R.string.module_uninstall) to onRequestUninstall)
                        }
                        ListPopupColumn {
                            entries.forEachIndexed { index, (label, action) ->
                                DropdownImpl(
                                    text = label,
                                    optionSize = entries.size,
                                    isSelected = false,
                                    index = index,
                                    onSelectedIndexChange = {
                                        showMenu = false
                                        action()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = item.description.ifBlank { stringResource(R.string.module_empty_description) },
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.alpha(contentAlpha),
            )

            if (item.warningText != null) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = semantic.errorCardContent,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(top = 2.dp),
                    )
                    Text(
                        text = item.warningText,
                        style = MiuixTheme.textStyles.footnote1,
                        color = semantic.errorCardContent,
                    )
                }
            }
        }
    }
}
