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
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.lsposed.lspd.ILSPManagerService
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.LSPosedConfirmDialog
import org.lsposed.manager.ui.compose.components.LSPosedTopAppBar
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 首页 Miuix 皮肤视图。
 */
@Composable
internal fun HomeMiuix(
    contentPadding: PaddingValues,
    state: HomeState,
    derived: HomeUiDerived,
    actions: HomeActions,
) {
    val semantic = LocalSemanticColors.current
    val scrollBehavior = MiuixScrollBehavior()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
        LSPosedTopAppBar(
            title = stringResource(R.string.app_name),
            scrollBehavior = scrollBehavior,
            actions = {
                if (state.binderAlive) {
                    IconButton(onClick = actions.onOpenRebootConfirm) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = stringResource(R.string.reboot),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 主状态大卡片
            item(key = "status_hero") {
                MiuixStatusHeroCard(
                    state = state,
                    partialActivated = derived.partialActivated,
                    onClick = actions.onOpenStatusDetail,
                )
            }

            // 更新 / 安装提示卡
            if (derived.showUpdateOrInstall) {
                item(key = "update_card") {
                    MiuixNoticeActionCard(
                        title = stringResource(
                            if (derived.isInstallMode) R.string.install else R.string.need_update,
                        ),
                        summary = stringResource(
                            if (derived.isInstallMode) R.string.install_summary
                            else R.string.please_update_summary,
                        ),
                        containerColor = MiuixTheme.colorScheme.primaryContainer,
                        contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                        icon = Icons.Rounded.SystemUpdate,
                        onClick = actions.onUpdateOrInstallClick,
                    )
                }
            }

            // Irena 独有：HyperOS Runtime 状态警告卡
            if (derived.runtimeAbnormal) {
                item(key = "hyos_runtime_warning") {
                    val unavailable = state.hyosRuntimeStatus == ILSPManagerService.HYOS_RUNTIME_UNAVAILABLE
                    MiuixNoticeActionCard(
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
                    )
                }
            }

            // 框架异常警告卡（SEPolicy / System Server / dex2oat 属性异常）
            if (derived.frameworkAbnormal) {
                item(key = "framework_warning") {
                    MiuixNoticeActionCard(
                        title = stringResource(derived.frameworkWarningTitleRes),
                        summary = derived.frameworkWarningSummary,
                        containerColor = semantic.noticeCardBg,
                        contentColor = semantic.noticeCardContent,
                        icon = Icons.Rounded.WarningAmber,
                    )
                }
            }

            // 开发者部署优化提示卡
            if (state.binderAlive && state.loaded && state.developer) {
                item(key = "developer_warning") {
                    MiuixNoticeActionCard(
                        title = stringResource(R.string.developer_warning_title),
                        summary = stringResource(R.string.developer_warning_summary),
                        containerColor = semantic.noticeCardBg,
                        contentColor = semantic.noticeCardContent,
                        icon = Icons.Rounded.WarningAmber,
                    )
                }
            }

            // 快捷入口卡片
            item(key = "quick_actions") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    if (state.binderAlive) {
                        ArrowPreference(
                            title = stringResource(R.string.Logs),
                            startAction = {
                                Icon(
                                    imageVector = Icons.Rounded.BugReport,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .size(22.dp),
                                )
                            },
                            onClick = actions.onOpenLogs,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = stringResource(R.string.reboot),
                            startAction = {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .size(22.dp),
                                )
                            },
                            onClick = actions.onOpenRebootConfirm,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                    ArrowPreference(
                        title = stringResource(R.string.About),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp),
                            )
                        },
                        onClick = actions.onOpenAbout,
                    )
                }
            }

            // 系统与环境信息卡（整卡点击复制）
            item(key = "system_info_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SmallTitle(
                        text = stringResource(R.string.overview),
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.info_copied),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = actions.onCopySystemInfo),
                    )
                }
            }

            item(key = "system_info_card") {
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

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainer)
                        .clickable(onClick = actions.onCopySystemInfo),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    ) {
                        MiuixInfoRow(stringResource(R.string.info_api_version), apiVersionDisplay)
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        MiuixInfoRow(
                            stringResource(R.string.settings_xposed_api_call_protection),
                            dexObfuscateDisplay,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        MiuixInfoRowWithDot(
                            label = stringResource(R.string.info_dex2oat_wrapper),
                            value = derived.dex2oatText,
                            badgeColors = dex2oatBadgeColors(state, semantic),
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        MiuixInfoRowWithDot(
                            label = stringResource(R.string.hyos_runtime),
                            value = derived.hyosRuntimeText,
                            badgeColors = hyosBadgeColors(state, semantic),
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        MiuixInfoRow(stringResource(R.string.info_framework_version), frameworkVersionDisplay)
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        MiuixInfoRow(stringResource(R.string.info_manager_package_name), state.managerPackageName)
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        MiuixInfoRow(stringResource(R.string.info_system_version), state.systemVersion)
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        MiuixInfoRow(stringResource(R.string.info_device), state.device)
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        MiuixInfoRow(stringResource(R.string.info_system_abi), state.systemAbi)
                    }
                }
            }
        }
    }

    // 主状态卡片详情弹窗
    MiuixStatusDetailDialog(
        show = derived.showStatusDetailDialog,
        state = state,
        partialActivated = derived.partialActivated,
        dex2oatText = derived.dex2oatText,
        hyosRuntimeText = derived.hyosRuntimeText,
        onDismiss = actions.onDismissStatusDetail,
    )

    // 重启确认弹窗
    LSPosedConfirmDialog(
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
private fun MiuixStatusHeroCard(
    state: HomeState,
    partialActivated: Boolean,
    onClick: () -> Unit,
) {
    val semantic = LocalSemanticColors.current
    val active = state.binderAlive && !partialActivated

    val bgColor = when {
        !state.binderAlive -> semantic.errorCardBg
        !state.loaded -> MiuixTheme.colorScheme.surfaceContainer
        partialActivated -> semantic.noticeCardBg
        else -> semantic.successCardBg
    }
    val contentColor = when {
        !state.binderAlive -> semantic.errorCardContent
        !state.loaded -> MiuixTheme.colorScheme.onSurfaceContainer
        partialActivated -> semantic.noticeCardContent
        else -> semantic.successCardContent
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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 112.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(20.dp),
    ) {
        // 右下角状态水印图标（对齐 HyperOS Miuix）
        if (state.loaded || !state.binderAlive) {
            if (active && state.loaded) {
                Icon(
                    painter = painterResource(R.drawable.ic_miuix_status_success),
                    contentDescription = null,
                    tint = contentColor.copy(alpha = 0.22f),
                    modifier = Modifier
                        .size(72.dp)
                        .align(Alignment.BottomEnd),
                )
            } else {
                Icon(
                    imageVector = if (partialActivated) Icons.Rounded.WarningAmber else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = contentColor.copy(alpha = 0.22f),
                    modifier = Modifier
                        .size(72.dp)
                        .align(Alignment.BottomEnd),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 56.dp),
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MiuixTheme.textStyles.body2,
                    color = contentColor.copy(alpha = 0.88f),
                )
            }

            if (state.binderAlive) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val apiLabel = if (state.loaded && state.apiVersion > 0) "API ${state.apiVersion}" else "API --"
                    StatusBadge(
                        text = apiLabel,
                        containerColor = contentColor.copy(alpha = 0.14f),
                        contentColor = contentColor,
                    )
                    if (state.loaded) {
                        StatusBadge(
                            text = "${state.enabledModulesCount}/${state.installedModulesCount}",
                            containerColor = contentColor.copy(alpha = 0.14f),
                            contentColor = contentColor,
                        )
                    }
                    if (state.systemAbi.isNotBlank()) {
                        StatusBadge(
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

@Composable
private fun MiuixNoticeActionCard(
    title: String,
    summary: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector,
    onClick: (() -> Unit)? = null,
) {
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .then(clickableModifier)
            .padding(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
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
                style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = summary,
                style = MiuixTheme.textStyles.body2,
                color = contentColor.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
private fun MiuixInfoRow(label: String, value: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
            color = MiuixTheme.colorScheme.onSurfaceContainer,
        )
    }
}

@Composable
private fun MiuixInfoRowWithDot(
    label: String,
    value: String,
    badgeColors: Pair<Color, Color>?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                color = MiuixTheme.colorScheme.onSurfaceContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (badgeColors != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(badgeColors.second),
            )
        }
    }
}

@Composable
private fun MiuixStatusDetailDialog(
    show: Boolean,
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
        else -> semantic.successCardContent
    }

    OverlayDialog(
        show = show,
        title = statusText,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (state.binderAlive && state.loaded) {
                        "${state.versionName} (${state.versionCode}) · API ${state.apiVersion}"
                    } else {
                        stringResource(
                            if (state.peerMismatch) R.string.version_mismatch_summary
                            else R.string.not_install_summary,
                        )
                    },
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                )
            }

            if (state.binderAlive && state.loaded) {
                HorizontalDivider()
                MiuixDetailLine(
                    label = stringResource(R.string.Modules),
                    value = "${state.enabledModulesCount} / ${state.installedModulesCount}",
                )
                MiuixDetailLine(
                    label = stringResource(R.string.info_system_abi),
                    value = state.systemAbi,
                )
                MiuixDetailLine(
                    label = "Manager ABI",
                    value = state.managerAbi,
                )
                MiuixDetailLine(
                    label = stringResource(R.string.info_dex2oat_wrapper),
                    value = dex2oatText,
                )
                MiuixDetailLine(
                    label = stringResource(R.string.hyos_runtime),
                    value = hyosRuntimeText,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                text = stringResource(android.R.string.ok),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}

@Composable
private fun MiuixDetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
            color = MiuixTheme.colorScheme.onSurfaceContainer,
        )
    }
}
