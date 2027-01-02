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

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import org.lsposed.manager.App
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import org.lsposed.manager.adapters.AppHelper
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.components.rememberAppSnackbarController
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.UiMode
import java.text.Collator
import java.util.LinkedHashMap
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Immutable
internal data class InlineHookAppEntry(
    val info: PackageInfo,
    val label: String,
    val isUninstalled: Boolean,
    val isSystem: Boolean,
)

@Immutable
internal data class InlineHookTextBundle(
    val uninstalledBadgeLabel: String,
    val systemBadgeLabel: String,
    val retryLabel: String,
    val sortFieldLabels: List<String>,
)

@Immutable
internal data class InlineHookUiState(
    val loaded: Boolean,
    val loading: Boolean,
    val loadError: Boolean,
    val visibleApps: List<InlineHookAppEntry>,
    val selected: Set<String>,
    val pending: Set<String>,
    val searchExpanded: Boolean,
    val query: String,
    val selectedOnly: Boolean,
    val showSystem: Boolean,
    val sortMode: Int,
    val texts: InlineHookTextBundle,
)

internal class InlineHookCallbacks(
    val onBack: () -> Unit,
    val onToggleSearch: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onToggleSelectedOnly: () -> Unit,
    val onToggleShowSystem: () -> Unit,
    val onSortModeChange: (Int) -> Unit,
    val onRefresh: () -> Unit,
    val onToggleEntry: (InlineHookAppEntry) -> Unit,
)

/**
 * Irena 独有：内联钩子兼容模式（ART inline hooks）管理页共享状态与业务层。
 *
 * 关键语义不变量（严格对齐 `InlineHookAppsFragment.java`）：
 * 1. 使用独立单线程串行 `ExecutorService` (`Executors.newSingleThreadExecutor`)，所有读写严格排队；
 *    退出页面时仅调用 `worker.shutdown()`，绝不调用 `shutdownNow()`，确保已接受的写入落盘。
 * 2. 必须调用 `getInvalidateArtInlineHookPackages()` 与 `getInstalledPackagesFromAllUsersOrThrow(0, true)`，
 *    严格区分「空集合」与「IPC 失败」；失败时绝不把失败当成空集合覆盖保存，保留原状态并展示错误卡与重试按钮。
 * 3. 排除 `"system"`，但保留已卸载的已选包名（以特殊标签展示以便用户取消勾选）。
 * 4. `loading || pending.isNotEmpty()` 时拒绝发起新 `refresh()`，防止读覆盖待写。
 */
