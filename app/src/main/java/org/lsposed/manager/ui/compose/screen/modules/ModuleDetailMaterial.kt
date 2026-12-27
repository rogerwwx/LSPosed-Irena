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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.lsposed.manager.R
import org.lsposed.manager.adapters.AppHelper
import org.lsposed.manager.ui.compose.components.AppIconImage
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.components.ExpressiveConfirmDialog
import org.lsposed.manager.ui.compose.components.ExpressiveEmptyState
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.ExpressiveSearchField
import org.lsposed.manager.ui.compose.components.ExpressiveSectionTitle
import org.lsposed.manager.ui.compose.components.ExpressiveSmallTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveStatusBadge
import org.lsposed.manager.ui.compose.components.ExpressiveTabRow
import org.lsposed.manager.ui.compose.components.TonalCard
import org.lsposed.manager.ui.compose.components.expressiveCardColor
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors

internal fun segmentedRowShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(20.dp)
    index == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
    else -> RoundedCornerShape(4.dp)
}

/**
 * Material 3 Expressive 皮肤下的模块详情与作用域管理页视图。
 */
@Composable
internal fun ModuleDetailMaterial(
    state: ModuleDetailUiState,
    snackbarController: AppSnackbarController,
    callbacks: ModuleDetailCallbacks,
) {
    val semantic = LocalSemanticColors.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val listState = rememberLazyListState()

    var showFilterMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val mod = state.currentModule
    val scopeState = state.scopeState
    val texts = state.texts
    val showTabs = state.availableUsers.size > 1

    ExpressiveScaffold(
        snackbarHost = { SnackbarHost(snackbarController.materialHostState) },
        topBar = {
            Column {
                ExpressiveSmallTopAppBar(
                    title = texts.topTitle,
                    subtitle = texts.topSubtitle,
                    onBack = callbacks.onBack,
                    scrollBehavior = scrollBehavior,
                    actions = {
                        if (mod != null) {
                            IconButton(onClick = callbacks.onToggleSearch) {
                                Icon(
                                    imageVector = if (state.searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = null,
                                )
                            }

                            Box {
                                IconButton(onClick = { showFilterMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.FilterList,
                                        contentDescription = null,
                                    )
                                }
                                DropdownMenu(
                                    expanded = showFilterMenu,
                                    onDismissRequest = { showFilterMenu = false },
                                ) {
                                    val filterItems = listOf(
                                        Triple(stringResource(R.string.menu_show_system_apps), !state.hideSystemApps, callbacks.onToggleHideSystem),
                                        Triple(stringResource(R.string.menu_show_games), !state.hideGames, callbacks.onToggleHideGames),
                                        Triple(stringResource(R.string.menu_show_modules), !state.hideModules, callbacks.onToggleHideModules),
                                        Triple(stringResource(R.string.menu_show_denylist), !state.hideDenylist, callbacks.onToggleHideDenylist),
                                        Triple(texts.selectedOnlyLabel, state.selectedOnly, callbacks.onToggleSelectedOnly),
                                    )
                                    filterItems.forEach { (label, checked, toggle) ->
                                        DropdownMenuItem(
                                            text = { Text(text = label) },
                                            trailingIcon = {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = null,
                                                )
                                            },
                                            onClick = toggle,
                                        )
                                    }
                                }
                            }

                            Box {
                                IconButton(onClick = { showSortMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Sort,
                                        contentDescription = stringResource(R.string.menu_sort),
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false },
                                ) {
                                    val currentField = (state.sortMode / 2).coerceIn(0, 3)
                                    val isReversed = state.sortMode % 2 != 0
                                    texts.sortFieldLabels.forEachIndexed { index, label ->
                                        DropdownMenuItem(
                                            text = { Text(text = label) },
                                            trailingIcon = if (currentField == index) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            onClick = {
                                                val next = index * 2 + if (isReversed) 1 else 0
                                                callbacks.onSortModeChange(next)
                                                showSortMenu = false
                                            },
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(text = stringResource(R.string.sort_reverse)) },
                                        trailingIcon = if (isReversed) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            val next = if (state.sortMode % 2 == 0) state.sortMode + 1 else state.sortMode - 1
                                            callbacks.onSortModeChange(next)
                                            showSortMenu = false
                                        },
                                    )
                                }
                            }

                            Box {
                                IconButton(onClick = { showMoreMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = null,
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false },
                                ) {
                                    if (scopeState.recommendedSet.isNotEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text(text = stringResource(R.string.use_recommended)) },
                                            onClick = {
                                                showMoreMenu = false
                                                callbacks.onRequestApplyRecommended()
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(text = texts.selectAllLabel) },
                                        onClick = {
                                            showMoreMenu = false
                                            callbacks.onSelectAllVisible()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(text = texts.invertSelectionLabel) },
                                        onClick = {
                                            showMoreMenu = false
                                            callbacks.onInvertVisible()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(text = texts.clearScopeLabel) },
                                        onClick = {
                                            showMoreMenu = false
                                            callbacks.onRequestClearScope()
                                        },
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(text = stringResource(R.string.menu_backup)) },
                                        onClick = {
                                            showMoreMenu = false
                                            callbacks.onBackup()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(text = stringResource(R.string.menu_restore)) },
                                        onClick = {
                                            showMoreMenu = false
                                            callbacks.onRestore()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(text = stringResource(R.string.module_app_info)) },
                                        onClick = {
                                            showMoreMenu = false
                                            callbacks.onOpenModuleAppInfo()
                                        },
                                    )
                                }
                            }
                        }
                    },
                )

                if (state.searchExpanded) {
                    ExpressiveSearchField(
                        query = state.searchQuery,
                        onQueryChange = callbacks.onSearchQueryChange,
                        placeholder = texts.topTitle,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 8.dp),
                    )
                }

                if (showTabs) {
                    val selectedIdx = state.availableUsers.indexOfFirst { it.id == state.activeUserId }.coerceAtLeast(0)
                    ExpressiveTabRow(
                        selectedTabIndex = selectedIdx,
                        tabs = state.availableUsers.map { it.name ?: "User ${it.id}" },
                        onSelect = { index ->
                            state.availableUsers.getOrNull(index)?.let(callbacks.onSelectUser)
                        },
                    )
                }
            }
        },
        floatingActionButton = {
            if (mod != null && state.moduleSettingsIntent != null) {
                FloatingActionButton(onClick = callbacks.onLaunchModuleSettings) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Launch,
                        contentDescription = stringResource(R.string.app_launch),
                    )
                }
            }
        },
    ) { innerPadding ->
        if (state.awaitingModule || mod == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            PullToRefreshBox(
                isRefreshing = scopeState.isRefreshing || !scopeState.isLoaded,
                onRefresh = callbacks.onRefresh,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = innerPadding.calculateBottomPadding() + 88.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // 顶部模块信息 + 大开关 TonalCard
                    item(key = "module_header") {
                        TonalCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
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
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.app_version,
                                            "${mod.versionName ?: ""} (${mod.versionCode})".trim(),
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = mod.description.ifBlank { stringResource(R.string.module_empty_description) },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    ExpressiveStatusBadge(
                                        text = "${stringResource(R.string.requested_by_module)}: ${scopeState.recommendedSet.size}",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { callbacks.onToggleModuleEnabled(!scopeState.moduleEnabled) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.enable_module),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(
                                    checked = scopeState.moduleEnabled,
                                    onCheckedChange = callbacks.onToggleModuleEnabled,
                                )
                            }
                        }
                    }

                    if (scopeState.isLoaded && state.groupedApps.isEmpty()) {
                        item(key = "empty") {
                            ExpressiveEmptyState(
                                icon = Icons.Rounded.Android,
                                title = stringResource(R.string.list_empty),
                            )
                        }
                    } else {
                        state.groupedApps.forEach { (section, sectionItems) ->
                            item(key = "header_${section.name}") {
                                val title = when (section) {
                                    ScopeSection.Checked -> String.format(texts.sectionCheckedTitle, sectionItems.size)
                                    ScopeSection.Recommended -> String.format(texts.sectionRecommendedTitle, sectionItems.size)
                                    ScopeSection.Other -> String.format(texts.sectionOtherTitle, sectionItems.size)
                                }
                                ExpressiveSectionTitle(
                                    text = title,
                                    modifier = Modifier.padding(horizontal = 0.dp),
                                )
                            }
                            itemsIndexed(
                                items = sectionItems,
                                key = { _, it -> "${it.packageName}!${it.application.userId}" },
                            ) { index, item ->
                                ScopeAppRowMaterial(
                                    item = item,
                                    index = index,
                                    count = sectionItems.size,
                                    checked = item.application in scopeState.checkedSet,
                                    moduleEnabled = scopeState.moduleEnabled,
                                    systemTagLabel = texts.systemTagLabel,
                                    denylistColor = semantic.errorCardContent,
                                    denylistBg = semantic.errorCardBg,
                                    onToggle = { callbacks.onToggleScopeItem(item) },
                                    onLaunch = { callbacks.onLaunchApp(item) },
                                    onForceStopOrReboot = { callbacks.onRequestForceStopOrReboot(item) },
                                    onCompileSpeed = { callbacks.onCompileSpeed(item) },
                                    onOtherApp = { callbacks.onOtherApp(item) },
                                    onAppInfo = { callbacks.onAppInfo(item) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 返回时作用域为空弹窗（保留 ScopeAdapter.onBackPressed 语义）
    val hasRecommended = scopeState.recommendedSet.isNotEmpty()
    if (state.showEmptyScopeBackDialog && mod != null) {
        AlertDialog(
            onDismissRequest = callbacks.onDismissEmptyScopeDialog,
            text = {
                Text(
                    text = stringResource(
                        if (hasRecommended) R.string.no_scope_selected_has_recommended else R.string.no_scope_selected,
                    ),
                )
            },
            dismissButton = {
                TextButton(onClick = callbacks.onEmptyScopeDisableAndLeave) {
                    Text(text = stringResource(if (hasRecommended) android.R.string.cancel else android.R.string.ok))
                }
            },
            confirmButton = {
                Button(onClick = callbacks.onEmptyScopeStayOrApplyRecommended) {
                    Text(text = stringResource(if (hasRecommended) android.R.string.ok else android.R.string.cancel))
                }
            },
        )
    }

    // 推荐作用域确认弹窗
    ExpressiveConfirmDialog(
        show = state.showRecommendedConfirmDialog,
        title = stringResource(R.string.use_recommended),
        summary = stringResource(R.string.use_recommended_message),
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        onConfirm = callbacks.onConfirmApplyRecommended,
        onDismiss = callbacks.onDismissRecommendedDialog,
    )

    // 清空作用域确认弹窗
    ExpressiveConfirmDialog(
        show = state.showClearScopeConfirmDialog,
        title = texts.clearScopeLabel,
        summary = texts.clearScopeSummary,
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = callbacks.onConfirmClearScope,
        onDismiss = callbacks.onDismissClearScopeDialog,
    )

    // 强行停止确认弹窗
    ExpressiveConfirmDialog(
        show = state.pendingForceStop != null,
        title = stringResource(R.string.force_stop_dlg_title),
        summary = stringResource(R.string.force_stop_dlg_text),
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = callbacks.onConfirmForceStop,
        onDismiss = callbacks.onDismissForceStop,
    )

    // 重启确认弹窗
    ExpressiveConfirmDialog(
        show = state.pendingReboot,
        title = stringResource(R.string.reboot),
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = callbacks.onConfirmReboot,
        onDismiss = callbacks.onDismissReboot,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScopeAppRowMaterial(
    item: ScopeAppItem,
    index: Int,
    count: Int,
    checked: Boolean,
    moduleEnabled: Boolean,
    systemTagLabel: String,
    denylistColor: Color,
    denylistBg: Color,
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
    val rowShape = segmentedRowShape(index = index, count = count)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .combinedClickable(
                enabled = true,
                onClick = { if (moduleEnabled) onToggle() },
                onLongClick = { showMenu = true },
            ),
        shape = rowShape,
        color = expressiveCardColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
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
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.isRecommended || item.isDenylist || item.isSystem) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        if (item.isRecommended) {
                            ExpressiveStatusBadge(
                                text = stringResource(R.string.requested_by_module),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        if (item.isDenylist) {
                            ExpressiveStatusBadge(
                                text = stringResource(R.string.deny_list_info),
                                containerColor = denylistBg,
                                contentColor = denylistColor,
                            )
                        }
                        if (item.isSystem) {
                            ExpressiveStatusBadge(
                                text = systemTagLabel,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    if (item.isFramework) {
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.reboot)) },
                            onClick = {
                                showMenu = false
                                onForceStopOrReboot()
                            },
                        )
                    } else {
                        if (hasLaunchIntent) {
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.app_launch)) },
                                onClick = {
                                    showMenu = false
                                    onLaunch()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.force_stop)) },
                            onClick = {
                                showMenu = false
                                onForceStopOrReboot()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.compile_speed)) },
                            onClick = {
                                showMenu = false
                                onCompileSpeed()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.modules_other_app)) },
                            onClick = {
                                showMenu = false
                                onOtherApp()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.module_app_info)) },
                            onClick = {
                                showMenu = false
                                onAppInfo()
                            },
                        )
                    }
                }
            }
            Checkbox(
                checked = checked,
                onCheckedChange = if (moduleEnabled) { _ -> onToggle() } else null,
                enabled = moduleEnabled,
            )
        }
    }
}
