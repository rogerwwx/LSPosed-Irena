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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.lsposed.lspd.ILSPManagerService
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.CombinedScaffoldPaddingValues
import org.lsposed.manager.ui.compose.components.ExpressiveConfirmDialog
import org.lsposed.manager.ui.compose.components.ExpressiveLargeTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.MaterialArrowItem
import org.lsposed.manager.ui.compose.components.SegmentedColumn
import org.lsposed.manager.ui.compose.components.TonalCard
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors

/**
 * 首页 Material 3 Expressive 皮肤视图（严格对齐官方 `HomeScreenMaterial`：
 * 水平语义色 `16.dp` 圆角状态卡 + 单张纯文字无图标信息卡 + `SegmentedColumn` 2 行快捷入口）。
 */
@Composable
internal fun HomeMaterial(
    contentPadding: PaddingValues,
    state: HomeState,
    derived: HomeUiDerived,
    actions: HomeActions,
) {
    val semantic = LocalSemanticColors.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var showOverflowMenu by remember { mutableStateOf(false) }

    ExpressiveScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ExpressiveLargeTopAppBar(
                title = stringResource(R.string.app_name),
                scrollBehavior = scrollBehavior,
                actions = {
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = null,
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            if (state.binderAlive) {
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.reboot)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.RestartAlt,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        actions.onOpenRebootConfirm()
                                    },
                                )
                            }
                            if (derived.showUpdateOrInstall) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(
                                                if (derived.isInstallMode) R.string.install
                                                else R.string.need_update,
                                            ),
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.SystemUpdate,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        actions.onUpdateOrInstallClick()
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.menuReload)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    actions.onRefresh()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.About)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    actions.onOpenAbout()
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = CombinedScaffoldPaddingValues(
                scaffoldPadding = innerPadding,
                extraTop = 8.dp,
                bottomPadding = contentPadding,
                extraBottom = 24.dp,
                horizontal = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            // 1. 水平语义色状态卡（16.dp 圆角，绝不使用 110.dp 大水印色卡）
            item(key = "status_card") {
                StatusCardMaterial(
                    state = state,
                    partialActivated = derived.partialActivated,
                    onClick = actions.onOpenStatusDetail,
                )
            }

            // 2. 更新 / 安装提示卡
            if (derived.showUpdateOrInstall) {
                item(key = "update_card") {
                    MaterialNoticeCard(
                        title = stringResource(
                            if (derived.isInstallMode) R.string.install else R.string.need_update,
                        ),
                        summary = stringResource(
                            if (derived.isInstallMode) R.string.install_summary
                            else R.string.please_update_summary,
                        ),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = actions.onUpdateOrInstallClick,
                    )
                }
            }

            // Irena 独有：HyperOS Runtime 状态警告卡
            if (derived.runtimeAbnormal) {
                item(key = "hyos_runtime_warning") {
                    val unavailable = state.hyosRuntimeStatus == ILSPManagerService.HYOS_RUNTIME_UNAVAILABLE
                    MaterialNoticeCard(
                        title = stringResource(
                            if (unavailable) R.string.hyos_runtime_injection_failed
                            else R.string.hyos_runtime_status_unknown,
                        ),
                        summary = stringResource(
                            if (unavailable) R.string.hyos_runtime_injection_failed_summary
                            else R.string.hyos_runtime_status_unknown_summary,
                        ),
                        containerColor = if (unavailable) MaterialTheme.colorScheme.errorContainer else semantic.noticeCardBg,
                        contentColor = if (unavailable) MaterialTheme.colorScheme.onErrorContainer else semantic.noticeCardContent,
                    )
                }
            }

            // 框架异常警告卡（SEPolicy / System Server / dex2oat 属性异常）
            if (derived.frameworkAbnormal) {
                item(key = "framework_warning") {
                    MaterialNoticeCard(
                        title = stringResource(derived.frameworkWarningTitleRes),
                        summary = derived.frameworkWarningSummary,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }

            // 开发者部署优化提示卡
            if (state.binderAlive && state.loaded && state.developer) {
                item(key = "developer_warning") {
                    MaterialNoticeCard(
                        title = stringResource(R.string.developer_warning_title),
                        summary = stringResource(R.string.developer_warning_summary),
                        containerColor = semantic.noticeCardBg,
                        contentColor = semantic.noticeCardContent,
                    )
                }
            }

            // 3. 系统信息卡：合并为 1 张 TonalCard，纯文字无图标，点击复制全部信息
            item(key = "system_info_card") {
                val dexObfuscateDisplay = when {
                    !state.binderAlive -> stringResource(R.string.not_installed)
                    !state.loaded -> "--"
                    state.dexObfuscateEnabled -> stringResource(R.string.enabled)
                    else -> stringResource(R.string.not_enabled)
                }
                val frameworkVersionDisplay = when {
                    !state.binderAlive -> stringResource(R.string.not_installed)
                    !state.loaded -> "--"
                    else -> "${state.versionName} (${state.versionCode})"
                }

                TonalCard(
                    onClick = actions.onCopySystemInfo,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        InfoCardItem(
                            label = stringResource(R.string.info_dex2oat_wrapper),
                            content = derived.dex2oatText,
                        )
                        InfoCardItem(
                            label = stringResource(R.string.hyos_runtime),
                            content = derived.hyosRuntimeText,
                        )
                        InfoCardItem(
                            label = stringResource(R.string.settings_xposed_api_call_protection),
                            content = dexObfuscateDisplay,
                        )
                        InfoCardItem(
                            label = stringResource(R.string.info_framework_version),
                            content = frameworkVersionDisplay,
                        )
                        InfoCardItem(
                            label = stringResource(R.string.info_manager_package_name),
                            content = state.managerPackageName,
                        )
                        InfoCardItem(
                            label = stringResource(R.string.info_system_version),
                            content = state.systemVersion,
                        )
                        InfoCardItem(
                            label = stringResource(R.string.info_device),
                            content = state.device,
                        )
                        InfoCardItem(
                            label = stringResource(R.string.info_system_abi),
                            content = state.systemAbi,
                        )
                    }
                }
            }

            // 4. 底部快捷入口：SegmentedColumn 2 项 MaterialArrowItem（日志 + 关于）
            item(key = "quick_links") {
                SegmentedColumn {
                    MaterialArrowItem(
                        index = 0,
                        count = 2,
                        title = stringResource(R.string.Logs),
                        leadingIcon = Icons.AutoMirrored.Filled.Article,
                        onClick = actions.onOpenLogs,
                    )
                    MaterialArrowItem(
                        index = 1,
                        count = 2,
                        title = stringResource(R.string.About),
                        leadingIcon = Icons.Filled.Info,
                        onClick = actions.onOpenAbout,
                    )
                }
            }
        }
    }

    // 主状态卡片详情弹窗
    if (derived.showStatusDetailDialog) {
        MaterialStatusDetailDialog(
            state = state,
            partialActivated = derived.partialActivated,
            dex2oatText = derived.dex2oatText,
            hyosRuntimeText = derived.hyosRuntimeText,
            onDismiss = actions.onDismissStatusDetail,
        )
    }

    // 重启确认弹窗
    ExpressiveConfirmDialog(
        show = derived.showRebootConfirmDialog,
        title = stringResource(R.string.reboot),
        summary = stringResource(R.string.reboot_required),
        confirmText = stringResource(R.string.reboot),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = actions.onConfirmReboot,
        onDismiss = actions.onDismissRebootConfirm,
    )
}

