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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import kotlinx.coroutines.launch
import org.lsposed.manager.App
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import org.lsposed.manager.adapters.AppHelper
import org.lsposed.manager.ui.compose.components.AppIconImage
import org.lsposed.manager.ui.compose.components.EmptyStateView
import org.lsposed.manager.ui.compose.components.LSPosedSmallTopAppBar
import org.lsposed.manager.ui.compose.components.MiuixSearchField
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.components.rememberSafeBackdrop
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.theme.LocalAppBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.Collator
import java.util.LinkedHashMap
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private data class InlineHookAppEntry(
    val info: PackageInfo,
    val label: String,
    val isUninstalled: Boolean,
    val isSystem: Boolean,
)

/**
 * Irena 独有：内联钩子兼容模式（ART inline hooks）管理页。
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
    val semantic = LocalSemanticColors.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val backdrop = rememberSafeBackdrop(enabled = themeState.enableBlur)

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

    var showFilterMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    fun showSnack(message: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message)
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

    val uninstalledBadgeLabel = localizedText("已卸载", "Uninstalled")
    val systemBadgeLabel = localizedText("系统", "System")
    val retryLabel = localizedText("重试", "Retry")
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
                    title = stringResource(R.string.inline_hooks_title),
                    subtitle = stringResource(R.string.inline_hooks_selected_count, selected.size),
                    onBack = { navController.pop() },
                    scrollBehavior = scrollBehavior,
                    progressiveBlur = backdrop != null,
                    actions = {
                        IconButton(onClick = {
                            searchExpanded = !searchExpanded
                            if (!searchExpanded) query = ""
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
                                ListPopupColumn {
                                    DropdownImpl(
                                        text = stringResource(R.string.inline_hooks_selected_only),
                                        optionSize = 2,
                                        isSelected = selectedOnly,
                                        index = 0,
                                        onSelectedIndexChange = {
                                            selectedOnly = !selectedOnly
                                        },
                                    )
                                    DropdownImpl(
                                        text = stringResource(R.string.menu_show_system_apps),
                                        optionSize = 2,
                                        isSelected = showSystem,
                                        index = 1,
                                        onSelectedIndexChange = {
                                            showSystem = !showSystem
                                        },
                                    )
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
                    },
                    bottomContent = {
                        if (searchExpanded) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 8.dp),
                            ) {
                                MiuixSearchField(
                                    query = query,
                                    onQueryChange = { query = it },
                                    placeholder = stringResource(R.string.inline_hooks_title),
                                )
                            }
                        }
                    },
                )
            },
        ) { innerPadding ->
            val contentModifier = if (backdrop != null) {
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
            } else {
                Modifier.fillMaxSize()
            }

            PullToRefresh(
                isRefreshing = loading,
                onRefresh = refresh,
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
                        bottom = innerPadding.calculateBottomPadding() + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // 顶部常驻风险警示卡
                    item(key = "notice") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.defaultColors(
                                color = semantic.noticeCardBg,
                                contentColor = semantic.noticeCardContent,
                            ),
                            insideMargin = PaddingValues(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = semantic.noticeCardContent,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .padding(top = 2.dp),
                                )
                                Text(
                                    text = stringResource(R.string.inline_hooks_warning),
                                    style = MiuixTheme.textStyles.body2,
                                    color = semantic.noticeCardContent,
                                )
                            }
                        }
                    }

                    // IPC 读取失败错误卡（严格区别于空集合）
                    if (loadError) {
                        item(key = "error") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.defaultColors(
                                    color = semantic.errorCardBg,
                                    contentColor = semantic.errorCardContent,
                                ),
                                insideMargin = PaddingValues(14.dp),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = semantic.errorCardContent,
                                        )
                                        Text(
                                            text = stringResource(R.string.inline_hooks_load_failed),
                                            style = MiuixTheme.textStyles.body2,
                                            color = semantic.errorCardContent,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    TextButton(
                                        text = retryLabel,
                                        onClick = refresh,
                                        enabled = !loading && pending.isEmpty(),
                                        colors = ButtonDefaults.textButtonColorsPrimary(
                                            color = semantic.errorAccent,
                                            textColor = MiuixTheme.colorScheme.onError,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    if (loaded && visibleApps.isEmpty()) {
                        item(key = "empty") {
                            EmptyStateView(
                                icon = Icons.Rounded.Android,
                                title = stringResource(R.string.list_empty),
                            )
                        }
                    } else if (loaded) {
                        items(
                            items = visibleApps,
                            key = { it.info.packageName },
                        ) { entry ->
                            val pkg = entry.info.packageName
                            val checked = pkg in selected
                            val isPending = pkg in pending
                            val rowEnabled = loaded && !loading && !isPending
                            InlineHookAppRowCard(
                                entry = entry,
                                checked = checked,
                                enabled = rowEnabled,
                                uninstalledBadgeLabel = uninstalledBadgeLabel,
                                systemBadgeLabel = systemBadgeLabel,
                                errorBg = semantic.errorCardBg,
                                errorContent = semantic.errorCardContent,
                                onToggle = { toggleEntry(entry) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineHookAppRowCard(
    entry: InlineHookAppEntry,
    checked: Boolean,
    enabled: Boolean,
    uninstalledBadgeLabel: String,
    systemBadgeLabel: String,
    errorBg: androidx.compose.ui.graphics.Color,
    errorContent: androidx.compose.ui.graphics.Color,
    onToggle: () -> Unit,
) {
    val alpha = if (enabled) 1f else 0.5f

    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        showIndication = enabled,
        onClick = if (enabled) onToggle else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(alpha),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconImage(
                packageInfo = if (entry.isUninstalled) null else entry.info,
                packageName = entry.info.packageName,
                modifier = Modifier.size(40.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = entry.label,
                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = entry.info.packageName,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.isUninstalled || entry.isSystem) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        if (entry.isUninstalled) {
                            StatusBadge(
                                text = uninstalledBadgeLabel,
                                containerColor = errorBg,
                                contentColor = errorContent,
                            )
                        }
                        if (entry.isSystem) {
                            StatusBadge(
                                text = systemBadgeLabel,
                                containerColor = MiuixTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Checkbox(
                state = if (checked) ToggleableState.On else ToggleableState.Off,
                onClick = if (enabled) onToggle else null,
                enabled = enabled,
            )
        }
    }
}
