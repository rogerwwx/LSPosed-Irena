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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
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
import org.lsposed.manager.ui.compose.components.LSPosedConfirmDialog
import org.lsposed.manager.ui.compose.components.LSPosedTopAppBar
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 首页 Miuix 皮肤视图（严格对齐官方 `HomeScreenMiuix`：
 * `110.dp` 固定高大水印状态色卡 + 2 张带 `24.dp` 图标信息卡 + 单张 2 行 `HomeLinks`）。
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
                if (derived.showUpdateOrInstall) {
                    IconButton(onClick = actions.onUpdateOrInstallClick) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = stringResource(
                                if (derived.isInstallMode) R.string.install else R.string.need_update,
                            ),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
                IconButton(onClick = actions.onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.menuReload),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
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
            // 1. 固定 110.dp 大彩底水印 Hero 状态卡
            item(key = "status_hero") {
                MiuixStatusHeroCard(
                    state = state,
                    partialActivated = derived.partialActivated,
                    onClick = actions.onOpenStatusDetail,
                )
            }

            // 2. 更新 / 安装提示卡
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
                        containerColor = semantic.errorCardBg,
                        contentColor = semantic.errorCardContent,
                        icon = Icons.Rounded.ErrorOutline,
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

            // 3. 系统信息区：拆分为 2 张独立 Miuix Card（每行左侧 24.dp 图标，点击复制全部信息）
            item(key = "info_card_framework") {
                val dexObfuscateDisplay = when {
                    !state.binderAlive -> stringResource(R.string.not_installed)
                    !state.loaded -> "--"
                    state.dexObfuscateEnabled -> stringResource(R.string.enabled)
                    else -> stringResource(R.string.not_enabled)
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(16.dp),
                    onClick = actions.onCopySystemInfo,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        MiuixInfoTextRow(
                            icon = Icons.Rounded.Tune,
                            title = stringResource(R.string.info_dex2oat_wrapper),
                            content = derived.dex2oatText,
                            dotColor = dex2oatBadgeColors(state, semantic)?.second,
                        )
                        MiuixInfoTextRow(
                            icon = Icons.Rounded.Layers,
                            title = stringResource(R.string.hyos_runtime),
                            content = derived.hyosRuntimeText,
                            dotColor = hyosBadgeColors(state, semantic)?.second,
                        )
                        MiuixInfoTextRow(
                            icon = Icons.Rounded.Shield,
                            title = stringResource(R.string.settings_xposed_api_call_protection),
                            content = dexObfuscateDisplay,
                        )
                        MiuixInfoTextRow(
                            icon = Icons.Rounded.Description,
                            title = stringResource(R.string.info_manager_package_name),
                            content = state.managerPackageName,
                        )
                    }
                }
            }

            item(key = "info_card_device") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(16.dp),
                    onClick = actions.onCopySystemInfo,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        MiuixInfoTextRow(
                            icon = Icons.Rounded.Android,
                            title = stringResource(R.string.info_system_version),
                            content = state.systemVersion,
                        )
                        MiuixInfoTextRow(
                            icon = Icons.Rounded.PhoneAndroid,
                            title = stringResource(R.string.info_device),
                            content = state.device,
                        )
                        MiuixInfoTextRow(
                            icon = Icons.Rounded.Memory,
                            title = stringResource(R.string.info_system_abi),
                            content = state.systemAbi,
                        )
                    }
                }
            }

            // 4. 底部快捷入口 HomeLinks：单张 Miuix Card 包裹 2 行（日志 + 关于，6.dp 图标内距）
            item(key = "home_links") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.Logs),
                        startAction = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Article,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(6.dp),
                            )
                        },
                        onClick = actions.onOpenLogs,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = stringResource(R.string.About),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(6.dp),
                            )
                        },
                        onClick = actions.onOpenAbout,
                    )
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
    val isDark = LocalSemanticColors.current.isDark
    val active = state.binderAlive && !partialActivated

    val bgColor = when {
        !state.binderAlive -> if (isDark) Color(0xFF310808) else Color(0xFFF8E2E2)
        !state.loaded -> MiuixTheme.colorScheme.surfaceContainer
        partialActivated -> if (isDark) Color(0xFF3E2F1B) else Color(0xFFFFF0DB)
        else -> if (isDark) Color(0xFF1A3825) else Color(0xFFDFFAE4)
    }
    val textColor = when {
        !state.binderAlive -> Color(0xFFF72727)
        !state.loaded -> MiuixTheme.colorScheme.onSurfaceContainer
        partialActivated -> if (isDark) Color(0xFFF5A623) else Color(0xFF663C00)
        else -> if (isDark) Color(0xFFDFFAE4) else Color(0xFF146C38)
    }
    val watermarkTint = when {
        !state.binderAlive -> Color(0xFFF72727)
        partialActivated -> if (isDark) Color(0xFFF5A623) else Color(0xFF663C00)
        else -> Color(0xFF36D167)
    }
    val watermarkIcon = when {
        !state.binderAlive -> Icons.Rounded.RemoveCircleOutline
        partialActivated -> Icons.Rounded.ErrorOutline
        else -> Icons.Rounded.CheckCircleOutline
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp),
        cornerRadius = 16.dp,
        colors = CardDefaults.defaultColors(
            color = bgColor,
            contentColor = textColor,
        ),
        onClick = onClick,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 右下角大号半透明水印图标（对齐官方 size(120.dp) + offset(27.dp, 31.dp)）
            if (state.loaded || !state.binderAlive) {
                Icon(
                    imageVector = watermarkIcon,
                    contentDescription = null,
                    tint = watermarkTint.copy(alpha = 0.2f),
                    modifier = Modifier
                        .size(120.dp)
                        .align(Alignment.BottomEnd)
                        .offset(x = 27.dp, y = 31.dp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 10.dp),
            ) {
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.Bold),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = subtitle,
                        style = MiuixTheme.textStyles.body2,
                        color = textColor.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (state.binderAlive) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val apiLabel = if (state.loaded && state.apiVersion > 0) {
                            "API ${state.apiVersion}"
                        } else {
                            "API --"
                        }
                        StatusBadge(
                            text = apiLabel,
                            containerColor = (if (active) watermarkTint else textColor).copy(alpha = 0.16f),
                            contentColor = textColor,
                        )
                        if (state.loaded) {
                            StatusBadge(
                                text = "${state.enabledModulesCount}/${state.installedModulesCount}",
                                containerColor = (if (active) watermarkTint else textColor).copy(alpha = 0.16f),
                                contentColor = textColor,
                            )
                        }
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
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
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

    if (onClick != null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            insideMargin = PaddingValues(16.dp),
            colors = CardDefaults.defaultColors(
                color = containerColor,
                contentColor = contentColor,
            ),
            onClick = onClick,
        ) {
            content()
        }
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            insideMargin = PaddingValues(16.dp),
            colors = CardDefaults.defaultColors(
                color = containerColor,
                contentColor = contentColor,
            ),
        ) {
            content()
        }
    }
}

@Composable
private fun MiuixInfoTextRow(
    icon: ImageVector,
    title: String,
    content: String,
    dotColor: Color? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.Medium),
                color = MiuixTheme.colorScheme.onSurfaceContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = content,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (dotColor != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor),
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
