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

package org.lsposed.manager.ui.compose.screen.logs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.ExpressiveConfirmDialog
import org.lsposed.manager.ui.compose.components.ExpressiveEmptyState
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.ExpressiveSearchField
import org.lsposed.manager.ui.compose.components.ExpressiveSmallTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveStatusBadge
import org.lsposed.manager.ui.compose.components.ExpressiveTabRow
import org.lsposed.manager.ui.compose.components.TonalCard
import org.lsposed.manager.ui.compose.components.expressiveSurfaceColor
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors

@Composable
internal fun LogsMaterial(
    state: LogsUiState,
    actions: LogsUiActions,
) {
    val semanticColors = LocalSemanticColors.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    val pullToRefreshState = rememberPullToRefreshState()

    val baseSurface = expressiveSurfaceColor()
    val scrolledSurface = MaterialTheme.colorScheme.surfaceContainerHigh
    val headerBg = lerp(
        baseSurface,
        scrolledSurface,
        scrollBehavior.state.overlappedFraction.coerceIn(0f, 1f),
    )

    ExpressiveScaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = baseSurface,
        snackbarHost = { SnackbarHost(state.snackbarController.materialHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg),
            ) {
                ExpressiveSmallTopAppBar(
                    title = stringResource(R.string.Logs),
                    subtitle = state.subtitle,
                    onBack = actions.onBack,
                    scrollBehavior = scrollBehavior,
                    containerColor = baseSurface,
                    scrolledContainerColor = scrolledSurface,
                    actions = {
                        IconButton(onClick = actions.onToggleSearch) {
                            Icon(
                                imageVector = if (state.searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.Logs),
                            )
                        }
                        IconButton(onClick = actions.onExportLogs) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = stringResource(R.string.menuSaveToSd),
                            )
                        }
                        Box {
                            IconButton(onClick = { actions.onShowMenuChange(true) }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = null,
                                )
                            }
                            DropdownMenu(
                                expanded = state.showMenu,
                                onDismissRequest = { actions.onShowMenuChange(false) },
                            ) {
                                LogDropdownItemMaterial(
                                    title = stringResource(R.string.logs_parsed_view),
                                    icon = null,
                                    checked = state.parsedView,
                                    onClick = {
                                        actions.onToggleParsedView()
                                        actions.onShowMenuChange(false)
                                    },
                                )
                                LogDropdownItemMaterial(
                                    title = stringResource(R.string.logs_word_wrap),
                                    icon = null,
                                    checked = state.wordWrap,
                                    onClick = {
                                        actions.onToggleWordWrap()
                                        actions.onShowMenuChange(false)
                                    },
                                )
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                LogDropdownItemMaterial(
                                    title = stringResource(R.string.menuReload),
                                    icon = Icons.Rounded.Refresh,
                                    checked = false,
                                    onClick = {
                                        actions.onShowMenuChange(false)
                                        actions.onReload()
                                    },
                                )
                                LogDropdownItemMaterial(
                                    title = stringResource(R.string.scroll_top),
                                    icon = Icons.Rounded.VerticalAlignTop,
                                    checked = false,
                                    onClick = {
                                        actions.onShowMenuChange(false)
                                        actions.onScrollTop()
                                    },
                                )
                                LogDropdownItemMaterial(
                                    title = stringResource(R.string.scroll_bottom),
                                    icon = Icons.Rounded.VerticalAlignBottom,
                                    checked = false,
                                    onClick = {
                                        actions.onShowMenuChange(false)
                                        actions.onScrollBottom()
                                    },
                                )
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                LogDropdownItemMaterial(
                                    title = stringResource(R.string.menuClearLog),
                                    icon = Icons.Rounded.Delete,
                                    checked = false,
                                    isDestructive = true,
                                    onClick = {
                                        actions.onShowMenuChange(false)
                                        actions.onShowClearConfirmChange(true)
                                    },
                                )
                            }
                        }
                    },
                )

                ExpressiveTabRow(
                    selectedTabIndex = state.selectedTab,
                    tabs = state.tabs,
                    onSelect = actions.onSelectTab,
                    containerColor = Color.Transparent,
                )

                AnimatedVisibility(visible = state.searchExpanded) {
                    ExpressiveSearchField(
                        query = state.searchQuery,
                        onQueryChange = actions.onSearchQueryChange,
                        placeholder = stringResource(R.string.Logs),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LogLevelFilter.entries.forEach { filter ->
                        val label = if (filter == LogLevelFilter.All) {
                            stringResource(R.string.logs_level_all)
                        } else {
                            filter.code.orEmpty()
                        }
                        FilterChip(
                            selected = state.levelFilter == filter,
                            onClick = { actions.onSelectLevelFilter(filter) },
                            label = {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                )
                            },
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    FilterChip(
                        selected = state.parsedView,
                        onClick = actions.onToggleParsedView,
                        label = {
                            Text(
                                text = if (state.parsedView) {
                                    stringResource(R.string.logs_parsed_view)
                                } else {
                                    stringResource(R.string.logs_raw_view)
                                },
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
        },
        floatingActionButton = {
            if (state.totalItemCount > 0) {
                FloatingActionButton(onClick = actions.onFabScrollToggle) {
                    Icon(
                        imageVector = if (state.isNearBottom) {
                            Icons.Rounded.KeyboardArrowUp
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = stringResource(
                            if (state.isNearBottom) R.string.scroll_top else R.string.scroll_bottom,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = actions.onReload,
            state = pullToRefreshState,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            if (!state.hasLoadedOnce) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding()),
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
            } else {
                // 日志内容强制 LTR，避免 RTL 语言下时间戳和日志格式倒序。
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    LazyColumn(
                        state = state.listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        contentPadding = PaddingValues(
                            top = 10.dp,
                            bottom = innerPadding.calculateBottomPadding() + 92.dp,
                            start = 16.dp,
                            end = 16.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (state.parsedView) 10.dp else 2.dp),
                    ) {
                        if (state.verbose && !state.loadedLogs.verboseEnabled) {
                            item(key = "verbose_notice") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = semanticColors.noticeCardBg,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Warning,
                                            contentDescription = null,
                                            tint = semanticColors.noticeCardContent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.disabled_verbose_log),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = semanticColors.noticeCardContent,
                                        )
                                    }
                                }
                            }
                        }

                        if (state.loadedLogs.truncated) {
                            item(key = "truncated_notice") {
                                Text(
                                    text = "… showing latest $MAX_LOG_LINES lines",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                )
                            }
                        }

                        if (state.totalItemCount == 0) {
                            item(key = "empty") {
                                ExpressiveEmptyState(
                                    icon = Icons.Rounded.Article,
                                    title = stringResource(R.string.list_empty),
                                    subtitle = stringResource(R.string.logs_copy_hint),
                                )
                            }
                        } else if (state.parsedView) {
                            item(key = "copy_hint") {
                                Text(
                                    text = stringResource(R.string.logs_copy_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                )
                            }
                            itemsIndexed(
                                items = state.filteredEntries,
                                key = { _, entry -> entry.id },
                            ) { _, entry ->
                                if (entry.isParsedHeader) {
                                    val isExpanded = state.expandedEntries[entry.id] == true
                                    ParsedLogCardMaterial(
                                        entry = entry,
                                        expanded = isExpanded,
                                        wordWrap = state.wordWrap,
                                        onToggleExpand = { actions.onToggleEntryExpand(entry.id) },
                                        onHoldCopy = { actions.onCopyEntry(entry.rawText) },
                                    )
                                } else {
                                    RawLogLineItemMaterial(
                                        itemKey = "entry_${entry.id}",
                                        text = entry.rawText,
                                        wordWrap = state.wordWrap,
                                        onHoldCopy = { actions.onCopyEntry(entry.rawText) },
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = state.filteredRawLines,
                                key = { idx, _ -> "raw_$idx" },
                            ) { idx, line ->
                                RawLogLineItemMaterial(
                                    itemKey = "raw_$idx",
                                    text = line,
                                    wordWrap = state.wordWrap,
                                    onHoldCopy = { actions.onCopyEntry(line) },
                                )
                            }
                        }
                    }
                }
            }
        }

        ExpressiveConfirmDialog(
            show = state.showClearConfirm,
            title = stringResource(R.string.menuClearLog),
            confirmText = stringResource(R.string.menuClearLog),
            dismissText = stringResource(android.R.string.cancel),
            isDestructive = true,
            onDismiss = { actions.onShowClearConfirmChange(false) },
            onConfirm = actions.onClearLogsConfirmed,
        )
    }
}

@Composable
private fun ParsedLogCardMaterial(
    entry: LogEntry,
    expanded: Boolean,
    wordWrap: Boolean,
    onToggleExpand: () -> Unit,
    onHoldCopy: () -> Unit,
) {
    val semanticColors = LocalSemanticColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val holdProgress = remember(entry.id) { Animatable(0f) }
    var holdAnimJob by remember(entry.id) { mutableStateOf<Job?>(null) }

    val (badgeBg, badgeFg) = when (entry.level) {
        "E", "F" -> semanticColors.errorCardBg to semanticColors.errorCardContent
        "W" -> semanticColors.noticeCardBg to semanticColors.noticeCardContent
        "I" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }

    TonalCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(entry.id) {
                detectLongHoldCopy(
                    onHoldStart = {
                        holdAnimJob?.cancel()
                        holdAnimJob = scope.launch {
                            holdProgress.snapTo(0f)
                            holdProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = COPY_HOLD_MS.toInt(),
                                    easing = LinearEasing,
                                ),
                            )
                        }
                    },
                    onHoldCancel = {
                        holdAnimJob?.cancel()
                        scope.launch { holdProgress.snapTo(0f) }
                    },
                    onHoldComplete = {
                        holdAnimJob?.cancel()
                        scope.launch { holdProgress.snapTo(0f) }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onHoldCopy()
                    },
                    onShortTap = onToggleExpand,
                )
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.09f * holdProgress.value),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!entry.level.isNullOrEmpty()) {
                        ExpressiveStatusBadge(
                            text = entry.level,
                            containerColor = badgeBg,
                            contentColor = badgeFg,
                        )
                    }
                    Text(
                        text = "${entry.tag} (${entry.uid}:${entry.pid})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = entry.time,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                if (entry.message.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val textModifier = if (wordWrap) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    }
                    Text(
                        text = entry.message,
                        modifier = textModifier,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 17.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        softWrap = wordWrap,
                        maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_MAX_LINES,
                        overflow = if (expanded) TextOverflow.Clip else TextOverflow.Ellipsis,
                    )
                }
            }

            if (holdProgress.value > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(holdProgress.value)
                        .height(3.dp)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun RawLogLineItemMaterial(
    itemKey: String,
    text: String,
    wordWrap: Boolean,
    onHoldCopy: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val holdProgress = remember(itemKey) { Animatable(0f) }
    var holdAnimJob by remember(itemKey) { mutableStateOf<Job?>(null) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f * holdProgress.value),
            )
            .pointerInput(itemKey, text) {
                detectLongHoldCopy(
                    onHoldStart = {
                        holdAnimJob?.cancel()
                        holdAnimJob = scope.launch {
                            holdProgress.snapTo(0f)
                            holdProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = COPY_HOLD_MS.toInt(),
                                    easing = LinearEasing,
                                ),
                            )
                        }
                    },
                    onHoldCancel = {
                        holdAnimJob?.cancel()
                        scope.launch { holdProgress.snapTo(0f) }
                    },
                    onHoldComplete = {
                        holdAnimJob?.cancel()
                        scope.launch { holdProgress.snapTo(0f) }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onHoldCopy()
                    },
                    onShortTap = {},
                )
            }
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        val textModifier = if (wordWrap) {
            Modifier.fillMaxWidth()
        } else {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        }
        Text(
            text = text,
            modifier = textModifier,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                lineHeight = 15.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            softWrap = wordWrap,
        )
        if (holdProgress.value > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(holdProgress.value)
                    .height(2.dp)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun LogDropdownItemMaterial(
    title: String,
    icon: ImageVector?,
    checked: Boolean,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val contentColor = when {
        isDestructive -> MaterialTheme.colorScheme.error
        checked -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    DropdownMenuItem(
        text = {
            Text(
                text = title,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                color = contentColor,
            )
        },
        onClick = onClick,
        leadingIcon = icon?.let {
            {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        trailingIcon = if (checked) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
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
