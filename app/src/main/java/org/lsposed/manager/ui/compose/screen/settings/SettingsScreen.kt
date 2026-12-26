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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SpeakerNotes
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lsposed.manager.App
import org.lsposed.manager.BuildConfig
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import org.lsposed.manager.repo.RepoLoader
import org.lsposed.manager.ui.compose.components.LSPosedTopAppBar
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalMainSnackbarHostState
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.navigation.Route
import org.lsposed.manager.util.BackupUtils
import org.lsposed.manager.util.CloudflareDNS
import org.lsposed.manager.util.LangList
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarResult
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.LocalDateTime
import java.util.Locale

private const val LANG_SYSTEM = "SYSTEM"
private const val CROWDIN_URL = "https://lsposed.crowdin.com/lsposed"

@Composable
fun SettingsScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val activityActions = LocalActivityActions.current
    val snackbarHostState = LocalMainSnackbarHostState.current
    val coroutineScope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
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

    val translatorsText = remember {
        HtmlCompat.fromHtml(context.getString(R.string.translators), HtmlCompat.FROM_HTML_MODE_LEGACY)
            .toString()
    }
    val showTranslators = translatorsText.isNotBlank() && translatorsText != "null"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
        LSPosedTopAppBar(
            title = stringResource(R.string.Settings),
            subtitle = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            scrollBehavior = scrollBehavior,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 外观与通用
            item(key = "header_appearance") {
                SmallTitle(text = stringResource(R.string.settings_group_theme))
            }
            item(key = "card_appearance") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.settings_theme_settings),
                        summary = stringResource(R.string.settings_theme_settings_summary),
                        startAction = {
                            SettingIcon(Icons.Rounded.Palette)
                        },
                        onClick = { navController.push(Route.ThemeSettings) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    OverlayDropdownPreference(
                        items = languageLabels,
                        selectedIndex = selectedLangIndex,
                        title = stringResource(R.string.settings_language),
                        startAction = {
                            SettingIcon(Icons.Rounded.Language)
                        },
                        onSelectedIndexChange = { index ->
                            val newTag = languageValues.getOrNull(index) ?: return@OverlayDropdownPreference
                            if (newTag == currentLang) return@OverlayDropdownPreference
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
                    )
                    if (showTranslators) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = stringResource(R.string.settings_translation_contributors),
                            summary = translatorsText,
                            startAction = {
                                SettingIcon(Icons.Rounded.Groups)
                            },
                            onClick = {
                                activityActions.copyToClipboard(
                                    context.getString(R.string.settings_translation_contributors),
                                    translatorsText,
                                )
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(context.getString(R.string.copied_to_clipboard))
                                }
                            },
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = stringResource(R.string.settings_translation),
                        summary = stringResource(
                            R.string.settings_translation_summary,
                            stringResource(R.string.app_name),
                        ),
                        startAction = {
                            SettingIcon(Icons.Rounded.Translate)
                        },
                        onClick = { activityActions.openUrl(CROWDIN_URL) },
                    )
                }
            }

            // 网络与仓库
            item(key = "header_network_repo") {
                SmallTitle(text = stringResource(R.string.settings_group_repo))
            }
            item(key = "card_network_repo") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    if (showDoH) {
                        SwitchPreference(
                            checked = dohEnabled,
                            onCheckedChange = { checked ->
                                dohEnabled = checked
                                prefs.edit().putBoolean("doh", checked).apply()
                                dns?.DoH = checked
                                coroutineScope.launch {
                                    withContext(Dispatchers.IO) {
                                        App.getOkHttpClient().connectionPool.evictAll()
                                    }
                                }
                            },
                            title = stringResource(R.string.dns_over_http),
                            summary = stringResource(R.string.dns_over_http_summary),
                            startAction = {
                                SettingIcon(Icons.Rounded.Dns)
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                    OverlayDropdownPreference(
                        items = channelTexts,
                        selectedIndex = selectedChannelIndex,
                        title = stringResource(R.string.settings_update_channel),
                        startAction = {
                            SettingIcon(Icons.Rounded.Update)
                        },
                        onSelectedIndexChange = { index ->
                            val newChannel = channelValues.getOrNull(index) ?: return@OverlayDropdownPreference
                            if (newChannel == currentChannel) return@OverlayDropdownPreference
                            currentChannel = newChannel
                            prefs.edit().putString("update_channel", newChannel).apply()
                            RepoLoader.getInstance().updateLatestVersion(newChannel)
                        },
                    )
                }
            }

            // 框架设置（仅 binderAlive 时显示）
            if (binderAlive) {
                item(key = "header_framework") {
                    SmallTitle(text = stringResource(R.string.settings_group_framework))
                }
                item(key = "card_framework") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = stringResource(R.string.inline_hooks_title),
                            summary = stringResource(R.string.inline_hooks_summary),
                            startAction = {
                                SettingIcon(Icons.Rounded.SettingsBackupRestore)
                            },
                            onClick = { navController.push(Route.InlineHookApps) },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = !verboseLogEnabled,
                            onCheckedChange = { disableVerbose ->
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
                            title = stringResource(R.string.settings_disable_verbose_log),
                            summary = stringResource(R.string.settings_disable_verbose_log_summary),
                            enabled = !BuildConfig.DEBUG && frameworkLoaded,
                            startAction = {
                                SettingIcon(Icons.Rounded.SpeakerNotes)
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = dexObfuscateEnabled,
                            onCheckedChange = { enabled ->
                                dexObfuscateEnabled = enabled
                                coroutineScope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        ConfigManager.setDexObfuscateEnabled(enabled)
                                    }
                                    if (ok) {
                                        val result = snackbarHostState.showSnackbar(
                                            message = context.getString(R.string.reboot_required),
                                            actionLabel = context.getString(R.string.reboot),
                                            duration = SnackbarDuration.Long,
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            withContext(Dispatchers.IO) { ConfigManager.reboot() }
                                        }
                                    } else {
                                        dexObfuscateEnabled = !enabled
                                    }
                                }
                            },
                            title = stringResource(R.string.settings_xposed_api_call_protection),
                            summary = stringResource(R.string.settings_xposed_api_call_protection_summary),
                            enabled = frameworkLoaded,
                            startAction = {
                                SettingIcon(Icons.Rounded.Shield)
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = statusNotificationEnabled,
                            onCheckedChange = { enabled ->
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
                            title = stringResource(R.string.settings_enable_status_notification),
                            summary = stringResource(R.string.settings_enable_status_notification_summary),
                            enabled = frameworkLoaded,
                            startAction = {
                                SettingIcon(Icons.Rounded.Notifications)
                            },
                        )
                        if (!App.isParasitic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(
                                checked = showHiddenIconsEnabled,
                                onCheckedChange = { show ->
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
                                title = stringResource(R.string.settings_show_hidden_icon_apps_enabled),
                                summary = stringResource(R.string.settings_show_hidden_icon_apps_enabled_summary),
                                enabled = frameworkLoaded,
                                startAction = {
                                    SettingIcon(Icons.Rounded.Visibility)
                                },
                            )
                        }
                    }
                }

                // 备份与还原
                item(key = "header_backup") {
                    SmallTitle(text = stringResource(R.string.settings_backup_and_restore))
                }
                item(key = "card_backup") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = stringResource(R.string.settings_backup),
                            summary = stringResource(R.string.settings_backup_summery),
                            startAction = {
                                SettingIcon(Icons.Rounded.Backup)
                            },
                            onClick = {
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
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = stringResource(R.string.settings_restore),
                            summary = stringResource(R.string.settings_restore_summery),
                            startAction = {
                                SettingIcon(Icons.Rounded.Restore)
                            },
                            onClick = {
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
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            },
                        )
                    }
                }
            }

            // 关于
            item(key = "header_about") {
                SmallTitle(text = stringResource(R.string.About))
            }
            item(key = "card_about") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.About),
                        summary = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        startAction = {
                            SettingIcon(Icons.Rounded.Info)
                        },
                        onClick = { navController.push(Route.About) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingIcon(imageVector: androidx.compose.ui.graphics.vector.ImageVector) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = MiuixTheme.colorScheme.primary,
        modifier = Modifier
            .padding(end = 12.dp)
            .size(22.dp),
    )
}
