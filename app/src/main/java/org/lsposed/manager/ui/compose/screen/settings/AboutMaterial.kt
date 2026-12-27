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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Translate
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
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.ExpressiveSectionTitle
import org.lsposed.manager.ui.compose.components.ExpressiveSmallTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveStatusBadge
import org.lsposed.manager.ui.compose.components.MaterialArrowItem
import org.lsposed.manager.ui.compose.components.SegmentedListGroup
import org.lsposed.manager.ui.compose.components.TonalCard

/**
 * 关于页 Material 3 Expressive 皮肤视图。
 */
@Composable
internal fun AboutMaterial(
    state: AboutUiState,
    actions: AboutActions,
    snackbarController: AppSnackbarController,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showSourceDialog by remember { mutableStateOf(false) }
    var showTranslatorsDialog by remember { mutableStateOf(false) }
    var showLicenseDialog by remember { mutableStateOf(false) }

    ExpressiveScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            ExpressiveSmallTopAppBar(
                title = stringResource(R.string.About),
                onBack = actions.onBack,
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarController.materialHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 12.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部应用信息卡片
            item(key = "about_hero") {
                TonalCard(
                    onClick = actions.onCopyVersionInfo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(colorResource(R.color.ic_launcher_background)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = stringResource(R.string.app_name),
                                modifier = Modifier.size(66.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "LSPosed-Irena",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ExpressiveStatusBadge(
                            text = state.versionLabel,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        if (state.buildTimeLabel.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = state.buildTimeLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // 仓库与社区链接
            item(key = "header_links") {
                ExpressiveSectionTitle(text = stringResource(R.string.About))
            }
            item(key = "group_links") {
                val count = if (state.showTranslators) 5 else 4
                SegmentedListGroup {
                    MaterialArrowItem(
                        index = 0,
                        count = count,
                        title = "GitHub",
                        summary = ABOUT_REPO_URL,
                        leadingIcon = Icons.Rounded.Code,
                        onClick = { showSourceDialog = true },
                    )
                    MaterialArrowItem(
                        index = 1,
                        count = count,
                        title = stringResource(R.string.module_releases),
                        summary = state.latestUrl,
                        leadingIcon = Icons.Rounded.NewReleases,
                        onClick = actions.onOpenReleases,
                    )
                    MaterialArrowItem(
                        index = 2,
                        count = count,
                        title = "Telegram",
                        summary = ABOUT_TELEGRAM_URL,
                        leadingIcon = Icons.Rounded.Send,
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
                        leadingIcon = Icons.Rounded.Translate,
                        onClick = actions.onOpenTranslate,
                    )
                    if (state.showTranslators) {
                        MaterialArrowItem(
                            index = 4,
                            count = count,
                            title = stringResource(R.string.settings_translation_contributors),
                            summary = state.translatorsText,
                            leadingIcon = Icons.Rounded.Groups,
                            onClick = { showTranslatorsDialog = true },
                        )
                    }
                }
            }

            // 开源许可
            item(key = "group_license") {
                SegmentedListGroup {
                    MaterialArrowItem(
                        index = 0,
                        count = 1,
                        title = "GNU General Public License v3.0",
                        summary = ABOUT_GPL_V3_URL,
                        leadingIcon = Icons.Rounded.Gavel,
                        onClick = { showLicenseDialog = true },
                    )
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
