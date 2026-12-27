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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalMainSnackbarController
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.navigation.Route
import org.lsposed.manager.ui.compose.theme.LSPosedSemanticColors
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.UiMode
import org.lsposed.manager.util.ModuleUtil
import org.lsposed.manager.util.UpdateUtil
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
internal data class HomeState(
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

@Immutable
internal data class HomeUiDerived(
    val frameworkAbnormal: Boolean,
    val runtimeAbnormal: Boolean,
    val partialActivated: Boolean,
    val showUpdateOrInstall: Boolean,
    val isInstallMode: Boolean,
    val dex2oatText: String,
    val hyosRuntimeText: String,
    val frameworkWarningTitleRes: Int,
    val frameworkWarningSummary: String,
    val showStatusDetailDialog: Boolean,
    val showRebootConfirmDialog: Boolean,
)

@Immutable
internal class HomeActions(
    val onRefresh: () -> Unit,
    val onCopySystemInfo: () -> Unit,
    val onOpenLogs: () -> Unit,
    val onOpenAbout: () -> Unit,
    val onUpdateOrInstallClick: () -> Unit,
    val onOpenStatusDetail: () -> Unit,
    val onDismissStatusDetail: () -> Unit,
    val onOpenRebootConfirm: () -> Unit,
    val onDismissRebootConfirm: () -> Unit,
    val onConfirmReboot: () -> Unit,
)

/**
 * 首页共享状态与业务层：按当前 [UiMode] 分发到 [HomeMiuix] 或 [HomeMaterial]。
 */
@Composable
fun HomeScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val themeState = LocalAppThemeState.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = LocalNavController.current
    val activityActions = LocalActivityActions.current
    val snackbarController = LocalMainSnackbarController.current
    val coroutineScope = rememberCoroutineScope()

    var state by remember { mutableStateOf(buildStaticInitialState(context)) }
    var generation by remember { mutableIntStateOf(0) }
    var showFlashDialog by remember { mutableStateOf(false) }
    var showStatusDetailDialog by remember { mutableStateOf(false) }
    var showRebootConfirmDialog by remember { mutableStateOf(false) }

    val refreshHomeState: () -> Unit = remember(context, coroutineScope) {
        {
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

    // 在 ON_RESUME 时于 Dispatchers.IO 采集一次完整快照，并通过代数防止旧回调覆盖新状态
    DisposableEffect(lifecycleOwner, refreshHomeState) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshHomeState()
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
    val showUpdateOrInstall = (state.needUpdate && state.binderAlive) ||
        (!state.binderAlive && state.loaded && state.magiskInstalled)
    val isInstallMode = !state.binderAlive

    val dex2oatText = formatDex2OatStatus(context, state)
    val hyosRuntimeText = formatHyosRuntimeStatus(context, state.hyosRuntimeStatus)

    val (frameworkWarningTitleRes, htmlSummaryRes) = when {
        state.dex2oatAbnormal ->
            R.string.system_prop_incorrect_summary to R.string.system_prop_incorrect
        state.systemServerAbnormal ->
            R.string.system_inject_fail_summary to R.string.system_inject_fail
        else ->
            R.string.selinux_policy_not_loaded_summary to R.string.selinux_policy_not_loaded
    }
    val frameworkWarningSummary = remember(htmlSummaryRes, context) {
        HtmlCompat.fromHtml(
            context.getString(htmlSummaryRes),
            HtmlCompat.FROM_HTML_MODE_LEGACY,
        ).toString().trim()
    }

    val derived = HomeUiDerived(
        frameworkAbnormal = frameworkAbnormal,
        runtimeAbnormal = runtimeAbnormal,
        partialActivated = partialActivated,
        showUpdateOrInstall = showUpdateOrInstall,
        isInstallMode = isInstallMode,
        dex2oatText = dex2oatText,
        hyosRuntimeText = hyosRuntimeText,
        frameworkWarningTitleRes = frameworkWarningTitleRes,
        frameworkWarningSummary = frameworkWarningSummary,
        showStatusDetailDialog = showStatusDetailDialog,
        showRebootConfirmDialog = showRebootConfirmDialog,
    )

    val actions = remember(
        context,
        state,
        dex2oatText,
        hyosRuntimeText,
        copiedHint,
        isInstallMode,
        installUrl,
        latestUrl,
        refreshHomeState,
    ) {
        HomeActions(
            onRefresh = refreshHomeState,
            onCopySystemInfo = {
                val text = buildCopyInfoText(context, state, dex2oatText, hyosRuntimeText)
                activityActions.copyToClipboard(context.getString(R.string.overview), text)
                coroutineScope.launch {
                    snackbarController.show(copiedHint)
                }
            },
            onOpenLogs = { navController.push(Route.Logs) },
            onOpenAbout = { navController.push(Route.About) },
            onUpdateOrInstallClick = {
                if (UpdateUtil.canInstall()) {
                    showFlashDialog = true
                } else {
                    activityActions.openUrl(if (isInstallMode) installUrl else latestUrl)
                }
            },
            onOpenStatusDetail = { showStatusDetailDialog = true },
            onDismissStatusDetail = { showStatusDetailDialog = false },
            onOpenRebootConfirm = { showRebootConfirmDialog = true },
            onDismissRebootConfirm = { showRebootConfirmDialog = false },
            onConfirmReboot = {
                showRebootConfirmDialog = false
                coroutineScope.launch {
                    val ok = withContext(Dispatchers.IO) { ConfigManager.reboot() }
                    if (!ok) {
                        snackbarController.show(context.getString(R.string.not_installed))
                    }
                }
            },
        )
    }

    when (themeState.uiMode) {
        UiMode.Miuix -> HomeMiuix(
            contentPadding = contentPadding,
            state = state,
            derived = derived,
            actions = actions,
        )
        UiMode.Material -> HomeMaterial(
            contentPadding = contentPadding,
            state = state,
            derived = derived,
            actions = actions,
        )
    }

    // 刷入 / 更新弹窗（内部自动按 UiMode 渲染 Miuix 或 Material）
    FlashDialog(
        show = showFlashDialog,
        onDismissRequest = { showFlashDialog = false },
    )
}

internal fun dex2oatBadgeColors(
    state: HomeState,
    semantic: LSPosedSemanticColors,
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

internal fun hyosBadgeColors(
    state: HomeState,
    semantic: LSPosedSemanticColors,
): Pair<Color, Color>? {
    if (!state.binderAlive || !state.loaded) return null
    return when (state.hyosRuntimeStatus) {
        ILSPManagerService.HYOS_RUNTIME_ACTIVE -> semantic.successCardBg to semantic.successCardContent
        ILSPManagerService.HYOS_RUNTIME_NOT_PRESENT -> null
        ILSPManagerService.HYOS_RUNTIME_UNAVAILABLE -> semantic.errorCardBg to semantic.errorCardContent
        else -> semantic.noticeCardBg to semantic.noticeCardContent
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
