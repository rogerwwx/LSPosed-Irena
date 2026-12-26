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

import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lsposed.manager.App
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import org.lsposed.manager.receivers.LSPManagerServiceHolder
import org.lsposed.manager.ui.compose.components.EmptyStateView
import org.lsposed.manager.ui.compose.components.LSPosedConfirmDialog
import org.lsposed.manager.ui.compose.components.LSPosedSmallTopAppBar
import org.lsposed.manager.ui.compose.components.MiuixSearchField
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.components.rememberSafeBackdrop
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.theme.LocalAppBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.ArrayDeque
import java.util.Locale
import java.util.regex.Pattern

private const val PREF_LOGS_PARSED_VIEW = "logs_parsed_view"
private const val PREF_LOGS_WORD_WRAP = "logs_word_wrap"
private const val COPY_HOLD_MS = 2000L
private const val MAX_LOG_LINES = 12_000
private const val COLLAPSED_MAX_LINES = 4

private val LOG_HEADER_PATTERN: Pattern = Pattern.compile(
    """\[\s*(\d{4}-\d{2}-\d{2}T(\d{2}:\d{2}:\d{2}))(?:\.\d+)?\s+(\d+):\s*(\d+):\s*(\d+)\s+([VDIWEF])/([^\]]*?)\s*\]\s?(.*)""",
)

private enum class LogLevelFilter(val code: String?) {
    All(null),
    V("V"),
    D("D"),
    I("I"),
    W("W"),
    E("E");

    fun matches(level: String?): Boolean {
        val target = code ?: return true
        if (level == null) return false
        return if (target == "E") {
            level == "E" || level == "F"
        } else {
            level == target
        }
    }
}

private data class LogEntry(
    val id: Int,
    val isParsedHeader: Boolean,
    val time: String,
    val pid: String,
    val uid: String,
    val level: String?,
    val tag: String,
    val message: String,
    val rawText: String,
)

private data class LoadedLogs(
    val entries: List<LogEntry>,
    val rawLines: List<String>,
    val truncated: Boolean,
    val verboseEnabled: Boolean,
)

private fun readAndParseLogs(verbose: Boolean): LoadedLogs {
    val verboseEnabled = runCatching { ConfigManager.isVerboseLogEnabled() }.getOrDefault(false)
    val ring = ArrayDeque<String>(minOf(MAX_LOG_LINES, 1024))
    var truncated = false
    try {
        val pfd = ConfigManager.getLog(verbose)
        if (pfd != null) {
            ParcelFileDescriptor.AutoCloseInputStream(pfd)
                .bufferedReader(Charsets.UTF_8)
                .use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (ring.size >= MAX_LOG_LINES) {
                            ring.removeFirst()
                            truncated = true
                        }
                        ring.addLast(line)
                    }
                }
        }
    } catch (e: Throwable) {
        Log.getStackTraceString(e).lineSequence().forEach { line ->
            if (ring.size >= MAX_LOG_LINES) {
                ring.removeFirst()
                truncated = true
            }
            ring.addLast(line)
        }
    }

    val rawLines = ring.toList()
    val entries = ArrayList<LogEntry>(rawLines.size / 2 + 1)
    var nextId = 0

    var curTime = ""
    var curUid = ""
    var curPid = ""
    var curLevel: String? = null
    var curTag = ""
    var curBody: StringBuilder? = null
    var curRaw: ArrayList<String>? = null

    fun flushCurrent() {
        val body = curBody ?: return
        val raw = curRaw ?: return
        entries.add(
            LogEntry(
                id = nextId++,
                isParsedHeader = true,
                time = curTime,
                pid = curPid,
                uid = curUid,
                level = curLevel,
                tag = curTag,
                message = body.toString(),
                rawText = raw.joinToString("\n"),
            ),
        )
        curBody = null
        curRaw = null
    }

    for (line in rawLines) {
        val matcher = LOG_HEADER_PATTERN.matcher(line)
        if (matcher.matches()) {
            flushCurrent()
            val fullDate = matcher.group(1).orEmpty()
            val tIdx = fullDate.indexOf('T')
            curTime = if (tIdx >= 5) {
                "${fullDate.substring(5, tIdx)} ${fullDate.substring(tIdx + 1)}"
            } else {
                fullDate
            }
            curUid = matcher.group(3).orEmpty()
            curPid = matcher.group(4).orEmpty()
            curLevel = matcher.group(6)
            curTag = matcher.group(7).orEmpty().trim()
            val msg = matcher.group(8).orEmpty()
            curBody = StringBuilder(msg)
            curRaw = arrayListOf(line)
        } else if (curBody != null && curRaw != null) {
            curRaw!!.add(line)
            if (curBody!!.isNotEmpty()) curBody!!.append('\n')
            curBody!!.append(line)
        } else {
            entries.add(
                LogEntry(
                    id = nextId++,
                    isParsedHeader = false,
                    time = "",
                    pid = "",
                    uid = "",
                    level = null,
                    tag = "",
                    message = line,
                    rawText = line,
                ),
            )
        }
    }
    flushCurrent()

    return LoadedLogs(
        entries = entries,
        rawLines = rawLines,
        truncated = truncated,
        verboseEnabled = verboseEnabled,
    )
}

