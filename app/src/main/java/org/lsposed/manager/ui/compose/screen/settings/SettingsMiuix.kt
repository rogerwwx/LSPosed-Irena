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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.LSPosedTopAppBar
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * 设置页 Miuix 皮肤视图（对齐官方 HyperOS 原生设置风：纯净无左侧图标分组卡片）。
 */
@Composable
internal fun SettingsMiuix(
    contentPadding: PaddingValues,
    state: SettingsUiState,
    actions: SettingsActions,
) {
    val scrollBehavior = MiuixScrollBehavior()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
        LSPosedTopAppBar(
            title = stringResource(R.string.Settings),
            subtitle = state.versionSubtitle,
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
            // 主题与语言
            item(key = "header_appearance") {
                SmallTitle(text = stringResource(R.string.settings_group_theme))
            }
            item(key = "card_appearance") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.settings_theme_settings),
                        summary = stringResource(R.string.settings_theme_settings_summary),
                        onClick = actions.onOpenThemeSettings,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    OverlayDropdownPreference(
                        items = state.languageLabels,
                        selectedIndex = state.selectedLangIndex,
                        title = stringResource(R.string.settings_language),
                        onSelectedIndexChange = actions.onSelectLanguage,
                    )
                    if (state.showTranslators) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = stringResource(R.string.settings_translation_contributors),
                            summary = state.translatorsText,
                            onClick = actions.onCopyTranslators,
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ArrowPreference(
                        title = stringResource(R.string.settings_translation),
                        summary = stringResource(
                            R.string.settings_translation_summary,
                            stringResource(R.string.app_name),
                        ),
                        onClick = actions.onOpenTranslation,
                    )
                }
            }

            // 网络与仓库
            item(key = "header_network_repo") {
                SmallTitle(text = stringResource(R.string.settings_group_repo))
            }
            item(key = "card_network_repo") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    if (state.showDoH) {
                        SwitchPreference(
                            checked = state.dohEnabled,
                            onCheckedChange = actions.onToggleDoH,
                            title = stringResource(R.string.dns_over_http),
                            summary = stringResource(R.string.dns_over_http_summary),
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                    OverlayDropdownPreference(
                        items = state.channelTexts,
                        selectedIndex = state.selectedChannelIndex,
                        title = stringResource(R.string.settings_update_channel),
                        onSelectedIndexChange = actions.onSelectChannel,
                    )
                }
            }

            // 框架设置（仅 binderAlive 时显示）
            if (state.binderAlive) {
                item(key = "header_framework") {
                    SmallTitle(text = stringResource(R.string.settings_group_framework))
                }
                item(key = "card_framework") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = stringResource(R.string.inline_hooks_title),
                            summary = stringResource(R.string.inline_hooks_summary),
                            onClick = actions.onOpenInlineHooks,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = !state.verboseLogEnabled,
                            onCheckedChange = actions.onToggleDisableVerboseLog,
                            title = stringResource(R.string.settings_disable_verbose_log),
                            summary = stringResource(R.string.settings_disable_verbose_log_summary),
                            enabled = !state.isDebugBuild && state.frameworkLoaded,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = state.dexObfuscateEnabled,
                            onCheckedChange = actions.onToggleDexObfuscate,
                            title = stringResource(R.string.settings_xposed_api_call_protection),
                            summary = stringResource(R.string.settings_xposed_api_call_protection_summary),
                            enabled = state.frameworkLoaded,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = state.statusNotificationEnabled,
                            onCheckedChange = actions.onToggleStatusNotification,
                            title = stringResource(R.string.settings_enable_status_notification),
                            summary = stringResource(R.string.settings_enable_status_notification_summary),
                            enabled = state.frameworkLoaded,
                        )
                        if (!state.isParasitic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(
                                checked = state.showHiddenIconsEnabled,
                                onCheckedChange = actions.onToggleShowHiddenIcons,
                                title = stringResource(R.string.settings_show_hidden_icon_apps_enabled),
                                summary = stringResource(R.string.settings_show_hidden_icon_apps_enabled_summary),
                                enabled = state.frameworkLoaded,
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
                            onClick = actions.onBackup,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = stringResource(R.string.settings_restore),
                            summary = stringResource(R.string.settings_restore_summery),
                            onClick = actions.onRestore,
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
                        summary = state.versionSubtitle,
                        onClick = actions.onOpenAbout,
                    )
                }
            }
        }
    }
}
