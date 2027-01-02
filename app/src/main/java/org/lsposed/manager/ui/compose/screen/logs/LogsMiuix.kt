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
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.Warning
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
import org.lsposed.manager.ui.compose.components.EmptyStateView
import org.lsposed.manager.ui.compose.components.LSPosedConfirmDialog
import org.lsposed.manager.ui.compose.components.LSPosedSmallTopAppBar
import org.lsposed.manager.ui.compose.components.MiuixSearchField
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
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val LogBadgeInfoColor = Color(0xFF81C784)
private val LogBadgeWarnColor = Color(0xFFFFB74D)
private val LogBadgeDebugColor = Color(0xFF69C0FF)
private val LogBadgeErrorColor = Color(0xFFE57373)
private val LogRemoteBadgeColor = Color(0xFF7E57C2)

/**
 * Miuix 皮肤日志页面：对齐官方 `LogsScreenMiuix` 精简顶栏（无底部 FAB），
 * 将视图切换、自动换行、滚顶/滚底、导出与清空全部收进 Miuix 弹出菜单。
 */
@Composable
internal fun LogsMiuix(
    state: LogsUiState,
    actions: LogsUiActions,
) {
    val themeState = LocalAppThemeState.current
    val semanticColors = LocalSemanticColors.current
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val pullToRefreshState = rememberPullToRefreshState()
    val localBackdrop = rememberSafeBackdrop(enabled = themeState.enableBlur)

    CompositionLocalProvider(LocalAppBackdrop provides localBackdrop) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(state.snackbarController.miuixHostState) },
            topBar = {
                LSPosedSmallTopAppBar(
                    title = stringResource(R.string.Logs),
                    subtitle = state.subtitle,
                    onBack = actions.onBack,
                    scrollBehavior = scrollBehavior,
                    progressiveBlur = true,
                    actions = {
                        IconButton(onClick = actions.onToggleSearch) {
                            Icon(
                                imageVector = if (state.searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.Logs),
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                        Box {
                            IconButton(onClick = { actions.onShowFilterMenuChange(true) }) {
                                Icon(
                                    imageVector = Icons.Rounded.FilterList,
                                    contentDescription = stringResource(R.string.logs_level_all),
                                    tint = if (state.levelFilter != LogLevelFilter.All) {
                                        MiuixTheme.colorScheme.primary
                                    } else {
                                        MiuixTheme.colorScheme.onSurface
                                    },
                                )
                            }
                            OverlayListPopup(
                                show = state.showFilterMenu,
                                alignment = PopupPositionProvider.Align.End,
                                onDismissRequest = { actions.onShowFilterMenuChange(false) },
                            ) {
                                ListPopupColumn {
                                    LogLevelFilter.entries.forEach { filter ->
                                        val label = if (filter == LogLevelFilter.All) {
                                            stringResource(R.string.logs_level_all)
                                        } else {
                                            filter.code.orEmpty()
                                        }
                                        LogPopupMenuItemMiuix(
                                            title = label,
                                            icon = null,
                                            checked = state.levelFilter == filter,
                                            onClick = { actions.onSelectLevelFilter(filter) },
                                        )
                                    }
                                }
                            }
                        }
                        Box {
                            IconButton(onClick = { actions.onShowMenuChange(true) }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                            OverlayListPopup(
                                show = state.showMenu,
                                alignment = PopupPositionProvider.Align.End,
                                onDismissRequest = { actions.onShowMenuChange(false) },
                            ) {
                                ListPopupColumn {
                                    LogPopupMenuItemMiuix(
                                        title = stringResource(R.string.logs_parsed_view),
                                        icon = null,
                                        checked = state.parsedView,
                                        onClick = {
                                            actions.onToggleParsedView()
                                            actions.onShowMenuChange(false)
                                        },
                                    )
                                    LogPopupMenuItemMiuix(
                                        title = stringResource(R.string.logs_word_wrap),
                                        icon = null,
                                        checked = state.wordWrap,
                                        onClick = {
                                            actions.onToggleWordWrap()
                                            actions.onShowMenuChange(false)
                                        },
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                    LogPopupMenuItemMiuix(
                                        title = stringResource(R.string.menuReload),
                                        icon = Icons.Rounded.Refresh,
                                        checked = false,
                                        onClick = {
                                            actions.onShowMenuChange(false)
                                            actions.onReload()
                                        },
                                    )
                                    LogPopupMenuItemMiuix(
                                        title = stringResource(R.string.scroll_top),
                                        icon = Icons.Rounded.VerticalAlignTop,
                                        checked = false,
                                        onClick = {
                                            actions.onShowMenuChange(false)
                                            actions.onScrollTop()
                                        },
                                    )
                                    LogPopupMenuItemMiuix(
                                        title = stringResource(R.string.scroll_bottom),
                                        icon = Icons.Rounded.VerticalAlignBottom,
                                        checked = false,
                                        onClick = {
                                            actions.onShowMenuChange(false)
                                            actions.onScrollBottom()
                                        },
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                    LogPopupMenuItemMiuix(
                                        title = stringResource(R.string.menuSaveToSd),
                                        icon = Icons.Rounded.Save,
                                        checked = false,
                                        onClick = {
                                            actions.onShowMenuChange(false)
                                            actions.onExportLogs()
                                        },
                                    )
                                    LogPopupMenuItemMiuix(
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
                        }
                    },
                    bottomContent = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TabRow(
                                tabs = state.tabs,
                                selectedTabIndex = state.selectedTab,
                                onTabSelected = actions.onSelectTab,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                            AnimatedVisibility(visible = state.searchExpanded) {
                                MiuixSearchField(
                                    query = state.searchQuery,
                                    onQueryChange = actions.onSearchQueryChange,
                                    placeholder = stringResource(R.string.Logs),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    },
                )
            },
        ) { innerPadding ->
            val backdropModifier = if (localBackdrop != null) {
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(localBackdrop)
            } else {
                Modifier.fillMaxSize()
            }

            PullToRefresh(
                isRefreshing = state.isRefreshing,
                onRefresh = actions.onReload,
                pullToRefreshState = pullToRefreshState,
                contentPadding = PaddingValues(top = innerPadding.calculateTopPadding()),
                topAppBarScrollBehavior = scrollBehavior,
                refreshTexts = rememberMiuixRefreshTexts(),
                modifier = backdropModifier,
            ) {
                if (!state.hasLoadedOnce) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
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
                } else {
                    // 日志内容强制 LTR，避免 RTL 语言下时间戳和日志格式倒序。
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        LazyColumn(
                            state = state.listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                top = innerPadding.calculateTopPadding() + 8.dp,
                                bottom = innerPadding.calculateBottomPadding() + 24.dp,
                                start = 12.dp,
                                end = 12.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(if (state.parsedView) 8.dp else 2.dp),
                        ) {
                            if (state.levelFilter != LogLevelFilter.All) {
                                item(key = "active_filter") {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(MiuixTheme.colorScheme.primaryContainer)
                                            .clickable { actions.onSelectLevelFilter(LogLevelFilter.All) }
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = state.levelFilter.code.orEmpty(),
                                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                            color = MiuixTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.logs_level_all),
                                            tint = MiuixTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }

                            if (state.verbose && !state.loadedLogs.verboseEnabled) {
                                item(key = "verbose_notice") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(semanticColors.noticeCardBg)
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
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = semanticColors.noticeCardContent,
                                        )
                                    }
                                }
                            }

                            if (state.loadedLogs.truncated) {
                                item(key = "truncated_notice") {
                                    Text(
                                        text = "… showing latest $MAX_LOG_LINES lines",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                    )
                                }
                            }

                            if (state.totalItemCount == 0) {
                                item(key = "empty") {
                                    EmptyStateView(
                                        icon = Icons.Rounded.Article,
                                        title = stringResource(R.string.list_empty),
                                        subtitle = stringResource(R.string.logs_copy_hint),
                                    )
                                }
                            } else if (state.parsedView) {
                                item(key = "copy_hint") {
                                    Text(
                                        text = stringResource(R.string.logs_copy_hint),
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                    )
                                }
                                itemsIndexed(
                                    items = state.filteredEntries,
                                    key = { _, entry -> entry.id },
                                ) { _, entry ->
                                    if (entry.isParsedHeader) {
                                        val isExpanded = state.expandedEntries[entry.id] == true
                                        ParsedLogCardMiuix(
                                            entry = entry,
                                            expanded = isExpanded,
                                            wordWrap = state.wordWrap,
                                            onToggleExpand = { actions.onToggleEntryExpand(entry.id) },
                                            onHoldCopy = { actions.onCopyEntry(entry.rawText) },
                                        )
                                    } else {
                                        RawLogLineItemMiuix(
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
                                    RawLogLineItemMiuix(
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

            LSPosedConfirmDialog(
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
}

@Composable
private fun ParsedLogCardMiuix(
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
        "E", "F" -> LogBadgeErrorColor
        "W" -> LogBadgeWarnColor
        "I" -> LogBadgeInfoColor
        else -> LogBadgeDebugColor
    }

    Card(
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
        insideMargin = PaddingValues(0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MiuixTheme.colorScheme.primary.copy(alpha = 0.09f * holdProgress.value),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!entry.level.isNullOrEmpty()) {
                        LogLetterBadgeMiuix(
                            letter = entry.level,
                            color = badgeColor,
                        )
                    }
                    if (entry.uid == "0") {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(LogRemoteBadgeColor)
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "UID 0",
                                style = MiuixTheme.textStyles.footnote2.copy(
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
                        style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = entry.time,
                        style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }

                if (entry.message.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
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
                        style = MiuixTheme.textStyles.body2.copy(
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 18.sp,
                        ),
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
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
                        .background(MiuixTheme.colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun LogLetterBadgeMiuix(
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
            style = MiuixTheme.textStyles.footnote2.copy(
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
private fun RawLogLineItemMiuix(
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
                MiuixTheme.colorScheme.primary.copy(alpha = 0.12f * holdProgress.value),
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
            style = MiuixTheme.textStyles.body2.copy(
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 18.sp,
            ),
            color = MiuixTheme.colorScheme.onSurfaceSecondary,
            softWrap = wordWrap,
        )
        if (holdProgress.value > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(holdProgress.value)
                    .height(2.dp)
                    .background(MiuixTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun LogPopupMenuItemMiuix(
    title: String,
    icon: ImageVector?,
    checked: Boolean,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val contentColor = when {
        isDestructive -> MiuixTheme.colorScheme.error
        checked -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = title,
            style = MiuixTheme.textStyles.body1.copy(
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (checked) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
