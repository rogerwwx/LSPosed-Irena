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

package org.lsposed.manager.ui.compose.screen.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.components.CombinedScaffoldPaddingValues
import org.lsposed.manager.ui.compose.components.ExpressiveLargeTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.MaterialArrowItem
import org.lsposed.manager.ui.compose.components.SegmentedColumn
import org.lsposed.manager.ui.compose.components.SegmentedListGroup

/**
 * 关于页 Material 3 Expressive 皮肤视图（对齐官方 `AboutScreenMaterial`：
 * `LargeFlexibleTopAppBar` + `180.dp` 居中 `96.dp` 图标区 + `SegmentedColumn` 分段链接列表）。
 */
@Composable
internal fun AboutMaterial(
    state: AboutUiState,
    actions: AboutActions,
    snackbarController: AppSnackbarController,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var showSourceDialog by remember { mutableStateOf(false) }
    var showTranslatorsDialog by remember { mutableStateOf(false) }
    var showLicenseDialog by remember { mutableStateOf(false) }

    ExpressiveScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            ExpressiveLargeTopAppBar(
                title = stringResource(R.string.About),
                onBack = actions.onBack,
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarController.materialHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = CombinedScaffoldPaddingValues(
                scaffoldPadding = innerPadding,
                extraTop = 8.dp,
                extraBottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部居中图标区域（官方 180.dp 容器 + 96.dp 图标 + spacedBy 12.dp）
            item(key = "about_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clickable(onClick = actions.onCopyVersionInfo),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(colorResource(R.color.ic_launcher_background)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = stringResource(R.string.app_name),
                                modifier = Modifier.size(82.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (state.buildTimeLabel.isNotEmpty()) {
                                "${state.versionLabel} · ${state.buildTimeLabel}"
                            } else {
                                state.versionLabel
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 仓库与社区链接（SegmentedColumn）
            item(key = "group_links") {
                SegmentedColumn {
                    val count = if (state.showTranslators) 5 else 4
                    SegmentedListGroup {
                        MaterialArrowItem(
                            index = 0,
                            count = count,
                            title = "GitHub",
                            summary = ABOUT_REPO_URL,
                            leadingIcon = Icons.Filled.Code,
                            onClick = { showSourceDialog = true },
                        )
                        MaterialArrowItem(
                            index = 1,
                            count = count,
                            title = stringResource(R.string.module_releases),
                            summary = state.latestUrl,
                            leadingIcon = Icons.Filled.NewReleases,
                            onClick = actions.onOpenReleases,
                        )
                        MaterialArrowItem(
                            index = 2,
                            count = count,
                            title = "Telegram",
                            summary = ABOUT_TELEGRAM_URL,
                            leadingIcon = Icons.AutoMirrored.Filled.Chat,
                            onClick = actions.onOpenTelegram,
                        )
                        MaterialArrowItem(
                            index = 3,
                            count = count,
                            title = stringResource(R.string.settings_translation),
                            summary = stringResource(
                                R.string.settings_translation_summary,
                                stringResource(R.string.app_name),
                            ),
                            leadingIcon = Icons.Filled.Translate,
                            onClick = actions.onOpenTranslate,
                        )
                        if (state.showTranslators) {
                            MaterialArrowItem(
                                index = 4,
                                count = count,
                                title = stringResource(R.string.settings_translation_contributors),
                                summary = state.translatorsText,
                                leadingIcon = Icons.Filled.Groups,
                                onClick = { showTranslatorsDialog = true },
                            )
                        }
                    }
                }
            }

            // 开源许可
            item(key = "group_license") {
                SegmentedColumn {
                    SegmentedListGroup {
                        MaterialArrowItem(
                            index = 0,
                            count = 1,
                            title = "GNU General Public License v3.0",
                            summary = ABOUT_GPL_V3_URL,
                            leadingIcon = Icons.Filled.Gavel,
                            onClick = { showLicenseDialog = true },
                        )
                    }
                }
            }
        }
    }

    // 源码信息弹窗
    if (showSourceDialog) {
        AlertDialog(
            onDismissRequest = { showSourceDialog = false },
            title = { Text(text = "GitHub") },
            text = {
                Text(
                    text = ABOUT_REPO_URL,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSourceDialog = false
                        actions.onOpenRepo()
                    },
                ) {
                    Text(text = stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSourceDialog = false }) {
                    Text(text = stringResource(android.R.string.cancel))
                }
            },
        )
    }

    // 译者名单弹窗
    if (showTranslatorsDialog) {
        AlertDialog(
            onDismissRequest = { showTranslatorsDialog = false },
            title = { Text(text = stringResource(R.string.settings_translation_contributors)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = state.translatorsText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTranslatorsDialog = false
                        actions.onCopyTranslators()
                    },
                ) {
                    Text(text = stringResource(android.R.string.copy))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTranslatorsDialog = false }) {
                    Text(text = stringResource(android.R.string.cancel))
                }
            },
        )
    }

    // 开源许可弹窗
    if (showLicenseDialog) {
        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            title = { Text(text = "GNU General Public License v3.0") },
            text = {
                Text(
                    text = ABOUT_GPL_V3_URL,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLicenseDialog = false
                        actions.onOpenLicense()
                    },
                ) {
                    Text(text = stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLicenseDialog = false }) {
                    Text(text = stringResource(android.R.string.cancel))
                }
            },
        )
    }
}
