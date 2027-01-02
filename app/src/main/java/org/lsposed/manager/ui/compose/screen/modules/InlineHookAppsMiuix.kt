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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.AppIconImage
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.components.EmptyStateView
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
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Miuix 皮肤下的内联钩子排除应用管理页视图。
 */
@Composable
internal fun InlineHookAppsMiuix(
    state: InlineHookUiState,
    snackbarController: AppSnackbarController,
    callbacks: InlineHookCallbacks,
) {
    val themeState = LocalAppThemeState.current
    val semantic = LocalSemanticColors.current
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val backdrop = rememberSafeBackdrop(enabled = themeState.enableBlur)

    var showFilterMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    val texts = state.texts

    CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarController.miuixHostState) },
            topBar = {
                LSPosedSmallTopAppBar(
                    title = stringResource(R.string.inline_hooks_title),
                    subtitle = stringResource(R.string.inline_hooks_selected_count, state.selected.size),
                    onBack = callbacks.onBack,
                    scrollBehavior = scrollBehavior,
                    progressiveBlur = backdrop != null,
                    actions = {
                        IconButton(onClick = callbacks.onToggleSearch) {
                            Icon(
                                imageVector = if (state.searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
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
                                        isSelected = state.selectedOnly,
                                        index = 0,
                                        onSelectedIndexChange = { callbacks.onToggleSelectedOnly() },
                                    )
                                    DropdownImpl(
                                        text = stringResource(R.string.menu_show_system_apps),
                                        optionSize = 2,
                                        isSelected = state.showSystem,
                                        index = 1,
                                        onSelectedIndexChange = { callbacks.onToggleShowSystem() },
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
                    },
                    bottomContent = {
                        if (state.searchExpanded) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 8.dp),
                            ) {
                                MiuixSearchField(
                                    query = state.query,
                                    onQueryChange = callbacks.onQueryChange,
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
                isRefreshing = state.loading,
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
                    if (state.loadError) {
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
                                        text = texts.retryLabel,
                                        onClick = callbacks.onRefresh,
                                        enabled = !state.loading && state.pending.isEmpty(),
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

                    if (state.loaded && state.visibleApps.isEmpty()) {
                        item(key = "empty") {
                            EmptyStateView(
                                icon = Icons.Rounded.Android,
                                title = stringResource(R.string.list_empty),
                            )
                        }
                    } else if (state.loaded) {
                        items(
                            items = state.visibleApps,
                            key = { it.info.packageName },
                        ) { entry ->
                            val pkg = entry.info.packageName
                            val checked = pkg in state.selected
                            val isPending = pkg in state.pending
                            val rowEnabled = state.loaded && !state.loading && !isPending
                            InlineHookAppRowCardMiuix(
                                entry = entry,
                                checked = checked,
                                enabled = rowEnabled,
                                uninstalledBadgeLabel = texts.uninstalledBadgeLabel,
                                systemBadgeLabel = texts.systemBadgeLabel,
                                errorBg = semantic.errorCardBg,
                                errorContent = semantic.errorCardContent,
                                onToggle = { callbacks.onToggleEntry(entry) },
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
private fun InlineHookAppRowCardMiuix(
    entry: InlineHookAppEntry,
    checked: Boolean,
    enabled: Boolean,
    uninstalledBadgeLabel: String,
    systemBadgeLabel: String,
    errorBg: Color,
    errorContent: Color,
    onToggle: () -> Unit,
) {
    val alpha = if (enabled) 1f else 0.5f

    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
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
