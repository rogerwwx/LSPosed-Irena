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

import android.content.Context
import android.os.Build
import android.os.Process
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lsposed.lspd.ILSPManagerService
import org.lsposed.manager.App
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.Constants
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.LSPosedConfirmDialog
import org.lsposed.manager.ui.compose.components.LSPosedTopAppBar
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalMainSnackbarHostState
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.navigation.Route
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import org.lsposed.manager.util.ModuleUtil
import org.lsposed.manager.util.UpdateUtil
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
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Paths
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 进程内 HyperOS Runtime 状态单次锁存缓存。
 * 仅在拿到明确结论（NOT_PRESENT / ACTIVE / UNAVAILABLE）后锁存，
 * 瞬态 UNKNOWN 不锁存以便后续 resume 重试。
 */
private object HyosStatusCache {
    val fetched = AtomicBoolean(false)

    @Volatile
    var value: Int = ILSPManagerService.HYOS_RUNTIME_UNKNOWN

    fun getOrFetch(): Int {
        if (fetched.get()) return value
        val status = ConfigManager.getHyosRuntimeStatus()
        when (status) {
            ILSPManagerService.HYOS_RUNTIME_NOT_PRESENT,
            ILSPManagerService.HYOS_RUNTIME_ACTIVE,
            ILSPManagerService.HYOS_RUNTIME_UNAVAILABLE -> {
                value = status
                fetched.set(true)
            }
        }
        return status
    }
}

@Immutable
private data class HomeState(
    val loaded: Boolean = false,
    val binderAlive: Boolean = false,
    val magiskInstalled: Boolean = false,
    val peerMismatch: Boolean = false,
    val needUpdate: Boolean = false,
    val versionName: String = "",
    val versionCode: Int = -1,
    val apiVersion: Int = -1,
    val enabledModulesCount: Int = 0,
    val installedModulesCount: Int = 0,
    val dexObfuscateEnabled: Boolean = false,
    val sepolicyAbnormal: Boolean = false,
    val systemServerAbnormal: Boolean = false,
    val dex2oatCompatibility: Int = ILSPManagerService.DEX2OAT_OK,
    val dex2oatFlagsLoaded: Boolean = false,
    val dex2oatAbnormal: Boolean = false,
    val hyosRuntimeStatus: Int = ILSPManagerService.HYOS_RUNTIME_UNKNOWN,
    val developer: Boolean = false,
    val managerPackageName: String = "",
    val systemVersion: String = "",
    val device: String = "",
    val systemAbi: String = "",
    val managerAbi: String = "",
)