@Composable
fun LogsScreen() {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val activityActions = LocalActivityActions.current
    val themeState = LocalAppThemeState.current
    val semanticColors = LocalSemanticColors.current
    val coroutineScope = rememberCoroutineScope()
    val prefs = remember { App.getPreferences() }

    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val listState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    val localBackdrop = rememberSafeBackdrop(enabled = themeState.enableBlur)

    var selectedTab by remember { mutableStateOf(0) } // 0 = Modules, 1 = Verbose
    val verbose = selectedTab == 1
    val tabs = listOf(
        stringResource(R.string.nav_item_logs_module),
        stringResource(R.string.nav_item_logs_verbose),
    )

    var parsedView by remember { mutableStateOf(prefs.getBoolean(PREF_LOGS_PARSED_VIEW, true)) }
    var wordWrap by remember { mutableStateOf(prefs.getBoolean(PREF_LOGS_WORD_WRAP, true)) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var levelFilter by remember { mutableStateOf(LogLevelFilter.All) }
    var showMenu by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    var loadedLogs by remember {
        mutableStateOf(
            LoadedLogs(
                entries = emptyList(),
                rawLines = emptyList(),
                truncated = false,
                verboseEnabled = false,
            ),
        )
    }
    var hasLoadedOnce by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }
    val expandedEntries = remember { mutableStateMapOf<Int, Boolean>() }

    LaunchedEffect(verbose, reloadKey) {
        isRefreshing = true
        val result = withContext(Dispatchers.IO) { readAndParseLogs(verbose) }
        loadedLogs = result
        hasLoadedOnce = true
        isRefreshing = false
        expandedEntries.clear()
    }

    val filteredEntries = remember(loadedLogs.entries, searchQuery, levelFilter) {
        val query = searchQuery.trim().lowercase(Locale.getDefault())
        loadedLogs.entries.filter { entry ->
            val levelOk = if (levelFilter == LogLevelFilter.All) {
                true
            } else {
                entry.isParsedHeader && levelFilter.matches(entry.level)
            }
            if (!levelOk) return@filter false
            if (query.isEmpty()) return@filter true
            entry.tag.lowercase(Locale.getDefault()).contains(query) ||
                entry.message.lowercase(Locale.getDefault()).contains(query) ||
                entry.rawText.lowercase(Locale.getDefault()).contains(query)
        }
    }

    val filteredRawLines = remember(loadedLogs.rawLines, searchQuery, levelFilter) {
        val query = searchQuery.trim().lowercase(Locale.getDefault())
        if (query.isEmpty() && levelFilter == LogLevelFilter.All) {
            loadedLogs.rawLines
        } else {
            loadedLogs.rawLines.filter { line ->
                val queryOk = query.isEmpty() || line.lowercase(Locale.getDefault()).contains(query)
                val levelOk = if (levelFilter == LogLevelFilter.All) {
                    true
                } else {
                    val m = LOG_HEADER_PATTERN.matcher(line)
                    m.matches() && levelFilter.matches(m.group(6))
                }
                queryOk && levelOk
            }
        }
    }

    val totalItemCount = if (parsedView) filteredEntries.size else filteredRawLines.size
    val isNearBottom by remember(totalItemCount) {
        derivedStateOf {
            totalItemCount > 0 &&
                (listState.firstVisibleItemIndex + listState.layoutInfo.visibleItemsInfo.size) >=
                totalItemCount - 3
        }
    }

    val copyRawEntry: (String) -> Unit = { rawText ->
        activityActions.copyToClipboard("LSPosed Log", rawText)
        coroutineScope.launch {
            snackbarHostState.showSnackbar(
                message = context.getString(R.string.copied_to_clipboard),
                duration = SnackbarDuration.Short,
            )
        }
    }

    val exportLogsZip: () -> Unit = {
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US)
            .format(LocalDateTime.now())
        val fileName = "LSPosed_logs_$stamp.zip"
        activityActions.launchSaveLog(fileName) { uri ->
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.logs_saving),
                    duration = SnackbarDuration.Short,
                )
                val error = withContext(Dispatchers.IO) {
                    runCatching {
                        val service = LSPManagerServiceHolder.getService()
                            ?: throw IllegalStateException("Manager service unavailable")
                        context.contentResolver.openFileDescriptor(uri, "wt")?.use { pfd ->
                            service.getLogs(pfd)
                        } ?: throw IllegalStateException("Failed to open output stream")
                    }.exceptionOrNull()
                }
                if (error == null) {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.logs_saved),
                        duration = SnackbarDuration.Short,
                    )
                } else {
                    Log.w(App.TAG, "export logs failed", error)
                    val msg = error.cause?.message ?: error.message ?: ""
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.logs_save_failed2, msg),
                        duration = SnackbarDuration.Long,
                    )
                }
            }
        }
    }

    val subtitle = if (loadedLogs.verboseEnabled) {
        stringResource(R.string.enabled_verbose_log)
    } else {
        stringResource(R.string.disabled_verbose_log)
    }

    CompositionLocalProvider(LocalAppBackdrop provides localBackdrop) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                LSPosedSmallTopAppBar(
                    title = stringResource(R.string.Logs),
                    subtitle = subtitle,
                    onBack = { navController.pop() },
                    scrollBehavior = scrollBehavior,
                    progressiveBlur = true,
                    actions = {
                        IconButton(
                            onClick = {
                                searchExpanded = !searchExpanded
                                if (!searchExpanded) searchQuery = ""
                            },
                        ) {
                            Icon(
                                imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.Logs),
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                            OverlayListPopup(
                                show = showMenu,
                                alignment = PopupPositionProvider.Align.End,
                                onDismissRequest = { showMenu = false },
                            ) {
                                ListPopupColumn {
                                    LogPopupMenuItem(
                                        title = stringResource(R.string.logs_parsed_view),
                                        icon = null,
                                        checked = parsedView,
                                        onClick = {
                                            val next = !parsedView
                                            parsedView = next
                                            prefs.edit().putBoolean(PREF_LOGS_PARSED_VIEW, next).apply()
                                            showMenu = false
                                        },
                                    )
                                    LogPopupMenuItem(
                                        title = stringResource(R.string.logs_word_wrap),
                                        icon = null,
                                        checked = wordWrap,
                                        onClick = {
                                            val next = !wordWrap
                                            wordWrap = next
                                            prefs.edit().putBoolean(PREF_LOGS_WORD_WRAP, next).apply()
                                            showMenu = false
                                        },
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                    LogPopupMenuItem(
                                        title = stringResource(R.string.menuReload),
                                        icon = Icons.Rounded.Refresh,
                                        checked = false,
                                        onClick = {
                                            showMenu = false
                                            reloadKey++
                                        },
                                    )
                                    LogPopupMenuItem(
                                        title = stringResource(R.string.scroll_top),
                                        icon = Icons.Rounded.VerticalAlignTop,
                                        checked = false,
                                        onClick = {
                                            showMenu = false
                                            coroutineScope.launch {
                                                listState.animateScrollToItem(0)
                                            }
                                        },
                                    )
                                    LogPopupMenuItem(
                                        title = stringResource(R.string.scroll_bottom),
                                        icon = Icons.Rounded.VerticalAlignBottom,
                                        checked = false,
                                        onClick = {
                                            showMenu = false
                                            if (totalItemCount > 0) {
                                                coroutineScope.launch {
                                                    listState.animateScrollToItem(totalItemCount - 1)
                                                }
                                            }
                                        },
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                    LogPopupMenuItem(
                                        title = stringResource(R.string.menuSaveToSd),
                                        icon = Icons.Rounded.Save,
                                        checked = false,
                                        onClick = {
                                            showMenu = false
                                            exportLogsZip()
                                        },
                                    )
                                    LogPopupMenuItem(
                                        title = stringResource(R.string.menuClearLog),
                                        icon = Icons.Rounded.Delete,
                                        checked = false,
                                        isDestructive = true,
                                        onClick = {
                                            showMenu = false
                                            showClearConfirm = true
                                        },
                                    )
                                }
                            }
                        }
                    },
                    bottomContent = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TabRow(
                                tabs = tabs,
                                selectedTabIndex = selectedTab,
                                onTabSelected = { selectedTab = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                            AnimatedVisibility(visible = searchExpanded) {
                                MiuixSearchField(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    placeholder = stringResource(R.string.Logs),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LogLevelFilter.entries.forEach { filter ->
                                    val label = if (filter == LogLevelFilter.All) {
                                        stringResource(R.string.logs_level_all)
                                    } else {
                                        filter.code.orEmpty()
                                    }
                                    val selected = levelFilter == filter
                                    LogLevelFilterChip(
                                        label = label,
                                        selected = selected,
                                        onClick = { levelFilter = filter },
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                LogLevelFilterChip(
                                    label = if (parsedView) {
                                        stringResource(R.string.logs_parsed_view)
                                    } else {
                                        stringResource(R.string.logs_raw_view)
                                    },
                                    selected = parsedView,
                                    onClick = {
                                        val next = !parsedView
                                        parsedView = next
                                        prefs.edit().putBoolean(PREF_LOGS_PARSED_VIEW, next).apply()
                                    },
                                )
                            }
                        }
                    },
                )
            },
            floatingActionButton = {
                if (totalItemCount > 0) {
                    FloatingActionButton(
                        onClick = {
                            coroutineScope.launch {
                                if (isNearBottom) {
                                    listState.animateScrollToItem(0)
                                } else {
                                    listState.animateScrollToItem(totalItemCount - 1)
                                }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (isNearBottom) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = stringResource(
                                if (isNearBottom) R.string.scroll_top else R.string.scroll_bottom,
                            ),
                            tint = MiuixTheme.colorScheme.onPrimary,
                        )
                    }
                }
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
                isRefreshing = isRefreshing,
                onRefresh = { reloadKey++ },
                pullToRefreshState = pullToRefreshState,
                contentPadding = PaddingValues(top = innerPadding.calculateTopPadding()),
                topAppBarScrollBehavior = scrollBehavior,
                modifier = backdropModifier,
            ) {
                if (!hasLoadedOnce) {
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
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(
                                top = innerPadding.calculateTopPadding() + 8.dp,
                                bottom = innerPadding.calculateBottomPadding() + 92.dp,
                                start = 12.dp,
                                end = 12.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(if (parsedView) 8.dp else 2.dp),
                        ) {
                            if (verbose && !loadedLogs.verboseEnabled) {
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

                            if (loadedLogs.truncated) {
                                item(key = "truncated_notice") {
                                    Text(
                                        text = "… showing latest $MAX_LOG_LINES lines",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                    )
                                }
                            }

                            if (totalItemCount == 0) {
                                item(key = "empty") {
                                    EmptyStateView(
                                        icon = Icons.Rounded.Article,
                                        title = stringResource(R.string.list_empty),
                                        subtitle = stringResource(R.string.logs_copy_hint),
                                    )
                                }
                            } else if (parsedView) {
                                item(key = "copy_hint") {
                                    Text(
                                        text = stringResource(R.string.logs_copy_hint),
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                    )
                                }
                                itemsIndexed(
                                    items = filteredEntries,
                                    key = { _, entry -> entry.id },
                                ) { _, entry ->
                                    if (entry.isParsedHeader) {
                                        val isExpanded = expandedEntries[entry.id] == true
                                        ParsedLogCard(
                                            entry = entry,
                                            expanded = isExpanded,
                                            wordWrap = wordWrap,
                                            onToggleExpand = {
                                                expandedEntries[entry.id] = !isExpanded
                                            },
                                            onHoldCopy = { copyRawEntry(entry.rawText) },
                                        )
                                    } else {
                                        RawLogLineItem(
                                            itemKey = "entry_${entry.id}",
                                            text = entry.rawText,
                                            wordWrap = wordWrap,
                                            onHoldCopy = { copyRawEntry(entry.rawText) },
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = filteredRawLines,
                                    key = { idx, _ -> "raw_$idx" },
                                ) { idx, line ->
                                    RawLogLineItem(
                                        itemKey = "raw_$idx",
                                        text = line,
                                        wordWrap = wordWrap,
                                        onHoldCopy = { copyRawEntry(line) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LSPosedConfirmDialog(
                show = showClearConfirm,
                title = stringResource(R.string.menuClearLog),
                confirmText = stringResource(R.string.menuClearLog),
                dismissText = stringResource(android.R.string.cancel),
                isDestructive = true,
                onDismiss = { showClearConfirm = false },
                onConfirm = {
                    showClearConfirm = false
                    coroutineScope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            runCatching { ConfigManager.clearLogs(verbose) }.getOrDefault(false)
                        }
                        snackbarHostState.showSnackbar(
                            message = context.getString(
                                if (ok) R.string.logs_cleared else R.string.logs_clear_failed_2,
                            ),
                            duration = SnackbarDuration.Short,
                        )
                        if (ok) {
                            reloadKey++
                        }
                    }
                },
            )
        }
    }
}

/**
 * 保留 Irena 独有 2000ms 长按复制交互：
 * - 不消费 down 事件，保证 LazyColumn 滚动与短按展开/收起完全正常；
 * - 移动超出 touchSlop 或提前抬手时立即取消计时；
 * - 满 2000ms 触发触觉反馈与剪贴板复制，并吞掉随后的抬手短按。
 */
private suspend fun PointerInputScope.detectLongHoldCopy(
    holdDurationMs: Long = COPY_HOLD_MS,
    onHoldStart: () -> Unit,
    onHoldCancel: () -> Unit,
    onHoldComplete: () -> Unit,
    onShortTap: () -> Unit,
) {
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val pointerId = down.id
        val startPos = down.position
        var moved = false
        var released = false
        onHoldStart()

        val completed = withTimeoutOrNull(holdDurationMs) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (!change.pressed) {
                    released = true
                    break
                }
                if (change.isConsumed || (change.position - startPos).getDistance() > touchSlop) {
                    moved = true
                    break
                }
            }
            false
        } ?: true

        if (completed && !moved && !released) {
            onHoldComplete()
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (!change.pressed) break
            }
        } else {
            onHoldCancel()
            if (released && !moved) {
                onShortTap()
            }
        }
    }
}

@Composable
private fun ParsedLogCard(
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
        "I" -> MiuixTheme.colorScheme.primaryContainer to MiuixTheme.colorScheme.onPrimaryContainer
        else -> MiuixTheme.colorScheme.surfaceContainerHigh to MiuixTheme.colorScheme.onSurfaceVariantSummary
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
                    MiuixTheme.colorScheme.primary.copy(alpha = 0.08f * holdProgress.value),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!entry.level.isNullOrEmpty()) {
                        StatusBadge(
                            text = entry.level,
                            containerColor = badgeBg,
                            contentColor = badgeFg,
                        )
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
                        style = MiuixTheme.textStyles.footnote1.copy(
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 17.sp,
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
private fun RawLogLineItem(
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
            style = MiuixTheme.textStyles.footnote2.copy(
                fontFamily = FontFamily.Monospace,
                lineHeight = 15.sp,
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
private fun LogLevelFilterChip(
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
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = fgColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun LogPopupMenuItem(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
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
