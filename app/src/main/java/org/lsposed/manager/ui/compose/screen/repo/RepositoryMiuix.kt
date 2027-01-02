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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.EmptyStateView
import org.lsposed.manager.ui.compose.components.LSPosedSmallTopAppBar
import org.lsposed.manager.ui.compose.components.LSPosedTopAppBar
import org.lsposed.manager.ui.compose.components.MiuixSearchField
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.components.rememberMiuixRefreshTexts
import org.lsposed.manager.ui.compose.components.rememberSafeBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun RepositoryMiuix(
    state: RepositoryUiState,
    actions: RepositoryUiActions,
) {
    val themeState = LocalAppThemeState.current
    val semanticColors = LocalSemanticColors.current
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val pullToRefreshState = rememberPullToRefreshState()
    val localBackdrop = rememberSafeBackdrop(enabled = themeState.enableBlur)

    val topBarActions: @Composable RowScope.() -> Unit = {
        IconButton(onClick = actions.onToggleSearch) {
            Icon(
                imageVector = if (state.searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                contentDescription = stringResource(R.string.module_repo),
                tint = MiuixTheme.colorScheme.onSurface,
            )
        }

        Box {
            IconButton(onClick = { actions.onShowSortMenuChange(true) }) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = stringResource(R.string.menu_sort),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
            OverlayListPopup(
                show = state.showSortMenu,
                alignment = PopupPositionProvider.Align.End,
                onDismissRequest = { actions.onShowSortMenuChange(false) },
            ) {
                ListPopupColumn {
                    RepoPopupMenuItem(
                        title = stringResource(R.string.sort_by_name),
                        selected = state.sortOrder == SORT_BY_NAME,
                        onClick = { actions.onSelectSortOrder(SORT_BY_NAME) },
                    )
                    RepoPopupMenuItem(
                        title = stringResource(R.string.sort_by_update_time),
                        selected = state.sortOrder == SORT_BY_UPDATE_TIME,
                        onClick = { actions.onSelectSortOrder(SORT_BY_UPDATE_TIME) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    RepoPopupMenuItem(
                        title = stringResource(R.string.sort_upgradable_first),
                        selected = state.upgradableFirst,
                        onClick = actions.onToggleUpgradableFirst,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    state.channelValues.forEachIndexed { idx, value ->
                        val label = state.channelLabels.getOrElse(idx) { value }
                        RepoPopupMenuItem(
                            title = label,
                            selected = state.activeChannelValue == value,
                            onClick = { actions.onSelectActiveChannel(value) },
                        )
                    }
                }
            }
        }
    }

    val topBarBottomContent: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            AnimatedVisibility(visible = state.searchExpanded) {
                MiuixSearchField(
                    query = state.searchQuery,
                    onQueryChange = actions.onSearchQueryChange,
                    placeholder = stringResource(R.string.module_repo),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.FilterList,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(16.dp),
                )
                RepoChannel.entries.forEach { channel ->
                    val selected = channel in state.selectedChannels
                    val label = state.channelLabels.getOrElse(channel.index) { channel.name }
                    ChannelFilterChip(
                        label = label,
                        selected = selected,
                        onClick = { actions.onToggleChannelFilter(channel) },
                    )
                }
            }
        }
    }

    CompositionLocalProvider(LocalAppBackdrop provides localBackdrop) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(state.snackbarController.miuixHostState) },
            contentWindowInsets = if (state.standalone) {
                WindowInsets.systemBars.union(WindowInsets.displayCutout)
            } else {
                WindowInsets(0, 0, 0, 0)
            },
            topBar = {
                if (state.standalone) {
                    LSPosedSmallTopAppBar(
                        title = stringResource(R.string.module_repo),
                        subtitle = state.subtitle,
                        onBack = actions.onBack,
                        actions = topBarActions,
                        scrollBehavior = scrollBehavior,
                        progressiveBlur = true,
                        bottomContent = topBarBottomContent,
                    )
                } else {
                    LSPosedTopAppBar(
                        title = stringResource(R.string.module_repo),
                        subtitle = state.subtitle,
                        actions = topBarActions,
                        scrollBehavior = scrollBehavior,
                        progressiveBlur = true,
                        bottomContent = topBarBottomContent,
                    )
                }
            },
        ) { innerPadding ->
            val bottomSpace = if (state.standalone) {
                innerPadding.calculateBottomPadding() + 16.dp
            } else {
                state.contentPadding.calculateBottomPadding() + 16.dp
            }
            val listTopPadding = innerPadding.calculateTopPadding() + 8.dp
            val backdropModifier = if (localBackdrop != null) {
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(localBackdrop)
            } else {
                Modifier.fillMaxSize()
            }

            PullToRefresh(
                isRefreshing = state.isRefreshing,
                onRefresh = actions.onRefresh,
                pullToRefreshState = pullToRefreshState,
                contentPadding = PaddingValues(top = innerPadding.calculateTopPadding()),
                topAppBarScrollBehavior = scrollBehavior,
                refreshTexts = rememberMiuixRefreshTexts(),
                modifier = backdropModifier,
            ) {
                val showInitialLoading = state.allItems.isEmpty() && (!state.repoLoaded || state.isRefreshing)
                when {
                    showInitialLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = innerPadding.calculateTopPadding(), bottom = bottomSpace),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                InfiniteProgressIndicator()
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.loading),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }

                    state.filteredItems.isEmpty() -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                top = listTopPadding,
                                bottom = bottomSpace,
                                start = 12.dp,
                                end = 12.dp,
                            ),
                        ) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Rounded.CloudDownload,
                                    title = stringResource(R.string.list_empty),
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                top = listTopPadding,
                                bottom = bottomSpace,
                                start = 12.dp,
                                end = 12.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = state.filteredItems,
                                key = { it.packageName },
                            ) { item ->
                                RepoModuleCard(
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
    }
}

