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

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.core.text.HtmlCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lsposed.manager.App
import org.lsposed.manager.BuildConfig
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import org.lsposed.manager.repo.RepoLoader
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalMainSnackbarController
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.navigation.Route
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.UiMode
import org.lsposed.manager.util.BackupUtils
import org.lsposed.manager.util.CloudflareDNS
import org.lsposed.manager.util.LangList
import java.time.LocalDateTime
import java.util.Locale

private const val LANG_SYSTEM = "SYSTEM"
private const val CROWDIN_URL = "https://lsposed.crowdin.com/lsposed"

@Immutable
internal data class SettingsUiState(
    val versionSubtitle: String,
    val binderAlive: Boolean,
    val isParasitic: Boolean,
    val isDebugBuild: Boolean,
    val showDoH: Boolean,
    val dohEnabled: Boolean,
    val languageLabels: List<String>,
    val selectedLangIndex: Int,
    val showTranslators: Boolean,
    val translatorsText: String,
    val channelTexts: List<String>,
    val selectedChannelIndex: Int,
    val verboseLogEnabled: Boolean,
    val dexObfuscateEnabled: Boolean,
    val statusNotificationEnabled: Boolean,
    val showHiddenIconsEnabled: Boolean,
    val frameworkLoaded: Boolean,
)

@Immutable
internal class SettingsActions(
    val onOpenThemeSettings: () -> Unit,
    val onSelectLanguage: (Int) -> Unit,
    val onCopyTranslators: () -> Unit,
    val onOpenTranslation: () -> Unit,
    val onToggleDoH: (Boolean) -> Unit,
    val onSelectChannel: (Int) -> Unit,
    val onOpenInlineHooks: () -> Unit,
    val onToggleDisableVerboseLog: (Boolean) -> Unit,
    val onToggleDexObfuscate: (Boolean) -> Unit,
    val onToggleStatusNotification: (Boolean) -> Unit,
    val onToggleShowHiddenIcons: (Boolean) -> Unit,
    val onBackup: () -> Unit,
    val onRestore: () -> Unit,
    val onOpenAbout: () -> Unit,
)

/**
 * 设置页共享状态与业务层：按当前 [UiMode] 分发到 [SettingsMiuix] 或 [SettingsMaterial]。
 */
