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

package org.lsposed.manager.ui.compose.screen.home

import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lsposed.manager.App
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader

/**
 * 纯 Compose 刷入/更新对话框。
 * - 第一阶段：展示 release notes 与确认提示；滚到底部后才允许点击安装。
 * - 第二阶段：在 [Dispatchers.IO] 通过管道读取 [ConfigManager.flashZip] 输出，
 *   切回主线程实时追加到 [SnapshotStateList] 并自动滚底，修复旧版后台线程调 `fullScroll` 的问题。
 */
@Composable
fun FlashDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val notesScrollState = rememberScrollState()
    val logListState = rememberLazyListState()

    var releaseNotes by remember { mutableStateOf("") }
    var zipPath by remember { mutableStateOf<String?>(null) }
    var isFlashing by remember { mutableStateOf(false) }
    var flashFinished by remember { mutableStateOf(false) }
    var reachedBottom by remember { mutableStateOf(false) }
    val outputLines = remember { mutableStateListOf<String>() }

    // 每次打开弹窗时重新读取偏好并重置状态
    LaunchedEffect(show) {
        if (show) {
            val prefs = App.getPreferences()
            releaseNotes = prefs.getString("release_notes", "").orEmpty()
            zipPath = prefs.getString("zip_file", null)
            isFlashing = false
            flashFinished = false
            reachedBottom = false
            outputLines.clear()
            notesScrollState.scrollTo(0)
        }
    }

    // 仅在未刷入阶段检测是否已滚到底部（不可滚动时直接放行）
    LaunchedEffect(show, isFlashing, notesScrollState.canScrollForward, notesScrollState.maxValue) {
        if (show && !isFlashing && !notesScrollState.canScrollForward) {
            reachedBottom = true
        }
    }

    // 执行刷入流程，严格将 UI 状态更新与滚动留在主线程
    LaunchedEffect(isFlashing) {
        if (!isFlashing) return@LaunchedEffect
        val targetZip = zipPath
        if (targetZip.isNullOrBlank()) {
            outputLines.add("Zip file not found.")
            flashFinished = true
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            try {
                val pipe = ParcelFileDescriptor.createReliablePipe()
                val readSide = pipe[0]
                val writeSide = pipe[1]

                ConfigManager.flashZip(targetZip, writeSide)
                writeSide.close()

                BufferedReader(
                    InputStreamReader(ParcelFileDescriptor.AutoCloseInputStream(readSide)),
                ).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isNotEmpty()) {
                            withContext(Dispatchers.Main) {
                                outputLines.add(line)
                            }
                        }
                    }
                }
            } catch (e: IOException) {
                Log.e(App.TAG, "flash", e)
                val message = e.message ?: e.toString()
                withContext(Dispatchers.Main) {
                    outputLines.add("")
                    outputLines.add(message)
                }
            } finally {
                withContext(Dispatchers.Main) {
                    flashFinished = true
                }
            }
        }
    }

    // 新增输出行时在主线程自动滚动到底部
    LaunchedEffect(outputLines.size) {
        if (isFlashing && outputLines.isNotEmpty()) {
            logListState.animateScrollToItem(outputLines.lastIndex)
        }
    }

    val dismissEnabled = !isFlashing || flashFinished
    val confirmMsg = stringResource(R.string.update_lsposed_msg)

    OverlayDialog(
        show = show,
        onDismissRequest = {
            if (dismissEnabled) onDismissRequest()
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.update_lsposed),
                style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                color = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isFlashing) {
                        coroutineScope.launch { notesScrollState.animateScrollTo(0) }
                    }
                    .padding(bottom = 12.dp),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 340.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                    .padding(12.dp),
            ) {
                if (!isFlashing) {
                    SelectionContainer {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(notesScrollState),
                        ) {
                            val body = buildString {
                                if (releaseNotes.isNotBlank()) {
                                    append(releaseNotes)
                                    append("\n\n\n")
                                }
                                append(confirmMsg)
                            }
                            Text(
                                text = body,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceContainer,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = logListState,
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (outputLines.isEmpty() && !flashFinished) {
                            item(key = "flashing_placeholder") {
                                Text(
                                    text = stringResource(R.string.loading),
                                    style = MiuixTheme.textStyles.footnote1.copy(
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                        itemsIndexed(
                            items = outputLines,
                            key = { index, _ -> index },
                        ) { _, line ->
                            SelectionContainer {
                                Text(
                                    text = line,
                                    style = MiuixTheme.textStyles.footnote1.copy(
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!isFlashing) {
                    TextButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = onDismissRequest,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColors(),
                    )
                    TextButton(
                        text = stringResource(R.string.install),
                        onClick = { isFlashing = true },
                        enabled = reachedBottom,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                } else {
                    TextButton(
                        text = stringResource(android.R.string.ok),
                        onClick = onDismissRequest,
                        enabled = flashFinished,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }
}