@Composable
fun HomeScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = LocalNavController.current
    val activityActions = LocalActivityActions.current
    val snackbarHostState = LocalMainSnackbarHostState.current
    val semantic = LocalSemanticColors.current
    val coroutineScope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()

    var state by remember {
        mutableStateOf(buildStaticInitialState(context))
    }
    var generation by remember { mutableIntStateOf(0) }
    var showFlashDialog by remember { mutableStateOf(false) }
    var showStatusDetailDialog by remember { mutableStateOf(false) }
    var showRebootConfirmDialog by remember { mutableStateOf(false) }

    // 在 ON_RESUME 时于 Dispatchers.IO 采集一次完整快照，并通过代数防止旧回调覆盖新状态
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val currentGen = ++generation
                val initial = buildStaticInitialState(context)
                state = initial
                coroutineScope.launch {
                    val snapshot = withContext(Dispatchers.IO) {
                        readHomeState(context, initial.binderAlive)
                    }
                    if (currentGen == generation) {
                        state = snapshot
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            ++generation
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val copiedHint = stringResource(R.string.info_copied)
    val latestUrl = stringResource(R.string.latest_url)
    val installUrl = stringResource(R.string.install_url)

    val frameworkAbnormal = state.binderAlive && state.loaded &&
        (state.sepolicyAbnormal || state.systemServerAbnormal || state.dex2oatAbnormal)
    val runtimeAbnormal = state.binderAlive && state.loaded &&
        state.hyosRuntimeStatus != ILSPManagerService.HYOS_RUNTIME_NOT_PRESENT &&
        state.hyosRuntimeStatus != ILSPManagerService.HYOS_RUNTIME_ACTIVE
    val partialActivated = frameworkAbnormal || runtimeAbnormal

    val dex2oatText = formatDex2OatStatus(context, state)
    val hyosRuntimeText = formatHyosRuntimeStatus(context, state.hyosRuntimeStatus)

    val copySystemInfo: () -> Unit = {
        val text = buildCopyInfoText(context, state, dex2oatText, hyosRuntimeText)
        activityActions.copyToClipboard(context.getString(R.string.overview), text)
        coroutineScope.launch {
            snackbarHostState.showSnackbar(copiedHint)
        }
    }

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
                    IconButton(onClick = { showRebootConfirmDialog = true }) {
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
                StatusHeroCard(
                    state = state,
                    partialActivated = partialActivated,
                    onClick = { showStatusDetailDialog = true },
                )
            }

            // 更新 / 安装提示卡
            if ((state.needUpdate && state.binderAlive) ||
                (!state.binderAlive && state.loaded && state.magiskInstalled)
            ) {
                item(key = "update_card") {
                    val isInstallMode = !state.binderAlive
                    NoticeActionCard(
                        title = stringResource(if (isInstallMode) R.string.install else R.string.need_update),
                        summary = stringResource(
                            if (isInstallMode) R.string.install_summary else R.string.please_update_summary,
                        ),
                        containerColor = MiuixTheme.colorScheme.primaryContainer,
                        contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                        icon = Icons.Rounded.SystemUpdate,
                        onClick = {
                            if (UpdateUtil.canInstall()) {
                                showFlashDialog = true
                            } else {
                                activityActions.openUrl(if (isInstallMode) installUrl else latestUrl)
                            }
                        },
                    )
                }
            }

            // Irena 独有：HyperOS Runtime 状态警告卡
            if (runtimeAbnormal) {
                item(key = "hyos_runtime_warning") {
                    val unavailable = state.hyosRuntimeStatus == ILSPManagerService.HYOS_RUNTIME_UNAVAILABLE
                    NoticeActionCard(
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
            if (frameworkAbnormal) {
                item(key = "framework_warning") {
                    val (titleRes, htmlSummaryRes) = when {
                        state.dex2oatAbnormal ->
                            R.string.system_prop_incorrect_summary to R.string.system_prop_incorrect
                        state.systemServerAbnormal ->
                            R.string.system_inject_fail_summary to R.string.system_inject_fail
                        else ->
                            R.string.selinux_policy_not_loaded_summary to R.string.selinux_policy_not_loaded
                    }
                    val plainSummary = remember(htmlSummaryRes) {
                        HtmlCompat.fromHtml(
                            context.getString(htmlSummaryRes),
                            HtmlCompat.FROM_HTML_MODE_LEGACY,
                        ).toString().trim()
                    }
                    NoticeActionCard(
                        title = stringResource(titleRes),
                        summary = plainSummary,
                        containerColor = semantic.noticeCardBg,
                        contentColor = semantic.noticeCardContent,
                        icon = Icons.Rounded.WarningAmber,
                    )
                }
            }

            // 开发者部署优化提示卡
            if (state.binderAlive && state.loaded && state.developer) {
                item(key = "developer_warning") {
                    NoticeActionCard(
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
                            onClick = { navController.push(Route.Logs) },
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
                            onClick = { showRebootConfirmDialog = true },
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
                        onClick = { navController.push(Route.About) },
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
                            .clickable(onClick = copySystemInfo),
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
                        .clickable(onClick = copySystemInfo),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    ) {
                        InfoRow(stringResource(R.string.info_api_version), apiVersionDisplay)
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        InfoRow(
                            stringResource(R.string.settings_xposed_api_call_protection),
                            dexObfuscateDisplay,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        InfoRowWithBadge(
                            label = stringResource(R.string.info_dex2oat_wrapper),
                            value = dex2oatText,
                            badgeColors = dex2oatBadgeColors(state, semantic),
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        InfoRowWithBadge(
                            label = stringResource(R.string.hyos_runtime),
                            value = hyosRuntimeText,
                            badgeColors = hyosBadgeColors(state, semantic),
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        InfoRow(stringResource(R.string.info_framework_version), frameworkVersionDisplay)
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        InfoRow(stringResource(R.string.info_manager_package_name), state.managerPackageName)
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        InfoRow(stringResource(R.string.info_system_version), state.systemVersion)
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        InfoRow(stringResource(R.string.info_device), state.device)
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        InfoRow(stringResource(R.string.info_system_abi), state.systemAbi)
                    }
                }
            }
        }
    }

    // 刷入 / 更新弹窗
    FlashDialog(
        show = showFlashDialog,
        onDismissRequest = { showFlashDialog = false },
    )

    // 主状态卡片详情弹窗
    StatusDetailDialog(
        show = showStatusDetailDialog,
        state = state,
        partialActivated = partialActivated,
        dex2oatText = dex2oatText,
        hyosRuntimeText = hyosRuntimeText,
        onDismiss = { showStatusDetailDialog = false },
    )

    // 重启确认弹窗（仅调用 ILSPManagerService 提供的 ConfigManager.reboot()）
    LSPosedConfirmDialog(
        show = showRebootConfirmDialog,
        title = stringResource(R.string.reboot),
        summary = stringResource(R.string.reboot_required),
        confirmText = stringResource(R.string.reboot),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = {
            showRebootConfirmDialog = false
            coroutineScope.launch {
                val ok = withContext(Dispatchers.IO) { ConfigManager.reboot() }
                if (!ok) {
                    snackbarHostState.showSnackbar(context.getString(R.string.not_installed))
                }
            }
        },
        onDismiss = { showRebootConfirmDialog = false },
    )
}

@Composable
private fun StatusHeroCard(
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
private fun NoticeActionCard(
    title: String,
    summary: String,
    containerColor: Color,
    contentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
private fun InfoRow(label: String, value: String) {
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
private fun InfoRowWithBadge(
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
private fun StatusDetailDialog(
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
                DetailLine(
                    label = stringResource(R.string.Modules),
                    value = "${state.enabledModulesCount} / ${state.installedModulesCount}",
                )
                DetailLine(
                    label = stringResource(R.string.info_system_abi),
                    value = state.systemAbi,
                )
                DetailLine(
                    label = "Manager ABI",
                    value = state.managerAbi,
                )
                DetailLine(
                    label = stringResource(R.string.info_dex2oat_wrapper),
                    value = dex2oatText,
                )
                DetailLine(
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
private fun DetailLine(label: String, value: String) {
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

private fun buildStaticInitialState(context: Context): HomeState {
    val binderAlive = ConfigManager.isBinderAlive()
    val systemVersion = if (Build.VERSION.PREVIEW_SDK_INT != 0) {
        String.format(
            App.getLocale(),
            "%1\$s Preview (API %2\$d)",
            Build.VERSION.CODENAME,
            Build.VERSION.SDK_INT,
        )
    } else {
        String.format(
            App.getLocale(),
            "%1\$s (API %2\$d)",
            Build.VERSION.RELEASE,
            Build.VERSION.SDK_INT,
        )
    }
    return HomeState(
        loaded = false,
        binderAlive = binderAlive,
        peerMismatch = Constants.getPeerMismatch() != null,
        needUpdate = UpdateUtil.needUpdate(),
        managerPackageName = context.packageName,
        systemVersion = systemVersion,
        device = readDeviceName(),
        systemAbi = readSystemAbi(),
        managerAbi = readManagerAbi(),
    )
}

private fun readHomeState(context: Context, binderAlive: Boolean): HomeState {
    val base = buildStaticInitialState(context)
    if (!binderAlive) {
        return base.copy(
            loaded = true,
            binderAlive = false,
            magiskInstalled = ConfigManager.isMagiskInstalled(),
            hyosRuntimeStatus = ILSPManagerService.HYOS_RUNTIME_UNKNOWN,
        )
    }

    val versionName = ConfigManager.getXposedVersionName()
    val versionCode = ConfigManager.getXposedVersionCode()
    val apiVersion = ConfigManager.getXposedApiVersion()
    val sepolicyAbnormal = !ConfigManager.isSepolicyLoaded()
    val systemServerAbnormal = !ConfigManager.systemServerRequested()
    val dex2oatCompat = ConfigManager.getDex2OatWrapperCompatibility()
    val dex2oatFlags = ConfigManager.dex2oatFlagsLoaded()
    val dex2oatAbnormal = dex2oatCompat != ILSPManagerService.DEX2OAT_OK &&
        dex2oatCompat != ILSPManagerService.DEX2OAT_ZN_READY &&
        dex2oatCompat != ILSPManagerService.DEX2OAT_ZN_ACTIVE &&
        !dex2oatFlags
    val hyosStatus = HyosStatusCache.getOrFetch()
    val moduleUtil = ModuleUtil.getInstance()
    val enabledCount = moduleUtil.enabledModulesCount.coerceAtLeast(0)
    val installedCount = moduleUtil.modules?.size ?: 0

    return base.copy(
        loaded = true,
        binderAlive = true,
        versionName = versionName,
        versionCode = versionCode,
        apiVersion = apiVersion,
        enabledModulesCount = enabledCount,
        installedModulesCount = installedCount,
        dexObfuscateEnabled = ConfigManager.isDexObfuscateEnabled(),
        sepolicyAbnormal = sepolicyAbnormal,
        systemServerAbnormal = systemServerAbnormal,
        dex2oatCompatibility = dex2oatCompat,
        dex2oatFlagsLoaded = dex2oatFlags,
        dex2oatAbnormal = dex2oatAbnormal,
        hyosRuntimeStatus = hyosStatus,
        developer = isDeveloperActive(),
    )
}

private fun formatDex2OatStatus(context: Context, state: HomeState): String {
    if (!state.binderAlive) return context.getString(R.string.not_installed)
    if (!state.loaded) return "--"
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        return "${context.getString(R.string.unsupported)} (${context.getString(R.string.android_version_unsatisfied)})"
    }
    return when (state.dex2oatCompatibility) {
        ILSPManagerService.DEX2OAT_OK ->
            "${context.getString(R.string.supported)} (${context.getString(R.string.dex2oat_mounted)})"
        ILSPManagerService.DEX2OAT_CRASHED ->
            "${context.getString(R.string.unsupported)} (${context.getString(R.string.crashed)})"
        ILSPManagerService.DEX2OAT_MOUNT_FAILED ->
            "${context.getString(R.string.unsupported)} (${context.getString(R.string.mount_failed)})"
        ILSPManagerService.DEX2OAT_SELINUX_PERMISSIVE ->
            "${context.getString(R.string.unsupported)} (${context.getString(R.string.selinux_permissive)})"
        ILSPManagerService.DEX2OAT_SEPOLICY_INCORRECT ->
            "${context.getString(R.string.unsupported)} (${context.getString(R.string.sepolicy_incorrect)})"
        ILSPManagerService.DEX2OAT_ZN_WAITING ->
            context.getString(R.string.dex2oat_zn_waiting)
        ILSPManagerService.DEX2OAT_ZN_READY ->
            "${context.getString(R.string.supported)} (${context.getString(R.string.dex2oat_zn_ready)})"
        ILSPManagerService.DEX2OAT_ZN_ACTIVE ->
            "${context.getString(R.string.supported)} (${context.getString(R.string.dex2oat_zn_active)})"
        else ->
            context.getString(R.string.unsupported)
    }
}

private fun formatHyosRuntimeStatus(context: Context, status: Int): String = when (status) {
    ILSPManagerService.HYOS_RUNTIME_NOT_PRESENT -> context.getString(R.string.hyos_runtime_not_present)
    ILSPManagerService.HYOS_RUNTIME_ACTIVE -> context.getString(R.string.activated)
    ILSPManagerService.HYOS_RUNTIME_UNAVAILABLE -> context.getString(R.string.hyos_runtime_injection_failed)
    else -> context.getString(R.string.hyos_runtime_status_unknown)
}

private fun dex2oatBadgeColors(
    state: HomeState,
    semantic: org.lsposed.manager.ui.compose.theme.LSPosedSemanticColors,
): Pair<Color, Color>? {
    if (!state.binderAlive || !state.loaded) return null
    return when (state.dex2oatCompatibility) {
        ILSPManagerService.DEX2OAT_OK,
        ILSPManagerService.DEX2OAT_ZN_READY,
        ILSPManagerService.DEX2OAT_ZN_ACTIVE -> semantic.successCardBg to semantic.successCardContent
        ILSPManagerService.DEX2OAT_ZN_WAITING -> semantic.noticeCardBg to semantic.noticeCardContent
        else -> semantic.errorCardBg to semantic.errorCardContent
    }
}

private fun hyosBadgeColors(
    state: HomeState,
    semantic: org.lsposed.manager.ui.compose.theme.LSPosedSemanticColors,
): Pair<Color, Color>? {
    if (!state.binderAlive || !state.loaded) return null
    return when (state.hyosRuntimeStatus) {
        ILSPManagerService.HYOS_RUNTIME_ACTIVE -> semantic.successCardBg to semantic.successCardContent
        ILSPManagerService.HYOS_RUNTIME_NOT_PRESENT -> null
        ILSPManagerService.HYOS_RUNTIME_UNAVAILABLE -> semantic.errorCardBg to semantic.errorCardContent
        else -> semantic.noticeCardBg to semantic.noticeCardContent
    }
}

private fun buildCopyInfoText(
    context: Context,
    state: HomeState,
    dex2oatText: String,
    hyosRuntimeText: String,
): String {
    val apiVersion = if (state.binderAlive && state.loaded) state.apiVersion.toString() else context.getString(R.string.not_installed)
    val apiProtection = if (state.binderAlive && state.loaded) {
        context.getString(if (state.dexObfuscateEnabled) R.string.enabled else R.string.not_enabled)
    } else {
        context.getString(R.string.not_installed)
    }
    val frameworkVersion = if (state.binderAlive && state.loaded) {
        "${state.versionName} (${state.versionCode})"
    } else {
        context.getString(R.string.not_installed)
    }
    return buildString {
        appendLine(context.getString(R.string.info_api_version))
        appendLine(apiVersion)
        appendLine()
        appendLine(context.getString(R.string.settings_xposed_api_call_protection))
        appendLine(apiProtection)
        appendLine()
        appendLine(context.getString(R.string.info_dex2oat_wrapper))
        appendLine(dex2oatText)
        appendLine()
        appendLine(context.getString(R.string.hyos_runtime))
        appendLine(hyosRuntimeText)
        appendLine()
        appendLine(context.getString(R.string.info_framework_version))
        appendLine(frameworkVersion)
        appendLine()
        appendLine(context.getString(R.string.info_manager_package_name))
        appendLine(state.managerPackageName)
        appendLine()
        appendLine(context.getString(R.string.info_system_version))
        appendLine(state.systemVersion)
        appendLine()
        appendLine(context.getString(R.string.info_device))
        appendLine(state.device)
        appendLine()
        append(context.getString(R.string.info_system_abi))
        append('\n')
        append(state.systemAbi)
    }
}

private fun readSystemAbi(): String {
    val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
    val pageSize = runCatching { Os.sysconf(OsConstants._SC_PAGESIZE) }.getOrDefault(-1L)
    return if (pageSize > 0) {
        String.format(App.getLocale(), "%s (%dk)", primaryAbi, pageSize / 1024)
    } else {
        primaryAbi
    }
}

private fun readManagerAbi(): String {
    return if (Process.is64Bit()) {
        Build.SUPPORTED_64_BIT_ABIS.firstOrNull() ?: Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
    } else {
        Build.SUPPORTED_32_BIT_ABIS.firstOrNull() ?: Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
    }
}

private fun readDeviceName(): String {
    val manufacturer = Build.MANUFACTURER.orEmpty()
        .replaceFirstChar { it.uppercaseChar() }
    val brand = Build.BRAND.orEmpty()
    return buildString {
        append(manufacturer)
        if (brand.isNotEmpty() && !brand.equals(Build.MANUFACTURER, ignoreCase = false)) {
            append(' ')
            append(brand.replaceFirstChar { it.uppercaseChar() })
        }
        append(' ')
        append(Build.MODEL.orEmpty())
    }.trim()
}

private fun isDeveloperActive(): Boolean {
    val pidsDir = Paths.get("/data/local/tmp/.studio/ipids")
    return try {
        Files.list(pidsDir).use { stream ->
            val first = stream.findFirst().orElse(null) ?: return false
            val pid = first.fileName.toString().toIntOrNull() ?: return false
            try {
                Os.kill(pid, 0)
                true
            } catch (e: ErrnoException) {
                if (e.errno == OsConstants.ESRCH) {
                    runCatching { Files.delete(first) }
                    false
                } else {
                    true
                }
            }
        }
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
