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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.lsposed.manager.R
import org.lsposed.manager.adapters.AppHelper
import org.lsposed.manager.ui.compose.components.AppIconImage
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.components.EmptyStateView
import org.lsposed.manager.ui.compose.components.LSPosedConfirmDialog
import org.lsposed.manager.ui.compose.components.LSPosedSmallTopAppBar
import org.lsposed.manager.ui.compose.components.MiuixSearchField
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.components.rememberMiuixRefreshTexts
import org.lsposed.manager.ui.compose.components.rememberSafeBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
private fun ScopeMenuDividerMiuix() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .height(1.5.dp)
            .background(MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.18f)),
    )
}

/**
 * Miuix 皮肤下的模块详情与作用域管理页视图（对齐官方 `ModuleDetailScreenMiuix`：
 * 顶栏 Play/Sort/More、`1.5.dp` 分隔线、`24.dp` 悬浮风主开关卡、`48.dp` 图标应用卡片）。
 */
@Composable
internal fun ModuleDetailMiuix(
    state: ModuleDetailUiState,
    snackbarController: AppSnackbarController,
    callbacks: ModuleDetailCallbacks,
) {
    val themeState = LocalAppThemeState.current
    val semantic = LocalSemanticColors.current
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val backdrop = rememberSafeBackdrop(enabled = themeState.enableBlur)

    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val mod = state.currentModule
    val scopeState = state.scopeState
    val texts = state.texts

    CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarController.miuixHostState) },
            topBar = {
                LSPosedSmallTopAppBar(
                    title = texts.topTitle,
                    subtitle = texts.topSubtitle,
                    onBack = callbacks.onBack,
                    scrollBehavior = scrollBehavior,
                    progressiveBlur = backdrop != null,
                    actions = {
                        if (mod != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                IconButton(onClick = callbacks.onToggleSearch) {
                                    Icon(
                                        imageVector = if (state.searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onSurface,
                                    )
                                }

                                if (state.moduleSettingsIntent != null) {
                                    IconButton(onClick = callbacks.onLaunchModuleSettings) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = stringResource(R.string.app_launch),
                                            tint = MiuixTheme.colorScheme.onSurface,
                                        )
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
                                            val currentField = (state.sortMode / 2).coerceIn(0, 3)
                                            val isReversed = state.sortMode % 2 != 0
                                            texts.sortFieldLabels.forEachIndexed { index, label ->
                                                DropdownImpl(
                                                    text = label,
                                                    optionSize = texts.sortFieldLabels.size + 1,
                                                    isSelected = currentField == index,
                                                    index = index,
                                                    onSelectedIndexChange = {
                                                        val next = index * 2 + if (isReversed) 1 else 0
                                                        callbacks.onSortModeChange(next)
                                                        showSortMenu = false
                                                    },
                                                )
                                            }
                                            ScopeMenuDividerMiuix()
                                            DropdownImpl(
                                                text = stringResource(R.string.sort_reverse),
                                                optionSize = texts.sortFieldLabels.size + 1,
                                                isSelected = isReversed,
                                                index = texts.sortFieldLabels.size,
                                                onSelectedIndexChange = {
                                                    val next = if (state.sortMode % 2 == 0) state.sortMode + 1 else state.sortMode - 1
                                                    callbacks.onSortModeChange(next)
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
                                        val selectionActions = buildList<Pair<String, () -> Unit>> {
                                            if (scopeState.recommendedSet.isNotEmpty()) {
                                                add(stringResource(R.string.use_recommended) to callbacks.onRequestApplyRecommended)
                                            }
                                            add(texts.clearScopeLabel to callbacks.onRequestClearScope)
                                            add(texts.selectAllLabel to callbacks.onSelectAllVisible)
                                            add(texts.invertSelectionLabel to callbacks.onInvertVisible)
                                        }
                                        val filterItems = listOf(
                                            Triple(stringResource(R.string.menu_show_system_apps), !state.hideSystemApps, callbacks.onToggleHideSystem),
                                            Triple(stringResource(R.string.menu_show_games), !state.hideGames, callbacks.onToggleHideGames),
                                            Triple(stringResource(R.string.menu_show_modules), !state.hideModules, callbacks.onToggleHideModules),
                                            Triple(stringResource(R.string.menu_show_denylist), !state.hideDenylist, callbacks.onToggleHideDenylist),
                                            Triple(texts.selectedOnlyLabel, state.selectedOnly, callbacks.onToggleSelectedOnly),
                                        )
                                        val backupActions = listOf(
                                            stringResource(R.string.menu_backup) to callbacks.onBackup,
                                            stringResource(R.string.menu_restore) to callbacks.onRestore,
                                        )
                                        val trailingActions = buildList<Pair<String, () -> Unit>> {
                                            if (!mod.legacy) {
                                                add(stringResource(R.string.reset_scope_request_setting) to callbacks.onResetScopeRequest)
                                            }
                                            add(stringResource(R.string.module_app_info) to callbacks.onOpenModuleAppInfo)
                                        }
                                        val totalOptions = selectionActions.size + filterItems.size + backupActions.size + trailingActions.size
                                        var idx = 0

                                        ListPopupColumn {
                                            selectionActions.forEach { (label, action) ->
                                                DropdownImpl(
                                                    text = label,
                                                    optionSize = totalOptions,
                                                    isSelected = false,
                                                    index = idx++,
                                                    onSelectedIndexChange = {
                                                        showMoreMenu = false
                                                        action()
                                                    },
                                                )
                                            }
                                            ScopeMenuDividerMiuix()
                                            filterItems.forEach { (label, checked, toggle) ->
                                                DropdownImpl(
                                                    text = label,
                                                    optionSize = totalOptions,
                                                    isSelected = checked,
                                                    index = idx++,
                                                    onSelectedIndexChange = { toggle() },
                                                )
                                            }
                                            ScopeMenuDividerMiuix()
                                            backupActions.forEach { (label, action) ->
                                                DropdownImpl(
                                                    text = label,
                                                    optionSize = totalOptions,
                                                    isSelected = false,
                                                    index = idx++,
                                                    onSelectedIndexChange = {
                                                        showMoreMenu = false
                                                        action()
                                                    },
                                                )
                                            }
                                            ScopeMenuDividerMiuix()
                                            trailingActions.forEach { (label, action) ->
                                                DropdownImpl(
                                                    text = label,
                                                    optionSize = totalOptions,
                                                    isSelected = false,
                                                    index = idx++,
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
                        }
                    },
                    bottomContent = {
                        val showTabs = state.availableUsers.size > 1
                        if (state.searchExpanded || showTabs) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (state.searchExpanded) {
                                    MiuixSearchField(
                                        query = state.searchQuery,
                                        onQueryChange = callbacks.onSearchQueryChange,
                                        placeholder = texts.topTitle,
                                    )
                                }
                                if (showTabs) {
                                    val selectedIdx = state.availableUsers.indexOfFirst { it.id == state.activeUserId }.coerceAtLeast(0)
                                    TabRow(
                                        tabs = state.availableUsers.map { it.name ?: "User ${it.id}" },
                                        selectedTabIndex = selectedIdx,
                                        onTabSelected = { index ->
                                            state.availableUsers.getOrNull(index)?.let(callbacks.onSelectUser)
                                        },
                                    )
                                }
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

            if (state.awaitingModule || mod == null) {
                Box(
                    modifier = contentModifier.padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    InfiniteProgressIndicator()
                }
            } else {
                PullToRefresh(
                    isRefreshing = scopeState.isRefreshing || !scopeState.isLoaded,
                    onRefresh = callbacks.onRefresh,
                    contentPadding = PaddingValues(top = innerPadding.calculateTopPadding()),
                    topAppBarScrollBehavior = scrollBehavior,
                    refreshTexts = rememberMiuixRefreshTexts(),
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
                            top = innerPadding.calculateTopPadding() + 6.dp,
                            bottom = innerPadding.calculateBottomPadding() + 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // 独立悬浮风格主开关卡（圆角 24.dp）
                        item(key = "module_switch") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(MiuixTheme.colorScheme.surfaceContainer)
                                    .clickable { callbacks.onToggleModuleEnabled(!scopeState.moduleEnabled) }
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(R.string.enable_module),
                                        style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                                        color = MiuixTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Switch(
                                        checked = scopeState.moduleEnabled,
                                        onCheckedChange = callbacks.onToggleModuleEnabled,
                                    )
                                }
                            }
                        }

                        // 模块基础信息卡
                        item(key = "module_header") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AppIconImage(
                                            packageInfo = mod.pkg,
                                            packageName = mod.packageName,
                                            modifier = Modifier.size(48.dp),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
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
                                        StatusBadge(
                                            text = "${stringResource(R.string.requested_by_module)}: ${scopeState.recommendedSet.size}",
                                            containerColor = MiuixTheme.colorScheme.primaryContainer,
                                            contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                            }
                        }

                        if (scopeState.isLoaded && state.groupedApps.isEmpty()) {
                            item(key = "empty") {
                                EmptyStateView(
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
                                    SmallTitle(
                                        text = title,
                                        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                items(
                                    items = sectionItems,
                                    key = { "${it.packageName}!${it.application.userId}" },
                                ) { item ->
                                    ScopeAppRowCardMiuix(
                                        item = item,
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
    }

    // 返回时作用域为空弹窗（完全保留 ScopeAdapter.onBackPressed 语义）
    val hasRecommended = scopeState.recommendedSet.isNotEmpty()
    OverlayDialog(
        show = state.showEmptyScopeBackDialog && mod != null,
        summary = stringResource(
            if (hasRecommended) R.string.no_scope_selected_has_recommended else R.string.no_scope_selected,
        ),
        onDismissRequest = callbacks.onDismissEmptyScopeDialog,
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(
                text = stringResource(if (hasRecommended) android.R.string.cancel else android.R.string.ok),
                onClick = callbacks.onEmptyScopeDisableAndLeave,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColors(),
            )
            TextButton(
                text = stringResource(if (hasRecommended) android.R.string.ok else android.R.string.cancel),
                onClick = callbacks.onEmptyScopeStayOrApplyRecommended,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }

    // 推荐作用域确认弹窗
    LSPosedConfirmDialog(
        show = state.showRecommendedConfirmDialog,
        title = stringResource(R.string.use_recommended),
        summary = stringResource(R.string.use_recommended_message),
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        onConfirm = callbacks.onConfirmApplyRecommended,
        onDismiss = callbacks.onDismissRecommendedDialog,
    )

    // 清空作用域确认弹窗
    LSPosedConfirmDialog(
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
    LSPosedConfirmDialog(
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
    LSPosedConfirmDialog(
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
private fun ScopeAppRowCardMiuix(
    item: ScopeAppItem,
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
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
                    .size(48.dp)
                    .alpha(rowAlpha),
            )
            Spacer(modifier = Modifier.width(10.dp))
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
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
            Spacer(modifier = Modifier.width(12.dp))
        }
    }
}