@Composable
fun SettingsScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val themeState = LocalAppThemeState.current
    val navController = LocalNavController.current
    val activityActions = LocalActivityActions.current
    val snackbarController = LocalMainSnackbarController.current
    val coroutineScope = rememberCoroutineScope()
    val prefs = remember { App.getPreferences() }

    val binderAlive = remember { ConfigManager.isBinderAlive() }
    val dns = remember { App.getOkHttpClient().dns as? CloudflareDNS }
    val showDoH = remember(dns) { dns != null && dns.noProxy }

    var dohEnabled by remember { mutableStateOf(prefs.getBoolean("doh", false)) }
    var currentLang by remember { mutableStateOf(prefs.getString("language", LANG_SYSTEM) ?: LANG_SYSTEM) }

    val channelTexts = stringArrayResource(R.array.update_channel_texts).toList()
    val channelValues = stringArrayResource(R.array.update_channel_values).toList()
    var currentChannel by remember {
        mutableStateOf(
            prefs.getString("update_channel", channelValues.firstOrNull() ?: "CHANNEL_STABLE")
                ?: "CHANNEL_STABLE",
        )
    }

    var verboseLogEnabled by remember { mutableStateOf(false) }
    var dexObfuscateEnabled by remember { mutableStateOf(true) }
    var statusNotificationEnabled by remember { mutableStateOf(false) }
    var showHiddenIconsEnabled by remember { mutableStateOf(true) }
    var frameworkLoaded by remember { mutableStateOf(false) }

    // 异步读取框架实时开关状态，避免主线程 IPC 阻塞
    LaunchedEffect(binderAlive) {
        if (!binderAlive) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            val verbose = ConfigManager.isVerboseLogEnabled()
            val dexObf = ConfigManager.isDexObfuscateEnabled()
            val notif = ConfigManager.enableStatusNotification()
            val showHidden = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    Settings.Global.getInt(context.contentResolver, "show_hidden_icon_apps_enabled", 1) != 0
                }.getOrDefault(true)
            } else {
                true
            }
            booleanArrayOf(verbose, dexObf, notif, showHidden)
        }
        verboseLogEnabled = loaded[0]
        dexObfuscateEnabled = loaded[1]
        statusNotificationEnabled = loaded[2]
        showHiddenIconsEnabled = loaded[3]
        frameworkLoaded = true
    }

    val followSystemLabel = stringResource(R.string.color_mode_system)
    val languageValues = remember { LangList.LOCALES.toList() }
    val languageLabels = remember(languageValues, followSystemLabel) {
        languageValues.map { tag ->
            if (tag == LANG_SYSTEM) {
                followSystemLabel
            } else {
                val locale = Locale.forLanguageTag(tag)
                HtmlCompat.fromHtml(locale.getDisplayName(locale), HtmlCompat.FROM_HTML_MODE_LEGACY)
                    .toString()
            }
        }
    }
    val selectedLangIndex = languageValues.indexOf(currentLang).coerceAtLeast(0)
    val selectedChannelIndex = channelValues.indexOf(currentChannel).coerceAtLeast(0)

    val translatorsText = remember(context) {
        HtmlCompat.fromHtml(context.getString(R.string.translators), HtmlCompat.FROM_HTML_MODE_LEGACY)
            .toString()
    }
    val showTranslators = translatorsText.isNotBlank() && translatorsText != "null"

    val uiState = SettingsUiState(
        versionSubtitle = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        binderAlive = binderAlive,
        isParasitic = App.isParasitic,
        isDebugBuild = BuildConfig.DEBUG,
        showDoH = showDoH,
        dohEnabled = dohEnabled,
        languageLabels = languageLabels,
        selectedLangIndex = selectedLangIndex,
        showTranslators = showTranslators,
        translatorsText = translatorsText,
        channelTexts = channelTexts,
        selectedChannelIndex = selectedChannelIndex,
        verboseLogEnabled = verboseLogEnabled,
        dexObfuscateEnabled = dexObfuscateEnabled,
        statusNotificationEnabled = statusNotificationEnabled,
        showHiddenIconsEnabled = showHiddenIconsEnabled,
        frameworkLoaded = frameworkLoaded,
    )

    val actions = remember(
        context,
        prefs,
        dns,
        languageValues,
        currentLang,
        channelValues,
        currentChannel,
        translatorsText,
    ) {
        SettingsActions(
            onOpenThemeSettings = { navController.push(Route.ThemeSettings) },
            onSelectLanguage = { index ->
                val newTag = languageValues.getOrNull(index) ?: return@SettingsActions
                if (newTag == currentLang) return@SettingsActions
                currentLang = newTag
                prefs.edit().putString("language", newTag).apply()
                val app = App.getInstance()
                val locale = App.getLocale(newTag)
                val res = app.resources
                val config = res.configuration
                config.setLocale(locale)
                Locale.setDefault(locale)
                @Suppress("DEPRECATION")
                res.updateConfiguration(config, res.displayMetrics)
                activityActions.restartActivity()
            },
            onCopyTranslators = {
                activityActions.copyToClipboard(
                    context.getString(R.string.settings_translation_contributors),
                    translatorsText,
                )
                coroutineScope.launch {
                    snackbarController.show(context.getString(R.string.copied_to_clipboard))
                }
            },
            onOpenTranslation = { activityActions.openUrl(CROWDIN_URL) },
            onToggleDoH = { checked ->
                dohEnabled = checked
                prefs.edit().putBoolean("doh", checked).apply()
                dns?.DoH = checked
                coroutineScope.launch {
                    withContext(Dispatchers.IO) {
                        App.getOkHttpClient().connectionPool.evictAll()
                    }
                }
            },
            onSelectChannel = { index ->
                val newChannel = channelValues.getOrNull(index) ?: return@SettingsActions
                if (newChannel == currentChannel) return@SettingsActions
                currentChannel = newChannel
                prefs.edit().putString("update_channel", newChannel).apply()
                RepoLoader.getInstance().updateLatestVersion(newChannel)
            },
            onOpenInlineHooks = { navController.push(Route.InlineHookApps) },
            onToggleDisableVerboseLog = { disableVerbose ->
                val targetVerbose = !disableVerbose
                verboseLogEnabled = targetVerbose
                coroutineScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        ConfigManager.setVerboseLogEnabled(targetVerbose)
                    }
                    if (!ok) {
                        verboseLogEnabled = !targetVerbose
                    }
                }
            },
            onToggleDexObfuscate = { enabled ->
                dexObfuscateEnabled = enabled
                coroutineScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        ConfigManager.setDexObfuscateEnabled(enabled)
                    }
                    if (ok) {
                        val rebootClicked = snackbarController.show(
                            message = context.getString(R.string.reboot_required),
                            actionLabel = context.getString(R.string.reboot),
                        )
                        if (rebootClicked) {
                            withContext(Dispatchers.IO) { ConfigManager.reboot() }
                        }
                    } else {
                        dexObfuscateEnabled = !enabled
                    }
                }
            },
            onToggleStatusNotification = { enabled ->
                statusNotificationEnabled = enabled
                coroutineScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        ConfigManager.setEnableStatusNotification(enabled)
                    }
                    if (!ok) {
                        statusNotificationEnabled = !enabled
                    }
                }
            },
            onToggleShowHiddenIcons = { show ->
                showHiddenIconsEnabled = show
                coroutineScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        ConfigManager.setHiddenIcon(!show)
                    }
                    if (!ok) {
                        showHiddenIconsEnabled = !show
                    }
                }
            },
            onBackup = {
                val fileName = "LSPosed_${LocalDateTime.now()}.lsp"
                activityActions.launchBackup(fileName) { uri ->
                    coroutineScope.launch {
                        val error = withContext(Dispatchers.IO) {
                            runCatching { BackupUtils.backup(uri) }.exceptionOrNull()
                        }
                        val msg = if (error == null) {
                            context.getString(R.string.settings_backup)
                        } else {
                            context.getString(
                                R.string.settings_backup_failed2,
                                error.message ?: error.toString(),
                            )
                        }
                        snackbarController.show(msg)
                    }
                }
            },
            onRestore = {
                activityActions.launchRestore { uri ->
                    coroutineScope.launch {
                        val error = withContext(Dispatchers.IO) {
                            runCatching { BackupUtils.restore(uri) }.exceptionOrNull()
                        }
                        val msg = if (error == null) {
                            context.getString(R.string.settings_restore)
                        } else {
                            context.getString(
                                R.string.settings_restore_failed2,
                                error.message ?: error.toString(),
                            )
                        }
                        snackbarController.show(msg)
                    }
                }
            },
            onOpenAbout = { navController.push(Route.About) },
        )
    }

    when (themeState.uiMode) {
        UiMode.Miuix -> SettingsMiuix(
            contentPadding = contentPadding,
            state = uiState,
            actions = actions,
        )
        UiMode.Material -> SettingsMaterial(
            contentPadding = contentPadding,
            state = uiState,
            actions = actions,
        )
    }
}
