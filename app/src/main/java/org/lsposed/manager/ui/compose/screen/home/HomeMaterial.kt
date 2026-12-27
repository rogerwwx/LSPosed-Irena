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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.lsposed.lspd.ILSPManagerService
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.ExpressiveConfirmDialog
import org.lsposed.manager.ui.compose.components.ExpressiveLargeTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.ExpressiveSectionTitle
import org.lsposed.manager.ui.compose.components.ExpressiveStatusBadge
import org.lsposed.manager.ui.compose.components.MaterialArrowItem
import org.lsposed.manager.ui.compose.components.SegmentedListGroup
import org.lsposed.manager.ui.compose.components.SegmentedListItemRow
import org.lsposed.manager.ui.compose.components.TonalCard
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors

/**
 * 首页 Material 3 Expressive 皮肤视图。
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
        topBar = {
            ExpressiveLargeTopAppBar(
                title = stringResource(R.string.app_name),
                scrollBehavior = scrollBehavior,
                actions = {
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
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
                                            imageVector = Icons.Rounded.RestartAlt,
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
                                            imageVector = Icons.Rounded.SystemUpdate,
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
                                        imageVector = Icons.Rounded.Refresh,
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
                                        imageVector = Icons.Rounded.Info,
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
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 主状态横幅卡片（大圆角 24.dp）
            item(key = "status_hero") {
                MaterialStatusHeroCard(
                    state = state,
                    partialActivated = derived.partialActivated,
                    onClick = actions.onOpenStatusDetail,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // 更新 / 安装提示卡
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
                        icon = Icons.Rounded.SystemUpdate,
                        onClick = actions.onUpdateOrInstallClick,
                        modifier = Modifier.padding(horizontal = 16.dp),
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
                        containerColor = if (unavailable) semantic.errorCardBg else semantic.noticeCardBg,
                        contentColor = if (unavailable) semantic.errorCardContent else semantic.noticeCardContent,
                        icon = if (unavailable) Icons.Rounded.ErrorOutline else Icons.Rounded.WarningAmber,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            // 框架异常警告卡（SEPolicy / System Server / dex2oat 属性异常）
            if (derived.frameworkAbnormal) {
                item(key = "framework_warning") {
                    MaterialNoticeCard(
                        title = stringResource(derived.frameworkWarningTitleRes),
                        summary = derived.frameworkWarningSummary,
                        containerColor = semantic.noticeCardBg,
                        contentColor = semantic.noticeCardContent,
                        icon = Icons.Rounded.WarningAmber,
                        modifier = Modifier.padding(horizontal = 16.dp),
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
                        icon = Icons.Rounded.WarningAmber,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            // 快捷入口分段列表组
            item(key = "quick_actions") {
                val quickActionCount = if (state.binderAlive) 3 else 1
                SegmentedListGroup {
                    if (state.binderAlive) {
                        MaterialArrowItem(
                            index = 0,
                            count = quickActionCount,
                            title = stringResource(R.string.Logs),
                            leadingIcon = Icons.Rounded.BugReport,
                            onClick = actions.onOpenLogs,
                        )
                        MaterialArrowItem(
                            index = 1,
                            count = quickActionCount,
                            title = stringResource(R.string.reboot),
                            leadingIcon = Icons.Rounded.RestartAlt,
                            onClick = actions.onOpenRebootConfirm,
                        )
                        MaterialArrowItem(
                            index = 2,
                            count = quickActionCount,
                            title = stringResource(R.string.About),
                            leadingIcon = Icons.Rounded.Info,
                            onClick = actions.onOpenAbout,
                        )
                    } else {
                        MaterialArrowItem(
                            index = 0,
                            count = quickActionCount,
                            title = stringResource(R.string.About),
                            leadingIcon = Icons.Rounded.Info,
                            onClick = actions.onOpenAbout,
                        )
                    }
                }
            }

            // 系统与环境信息分组标题
            item(key = "system_info_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ExpressiveSectionTitle(
                        text = stringResource(R.string.overview),
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.info_copied),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = actions.onCopySystemInfo)
                            .padding(8.dp)
                            .size(18.dp),
                    )
                }
            }

            // 系统与环境信息分段列表组（点击任意行均复制环境信息并弹 Snackbar）
            item(key = "system_info_list") {
                val apiVersionDisplay = when {
                    !state.binderAlive -> stringResource(R.string.not_installed)
                    !state.loaded -> "--"
                    else -> state.apiVersion.toString()
                }
                val frameworkVersionDisplay = when {
                    !state.binderAlive -> stringResource(R.string.not_installed)
                    !state.loaded -> "--"
                    else -> "${state.versionName} (${state.versionCode})"
                }
                val dexObfuscateDisplay = when {
                    !state.binderAlive -> stringResource(R.string.not_installed)
                    !state.loaded -> "--"
                    state.dexObfuscateEnabled -> stringResource(R.string.enabled)
                    else -> stringResource(R.string.not_enabled)
                }
                val dex2oatDot = dex2oatBadgeColors(state, semantic)
                val hyosDot = hyosBadgeColors(state, semantic)
                val totalRows = 9

                SegmentedListGroup {
                    SegmentedListItemRow(
                        index = 0,
                        count = totalRows,
                        title = stringResource(R.string.info_api_version),
                        summary = apiVersionDisplay,
                        onClick = actions.onCopySystemInfo,
                    )
                    SegmentedListItemRow(
                        index = 1,
                        count = totalRows,
                        title = stringResource(R.string.settings_xposed_api_call_protection),
                        summary = dexObfuscateDisplay,
                        onClick = actions.onCopySystemInfo,
                    )
                    SegmentedListItemRow(
                        index = 2,
                        count = totalRows,
                        title = stringResource(R.string.info_dex2oat_wrapper),
                        summary = derived.dex2oatText,
                        trailingContent = dex2oatDot?.let { (_, dotColor) ->
                            {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            }
                        },
                        onClick = actions.onCopySystemInfo,
                    )
                    SegmentedListItemRow(
                        index = 3,
                        count = totalRows,
                        title = stringResource(R.string.hyos_runtime),
                        summary = derived.hyosRuntimeText,
                        trailingContent = hyosDot?.let { (_, dotColor) ->
                            {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            }
                        },
                        onClick = actions.onCopySystemInfo,
                    )
                    SegmentedListItemRow(
                        index = 4,
                        count = totalRows,
                        title = stringResource(R.string.info_framework_version),
                        summary = frameworkVersionDisplay,
                        onClick = actions.onCopySystemInfo,
                    )
                    SegmentedListItemRow(
                        index = 5,
                        count = totalRows,
                        title = stringResource(R.string.info_manager_package_name),
                        summary = state.managerPackageName,
                        onClick = actions.onCopySystemInfo,
                    )
                    SegmentedListItemRow(
                        index = 6,
                        count = totalRows,
                        title = stringResource(R.string.info_system_version),
                        summary = state.systemVersion,
                        onClick = actions.onCopySystemInfo,
                    )
                    SegmentedListItemRow(
                        index = 7,
                        count = totalRows,
                        title = stringResource(R.string.info_device),
                        summary = state.device,
                        onClick = actions.onCopySystemInfo,
                    )
                    SegmentedListItemRow(
                        index = 8,
                        count = totalRows,
                        title = stringResource(R.string.info_system_abi),
                        summary = state.systemAbi,
                        onClick = actions.onCopySystemInfo,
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
private fun MaterialStatusHeroCard(
    state: HomeState,
    partialActivated: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val active = state.binderAlive && !partialActivated

    val containerColor = when {
        !state.binderAlive -> semantic.errorCardBg
        !state.loaded -> MaterialTheme.colorScheme.surfaceContainerHigh
        partialActivated -> semantic.noticeCardBg
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = when {
        !state.binderAlive -> semantic.errorCardContent
        !state.loaded -> MaterialTheme.colorScheme.onSurface
        partialActivated -> semantic.noticeCardContent
        else -> MaterialTheme.colorScheme.onPrimaryContainer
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
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp),
        shape = RoundedCornerShape(24.dp),
        containerColor = containerColor,
        contentColor = contentColor,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
        ) {
            if (state.loaded || !state.binderAlive) {
                Icon(
                    imageVector = when {
                        active && state.loaded -> Icons.Rounded.CheckCircle
                        partialActivated -> Icons.Rounded.WarningAmber
                        else -> Icons.Rounded.ErrorOutline
                    },
                    contentDescription = null,
                    tint = contentColor.copy(alpha = 0.16f),
                    modifier = Modifier
                        .size(72.dp)
                        .align(Alignment.BottomEnd),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 56.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = contentColor,
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor.copy(alpha = 0.88f),
                    )
                }

                if (state.binderAlive) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val apiLabel = if (state.loaded && state.apiVersion > 0) {
                            "API ${state.apiVersion}"
                        } else {
                            "API --"
                        }
                        ExpressiveStatusBadge(
                            text = apiLabel,
                            containerColor = contentColor.copy(alpha = 0.14f),
                            contentColor = contentColor,
                        )
                        if (state.loaded) {
                            ExpressiveStatusBadge(
                                text = "${state.enabledModulesCount}/${state.installedModulesCount}",
                                containerColor = contentColor.copy(alpha = 0.14f),
                                contentColor = contentColor,
                            )
                        }
                        if (state.systemAbi.isNotBlank()) {
                            ExpressiveStatusBadge(
                                text = state.systemAbi,
                                containerColor = contentColor.copy(alpha = 0.14f),
                                contentColor = contentColor,
                            )
                        }
                    }
                }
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
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.9f),
                )
            }
        }
    }

    if (onClick != null) {
        TonalCard(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            containerColor = containerColor,
            contentColor = contentColor,
        ) {
            content()
        }
    } else {
        TonalCard(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            containerColor = containerColor,
            contentColor = contentColor,
        ) {
            content()
        }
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
        !state.binderAlive -> semantic.errorCardContent
        partialActivated -> semantic.noticeCardContent
        else -> MaterialTheme.colorScheme.primary
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (state.binderAlive && !partialActivated) {
                    Icons.Rounded.CheckCircle
                } else if (partialActivated) {
                    Icons.Rounded.WarningAmber
                } else {
                    Icons.Rounded.ErrorOutline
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