@Composable
private fun RepoModuleCard(
    item: RepoModuleUiItem,
    channelLabels: List<String>,
    noticeBg: Color,
    noticeContent: Color,
    successBg: Color,
    successContent: Color,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
        showIndication = true,
        onClick = onClick,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = item.displayName,
                    style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onSurface,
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
                        RepoChannel.Stable -> MiuixTheme.colorScheme.surfaceContainerHigh to MiuixTheme.colorScheme.onSurfaceVariantSummary
                        RepoChannel.Beta -> MiuixTheme.colorScheme.secondaryContainer to MiuixTheme.colorScheme.onSecondaryContainer
                        RepoChannel.Snapshot -> MiuixTheme.colorScheme.tertiaryContainer to MiuixTheme.colorScheme.onTertiaryContainer
                    }
                    StatusBadge(
                        text = chLabel,
                        containerColor = chBg,
                        contentColor = chFg,
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.packageName,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (item.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.summary,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (item.upgradableVersion != null || item.isInstalled || !item.latestVersionName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.upgradableVersion != null) {
                        StatusBadge(
                            text = stringResource(R.string.update_available, item.upgradableVersion),
                            containerColor = noticeBg,
                            contentColor = noticeContent,
                        )
                    } else if (item.isInstalled) {
                        StatusBadge(
                            text = stringResource(R.string.installed),
                            containerColor = successBg,
                            contentColor = successContent,
                        )
                    }
                    if (!item.latestVersionName.isNullOrBlank()) {
                        StatusBadge(
                            text = item.latestVersionName,
                            containerColor = MiuixTheme.colorScheme.primaryContainer,
                            contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            if (item.updatedText.isNotEmpty() || item.starCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.starCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = item.starCount.toString(),
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    if (item.updatedText.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = item.updatedText,
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = if (selected) {
        MiuixTheme.colorScheme.primaryContainer
    } else {
        MiuixTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = if (selected) {
        MiuixTheme.colorScheme.onPrimaryContainer
    } else {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = fgColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun RepoPopupMenuItem(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.body1.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (selected) {
                MiuixTheme.colorScheme.primary
            } else {
                MiuixTheme.colorScheme.onSurface
            },
            maxLines = 1,
        )
        if (selected) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
