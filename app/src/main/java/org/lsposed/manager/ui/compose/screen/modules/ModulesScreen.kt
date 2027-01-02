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

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalMainSnackbarController
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.navigation.Route
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.UiMode
import org.lsposed.manager.util.ModuleUtil
import java.util.Comparator

private const val PREF_MODULES_SORT = "modules_list_sort"

internal fun isZhConfiguration(language: String): Boolean = language.startsWith("zh")

@Composable
internal fun localizedText(zh: String, en: String): String {
    val config = LocalConfiguration.current
    val lang = config.locales.get(0)?.language.orEmpty()
    return if (isZhConfiguration(lang)) zh else en
}

@Immutable
internal data class ModuleListItem(
    val module: ModuleUtil.InstalledModule,
    val appName: String,
    val description: String,
    val enabled: Boolean,
    val updatableVersion: String?,
    val warningText: String?,
    val isOutdatedModernApi: Boolean,
    val hasOnlineRepo: Boolean,
)

@Immutable
internal data class ModulesSnapshotUi(
    val isLoaded: Boolean = false,
    val enabledCount: Int = -1,
    val xposedApiVersion: Int = -1,
    val users: List<UserInfo> = emptyList(),
    val allModules: List<ModuleListItem> = emptyList(),
)

internal sealed interface CompileUiState {
    data object Running : CompileUiState
    data object Success : CompileUiState
    data class Failed(val detail: String?) : CompileUiState
}

@Immutable
internal data class CompileDialogTarget(
    val packageName: String,
    val appName: String,
)

@Immutable
internal data class InstallToUserTarget(
    val module: ModuleUtil.InstalledModule,
    val appName: String,
    val user: UserInfo,
)

@Immutable
internal data class ModulesTextBundle(
    val subtitle: String,
    val disableAllLabel: String,
    val disableAllTitle: String,
    val disableAllSummary: String,
    val outdatedApiBadge: String,
    val sortFieldLabels: List<String>,
)

@Immutable
internal data class ModulesUiState(
    val snapshot: ModulesSnapshotUi,
    val isRefreshing: Boolean,
    val users: List<UserInfo>,
    val showUserTabs: Boolean,
    val selectedUserIndex: Int,
    val activeUser: UserInfo?,
    val displayModules: List<ModuleListItem>,
    val pickableModulesForActiveUser: List<ModuleListItem>,
    val searchExpanded: Boolean,
    val searchQuery: String,
    val sortMode: Int,
    val pendingUninstall: ModuleListItem?,
    val pendingDisableAll: Boolean,
    val compileTarget: CompileDialogTarget?,
    val pendingInstallToUser: InstallToUserTarget?,
    val showPickUserModuleDialog: Boolean,
    val texts: ModulesTextBundle,
)

internal class ModulesUiCallbacks(
    val onToggleSearch: () -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onSortModeChange: (Int) -> Unit,
    val onSelectUserIndex: (Int) -> Unit,
    val onRefresh: () -> Unit,
    val onRequestDisableAll: () -> Unit,
    val onDismissDisableAll: () -> Unit,
    val onConfirmDisableAll: () -> Unit,
    val onOpenDetail: (ModuleListItem) -> Unit,
    val onToggleEnabled: (ModuleListItem, Boolean) -> Unit,
    val onLaunch: (ModuleListItem) -> Unit,
    val onOtherApp: (ModuleListItem) -> Unit,
    val onAppInfo: (ModuleListItem) -> Unit,
    val onViewInRepo: (ModuleListItem) -> Unit,
    val onCompileSpeed: (ModuleListItem) -> Unit,
    val onResetScopeRequest: (ModuleListItem) -> Unit,
    val onRequestInstallToUser: (ModuleListItem, UserInfo) -> Unit,
    val onDismissInstallToUser: () -> Unit,
    val onConfirmInstallToUser: () -> Unit,
    val onRequestUninstall: (ModuleListItem) -> Unit,
    val onDismissUninstall: () -> Unit,
    val onConfirmUninstall: () -> Unit,
    val onOpenPickUserModuleDialog: () -> Unit,
    val onDismissPickUserModuleDialog: () -> Unit,
    val onPickModuleForActiveUser: (ModuleListItem) -> Unit,
    val onDismissCompileDialog: () -> Unit,
    val canInstallToUser: (ModuleListItem, UserInfo) -> Boolean,
)