@Composable
private fun StatusCardMaterial(
    state: HomeState,
    partialActivated: Boolean,
    onClick: () -> Unit,
) {
    val semantic = LocalSemanticColors.current

    val containerColor = when {
        !state.binderAlive -> MaterialTheme.colorScheme.errorContainer
        !state.loaded -> MaterialTheme.colorScheme.surfaceContainerHigh
        partialActivated -> semantic.noticeCardBg
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = when {
        !state.binderAlive -> MaterialTheme.colorScheme.onErrorContainer
        !state.loaded -> MaterialTheme.colorScheme.onSurface
        partialActivated -> semantic.noticeCardContent
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val icon: ImageVector = when {
        !state.binderAlive -> Icons.Filled.Block
        !state.loaded -> Icons.Filled.Info
        partialActivated -> Icons.Filled.Warning
        else -> Icons.Filled.CheckCircle
    }
    val title = when {
        !state.binderAlive && state.peerMismatch -> stringResource(R.string.version_mismatch)
        !state.binderAlive -> stringResource(R.string.not_installed)
        !state.loaded -> stringResource(R.string.loading)
        partialActivated -> stringResource(R.string.partial_activated)
        else -> stringResource(R.string.activated)
    }
    val subtitle = when {
        !state.binderAlive && state.peerMismatch -> stringResource(R.string.version_mismatch_summary)
        !state.binderAlive -> stringResource(R.string.not_install_summary)
        !state.loaded -> ""
        else -> "${state.versionName} (${state.versionCode})"
    }

    TonalCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        containerColor = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (state.binderAlive && state.loaded && state.apiVersion > 0) {
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "API ${state.apiVersion}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = contentColor.copy(alpha = 0.9f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun MaterialNoticeCard(
    title: String,
    summary: String,
    containerColor: Color,
    contentColor: Color,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor.copy(alpha = 0.9f),
            )
        }
    }

    if (onClick != null) {
        TonalCard(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            containerColor = containerColor,
            contentColor = contentColor,
        ) {
            content()
        }
    } else {
        TonalCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            containerColor = containerColor,
            contentColor = contentColor,
        ) {
            content()
        }
    }
}

