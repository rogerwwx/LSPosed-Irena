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

package org.lsposed.manager.ui.compose.screen.repo

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.CombinedScaffoldPaddingValues
import org.lsposed.manager.ui.compose.components.ExpressiveEmptyState
import org.lsposed.manager.ui.compose.components.ExpressiveLargeTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.ExpressiveSearchBar
import org.lsposed.manager.ui.compose.components.ExpressiveSmallTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveStatusBadge
import org.lsposed.manager.ui.compose.components.TonalCard
import org.lsposed.manager.ui.compose.components.TopOnlyPaddingValues
import org.lsposed.manager.ui.compose.components.expressiveSurfaceColor
import org.lsposed.manager.ui.compose.components.scrolledTopBarBackground
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors

@Composable
internal fun RepositoryMaterial(
    state: RepositoryUiState,
    actions: RepositoryUiActions,
) {
    val semanticColors = LocalSemanticColors.current
    val listState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    val topAppBarState = rememberTopAppBarState()
    val scrollBehavior = if (state.standalone) {
        TopAppBarDefaults.pinnedScrollBehavior(topAppBarState)
    } else {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(topAppBarState)
    }

    val baseSurface = expressiveSurfaceColor()
    val scrolledSurface = MaterialTheme.colorScheme.surfaceContainerHigh

    val topBarActions: @Composable RowScope.() -> Unit = {
        IconButton(onClick = actions.onToggleSearch) {
            Icon(
                imageVector = if (state.searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                contentDescription = stringResource(R.string.module_repo),
            )
        }

        Box {
            IconButton(onClick = { actions.onShowSortMenuChange(true) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = stringResource(R.string.menu_sort),
                )
            }
            DropdownMenu(
                expanded = state.showSortMenu,
                onDismissRequest = { actions.onShowSortMenuChange(false) },
            ) {
                RepoSortDropdownItem(
                    title = stringResource(R.string.sort_by_name),
                    selected = state.sortOrder == SORT_BY_NAME,
                    onClick = { actions.onSelectSortOrder(SORT_BY_NAME) },
                )
                RepoSortDropdownItem(
                    title = stringResource(R.string.sort_by_update_time),
                    selected = state.sortOrder == SORT_BY_UPDATE_TIME,
                    onClick = { actions.onSelectSortOrder(SORT_BY_UPDATE_TIME) },
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                RepoSortDropdownItem(
                    title = stringResource(R.string.sort_upgradable_first),
                    selected = state.upgradableFirst,
                    onClick = actions.onToggleUpgradableFirst,
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                state.channelValues.forEachIndexed { idx, value ->
                    val label = state.channelLabels.getOrElse(idx) { value }
                    RepoSortDropdownItem(
                        title = label,
                        selected = state.activeChannelValue == value,
                        onClick = { actions.onSelectActiveChannel(value) },
                    )
                }
            }
        }
    }

    val scaffoldContent: @Composable (PaddingValues) -> Unit = { innerPadding ->
        val bottomPaddingSource = if (state.standalone) innerPadding else state.contentPadding
        val loadingBottomPadding = CombinedScaffoldPaddingValues(
            scaffoldPadding = PaddingValues(0.dp),
            bottomPadding = bottomPaddingSource,
            extraBottom = 16.dp,
        )
        val listContentPadding = CombinedScaffoldPaddingValues(
            scaffoldPadding = PaddingValues(0.dp),
            extraTop = 8.dp,
            bottomPadding = bottomPaddingSource,
            extraBottom = 16.dp,
            horizontal = 16.dp,
        )

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = actions.onRefresh,
            state = pullToRefreshState,
            modifier = Modifier
                .fillMaxSize()
                .padding(TopOnlyPaddingValues(innerPadding)),
        ) {
            val showInitialLoading = state.allItems.isEmpty() && (!state.repoLoaded || state.isRefreshing)
            when {
                showInitialLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(loadingBottomPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                state.filteredItems.isEmpty() -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = listContentPadding,
                    ) {
                        item(contentType = "empty") {
                            ExpressiveEmptyState(
                                icon = Icons.Rounded.CloudDownload,
                                title = stringResource(R.string.list_empty),
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = listContentPadding,
                        verticalArrangement = Arrangement.spacedBy(13.dp),
                    ) {
                        items(
                            items = state.filteredItems,
                            key = { it.packageName },
                            contentType = { "repo_module" },
                        ) { item ->
                            RepoModuleCardMaterial(
                                item = item,
                                channelLabels = state.channelLabels,
                                noticeBg = semanticColors.noticeCardBg,
                                noticeContent = semanticColors.noticeCardContent,
                                successBg = semanticColors.successCardBg,
                                successContent = semanticColors.successCardContent,
                                onClick = { actions.onOpenModule(item.packageName) },
                            )
                        }
                    }
                }
            }
        }
    }

    val topBarContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .scrolledTopBarBackground(
                    scrollBehavior = scrollBehavior,
                    containerColor = baseSurface,
                    scrolledContainerColor = scrolledSurface,
                ),
        ) {
            if (state.standalone) {
                ExpressiveSmallTopAppBar(
                    title = stringResource(R.string.module_repo),
                    subtitle = state.subtitle,
                    onBack = actions.onBack,
                    actions = topBarActions,
                    scrollBehavior = scrollBehavior,
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                )
            } else {
                ExpressiveLargeTopAppBar(
                    title = stringResource(R.string.module_repo),
                    subtitle = state.subtitle,
                    actions = topBarActions,
                    scrollBehavior = scrollBehavior,
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                )
            }

            ExpressiveSearchBar(
                visible = state.searchExpanded,
                query = state.searchQuery,
                onQueryChange = actions.onSearchQueryChange,
                onClose = {
                    if (state.searchExpanded) {
                        actions.onToggleSearch()
                    }
                },
                placeholder = stringResource(R.string.module_repo),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.FilterList,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                RepoChannel.entries.forEach { channel ->
                    val selected = channel in state.selectedChannels
                    val label = state.channelLabels.getOrElse(channel.index) { channel.name }
                    FilterChip(
                        selected = selected,
                        onClick = { actions.onToggleChannelFilter(channel) },
                        label = {
                            Text(
                                text = label,
                                maxLines = 1,
                            )
                        },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    if (state.standalone) {
        ExpressiveScaffold(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = baseSurface,
            snackbarHost = { SnackbarHost(state.snackbarController.materialHostState) },
            topBar = topBarContent,
            content = scaffoldContent,
        )
    } else {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = baseSurface,
            snackbarHost = { SnackbarHost(state.snackbarController.materialHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = topBarContent,
            content = scaffoldContent,
        )
    }
}

@Composable
private fun RepoModuleCardMaterial(
    item: RepoModuleUiItem,
    channelLabels: List<String>,
    noticeBg: Color,
    noticeContent: Color,
    successBg: Color,
    successContent: Color,
    onClick: () -> Unit,
) {
    TonalCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (item.channelBadge != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    val chLabel = channelLabels.getOrElse(item.channelBadge.index) {
                        item.channelBadge.name
                    }
                    val (chBg, chFg) = when (item.channelBadge) {
                        RepoChannel.Stable -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
                        RepoChannel.Beta -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                        RepoChannel.Snapshot -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                    }
                    ExpressiveStatusBadge(
                        text = chLabel,
                        containerColor = chBg,
                        contentColor = chFg,
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (item.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (item.upgradableVersion != null || item.isInstalled || !item.latestVersionName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.upgradableVersion != null) {
                        ExpressiveStatusBadge(
                            text = stringResource(R.string.update_available, item.upgradableVersion),
                            containerColor = noticeBg,
                            contentColor = noticeContent,
                        )
                    } else if (item.isInstalled) {
                        ExpressiveStatusBadge(
                            text = stringResource(R.string.installed),
                            containerColor = successBg,
                            contentColor = successContent,
                        )
                    }
                    if (!item.latestVersionName.isNullOrBlank()) {
                        ExpressiveStatusBadge(
                            text = item.latestVersionName,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            if (item.updatedText.isNotEmpty() || item.starCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.updatedText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (item.starCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = item.starCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoSortDropdownItem(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = title,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        },
        onClick = onClick,
        trailingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
    )
}
