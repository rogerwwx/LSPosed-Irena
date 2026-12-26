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
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lsposed.lspd.models.UserInfo
import org.lsposed.manager.App
import org.lsposed.manager.BuildConfig
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import org.lsposed.manager.adapters.AppHelper
import org.lsposed.manager.adapters.AppHelper.ApplicationWithEquals
import org.lsposed.manager.ui.compose.components.AppIconImage
import org.lsposed.manager.ui.compose.components.EmptyStateView
import org.lsposed.manager.ui.compose.components.LSPosedConfirmDialog
import org.lsposed.manager.ui.compose.components.LSPosedSmallTopAppBar
import org.lsposed.manager.ui.compose.components.MiuixSearchField
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.components.rememberSafeBackdrop
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.theme.LocalAppBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import org.lsposed.manager.util.BackupUtils
import org.lsposed.manager.util.ModuleUtil
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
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
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Comparator

private data class ScopeAppItem(
    val packageInfo: PackageInfo,
    val applicationInfo: ApplicationInfo,
    val application: ApplicationWithEquals,
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val isFramework: Boolean,
    val isGame: Boolean,
    val isModule: Boolean,
    val isDenylist: Boolean,
    val isRecommended: Boolean,
)

private enum class ScopeSection {
    Checked,
    Recommended,
    Other,
}

private data class ScopeUiState(
    val isLoaded: Boolean = false,
    val isRefreshing: Boolean = false,
    val apps: List<ScopeAppItem> = emptyList(),
    val checkedSet: Set<ApplicationWithEquals> = emptySet(),
    val recommendedSet: Set<ApplicationWithEquals> = emptySet(),
    val denyList: Set<String> = emptySet(),
    val moduleEnabled: Boolean = false,
)

/**
 * 模块详情与作用域管理页（原 `AppListFragment` + `ScopeAdapter`）。
 * 完整保留 `awaitingModule` 等待逻辑、多用户切换、推荐作用域、Denylist 告警、单模块备份/恢复与上下文菜单。
 */
