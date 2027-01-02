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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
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
import org.lsposed.manager.ui.compose.components.ExpressiveLargeTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.ExpressiveSearchBar
import org.lsposed.manager.ui.compose.components.ExpressiveTabRow
import org.lsposed.manager.ui.compose.components.TopOnlyPaddingValues
import org.lsposed.manager.ui.compose.components.expressiveSurfaceColor
import org.lsposed.manager.ui.compose.components.scrolledTopBarBackground
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors

private val MaterialLogInfoColor = Color(0xFF81C784)
private val MaterialLogWarnColor = Color(0xFFFFB74D)
private val MaterialLogDebugColor = Color(0xFF69C0FF)
private val MaterialLogErrorColor = Color(0xFFE57373)
private val MaterialLogRemoteColor = Color(0xFF7E57C2)

/**
 * Material 3 Expressive 皮肤日志页面：对齐官方 `LogsScreenMaterial` 高密度工具顶栏（无底部 FAB），
 * 直接平铺搜索、筛选、导出与分组溢出菜单，解析日志使用全宽分隔行。
 */
@Composable
internal fun LogsMaterial(
    state: LogsUiState,
    actions: LogsUiActions,
) {
    val semanticColors = LocalSemanticColors.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val pullToRefreshState = rememberPullToRefreshState()

    val baseSurface = expressiveSurfaceColor()
    val scrolledSurface = MaterialTheme.colorScheme.surfaceContainerHigh

    ExpressiveScaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = baseSurface,
        snackbarHost = { SnackbarHost(state.snackbarController.materialHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .scrolledTopBarBackground(scrollBehavior, baseSurface, scrolledSurface),
            ) {
                ExpressiveLargeTopAppBar(
                    title = stringResource(R.string.Logs),
                    subtitle = state.subtitle,
                    onBack = actions.onBack,
                    scrollBehavior = scrollBehavior,
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                    actions = {
                        IconButton(onClick = actions.onToggleSearch) {
                            Icon(
                                imageVector = if (state.searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = stringResource(R.string.Logs),
                            )
                        }
                        Box {
                            IconButton(onClick = { actions.onShowFilterMenuChange(true) }) {
                                Icon(
                                    imageVector = Icons.Filled.FilterList,
                                    contentDescription = stringResource(R.string.logs_level_all),
                                    tint = if (state.levelFilter != LogLevelFilter.All) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            DropdownMenu(
                                expanded = state.showFilterMenu,
                                onDismissRequest = { actions.onShowFilterMenuChange(false) },
                            ) {
                                LogLevelFilter.entries.forEach { filter ->
                                    val label = if (filter == LogLevelFilter.All) {
                                        stringResource(R.string.logs_level_all)
                                    } else {
                                        filter.code.orEmpty()
                                    }
                                    LogDropdownItemMaterial(
                                        title = label,
                                        icon = null,
                                        checked = state.levelFilter == filter,
                                        onClick = { actions.onSelectLevelFilter(filter) },
                                    )
                                }
                            }
                        }
                        IconButton(onClick = actions.onExportLogs) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = stringResource(R.string.menuSaveToSd),
                            )
                        }
                        Box {
                            IconButton(onClick = { actions.onShowMenuChange(true) }) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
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
                                    icon = Icons.Filled.Refresh,
                                    checked = false,
                                    onClick = {
                                        actions.onShowMenuChange(false)
                                        actions.onReload()
                                    },
                                )
                                LogDropdownItemMaterial(
                                    title = stringResource(R.string.scroll_top),
                                    icon = Icons.Filled.VerticalAlignTop,
                                    checked = false,
                                    onClick = {
                                        actions.onShowMenuChange(false)
                                        actions.onScrollTop()
                                    },
                                )
                                LogDropdownItemMaterial(
                                    title = stringResource(R.string.scroll_bottom),
                                    icon = Icons.Filled.VerticalAlignBottom,
                                    checked = false,
                                    onClick = {
                                        actions.onShowMenuChange(false)
                                        actions.onScrollBottom()
                                    },
                                )
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                LogDropdownItemMaterial(
                                    title = stringResource(R.string.menuClearLog),
                                    icon = Icons.Filled.Delete,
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

                ExpressiveSearchBar(
                    visible = state.searchExpanded,
                    query = state.searchQuery,
                    onQueryChange = actions.onSearchQueryChange,
                    onClose = {
                        if (state.searchExpanded) {
                            actions.onToggleSearch()
                        }
                    },
                    placeholder = stringResource(R.string.Logs),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )

                ExpressiveTabRow(
                    selectedTabIndex = state.selectedTab,
                    tabs = state.tabs,
                    onSelect = actions.onSelectTab,
                    containerColor = Color.Transparent,
                )
            }
        },
    ) { innerPadding ->
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = actions.onReload,
            state = pullToRefreshState,
            modifier = Modifier
                .fillMaxSize()
                .padding(TopOnlyPaddingValues(innerPadding)),
        ) {
            if (!state.hasLoadedOnce) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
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
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = navBarBottom + 24.dp,
                        ),
                    ) {
                        if (state.levelFilter != LogLevelFilter.All) {
                            item(key = "active_filter", contentType = "active_filter") {
                                Surface(
                                    onClick = { actions.onSelectLevelFilter(LogLevelFilter.All) },
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = state.levelFilter.code.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.logs_level_all),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (state.verbose && !state.loadedLogs.verboseEnabled) {
                            item(key = "verbose_notice", contentType = "verbose_notice") {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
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
                            item(key = "truncated_notice", contentType = "truncated_notice") {
                                Text(
                                    text = "… showing latest $MAX_LOG_LINES lines",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                )
                            }
                        }

                        if (state.totalItemCount == 0) {
                            item(key = "empty", contentType = "empty") {
                                ExpressiveEmptyState(
                                    icon = Icons.Rounded.Article,
                                    title = stringResource(R.string.list_empty),
                                    subtitle = stringResource(R.string.logs_copy_hint),
                                )
                            }
                        } else if (state.parsedView) {
                            item(key = "copy_hint", contentType = "copy_hint") {
                                Text(
                                    text = stringResource(R.string.logs_copy_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                )
                            }
                            itemsIndexed(
                                items = state.filteredEntries,
                                key = { _, entry -> entry.id },
                                contentType = { _, entry -> if (entry.isParsedHeader) "log_parsed" else "log_raw" },
                            ) { index, entry ->
                                if (entry.isParsedHeader) {
                                    val isExpanded = state.expandedEntries[entry.id] == true
                                    ParsedLogRowMaterial(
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
                                if (index < state.filteredEntries.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = state.filteredRawLines,
                                key = { idx, _ -> "raw_$idx" },
                                contentType = { _, _ -> "log_raw" },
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
private fun ParsedLogRowMaterial(
    entry: LogEntry,
    expanded: Boolean,
    wordWrap: Boolean,
    onToggleExpand: () -> Unit,
    onHoldCopy: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val holdProgress = remember(entry.id) { Animatable(0f) }
    var holdAnimJob by remember(entry.id) { mutableStateOf<Job?>(null) }

    val badgeColor = when (entry.level) {
        "E", "F" -> MaterialLogErrorColor
        "W" -> MaterialLogWarnColor
        "I" -> MaterialLogInfoColor
        else -> MaterialLogDebugColor
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.10f * holdProgress.value),
            )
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!entry.level.isNullOrEmpty()) {
                    LevelBadgeMaterial(
                        letter = entry.level,
                        color = badgeColor,
                    )
                }
                if (entry.uid == "0") {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialLogRemoteColor)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "UID 0",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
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
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 18.sp,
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

@Composable
private fun LevelBadgeMaterial(
    letter: String,
    color: Color,
) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 10.sp,
            ),
            color = Color(0xFF1A1A1A),
            maxLines = 1,
        )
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
            .padding(horizontal = 16.dp, vertical = 2.dp),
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
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 18.sp,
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
