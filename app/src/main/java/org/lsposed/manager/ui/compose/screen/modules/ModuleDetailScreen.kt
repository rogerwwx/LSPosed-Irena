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
import androidx.compose.ui.res.stringResource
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
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.components.rememberAppSnackbarController
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.UiMode
import org.lsposed.manager.util.BackupUtils
import org.lsposed.manager.util.ModuleUtil
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Comparator

@Immutable
internal data class ScopeAppItem(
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

internal enum class ScopeSection {
    Checked,
    Recommended,
    Other,
}

@Immutable
internal data class ScopeUiState(
    val isLoaded: Boolean = false,
    val isRefreshing: Boolean = false,
    val apps: List<ScopeAppItem> = emptyList(),
    val checkedSet: Set<ApplicationWithEquals> = emptySet(),
    val recommendedSet: Set<ApplicationWithEquals> = emptySet(),
    val denyList: Set<String> = emptySet(),
    val moduleEnabled: Boolean = false,
)

@Immutable
internal data class ModuleDetailTextBundle(
    val topTitle: String,
    val topSubtitle: String,
    val selectedOnlyLabel: String,
    val selectAllLabel: String,
    val invertSelectionLabel: String,
    val clearScopeLabel: String,
    val clearScopeSummary: String,
    val sectionCheckedTitle: String,
    val sectionRecommendedTitle: String,
    val sectionOtherTitle: String,
    val systemTagLabel: String,
    val sortFieldLabels: List<String>,
)

@Immutable
internal data class ModuleDetailUiState(
    val packageName: String,
    val awaitingModule: Boolean,
    val currentModule: ModuleUtil.InstalledModule?,
    val availableUsers: List<UserInfo>,
    val activeUserId: Int,
    val scopeState: ScopeUiState,
    val groupedApps: List<Pair<ScopeSection, List<ScopeAppItem>>>,
    val moduleSettingsIntent: Intent?,
    val searchExpanded: Boolean,
    val searchQuery: String,
    val hideSystemApps: Boolean,
    val hideGames: Boolean,
    val hideModules: Boolean,
    val hideDenylist: Boolean,
    val selectedOnly: Boolean,
    val sortMode: Int,
    val showEmptyScopeBackDialog: Boolean,
    val showRecommendedConfirmDialog: Boolean,
    val showClearScopeConfirmDialog: Boolean,
    val pendingForceStop: ScopeAppItem?,
    val pendingReboot: Boolean,
    val texts: ModuleDetailTextBundle,
)

internal class ModuleDetailCallbacks(
    val onBack: () -> Unit,
    val onToggleSearch: () -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onToggleHideSystem: () -> Unit,
    val onToggleHideGames: () -> Unit,
    val onToggleHideModules: () -> Unit,
    val onToggleHideDenylist: () -> Unit,
    val onToggleSelectedOnly: () -> Unit,
    val onSortModeChange: (Int) -> Unit,
    val onSelectUser: (UserInfo) -> Unit,
    val onRefresh: () -> Unit,
    val onLaunchModuleSettings: () -> Unit,
    val onToggleModuleEnabled: (Boolean) -> Unit,
    val onRequestApplyRecommended: () -> Unit,
    val onConfirmApplyRecommended: () -> Unit,
    val onDismissRecommendedDialog: () -> Unit,
    val onSelectAllVisible: () -> Unit,
    val onInvertVisible: () -> Unit,
    val onRequestClearScope: () -> Unit,
    val onConfirmClearScope: () -> Unit,
    val onDismissClearScopeDialog: () -> Unit,
    val onBackup: () -> Unit,
    val onRestore: () -> Unit,
    val onResetScopeRequest: () -> Unit,
    val onOpenModuleAppInfo: () -> Unit,
    val onToggleScopeItem: (ScopeAppItem) -> Unit,
    val onLaunchApp: (ScopeAppItem) -> Unit,
    val onRequestForceStopOrReboot: (ScopeAppItem) -> Unit,
    val onCompileSpeed: (ScopeAppItem) -> Unit,
    val onOtherApp: (ScopeAppItem) -> Unit,
    val onAppInfo: (ScopeAppItem) -> Unit,
    val onDismissEmptyScopeDialog: () -> Unit,
    val onEmptyScopeDisableAndLeave: () -> Unit,
    val onEmptyScopeStayOrApplyRecommended: () -> Unit,
    val onConfirmForceStop: () -> Unit,
    val onDismissForceStop: () -> Unit,
    val onConfirmReboot: () -> Unit,
    val onDismissReboot: () -> Unit,
)

/**
 * 模块详情与作用域管理页（原 `AppListFragment` + `ScopeAdapter`）：共享状态与业务层。
 * 完整保留 `awaitingModule` 等待逻辑、多用户切换、推荐作用域、全选/反选/清空、Denylist 告警、
 * 单模块备份/恢复、dexopt 编译及修复后的目标包名上下文菜单，
 * 并按当前主题模式分发至 `ModuleDetailMiuix` 或 `ModuleDetailMaterial`。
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
    val coroutineScope = rememberCoroutineScope()
    val snackbarController: AppSnackbarController = rememberAppSnackbarController()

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

    var showEmptyScopeBackDialog by remember { mutableStateOf(false) }
    var showRecommendedConfirmDialog by remember { mutableStateOf(false) }
    var showClearScopeConfirmDialog by remember { mutableStateOf(false) }
    var pendingForceStop by remember { mutableStateOf<ScopeAppItem?>(null) }
    var pendingReboot by remember { mutableStateOf(false) }
    var compileTarget by remember { mutableStateOf<CompileDialogTarget?>(null) }

    fun showSnack(message: String) {
        coroutineScope.launch {
            snackbarController.show(message)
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
                            ScopeUiState(
                                isLoaded = true,
                                isRefreshing = false,
                                apps = items,
                                checkedSet = rawScope,
                                recommendedSet = recSet,
                                denyList = denyList,
                                moduleEnabled = enabled,
                            ) to launchIntent
                        }
                    }
                    if (gen != scopeLoadGen) return@launch
                    result.onSuccess { (nextState, intent) ->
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

    val saveScopeSet: (Set<ApplicationWithEquals>) -> Unit = { nextSet ->
        val mod = currentModule
        if (mod != null) {
            if (!scopeState.moduleEnabled) {
                showSnack(context.getString(R.string.module_is_not_activated_yet))
            } else {
                val prevSet = scopeState.checkedSet
                scopeState = scopeState.copy(checkedSet = nextSet)
                coroutineScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        ConfigManager.setModuleScope(mod.packageName, mod.legacy, nextSet)
                    }
                    if (!ok) {
                        scopeState = scopeState.copy(checkedSet = prevSet)
                        showSnack(context.getString(R.string.failed_to_save_scope_list))
                    }
                }
            }
        }
    }

    val applyRecommended: () -> Unit = {
        val mod = currentModule
        if (mod != null) {
            if (!scopeState.moduleEnabled) {
                showSnack(context.getString(R.string.module_is_not_activated_yet))
            } else {
                val nextSet = scopeState.checkedSet
                    .filterNot { it.userId == mod.userId }
                    .toMutableSet()
                    .apply { addAll(scopeState.recommendedSet) }
                saveScopeSet(nextSet)
            }
        }
    }

    val clearCurrentUserScope: () -> Unit = {
        val mod = currentModule
        if (mod != null) {
            val prevSet = scopeState.checkedSet
            val nextSet = prevSet.filterNot { it.userId == mod.userId }.toSet()
            scopeState = scopeState.copy(checkedSet = nextSet)
            coroutineScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    ConfigManager.setModuleScope(mod.packageName, mod.legacy, nextSet)
                }
                if (!ok) {
                    scopeState = scopeState.copy(checkedSet = prevSet)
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
                    val actionPerformed = snackbarController.show(
                        message = context.getString(R.string.reboot_required),
                        actionLabel = context.getString(R.string.reboot),
                    )
                    if (actionPerformed) {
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

    val texts = ModuleDetailTextBundle(
        topTitle = topTitle,
        topSubtitle = topSubtitle,
        selectedOnlyLabel = localizedText("仅已勾选", "Selected only"),
        selectAllLabel = localizedText("全选当前列表", "Select all visible"),
        invertSelectionLabel = localizedText("反选当前列表", "Invert selection"),
        clearScopeLabel = localizedText("清空作用域", "Clear scope"),
        clearScopeSummary = localizedText(
            "确定清空当前用户下该模块的全部作用域吗？",
            "Remove all scoped apps for this module in the current user?",
        ),
        sectionCheckedTitle = localizedText("已勾选 (%d)", "Selected (%d)"),
        sectionRecommendedTitle = localizedText("推荐作用域 (%d)", "Recommended (%d)"),
        sectionOtherTitle = localizedText("其他应用 (%d)", "Other apps (%d)"),
        systemTagLabel = localizedText("系统", "System"),
        sortFieldLabels = listOf(
            stringResource(R.string.sort_by_name),
            stringResource(R.string.sort_by_package_name),
            stringResource(R.string.sort_by_install_time),
            stringResource(R.string.sort_by_update_time),
        ),
    )

    val uiState = ModuleDetailUiState(
        packageName = packageName,
        awaitingModule = awaitingModule,
        currentModule = mod,
        availableUsers = availableUsers,
        activeUserId = activeUserId,
        scopeState = scopeState,
        groupedApps = groupedApps,
        moduleSettingsIntent = moduleSettingsIntent,
        searchExpanded = searchExpanded,
        searchQuery = searchQuery,
        hideSystemApps = hideSystemApps,
        hideGames = hideGames,
        hideModules = hideModules,
        hideDenylist = hideDenylist,
        selectedOnly = selectedOnly,
        sortMode = sortMode,
        showEmptyScopeBackDialog = showEmptyScopeBackDialog,
        showRecommendedConfirmDialog = showRecommendedConfirmDialog,
        showClearScopeConfirmDialog = showClearScopeConfirmDialog,
        pendingForceStop = pendingForceStop,
        pendingReboot = pendingReboot,
        texts = texts,
    )

    val callbacks = ModuleDetailCallbacks(
        onBack = handleBack,
        onToggleSearch = {
            searchExpanded = !searchExpanded
            if (!searchExpanded) searchQuery = ""
        },
        onSearchQueryChange = { searchQuery = it },
        onToggleHideSystem = {
            hideSystemApps = !hideSystemApps
            prefs.edit().putBoolean("filter_system_apps", hideSystemApps).apply()
        },
        onToggleHideGames = {
            hideGames = !hideGames
            prefs.edit().putBoolean("filter_games", hideGames).apply()
        },
        onToggleHideModules = {
            hideModules = !hideModules
            prefs.edit().putBoolean("filter_modules", hideModules).apply()
        },
        onToggleHideDenylist = {
            hideDenylist = !hideDenylist
            prefs.edit().putBoolean("filter_denylist", hideDenylist).apply()
        },
        onToggleSelectedOnly = {
            selectedOnly = !selectedOnly
        },
        onSortModeChange = { next ->
            sortMode = next
            prefs.edit().putInt("list_sort", next).apply()
        },
        onSelectUser = { targetUser ->
            val nextMod = moduleUtil.getModule(packageName, targetUser.id)
            if (nextMod != null) {
                activeUserId = targetUser.id
                currentModule = nextMod
            }
        },
        onRefresh = { loadScope(true) },
        onLaunchModuleSettings = {
            val launchIntent = moduleSettingsIntent
            val targetMod = currentModule
            if (targetMod != null && launchIntent != null) {
                coroutineScope.launch(Dispatchers.IO) {
                    ConfigManager.startActivityAsUserWithFeature(launchIntent, targetMod.userId)
                }
            }
        },
        onToggleModuleEnabled = { checked ->
            val targetMod = currentModule
            if (targetMod != null) {
                val prevEnabled = scopeState.moduleEnabled
                val currentChecked = scopeState.checkedSet
                scopeState = scopeState.copy(moduleEnabled = checked)
                coroutineScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        val enabledOk = moduleUtil.setModuleEnabled(targetMod.packageName, targetMod.userId, checked)
                        if (!enabledOk) return@withContext false
                        if (checked && currentChecked.isNotEmpty()) {
                            ConfigManager.setModuleScope(targetMod.packageName, targetMod.legacy, currentChecked)
                        } else {
                            true
                        }
                    }
                    if (!ok) {
                        scopeState = scopeState.copy(moduleEnabled = prevEnabled)
                        showSnack(context.getString(R.string.failed_to_save_scope_list))
                    }
                }
            }
        },
        onRequestApplyRecommended = {
            if (scopeState.checkedSet.isNotEmpty()) {
                showRecommendedConfirmDialog = true
            } else {
                applyRecommended()
            }
        },
        onConfirmApplyRecommended = {
            showRecommendedConfirmDialog = false
            applyRecommended()
        },
        onDismissRecommendedDialog = { showRecommendedConfirmDialog = false },
        onSelectAllVisible = {
            val nextSet = scopeState.checkedSet.toMutableSet().apply {
                for (item in visibleApps) {
                    add(item.application)
                }
            }
            saveScopeSet(nextSet)
        },
        onInvertVisible = {
            val nextSet = scopeState.checkedSet.toMutableSet().apply {
                for (item in visibleApps) {
                    if (!remove(item.application)) {
                        add(item.application)
                    }
                }
            }
            saveScopeSet(nextSet)
        },
        onRequestClearScope = { showClearScopeConfirmDialog = true },
        onConfirmClearScope = {
            showClearScopeConfirmDialog = false
            clearCurrentUserScope()
        },
        onDismissClearScopeDialog = { showClearScopeConfirmDialog = false },
        onBackup = {
            val targetMod = currentModule
            if (targetMod != null) {
                val ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
                val fileName = "${targetMod.appName}_$ts.lsp"
                activityActions.launchBackup(fileName) { uri ->
                    coroutineScope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runCatching { BackupUtils.backup(uri, targetMod.packageName) }
                        }
                        res.onFailure { e ->
                            showSnack(context.getString(R.string.settings_backup_failed2, e.message ?: e.toString()))
                        }
                    }
                }
            }
        },
        onRestore = {
            val targetMod = currentModule
            if (targetMod != null) {
                activityActions.launchRestore { uri ->
                    coroutineScope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runCatching { BackupUtils.restore(uri, targetMod.packageName) }
                        }
                        res.onSuccess {
                            loadScope(false)
                        }.onFailure { e ->
                            showSnack(context.getString(R.string.settings_restore_failed2, e.message ?: e.toString()))
                        }
                    }
                }
            }
        },
        onResetScopeRequest = {
            val targetMod = currentModule
            if (targetMod != null) {
                coroutineScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        ConfigManager.removeBlockedScopeRequest(targetMod.packageName, targetMod.userId)
                    }
                    showSnack(
                        context.getString(
                            if (ok) R.string.scope_request_setting_reset else R.string.scope_request_setting_reset_failed,
                        ),
                    )
                }
            }
        },
        onOpenModuleAppInfo = {
            val targetMod = currentModule
            if (targetMod != null) {
                if (targetMod.userId == 0) {
                    activityActions.openAppInfo(targetMod.packageName)
                } else {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", targetMod.packageName, null),
                    )
                    coroutineScope.launch(Dispatchers.IO) {
                        ConfigManager.startActivityAsUserWithFeature(intent, targetMod.userId)
                    }
                }
            }
        },
        onToggleScopeItem = toggleScopeItem,
        onLaunchApp = { item ->
            val targetMod = currentModule
            if (targetMod != null) {
                coroutineScope.launch {
                    val intent = withContext(Dispatchers.IO) {
                        AppHelper.getLaunchIntentForPackage(item.packageName, item.application.userId)
                    }
                    if (intent != null) {
                        withContext(Dispatchers.IO) {
                            ConfigManager.startActivityAsUserWithFeature(intent, targetMod.userId)
                        }
                    }
                }
            }
        },
        onRequestForceStopOrReboot = { item ->
            if (item.isFramework) {
                pendingReboot = true
            } else {
                pendingForceStop = item
            }
        },
        onCompileSpeed = { item ->
            compileTarget = CompileDialogTarget(item.packageName, item.label)
        },
        // 修复原 ScopeAdapter 误传 module.packageName 的 bug，使用目标应用 item.packageName
        onOtherApp = { item ->
            val targetMod = currentModule
            if (targetMod != null) {
                val intent = Intent(Intent.ACTION_SHOW_APP_INFO).apply {
                    putExtra(Intent.EXTRA_PACKAGE_NAME, item.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                coroutineScope.launch(Dispatchers.IO) {
                    ConfigManager.startActivityAsUserWithFeature(intent, targetMod.userId)
                }
            }
        },
        onAppInfo = { item ->
            val targetMod = currentModule
            if (targetMod != null) {
                if (targetMod.userId == 0) {
                    activityActions.openAppInfo(item.packageName)
                } else {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", item.packageName, null),
                    )
                    coroutineScope.launch(Dispatchers.IO) {
                        ConfigManager.startActivityAsUserWithFeature(intent, targetMod.userId)
                    }
                }
            }
        },
        onDismissEmptyScopeDialog = { showEmptyScopeBackDialog = false },
        onEmptyScopeDisableAndLeave = {
            showEmptyScopeBackDialog = false
            val targetMod = currentModule
            if (targetMod != null) {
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
            }
        },
        onEmptyScopeStayOrApplyRecommended = {
            showEmptyScopeBackDialog = false
            if (scopeState.recommendedSet.isNotEmpty()) {
                applyRecommended()
            }
        },
        onConfirmForceStop = {
            val target = pendingForceStop
            pendingForceStop = null
            if (target != null) {
                coroutineScope.launch(Dispatchers.IO) {
                    ConfigManager.forceStopPackage(target.packageName, target.application.userId)
                }
            }
        },
        onDismissForceStop = { pendingForceStop = null },
        onConfirmReboot = {
            pendingReboot = false
            coroutineScope.launch(Dispatchers.IO) {
                ConfigManager.reboot()
            }
        },
        onDismissReboot = { pendingReboot = false },
    )

    when (themeState.uiMode) {
        UiMode.Miuix -> ModuleDetailMiuix(
            state = uiState,
            snackbarController = snackbarController,
            callbacks = callbacks,
        )

        UiMode.Material -> ModuleDetailMaterial(
            state = uiState,
            snackbarController = snackbarController,
            callbacks = callbacks,
        )
    }

    // dexopt speed 编译弹窗
    CompileSpeedDialog(
        target = compileTarget,
        onDismiss = { compileTarget = null },
    )
}