@Composable
fun ModuleDetailScreen(
    packageName: String,
    userId: Int,
) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val activityActions = LocalActivityActions.current
    val themeState = LocalAppThemeState.current
    val semantic = LocalSemanticColors.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val backdrop = rememberSafeBackdrop(enabled = themeState.enableBlur)

    val prefs = remember { App.getPreferences() }
    val pm = remember(context) { context.packageManager }
    val moduleUtil = remember { ModuleUtil.getInstance() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    // awaitingModule 状态：先注册监听再判断 isModulesLoaded()
    var activeUserId by remember(packageName, userId) { mutableIntStateOf(userId) }
    var awaitingModule by remember(packageName, userId) { mutableStateOf(true) }
    var currentModule by remember(packageName, userId) { mutableStateOf<ModuleUtil.InstalledModule?>(null) }
    var availableUsers by remember(packageName) { mutableStateOf<List<UserInfo>>(emptyList()) }
    var didPopMissing by remember(packageName, userId) { mutableStateOf(false) }

    var scopeState by remember { mutableStateOf(ScopeUiState()) }
    var scopeLoadGen by remember { mutableIntStateOf(0) }
    var moduleSettingsIntent by remember { mutableStateOf<Intent?>(null) }

    // 搜索与偏好（保持与原 ScopeAdapter 完全相同的 SharedPreferences 键与语义：filter_* = true 表示隐藏）
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var hideSystemApps by remember { mutableStateOf(prefs.getBoolean("filter_system_apps", true)) }
    var hideGames by remember { mutableStateOf(prefs.getBoolean("filter_games", true)) }
    var hideModules by remember { mutableStateOf(prefs.getBoolean("filter_modules", true)) }
    var hideDenylist by remember { mutableStateOf(prefs.getBoolean("filter_denylist", false)) }
    var selectedOnly by remember { mutableStateOf(false) }
    var sortMode by remember { mutableIntStateOf(prefs.getInt("list_sort", 0)) }

    var showFilterMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    var showEmptyScopeBackDialog by remember { mutableStateOf(false) }
    var showRecommendedConfirmDialog by remember { mutableStateOf(false) }
    var showClearScopeConfirmDialog by remember { mutableStateOf(false) }
    var pendingForceStop by remember { mutableStateOf<ScopeAppItem?>(null) }
    var pendingReboot by remember { mutableStateOf(false) }
    var compileTarget by remember { mutableStateOf<CompileDialogTarget?>(null) }

    fun showSnack(message: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    val checkAwaitedModule: () -> Unit = remember(moduleUtil, packageName, userId) {
        {
            if (moduleUtil.isModulesLoaded()) {
                val users = moduleUtil.users.orEmpty()
                val installedUsers = users.filter { moduleUtil.getModule(packageName, it.id) != null }
                val targetModule = moduleUtil.getModule(packageName, activeUserId)
                    ?: moduleUtil.getModule(packageName, userId)
                    ?: installedUsers.firstOrNull()?.let { moduleUtil.getModule(packageName, it.id) }
                if (targetModule != null) {
                    availableUsers = installedUsers
                    activeUserId = targetModule.userId
                    currentModule = targetModule
                    awaitingModule = false
                } else if (!didPopMissing) {
                    didPopMissing = true
                    awaitingModule = false
                    navController.pop()
                }
            }
        }
    }

    DisposableEffect(moduleUtil, packageName, userId) {
        val listener = object : ModuleUtil.ModuleListener {
            override fun onModulesReloaded() {
                mainHandler.post { checkAwaitedModule() }
            }

            override fun onSingleModuleReloaded(module: ModuleUtil.InstalledModule?) {
                mainHandler.post { checkAwaitedModule() }
            }
        }
        moduleUtil.addListener(listener)
        checkAwaitedModule()
        onDispose {
            moduleUtil.removeListener(listener)
        }
    }

    val loadScope: (Boolean) -> Unit = remember(moduleUtil, pm) {
        { force: Boolean ->
            val mod = currentModule
            if (mod != null) {
                val gen = ++scopeLoadGen
                scopeState = scopeState.copy(isRefreshing = true)
                val enabled = moduleUtil.isModuleEnabled(mod.packageName, mod.userId)
                coroutineScope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            val appList = AppHelper.getAppList(force)
                            val denyList = AppHelper.getDenyList(force).toSet()
                            val rawScope = ConfigManager.getModuleScope(mod.packageName).toMutableSet()
                            val recommendedNames = mod.scopeList?.toSet().orEmpty()
                            val emptyInitially = rawScope.isEmpty()

                            val installedSet = HashSet<ApplicationWithEquals>()
                            val recSet = HashSet<ApplicationWithEquals>()
                            val items = ArrayList<ScopeAppItem>()

                            for (info in appList) {
                                val appInfo = info.applicationInfo ?: continue
                                val appUserId = appInfo.uid / App.PER_USER_RANGE
                                val pkg = info.packageName
                                if ((pkg == "system" && appUserId != 0) ||
                                    pkg == mod.packageName ||
                                    pkg == BuildConfig.APPLICATION_ID
                                ) {
                                    continue
                                }
                                val appEq = ApplicationWithEquals(pkg, appUserId)
                                installedSet.add(appEq)

                                if (appUserId != mod.userId) continue

                                val isRec = pkg in recommendedNames
                                if (isRec) {
                                    recSet.add(appEq)
                                    if (emptyInitially) {
                                        rawScope.add(appEq)
                                    }
                                }

                                val isFramework = pkg == "system"
                                val isSystem = !isFramework && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                                @Suppress("DEPRECATION")
                                val isGame = appInfo.category == ApplicationInfo.CATEGORY_GAME ||
                                    (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                                val isMod = moduleUtil.getModule(pkg, appUserId) != null
                                val label = if (isFramework) {
                                    context.getString(R.string.android_framework)
                                } else {
                                    AppHelper.getAppLabel(info, pm)?.toString() ?: pkg
                                }

                                items.add(
                                    ScopeAppItem(
                                        packageInfo = info,
                                        applicationInfo = appInfo,
                                        application = appEq,
                                        packageName = pkg,
                                        label = label,
                                        isSystem = isSystem,
                                        isFramework = isFramework,
                                        isGame = isGame,
                                        isModule = isMod,
                                        isDenylist = pkg in denyList,
                                        isRecommended = isRec,
                                    ),
                                )
                            }
                            rawScope.retainAll(installedSet)
                            val launchIntent = AppHelper.getSettingsIntent(mod.packageName, mod.userId)
                            Triple(
                                ScopeUiState(
                                    isLoaded = true,
                                    isRefreshing = false,
                                    apps = items,
                                    checkedSet = rawScope,
                                    recommendedSet = recSet,
                                    denyList = denyList,
                                    moduleEnabled = enabled,
                                ),
                                launchIntent,
                                Unit,
                            )
                        }
                    }
                    if (gen != scopeLoadGen) return@launch
                    result.onSuccess { (nextState, intent, _) ->
                        scopeState = nextState
                        moduleSettingsIntent = intent
                    }.onFailure { err ->
                        Log.w(App.TAG, "failed to load scope list", err)
                        scopeState = scopeState.copy(isLoaded = true, isRefreshing = false)
                    }
                }
            }
        }
    }

    LaunchedEffect(currentModule?.packageName, currentModule?.userId) {
        if (currentModule != null) {
            loadScope(false)
        }
    }

    val applyRecommended: () -> Unit = {
        val mod = currentModule
        if (mod != null) {
            if (!scopeState.moduleEnabled) {
                showSnack(context.getString(R.string.module_is_not_activated_yet))
            } else {
                coroutineScope.launch {
                    val nextSet = scopeState.checkedSet
                        .filterNot { it.userId == mod.userId }
                        .toMutableSet()
                        .apply { addAll(scopeState.recommendedSet) }
                    val ok = withContext(Dispatchers.IO) {
                        ConfigManager.setModuleScope(mod.packageName, mod.legacy, nextSet)
                    }
                    if (ok) {
                        scopeState = scopeState.copy(checkedSet = nextSet)
                    } else {
                        showSnack(context.getString(R.string.failed_to_save_scope_list))
                    }
                }
            }
        }
    }

    val clearCurrentUserScope: () -> Unit = {
        val mod = currentModule
        if (mod != null) {
            coroutineScope.launch {
                val nextSet = scopeState.checkedSet
                    .filterNot { it.userId == mod.userId }
                    .toSet()
                val ok = withContext(Dispatchers.IO) {
                    ConfigManager.setModuleScope(mod.packageName, mod.legacy, nextSet)
                }
                if (ok) {
                    scopeState = scopeState.copy(checkedSet = nextSet)
                } else {
                    showSnack(context.getString(R.string.failed_to_save_scope_list))
                }
            }
        }
    }

    val toggleScopeItem: (ScopeAppItem) -> Unit = { item ->
        val mod = currentModule
        if (mod != null && scopeState.moduleEnabled) {
            val prevSet = scopeState.checkedSet
            val wasChecked = item.application in prevSet
            val nextSet = prevSet.toMutableSet().apply {
                if (wasChecked) remove(item.application) else add(item.application)
            }
            // 乐观更新
            scopeState = scopeState.copy(checkedSet = nextSet)
            coroutineScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    ConfigManager.setModuleScope(mod.packageName, mod.legacy, nextSet)
                }
                if (!ok) {
                    scopeState = scopeState.copy(checkedSet = prevSet)
                    showSnack(context.getString(R.string.failed_to_save_scope_list))
                } else if (!wasChecked && item.isFramework) {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.reboot_required),
                        actionLabel = context.getString(R.string.reboot),
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        withContext(Dispatchers.IO) { ConfigManager.reboot() }
                    }
                } else if (!wasChecked && item.isDenylist) {
                    showSnack(context.getString(R.string.deny_list, item.label))
                }
            }
        }
    }

    val currentUserCheckedCount = remember(scopeState.checkedSet, currentModule) {
        val mod = currentModule ?: return@remember 0
        scopeState.checkedSet.count { it.userId == mod.userId }
    }

    val handleBack: () -> Unit = {
        val mod = currentModule
        if (mod != null && scopeState.isLoaded && scopeState.moduleEnabled && currentUserCheckedCount == 0) {
            showEmptyScopeBackDialog = true
        } else {
            navController.pop()
        }
    }

    BackHandler(enabled = !awaitingModule && currentModule != null) {
        handleBack()
    }

    val visibleApps = remember(
        scopeState.apps,
        scopeState.checkedSet,
        hideSystemApps,
        hideGames,
        hideModules,
        hideDenylist,
        selectedOnly,
        searchQuery,
        sortMode,
    ) {
        val query = searchQuery.trim().lowercase()
        val cmp: Comparator<PackageInfo> = AppHelper.getAppListComparator(sortMode, pm)
        scopeState.apps.filter { item ->
            val checked = item.application in scopeState.checkedSet
            if (selectedOnly && !checked) return@filter false
            val passesFilter = item.isFramework || checked || item.isRecommended || (
                !(hideDenylist && item.isDenylist) &&
                    !(hideModules && item.isModule) &&
                    !(hideGames && item.isGame) &&
                    !(hideSystemApps && item.isSystem)
                )
            if (!passesFilter) return@filter false
            if (query.isEmpty()) true else {
                item.label.lowercase().contains(query) || item.packageName.lowercase().contains(query)
            }
        }.sortedWith { a, b ->
            val aChecked = a.application in scopeState.checkedSet
            val bChecked = b.application in scopeState.checkedSet
            if (aChecked != bChecked) return@sortedWith bChecked.compareTo(aChecked)
            if (a.isRecommended != b.isRecommended) return@sortedWith b.isRecommended.compareTo(a.isRecommended)
            if (a.isFramework != b.isFramework) return@sortedWith b.isFramework.compareTo(a.isFramework)
            cmp.compare(a.packageInfo, b.packageInfo)
        }
    }

    val groupedApps = remember(visibleApps, scopeState.checkedSet) {
        val checked = ArrayList<ScopeAppItem>()
        val recommended = ArrayList<ScopeAppItem>()
        val other = ArrayList<ScopeAppItem>()
        for (item in visibleApps) {
            when {
                item.application in scopeState.checkedSet -> checked.add(item)
                item.isRecommended -> recommended.add(item)
                else -> other.add(item)
            }
        }
        buildList<Pair<ScopeSection, List<ScopeAppItem>>> {
            if (checked.isNotEmpty()) add(ScopeSection.Checked to checked)
            if (recommended.isNotEmpty()) add(ScopeSection.Recommended to recommended)
            if (other.isNotEmpty()) add(ScopeSection.Other to other)
        }
    }

    val mod = currentModule
    val topTitle = when {
        mod == null -> packageName
        mod.userId != 0 -> "${mod.appName} (${mod.userId})"
        else -> mod.appName
    }
    val topSubtitle = if (mod == null) stringResource(R.string.loading) else mod.packageName

    val selectedOnlyLabel = localizedText("仅已勾选", "Selected only")
    val clearScopeLabel = localizedText("清空作用域", "Clear scope")
    val clearScopeSummary = localizedText(
        "确定清空当前用户下该模块的全部作用域吗？",
        "Remove all scoped apps for this module in the current user?",
    )
    val sectionCheckedTitle = localizedText("已勾选 (%d)", "Selected (%d)")
    val sectionRecommendedTitle = localizedText("推荐作用域 (%d)", "Recommended (%d)")
    val sectionOtherTitle = localizedText("其他应用 (%d)", "Other apps (%d)")
    val systemTagLabel = localizedText("系统", "System")
    val sortFieldLabels = listOf(
        stringResource(R.string.sort_by_name),
        stringResource(R.string.sort_by_package_name),
        stringResource(R.string.sort_by_install_time),
        stringResource(R.string.sort_by_update_time),
    )

    CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                LSPosedSmallTopAppBar(
                    title = topTitle,
                    subtitle = topSubtitle,
                    onBack = handleBack,
                    scrollBehavior = scrollBehavior,
                    progressiveBlur = backdrop != null,
                    actions = {
                        if (mod != null) {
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
                                IconButton(onClick = { showFilterMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.FilterList,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                                OverlayListPopup(
                                    show = showFilterMenu,
                                    alignment = PopupPositionProvider.Align.End,
                                    onDismissRequest = { showFilterMenu = false },
                                ) {
                                    val filterItems = listOf(
                                        Triple(stringResource(R.string.menu_show_system_apps), !hideSystemApps) {
                                            hideSystemApps = !hideSystemApps
                                            prefs.edit().putBoolean("filter_system_apps", hideSystemApps).apply()
                                        },
                                        Triple(stringResource(R.string.menu_show_games), !hideGames) {
                                            hideGames = !hideGames
                                            prefs.edit().putBoolean("filter_games", hideGames).apply()
                                        },
                                        Triple(stringResource(R.string.menu_show_modules), !hideModules) {
                                            hideModules = !hideModules
                                            prefs.edit().putBoolean("filter_modules", hideModules).apply()
                                        },
                                        Triple(stringResource(R.string.menu_show_denylist), !hideDenylist) {
                                            hideDenylist = !hideDenylist
                                            prefs.edit().putBoolean("filter_denylist", hideDenylist).apply()
                                        },
                                        Triple(selectedOnlyLabel, selectedOnly) {
                                            selectedOnly = !selectedOnly
                                        },
                                    )
                                    ListPopupColumn {
                                        filterItems.forEachIndexed { index, (label, checked, toggle) ->
                                            DropdownImpl(
                                                text = label,
                                                optionSize = filterItems.size,
                                                isSelected = checked,
                                                index = index,
                                                onSelectedIndexChange = {
                                                    toggle()
                                                },
                                            )
                                        }
                                    }
                                }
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
                                                    prefs.edit().putInt("list_sort", next).apply()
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
                                                prefs.edit().putInt("list_sort", next).apply()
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
                                    val entries = buildList<Pair<String, () -> Unit>> {
                                        if (scopeState.recommendedSet.isNotEmpty()) {
                                            add(stringResource(R.string.use_recommended) to {
                                                if (scopeState.checkedSet.isNotEmpty()) {
                                                    showRecommendedConfirmDialog = true
                                                } else {
                                                    applyRecommended()
                                                }
                                            })
                                        }
                                        add(clearScopeLabel to {
                                            showClearScopeConfirmDialog = true
                                        })
                                        add(stringResource(R.string.menu_backup) to {
                                            val ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
                                            val fileName = "${mod.appName}_$ts.lsp"
                                            activityActions.launchBackup(fileName) { uri ->
                                                coroutineScope.launch {
                                                    val res = withContext(Dispatchers.IO) {
                                                        runCatching { BackupUtils.backup(uri, mod.packageName) }
                                                    }
                                                    res.onFailure { e ->
                                                        showSnack(context.getString(R.string.settings_backup_failed2, e.message ?: e.toString()))
                                                    }
                                                }
                                            }
                                        })
                                        add(stringResource(R.string.menu_restore) to {
                                            activityActions.launchRestore { uri ->
                                                coroutineScope.launch {
                                                    val res = withContext(Dispatchers.IO) {
                                                        runCatching { BackupUtils.restore(uri, mod.packageName) }
                                                    }
                                                    res.onSuccess {
                                                        loadScope(false)
                                                    }.onFailure { e ->
                                                        showSnack(context.getString(R.string.settings_restore_failed2, e.message ?: e.toString()))
                                                    }
                                                }
                                            }
                                        })
                                        add(stringResource(R.string.module_app_info) to {
                                            if (mod.userId == 0) {
                                                activityActions.openAppInfo(mod.packageName)
                                            } else {
                                                val intent = Intent(
                                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                    Uri.fromParts("package", mod.packageName, null),
                                                )
                                                coroutineScope.launch(Dispatchers.IO) {
                                                    ConfigManager.startActivityAsUserWithFeature(intent, mod.userId)
                                                }
                                            }
                                        })
                                    }
                                    ListPopupColumn {
                                        entries.forEachIndexed { index, (label, action) ->
                                            DropdownImpl(
                                                text = label,
                                                optionSize = entries.size,
                                                isSelected = false,
                                                index = index,
                                                onSelectedIndexChange = {
                                                    showMoreMenu = false
                                                    action()
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    bottomContent = {
                        val showTabs = availableUsers.size > 1
                        if (searchExpanded || showTabs) {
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
                                        placeholder = topTitle,
                                    )
                                }
                                if (showTabs) {
                                    val selectedIdx = availableUsers.indexOfFirst { it.id == activeUserId }.coerceAtLeast(0)
                                    TabRow(
                                        tabs = availableUsers.map { it.name ?: "User ${it.id}" },
                                        selectedTabIndex = selectedIdx,
                                        onTabSelected = { index ->
                                            val targetUser = availableUsers.getOrNull(index) ?: return@TabRow
                                            val nextMod = moduleUtil.getModule(packageName, targetUser.id) ?: return@TabRow
                                            activeUserId = targetUser.id
                                            currentModule = nextMod
                                        },
                                    )
                                }
                            }
                        }
                    },
                )
            },
            floatingActionButton = {
                val launchIntent = moduleSettingsIntent
                if (mod != null && launchIntent != null) {
                    FloatingActionButton(
                        onClick = {
                            coroutineScope.launch(Dispatchers.IO) {
                                ConfigManager.startActivityAsUserWithFeature(launchIntent, mod.userId)
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Launch,
                            contentDescription = stringResource(R.string.app_launch),
                            tint = MiuixTheme.colorScheme.onPrimary,
                        )
                    }
                }
            },
        ) { innerPadding ->
            val contentModifier = if (backdrop != null) {
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
            } else {
                Modifier.fillMaxSize()
            }

            if (awaitingModule || mod == null) {
                Box(
                    modifier = contentModifier.padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    InfiniteProgressIndicator()
                }
            } else {
                PullToRefresh(
                    isRefreshing = scopeState.isRefreshing || !scopeState.isLoaded,
                    onRefresh = { loadScope(true) },
                    contentPadding = PaddingValues(top = innerPadding.calculateTopPadding()),
                    topAppBarScrollBehavior = scrollBehavior,
                    modifier = contentModifier,
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = innerPadding.calculateTopPadding() + 8.dp,
                            bottom = innerPadding.calculateBottomPadding() + 84.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // 模块信息 + 主开关卡片
                        item(key = "module_header") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        AppIconImage(
                                            packageInfo = mod.pkg,
                                            packageName = mod.packageName,
                                            modifier = Modifier.size(48.dp),
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = mod.appName,
                                                style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                                                color = MiuixTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.app_version,
                                                    "${mod.versionName ?: ""} (${mod.versionCode})".trim(),
                                                ),
                                                style = MiuixTheme.textStyles.footnote2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = mod.description.ifBlank { stringResource(R.string.module_empty_description) },
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (scopeState.recommendedSet.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp)
                                                .padding(bottom = 10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            StatusBadge(
                                                text = "${stringResource(R.string.requested_by_module)}: ${scopeState.recommendedSet.size}",
                                                containerColor = MiuixTheme.colorScheme.primaryContainer,
                                                contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                    }
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    SwitchPreference(
                                        checked = scopeState.moduleEnabled,
                                        onCheckedChange = { checked ->
                                            val prevEnabled = scopeState.moduleEnabled
                                            val currentChecked = scopeState.checkedSet
                                            scopeState = scopeState.copy(moduleEnabled = checked)
                                            coroutineScope.launch {
                                                val ok = withContext(Dispatchers.IO) {
                                                    val enabledOk = moduleUtil.setModuleEnabled(mod.packageName, mod.userId, checked)
                                                    if (!enabledOk) return@withContext false
                                                    if (checked && currentChecked.isNotEmpty()) {
                                                        ConfigManager.setModuleScope(mod.packageName, mod.legacy, currentChecked)
                                                    } else {
                                                        true
                                                    }
                                                }
                                                if (!ok) {
                                                    scopeState = scopeState.copy(moduleEnabled = prevEnabled)
                                                    showSnack(context.getString(R.string.failed_to_save_scope_list))
                                                }
                                            }
                                        },
                                        title = stringResource(R.string.enable_module),
                                    )
                                }
                            }
                        }

                        if (scopeState.isLoaded && groupedApps.isEmpty()) {
                            item(key = "empty") {
                                EmptyStateView(
                                    icon = Icons.Rounded.Android,
                                    title = stringResource(R.string.list_empty),
                                )
                            }
                        } else {
                            groupedApps.forEach { (section, sectionItems) ->
                                item(key = "header_${section.name}") {
                                    val title = when (section) {
                                        ScopeSection.Checked -> String.format(sectionCheckedTitle, sectionItems.size)
                                        ScopeSection.Recommended -> String.format(sectionRecommendedTitle, sectionItems.size)
                                        ScopeSection.Other -> String.format(sectionOtherTitle, sectionItems.size)
                                    }
                                    SmallTitle(
                                        text = title,
                                        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                items(
                                    items = sectionItems,
                                    key = { "${it.packageName}!${it.application.userId}" },
                                ) { item ->
                                    ScopeAppRowCard(
                                        item = item,
                                        checked = item.application in scopeState.checkedSet,
                                        moduleEnabled = scopeState.moduleEnabled,
                                        systemTagLabel = systemTagLabel,
                                        denylistColor = semantic.errorCardContent,
                                        denylistBg = semantic.errorCardBg,
                                        onToggle = { toggleScopeItem(item) },
                                        onLaunch = {
                                            coroutineScope.launch {
                                                val intent = withContext(Dispatchers.IO) {
                                                    AppHelper.getLaunchIntentForPackage(item.packageName, item.application.userId)
                                                }
                                                if (intent != null) {
                                                    withContext(Dispatchers.IO) {
                                                        ConfigManager.startActivityAsUserWithFeature(intent, mod.userId)
                                                    }
                                                }
                                            }
                                        },
                                        onForceStopOrReboot = {
                                            if (item.isFramework) {
                                                pendingReboot = true
                                            } else {
                                                pendingForceStop = item
                                            }
                                        },
                                        onCompileSpeed = {
                                            compileTarget = CompileDialogTarget(item.packageName, item.label)
                                        },
                                        // 修复原 ScopeAdapter 误传 module.packageName 的 bug，使用目标应用 info.packageName
                                        onOtherApp = {
                                            val intent = Intent(Intent.ACTION_SHOW_APP_INFO).apply {
                                                putExtra(Intent.EXTRA_PACKAGE_NAME, item.packageName)
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            coroutineScope.launch(Dispatchers.IO) {
                                                ConfigManager.startActivityAsUserWithFeature(intent, mod.userId)
                                            }
                                        },
                                        onAppInfo = {
                                            if (mod.userId == 0) {
                                                activityActions.openAppInfo(item.packageName)
                                            } else {
                                                val intent = Intent(
                                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                    Uri.fromParts("package", item.packageName, null),
                                                )
                                                coroutineScope.launch(Dispatchers.IO) {
                                                    ConfigManager.startActivityAsUserWithFeature(intent, mod.userId)
                                                }
                                            }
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

    // 返回时作用域为空弹窗（完全保留 ScopeAdapter.onBackPressed 语义）
    val hasRecommended = scopeState.recommendedSet.isNotEmpty()
    OverlayDialog(
        show = showEmptyScopeBackDialog && mod != null,
        summary = stringResource(
            if (hasRecommended) R.string.no_scope_selected_has_recommended else R.string.no_scope_selected,
        ),
        onDismissRequest = { showEmptyScopeBackDialog = false },
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(
                text = stringResource(if (hasRecommended) android.R.string.cancel else android.R.string.ok),
                onClick = {
                    showEmptyScopeBackDialog = false
                    val targetMod = mod ?: return@TextButton
                    coroutineScope.launch {
                        withContext(Dispatchers.IO) {
                            moduleUtil.setModuleEnabled(targetMod.packageName, targetMod.userId, false)
                        }
                        Toast.makeText(
                            context,
                            context.getString(R.string.module_disabled_no_selection, targetMod.appName),
                            Toast.LENGTH_LONG,
                        ).show()
                        navController.pop()
                    }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColors(),
            )
            TextButton(
                text = stringResource(if (hasRecommended) android.R.string.ok else android.R.string.cancel),
                onClick = {
                    showEmptyScopeBackDialog = false
                    if (hasRecommended) {
                        applyRecommended()
                    }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }

    // 推荐作用域确认弹窗
    LSPosedConfirmDialog(
        show = showRecommendedConfirmDialog,
        title = stringResource(R.string.use_recommended),
        summary = stringResource(R.string.use_recommended_message),
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        onConfirm = {
            showRecommendedConfirmDialog = false
            applyRecommended()
        },
        onDismiss = { showRecommendedConfirmDialog = false },
    )

    // 清空作用域确认弹窗
    LSPosedConfirmDialog(
        show = showClearScopeConfirmDialog,
        title = clearScopeLabel,
        summary = clearScopeSummary,
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = {
            showClearScopeConfirmDialog = false
            clearCurrentUserScope()
        },
        onDismiss = { showClearScopeConfirmDialog = false },
    )

    // 强行停止确认弹窗
    val forceStopTarget = pendingForceStop
    LSPosedConfirmDialog(
        show = forceStopTarget != null,
        title = stringResource(R.string.force_stop_dlg_title),
        summary = stringResource(R.string.force_stop_dlg_text),
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = {
            val target = forceStopTarget ?: return@LSPosedConfirmDialog
            pendingForceStop = null
            coroutineScope.launch(Dispatchers.IO) {
                ConfigManager.forceStopPackage(target.packageName, target.application.userId)
            }
        },
        onDismiss = { pendingForceStop = null },
    )

    // 重启确认弹窗
    LSPosedConfirmDialog(
        show = pendingReboot,
        title = stringResource(R.string.reboot),
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = {
            pendingReboot = false
            coroutineScope.launch(Dispatchers.IO) {
                ConfigManager.reboot()
            }
        },
        onDismiss = { pendingReboot = false },
    )

    // dexopt speed 编译弹窗
    CompileSpeedDialog(
        target = compileTarget,
        onDismiss = { compileTarget = null },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScopeAppRowCard(
    item: ScopeAppItem,
    checked: Boolean,
    moduleEnabled: Boolean,
    systemTagLabel: String,
    denylistColor: androidx.compose.ui.graphics.Color,
    denylistBg: androidx.compose.ui.graphics.Color,
    onToggle: () -> Unit,
    onLaunch: () -> Unit,
    onForceStopOrReboot: () -> Unit,
    onCompileSpeed: () -> Unit,
    onOtherApp: () -> Unit,
    onAppInfo: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    var hasLaunchIntent by remember { mutableStateOf(false) }

    LaunchedEffect(showMenu, item.packageName, item.application.userId) {
        if (!showMenu || item.isFramework) return@LaunchedEffect
        hasLaunchIntent = withContext(Dispatchers.IO) {
            AppHelper.getLaunchIntentForPackage(item.packageName, item.application.userId) != null
        }
    }

    val rowAlpha = if (moduleEnabled && !item.isDenylist) 1f else 0.55f

    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        showIndication = moduleEnabled,
        onClick = { if (moduleEnabled) onToggle() },
        onLongPress = { showMenu = true },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconImage(
                packageInfo = item.packageInfo,
                packageName = if (item.isFramework) "android" else item.packageName,
                modifier = Modifier
                    .size(40.dp)
                    .alpha(rowAlpha),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .alpha(rowAlpha),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.label,
                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subLine = if (item.isFramework || item.packageInfo.versionName.isNullOrBlank()) {
                    item.packageName
                } else {
                    "${item.packageName} · ${item.packageInfo.versionName}"
                }
                Text(
                    text = subLine,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.isRecommended || item.isDenylist || item.isSystem) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        if (item.isRecommended) {
                            StatusBadge(
                                text = stringResource(R.string.requested_by_module),
                                containerColor = MiuixTheme.colorScheme.primaryContainer,
                                contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        if (item.isDenylist) {
                            StatusBadge(
                                text = stringResource(R.string.deny_list_info),
                                containerColor = denylistBg,
                                contentColor = denylistColor,
                            )
                        }
                        if (item.isSystem) {
                            StatusBadge(
                                text = systemTagLabel,
                                containerColor = MiuixTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        modifier = Modifier.size(20.dp),
                    )
                }
                OverlayListPopup(
                    show = showMenu,
                    alignment = PopupPositionProvider.Align.End,
                    onDismissRequest = { showMenu = false },
                ) {
                    val entries = buildList<Pair<String, () -> Unit>> {
                        if (item.isFramework) {
                            add(stringResource(R.string.reboot) to onForceStopOrReboot)
                        } else {
                            if (hasLaunchIntent) {
                                add(stringResource(R.string.app_launch) to onLaunch)
                            }
                            add(stringResource(R.string.force_stop) to onForceStopOrReboot)
                            add(stringResource(R.string.compile_speed) to onCompileSpeed)
                            add(stringResource(R.string.modules_other_app) to onOtherApp)
                            add(stringResource(R.string.module_app_info) to onAppInfo)
                        }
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
            Checkbox(
                state = if (checked) ToggleableState.On else ToggleableState.Off,
                onClick = if (moduleEnabled) onToggle else null,
                enabled = moduleEnabled,
            )
        }
    }
}
