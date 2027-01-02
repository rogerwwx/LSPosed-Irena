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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.AppIconImage
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.components.ExpressiveEmptyState
import org.lsposed.manager.ui.compose.components.ExpressiveLargeTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.ExpressiveSearchBar
import org.lsposed.manager.ui.compose.components.ExpressiveStatusBadge
import org.lsposed.manager.ui.compose.components.TonalCard
import org.lsposed.manager.ui.compose.components.TopOnlyPaddingValues
import org.lsposed.manager.ui.compose.components.expressiveCardColor
import org.lsposed.manager.ui.compose.components.expressiveSurfaceColor
import org.lsposed.manager.ui.compose.components.rememberSegmentedShape
import org.lsposed.manager.ui.compose.components.scrolledTopBarBackground
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors

/**
 * Material 3 Expressive 皮肤下的内联钩子排除应用管理页视图（与 `ModuleDetailMaterial` 高度统一：
 * `ExpressiveLargeTopAppBar` + `ExpressiveSearchBar` + `16.dp`/`5.dp`/`2.dp` 分段圆角列表）。
 */
@Composable
internal fun InlineHookAppsMaterial(
    state: InlineHookUiState,
    snackbarController: AppSnackbarController,
    callbacks: InlineHookCallbacks,
) {
    val semantic = LocalSemanticColors.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()

    var showFilterMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    val texts = state.texts
    val baseSurface = expressiveSurfaceColor()
    val scrolledSurface = MaterialTheme.colorScheme.surfaceContainerHigh

    ExpressiveScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = baseSurface,
        snackbarHost = { SnackbarHost(snackbarController.materialHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .scrolledTopBarBackground(scrollBehavior, baseSurface, scrolledSurface),
            ) {
                ExpressiveLargeTopAppBar(
                    title = stringResource(R.string.inline_hooks_title),
                    subtitle = stringResource(R.string.inline_hooks_selected_count, state.selected.size),
                    onBack = callbacks.onBack,
                    scrollBehavior = scrollBehavior,
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                    actions = {
                        IconButton(onClick = callbacks.onToggleSearch) {
                            Icon(
                                imageVector = if (state.searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = null,
                            )
                        }

                        Box {
                            IconButton(onClick = { showFilterMenu = true }) {
                                Icon(
                                    imageVector = Icons.Filled.FilterList,
                                    contentDescription = null,
                                )
                            }
                            DropdownMenu(
                                expanded = showFilterMenu,
                                onDismissRequest = { showFilterMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.inline_hooks_selected_only)) },
                                    trailingIcon = if (state.selectedOnly) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = callbacks.onToggleSelectedOnly,
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.menu_show_system_apps)) },
                                    trailingIcon = if (state.showSystem) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = callbacks.onToggleShowSystem,
                                )
                            }
                        }

                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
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
                                                    imageVector = Icons.Filled.Check,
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
                                                imageVector = Icons.Filled.Check,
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
                    },
                )

                ExpressiveSearchBar(
                    visible = state.searchExpanded,
                    query = state.query,
                    onQueryChange = callbacks.onQueryChange,
                    onClose = callbacks.onToggleSearch,
                    placeholder = stringResource(R.string.inline_hooks_title),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp),
                )
            }
        },
    ) { innerPadding ->
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        PullToRefreshBox(
            isRefreshing = state.loading,
            onRefresh = callbacks.onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(TopOnlyPaddingValues(innerPadding)),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = navBarBottom + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // 顶部常驻风险警示卡
                item(key = "notice", contentType = "notice") {
                    TonalCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        shape = RoundedCornerShape(16.dp),
                        containerColor = semantic.noticeCardBg,
                        contentColor = semantic.noticeCardContent,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = semantic.noticeCardContent,
                                modifier = Modifier
                                    .size(20.dp)
                                    .padding(top = 2.dp),
                            )
                            Text(
                                text = stringResource(R.string.inline_hooks_warning),
                                style = MaterialTheme.typography.bodyMedium,
                                color = semantic.noticeCardContent,
                            )
                        }
                    }
                }

                // IPC 读取失败错误卡（严格区别于空集合）
                if (state.loadError) {
                    item(key = "error", contentType = "error") {
                        TonalCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            shape = RoundedCornerShape(16.dp),
                            containerColor = semantic.errorCardBg,
                            contentColor = semantic.errorCardContent,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Error,
                                        contentDescription = null,
                                        tint = semantic.errorCardContent,
                                    )
                                    Text(
                                        text = stringResource(R.string.inline_hooks_load_failed),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = semantic.errorCardContent,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Button(
                                    onClick = callbacks.onRefresh,
                                    enabled = !state.loading && state.pending.isEmpty(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = semantic.errorAccent,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(text = texts.retryLabel)
                                }
                            }
                        }
                    }
                }

                if (state.loaded && state.visibleApps.isEmpty()) {
                    item(key = "empty", contentType = "empty") {
                        ExpressiveEmptyState(
                            icon = Icons.Filled.Android,
                            title = stringResource(R.string.list_empty),
                        )
                    }
                } else if (state.loaded) {
                    itemsIndexed(
                        items = state.visibleApps,
                        key = { _, it -> it.info.packageName },
                        contentType = { _, _ -> "inline_app" },
                    ) { index, entry ->
                        val pkg = entry.info.packageName
                        val checked = pkg in state.selected
                        val isPending = pkg in state.pending
                        val rowEnabled = state.loaded && !state.loading && !isPending
                        InlineHookAppRowMaterial(
                            entry = entry,
                            index = index,
                            count = state.visibleApps.size,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineHookAppRowMaterial(
    entry: InlineHookAppEntry,
    index: Int,
    count: Int,
    checked: Boolean,
    enabled: Boolean,
    uninstalledBadgeLabel: String,
    systemBadgeLabel: String,
    errorBg: Color,
    errorContent: Color,
    onToggle: () -> Unit,
) {
    val alpha = if (enabled) 1f else 0.5f
    val rowShape = rememberSegmentedShape(index = index, count = count)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .clickable(enabled = enabled, onClick = onToggle),
        shape = rowShape,
        color = expressiveCardColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconImage(
                packageInfo = if (entry.isUninstalled) null else entry.info,
                packageName = entry.info.packageName,
                modifier = Modifier
                    .size(44.dp)
                    .alpha(alpha),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .alpha(alpha),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = entry.info.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.isUninstalled || entry.isSystem) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        if (entry.isUninstalled) {
                            ExpressiveStatusBadge(
                                text = uninstalledBadgeLabel,
                                containerColor = errorBg,
                                contentColor = errorContent,
                            )
                        }
                        if (entry.isSystem) {
                            ExpressiveStatusBadge(
                                text = systemBadgeLabel,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Checkbox(
                checked = checked,
                onCheckedChange = if (enabled) { _ -> onToggle() } else null,
                enabled = enabled,
            )
        }
    }
}
