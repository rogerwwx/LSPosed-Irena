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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lsposed.manager.App
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import org.lsposed.manager.receivers.LSPManagerServiceHolder
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.components.rememberAppSnackbarController
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.UiMode
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.ArrayDeque
import java.util.Locale
import java.util.regex.Pattern

internal const val PREF_LOGS_PARSED_VIEW = "logs_parsed_view"
internal const val PREF_LOGS_WORD_WRAP = "logs_word_wrap"
internal const val COPY_HOLD_MS = 2000L
internal const val MAX_LOG_LINES = 12_000
internal const val COLLAPSED_MAX_LINES = 4

internal val LOG_HEADER_PATTERN: Pattern = Pattern.compile(
    """\[\s*(\d{4}-\d{2}-\d{2}T(\d{2}:\d{2}:\d{2}))(?:\.\d+)?\s+(\d+):\s*(\d+):\s*(\d+)\s+([VDIWEF])/([^\]]*?)\s*\]\s?(.*)""",
)

internal enum class LogLevelFilter(val code: String?) {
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

internal data class LogEntry(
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

internal data class LoadedLogs(
    val entries: List<LogEntry>,
    val rawLines: List<String>,
    val truncated: Boolean,
    val verboseEnabled: Boolean,
)

@Immutable
internal data class LogsUiState(
    val selectedTab: Int,
    val verbose: Boolean,
    val tabs: List<String>,
    val subtitle: String,
    val parsedView: Boolean,
    val wordWrap: Boolean,
    val searchExpanded: Boolean,
    val searchQuery: String,
    val levelFilter: LogLevelFilter,
    val showMenu: Boolean,
    val showClearConfirm: Boolean,
    val loadedLogs: LoadedLogs,
    val filteredEntries: List<LogEntry>,
    val filteredRawLines: List<String>,
    val totalItemCount: Int,
    val isNearBottom: Boolean,
    val hasLoadedOnce: Boolean,
    val isRefreshing: Boolean,
    val expandedEntries: SnapshotStateMap<Int, Boolean>,
    val listState: LazyListState,
    val snackbarController: AppSnackbarController,
)

@Immutable
internal class LogsUiActions(
    val onBack: () -> Unit,
    val onSelectTab: (Int) -> Unit,
    val onToggleParsedView: () -> Unit,
    val onToggleWordWrap: () -> Unit,
    val onToggleSearch: () -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onSelectLevelFilter: (LogLevelFilter) -> Unit,
    val onShowMenuChange: (Boolean) -> Unit,
    val onShowClearConfirmChange: (Boolean) -> Unit,
    val onReload: () -> Unit,
    val onScrollTop: () -> Unit,
    val onScrollBottom: () -> Unit,
    val onFabScrollToggle: () -> Unit,
    val onExportLogs: () -> Unit,
    val onClearLogsConfirmed: () -> Unit,
    val onCopyEntry: (String) -> Unit,
    val onToggleEntryExpand: (Int) -> Unit,
)

internal fun readAndParseLogs(verbose: Boolean): LoadedLogs {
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

/**
 * 保留 Irena 独有 2000ms 长按复制交互：
 * - 不消费 down 事件，保证 LazyColumn 滚动与短按展开/收起完全正常；
 * - 移动超出 touchSlop 或提前抬手时立即取消计时；
 * - 满 2000ms 触发触觉反馈与剪贴板复制，并吞掉随后的抬手短按。
 */
internal suspend fun PointerInputScope.detectLongHoldCopy(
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
fun LogsScreen() {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val activityActions = LocalActivityActions.current
    val themeState = LocalAppThemeState.current
    val coroutineScope = rememberCoroutineScope()
    val prefs = remember { App.getPreferences() }

    val snackbarController = rememberAppSnackbarController()
    val listState = rememberLazyListState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Modules, 1 = Verbose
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
    var reloadKey by remember { mutableIntStateOf(0) }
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

    val subtitle = if (loadedLogs.verboseEnabled) {
        stringResource(R.string.enabled_verbose_log)
    } else {
        stringResource(R.string.disabled_verbose_log)
    }

    val uiState = LogsUiState(
        selectedTab = selectedTab,
        verbose = verbose,
        tabs = tabs,
        subtitle = subtitle,
        parsedView = parsedView,
        wordWrap = wordWrap,
        searchExpanded = searchExpanded,
        searchQuery = searchQuery,
        levelFilter = levelFilter,
        showMenu = showMenu,
        showClearConfirm = showClearConfirm,
        loadedLogs = loadedLogs,
        filteredEntries = filteredEntries,
        filteredRawLines = filteredRawLines,
        totalItemCount = totalItemCount,
        isNearBottom = isNearBottom,
        hasLoadedOnce = hasLoadedOnce,
        isRefreshing = isRefreshing,
        expandedEntries = expandedEntries,
        listState = listState,
        snackbarController = snackbarController,
    )

    val actions = remember(
        context,
        navController,
        activityActions,
        coroutineScope,
        prefs,
        listState,
        snackbarController,
        totalItemCount,
        isNearBottom,
    ) {
        LogsUiActions(
            onBack = { navController.pop() },
            onSelectTab = { selectedTab = it },
            onToggleParsedView = {
                val next = !parsedView
                parsedView = next
                prefs.edit().putBoolean(PREF_LOGS_PARSED_VIEW, next).apply()
            },
            onToggleWordWrap = {
                val next = !wordWrap
                wordWrap = next
                prefs.edit().putBoolean(PREF_LOGS_WORD_WRAP, next).apply()
            },
            onToggleSearch = {
                searchExpanded = !searchExpanded
                if (!searchExpanded) searchQuery = ""
            },
            onSearchQueryChange = { searchQuery = it },
            onSelectLevelFilter = { levelFilter = it },
            onShowMenuChange = { showMenu = it },
            onShowClearConfirmChange = { showClearConfirm = it },
            onReload = { reloadKey++ },
            onScrollTop = {
                coroutineScope.launch {
                    listState.animateScrollToItem(0)
                }
            },
            onScrollBottom = {
                if (totalItemCount > 0) {
                    coroutineScope.launch {
                        listState.animateScrollToItem(totalItemCount - 1)
                    }
                }
            },
            onFabScrollToggle = {
                coroutineScope.launch {
                    if (isNearBottom) {
                        listState.animateScrollToItem(0)
                    } else if (totalItemCount > 0) {
                        listState.animateScrollToItem(totalItemCount - 1)
                    }
                }
            },
            onExportLogs = {
                val stamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US)
                    .format(LocalDateTime.now())
                val fileName = "LSPosed_logs_$stamp.zip"
                activityActions.launchSaveLog(fileName) { uri ->
                    coroutineScope.launch {
                        snackbarController.show(context.getString(R.string.logs_saving))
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
                            snackbarController.show(context.getString(R.string.logs_saved))
                        } else {
                            Log.w(App.TAG, "export logs failed", error)
                            val msg = error.cause?.message ?: error.message ?: ""
                            snackbarController.show(
                                context.getString(R.string.logs_save_failed2, msg),
                            )
                        }
                    }
                }
            },
            onClearLogsConfirmed = {
                showClearConfirm = false
                val targetVerbose = selectedTab == 1
                coroutineScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        runCatching { ConfigManager.clearLogs(targetVerbose) }.getOrDefault(false)
                    }
                    snackbarController.show(
                        context.getString(
                            if (ok) R.string.logs_cleared else R.string.logs_clear_failed_2,
                        ),
                    )
                    if (ok) {
                        reloadKey++
                    }
                }
            },
            onCopyEntry = { rawText ->
                activityActions.copyToClipboard("LSPosed Log", rawText)
                coroutineScope.launch {
                    snackbarController.show(context.getString(R.string.copied_to_clipboard))
                }
            },
            onToggleEntryExpand = { id ->
                expandedEntries[id] = expandedEntries[id] != true
            },
        )
    }

    when (themeState.uiMode) {
        UiMode.Miuix -> LogsMiuix(state = uiState, actions = actions)
        UiMode.Material -> LogsMaterial(state = uiState, actions = actions)
    }
}