/**
 * 复用型 dexopt `speed` 编译对话框（原 `CompileDialogFragment`）。
 * 执行 `LSPManagerServiceHolder.getService().optimizePackage(pkg)`，展示进度与结果，
 * 并按当前主题模式分发至 Miuix 或 Material 3 Expressive 视图。
 */
@Composable
internal fun CompileSpeedDialog(
    target: CompileDialogTarget?,
    onDismiss: () -> Unit,
) {
    val themeState = LocalAppThemeState.current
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

    when (themeState.uiMode) {
        UiMode.Miuix -> CompileSpeedDialogMiuix(
            show = target != null,
            lastTarget = lastTarget,
            state = state,
            onDismiss = onDismiss,
        )

        UiMode.Material -> CompileSpeedDialogMaterial(
            show = target != null,
            lastTarget = lastTarget,
            state = state,
            onDismiss = onDismiss,
        )
    }
}

private fun isOutdatedModernModule(
    item: ModuleUtil.InstalledModule,
    installXposedVersion: Int,
): Boolean = !item.legacy &&
    installXposedVersion > 0 &&
    item.targetVersion >= ModuleUtil.MIN_OUTDATED_MODERN_MODULE_API &&
    item.targetVersion < installXposedVersion

private fun resolveModuleWarning(
    context: Context,
    item: ModuleUtil.InstalledModule,
    installXposedVersion: Int,
): String? = when {
    item.minVersion == 0 -> context.getString(R.string.no_min_version_specified)
    installXposedVersion > 0 && item.minVersion > installXposedVersion ->
        context.getString(R.string.warning_xposed_min_version, item.minVersion)
    installXposedVersion > 0 && item.targetVersion > installXposedVersion ->
        context.getString(R.string.warning_target_version_higher, item.targetVersion)
    isOutdatedModernModule(item, installXposedVersion) ->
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
    pm: PackageManager,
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
 * 模块列表页：共享状态与业务层。
 * 完整保留多用户切换、搜索、排序、全部禁用、下拉刷新、上下文菜单、过时 API 警示徽章及 dexopt 编译，
 * 并按当前主题模式分发至 `ModulesMiuix` 或 `ModulesMaterial`。
 */
@Composable
fun ModulesScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val activityActions = LocalActivityActions.current
    val snackbarController = LocalMainSnackbarController.current
    val themeState = LocalAppThemeState.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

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

    var pendingUninstall by remember { mutableStateOf<ModuleListItem?>(null) }
    var pendingDisableAll by remember { mutableStateOf(false) }
    var compileTarget by remember { mutableStateOf<CompileDialogTarget?>(null) }
    var pendingInstallToUser by remember { mutableStateOf<InstallToUserTarget?>(null) }
    var showPickUserModuleDialog by remember { mutableStateOf(false) }

    fun showSnack(message: String) {
        coroutineScope.launch {
            snackbarController.show(message)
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
                            isOutdatedModernApi = isOutdatedModernModule(installed, apiVersion),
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
                .filter {
                    it.module.userId != activeUser.id &&
                        it.module.packageName !in installedInTarget &&
                        seen.add(it.module.packageName)
                }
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
    val outdatedApiBadge = localizedText("API 过时", "Outdated API")
    val sortFieldLabels = listOf(
        stringResource(R.string.sort_by_name),
        stringResource(R.string.sort_by_package_name),
        stringResource(R.string.sort_by_install_time),
        stringResource(R.string.sort_by_update_time),
    )

    val uiState = ModulesUiState(
        snapshot = snapshot,
        isRefreshing = isRefreshing,
        users = users,
        showUserTabs = showUserTabs,
        selectedUserIndex = selectedUserIndex,
        activeUser = activeUser,
        displayModules = displayModules,
        pickableModulesForActiveUser = pickableModulesForActiveUser,
        searchExpanded = searchExpanded,
        searchQuery = searchQuery,
        sortMode = sortMode,
        pendingUninstall = pendingUninstall,
        pendingDisableAll = pendingDisableAll,
        compileTarget = compileTarget,
        pendingInstallToUser = pendingInstallToUser,
        showPickUserModuleDialog = showPickUserModuleDialog,
        texts = ModulesTextBundle(
            subtitle = subtitle,
            disableAllLabel = disableAllLabel,
            disableAllTitle = disableAllTitle,
            disableAllSummary = disableAllSummary,
            outdatedApiBadge = outdatedApiBadge,
            sortFieldLabels = sortFieldLabels,
        ),
    )

    val callbacks = ModulesUiCallbacks(
        onToggleSearch = {
            searchExpanded = !searchExpanded
            if (!searchExpanded) searchQuery = ""
        },
        onSearchQueryChange = { searchQuery = it },
        onSortModeChange = { next ->
            sortMode = next
            prefs.edit().putInt(PREF_MODULES_SORT, next).apply()
        },
        onSelectUserIndex = { selectedUserIndex = it },
        onRefresh = triggerFullRefresh,
        onRequestDisableAll = { pendingDisableAll = true },
        onDismissDisableAll = { pendingDisableAll = false },
        onConfirmDisableAll = {
            pendingDisableAll = false
            val targets = snapshot.allModules.filter { it.enabled }
            if (targets.isEmpty()) {
                showSnack(disableAllNoneMsg)
            } else {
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
            }
        },
        onOpenDetail = { item ->
            navController.push(Route.ModuleDetail(item.module.packageName, item.module.userId))
        },
        onToggleEnabled = { item, checked ->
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
        onLaunch = { item ->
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
        onOtherApp = { item ->
            val intent = Intent(Intent.ACTION_SHOW_APP_INFO).apply {
                putExtra(Intent.EXTRA_PACKAGE_NAME, item.module.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            coroutineScope.launch(Dispatchers.IO) {
                ConfigManager.startActivityAsUserWithFeature(intent, item.module.userId)
            }
        },
        onAppInfo = { item ->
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
        onViewInRepo = { item ->
            navController.push(Route.RepositoryDetail(item.module.packageName))
        },
        onCompileSpeed = { item ->
            compileTarget = CompileDialogTarget(item.module.packageName, item.appName)
        },
        onResetScopeRequest = { item ->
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
        onRequestInstallToUser = { item, user ->
            pendingInstallToUser = InstallToUserTarget(item.module, item.appName, user)
        },
        onDismissInstallToUser = { pendingInstallToUser = null },
        onConfirmInstallToUser = {
            val target = pendingInstallToUser
            if (target != null) {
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
            }
        },
        onRequestUninstall = { item ->
            pendingUninstall = item
        },
        onDismissUninstall = { pendingUninstall = null },
        onConfirmUninstall = {
            val target = pendingUninstall
            if (target != null) {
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
            }
        },
        onOpenPickUserModuleDialog = { showPickUserModuleDialog = true },
        onDismissPickUserModuleDialog = { showPickUserModuleDialog = false },
        onPickModuleForActiveUser = { candidate ->
            val targetUser = activeUser
            if (targetUser != null) {
                showPickUserModuleDialog = false
                pendingInstallToUser = InstallToUserTarget(candidate.module, candidate.appName, targetUser)
            }
        },
        onDismissCompileDialog = { compileTarget = null },
        canInstallToUser = { item, user ->
            item.module.userId == 0 &&
                snapshot.allModules.none {
                    it.module.packageName == item.module.packageName && it.module.userId == user.id
                }
        },
    )

    when (themeState.uiMode) {
        UiMode.Miuix -> ModulesMiuix(
            contentPadding = contentPadding,
            state = uiState,
            callbacks = callbacks,
        )

        UiMode.Material -> ModulesMaterial(
            contentPadding = contentPadding,
            state = uiState,
            callbacks = callbacks,
        )
    }

    // dexopt speed 编译对话框
    CompileSpeedDialog(
        target = compileTarget,
        onDismiss = callbacks.onDismissCompileDialog,
    )
}