@Composable
private fun InfoCardItem(
    label: String,
    content: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = content,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MaterialStatusDetailDialog(
    state: HomeState,
    partialActivated: Boolean,
    dex2oatText: String,
    hyosRuntimeText: String,
    onDismiss: () -> Unit,
) {
    val semantic = LocalSemanticColors.current
    val statusText = when {
        !state.binderAlive && state.peerMismatch -> stringResource(R.string.version_mismatch)
        !state.binderAlive -> stringResource(R.string.not_installed)
        !state.loaded -> stringResource(R.string.loading)
        partialActivated -> stringResource(R.string.partial_activated)
        else -> stringResource(R.string.activated)
    }
    val statusIconColor = when {
        !state.binderAlive -> MaterialTheme.colorScheme.error
        partialActivated -> semantic.noticeCardContent
        else -> MaterialTheme.colorScheme.primary
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (state.binderAlive && !partialActivated) {
                    Icons.Filled.CheckCircle
                } else if (partialActivated) {
                    Icons.Filled.Warning
                } else {
                    Icons.Filled.ErrorOutline
                },
                contentDescription = null,
                tint = statusIconColor,
            )
        },
        title = { Text(text = statusText) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (state.binderAlive && state.loaded) {
                        "${state.versionName} (${state.versionCode}) · API ${state.apiVersion}"
                    } else {
                        stringResource(
                            if (state.peerMismatch) R.string.version_mismatch_summary
                            else R.string.not_install_summary,
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (state.binderAlive && state.loaded) {
                    HorizontalDivider()
                    MaterialDetailLine(
                        label = stringResource(R.string.Modules),
                        value = "${state.enabledModulesCount} / ${state.installedModulesCount}",
                    )
                    MaterialDetailLine(
                        label = stringResource(R.string.info_system_abi),
                        value = state.systemAbi,
                    )
                    MaterialDetailLine(
                        label = "Manager ABI",
                        value = state.managerAbi,
                    )
                    MaterialDetailLine(
                        label = stringResource(R.string.info_dex2oat_wrapper),
                        value = dex2oatText,
                    )
                    MaterialDetailLine(
                        label = stringResource(R.string.hyos_runtime),
                        value = hyosRuntimeText,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(android.R.string.ok))
            }
        },
    )
}

@Composable
private fun MaterialDetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