@Composable
fun InlineHookAppsScreen() {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val themeState = LocalAppThemeState.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarController: AppSnackbarController = rememberAppSnackbarController()

    val pm = remember(context) { context.packageManager }
    val prefs = remember { App.getPreferences() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    // 独立单线程串行执行器：退出时仅 shutdown()，让已接受的写入继续完成
    val worker = remember { Executors.newSingleThreadExecutor() }
    val alive = remember { AtomicBoolean(true) }
    DisposableEffect(worker) {
        onDispose {
            alive.set(false)
            worker.shutdown()
        }
    }

    var loaded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<InlineHookAppEntry>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pending by remember { mutableStateOf<Set<String>>(emptySet()) }

    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedOnly by rememberSaveable { mutableStateOf(false) }
    var showSystem by rememberSaveable { mutableStateOf(true) }
    var sortMode by remember { mutableIntStateOf(prefs.getInt("list_sort", 0)) }

    fun showSnack(message: String) {
        coroutineScope.launch {
            snackbarController.show(message)
        }
    }

    val refresh: () -> Unit = {
        if (!loading && pending.isEmpty()) {
            loading = true
            loadError = false
            worker.execute {
                try {
                    val choices = HashSet(ConfigManager.getInvalidateArtInlineHookPackages())
                    val packages = LinkedHashMap<String, InlineHookAppEntry>()
                    for (info in ConfigManager.getInstalledPackagesFromAllUsersOrThrow(0, true)) {
                        val appInfo = info.applicationInfo ?: continue
                        if ("system" == info.packageName) continue
                        if ((appInfo.flags and ApplicationInfo.FLAG_INSTALLED) == 0) continue
                        packages.putIfAbsent(
                            info.packageName,
                            InlineHookAppEntry(
                                info = info,
                                label = AppHelper.getAppLabel(info, pm)?.toString() ?: info.packageName,
                                isUninstalled = false,
                                isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                            ),
                        )
                    }
                    // 保留已卸载的包名以便用户取消勾选
                    for (name in choices) {
                        if (!packages.containsKey(name)) {
                            val stub = PackageInfo().apply { packageName = name }
                            packages[name] = InlineHookAppEntry(
                                info = stub,
                                label = name,
                                isUninstalled = true,
                                isSystem = false,
                            )
                        }
                    }
                    val loadedList = packages.values.toList()
                    mainHandler.post {
                        if (!alive.get()) return@post
                        selected = choices
                        apps = loadedList
                        loaded = true
                        loading = false
                        loadError = false
                    }
                } catch (e: Exception) {
                    Log.e(App.TAG, "Cannot load inline hook applications", e)
                    mainHandler.post {
                        if (!alive.get()) return@post
                        // 失败时绝不清空已有 selected/apps/loaded
                        loading = false
                        loadError = true
                        showSnack(context.getString(R.string.inline_hooks_load_failed))
                    }
                }
            }
        }
    }

    val toggleEntry: (InlineHookAppEntry) -> Unit = { entry ->
        val name = entry.info.packageName
        if (loaded && !loading && name !in pending) {
            val newEnabled = name !in selected
            pending = pending + name
            // 读写串行排队；即便页面关闭，已提交到 worker 的写入也会继续落盘
            worker.execute {
                val success = ConfigManager.setInvalidateArtInlineHooks(name, newEnabled)
                mainHandler.post {
                    if (!alive.get()) return@post
                    pending = pending - name
                    if (success) {
                        selected = if (newEnabled) selected + name else selected - name
                    }
                    showSnack(
                        context.getString(
                            if (success) R.string.inline_hooks_restart else R.string.inline_hooks_save_failed,
                        ),
                    )
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        refresh()
    }

    val visibleApps = remember(apps, selected, selectedOnly, showSystem, query, sortMode) {
        val needle = query.trim().lowercase(Locale.ROOT)
        val comparator = AppHelper.getAppListComparator(sortMode, pm)
        val collator = Collator.getInstance()
        apps.filter { app ->
            val checked = app.info.packageName in selected
            if (selectedOnly && !checked) return@filter false
            if (!showSystem && !checked && app.isSystem) return@filter false
            if (needle.isNotEmpty() &&
                !app.label.lowercase(Locale.ROOT).contains(needle) &&
                !app.info.packageName.lowercase(Locale.ROOT).contains(needle)
            ) {
                return@filter false
            }
            true
        }.sortedWith { a, b ->
            val checkedOrder = (b.info.packageName in selected).compareTo(a.info.packageName in selected)
            if (checkedOrder != 0) return@sortedWith checkedOrder
            // 对 sort < 2 使用 cached label + Collator，确保已卸载项排序一致
            if (sortMode < 2) {
                val order = collator.compare(a.label, b.label)
                if (sortMode == 1) -order else order
            } else {
                comparator.compare(a.info, b.info)
            }
        }
    }

    val texts = InlineHookTextBundle(
        uninstalledBadgeLabel = localizedText("已卸载", "Uninstalled"),
        systemBadgeLabel = localizedText("系统", "System"),
        retryLabel = localizedText("重试", "Retry"),
        sortFieldLabels = listOf(
            stringResource(R.string.sort_by_name),
            stringResource(R.string.sort_by_package_name),
            stringResource(R.string.sort_by_install_time),
            stringResource(R.string.sort_by_update_time),
        ),
    )

    val uiState = InlineHookUiState(
        loaded = loaded,
        loading = loading,
        loadError = loadError,
        visibleApps = visibleApps,
        selected = selected,
        pending = pending,
        searchExpanded = searchExpanded,
        query = query,
        selectedOnly = selectedOnly,
        showSystem = showSystem,
        sortMode = sortMode,
        texts = texts,
    )

    val callbacks = InlineHookCallbacks(
        onBack = { navController.pop() },
        onToggleSearch = {
            searchExpanded = !searchExpanded
            if (!searchExpanded) query = ""
        },
        onQueryChange = { query = it },
        onToggleSelectedOnly = { selectedOnly = !selectedOnly },
        onToggleShowSystem = { showSystem = !showSystem },
        onSortModeChange = { next ->
            sortMode = next
            prefs.edit().putInt("list_sort", next).apply()
        },
        onRefresh = refresh,
        onToggleEntry = toggleEntry,
    )

    when (themeState.uiMode) {
        UiMode.Miuix -> InlineHookAppsMiuix(
            state = uiState,
            snackbarController = snackbarController,
            callbacks = callbacks,
        )

        UiMode.Material -> InlineHookAppsMaterial(
            state = uiState,
            snackbarController = snackbarController,
            callbacks = callbacks,
        )
    }
}
