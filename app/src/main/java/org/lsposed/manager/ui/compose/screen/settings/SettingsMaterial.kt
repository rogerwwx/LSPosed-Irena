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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.ExpressiveLargeTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.ExpressiveSectionTitle
import org.lsposed.manager.ui.compose.components.MaterialArrowItem
import org.lsposed.manager.ui.compose.components.MaterialDropdownItem
import org.lsposed.manager.ui.compose.components.MaterialSwitchItem
import org.lsposed.manager.ui.compose.components.SegmentedListGroup

/**
 * 设置页 Material 3 Expressive 皮肤视图。
 */
@Composable
internal fun SettingsMaterial(
    contentPadding: PaddingValues,
    state: SettingsUiState,
    actions: SettingsActions,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    ExpressiveScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            ExpressiveLargeTopAppBar(
                title = stringResource(R.string.Settings),
                subtitle = state.versionSubtitle,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // 外观与通用
            item(key = "header_appearance") {
                ExpressiveSectionTitle(text = stringResource(R.string.settings_group_theme))
            }
            item(key = "group_appearance") {
                val count = if (state.showTranslators) 4 else 3
                var idx = 0
                SegmentedListGroup {
                    MaterialArrowItem(
                        index = idx++,
                        count = count,
                        title = stringResource(R.string.settings_theme_settings),
                        summary = stringResource(R.string.settings_theme_settings_summary),
                        leadingIcon = Icons.Rounded.Palette,
                        onClick = actions.onOpenThemeSettings,
                    )
                    MaterialDropdownItem(
                        index = idx++,
                        count = count,
                        items = state.languageLabels,
                        selectedIndex = state.selectedLangIndex,
                        onSelectedIndexChange = actions.onSelectLanguage,
                        title = stringResource(R.string.settings_language),
                        leadingIcon = Icons.Rounded.Language,
                    )
                    if (state.showTranslators) {
                        MaterialArrowItem(
                            index = idx++,
                            count = count,
                            title = stringResource(R.string.settings_translation_contributors),
                            summary = state.translatorsText,
                            leadingIcon = Icons.Rounded.Groups,
                            onClick = actions.onCopyTranslators,
                        )
                    }
                    MaterialArrowItem(
                        index = idx,
                        count = count,
                        title = stringResource(R.string.settings_translation),
                        summary = stringResource(
                            R.string.settings_translation_summary,
                            stringResource(R.string.app_name),
                        ),
                        leadingIcon = Icons.Rounded.Translate,
                        onClick = actions.onOpenTranslation,
                    )
                }
            }

            // 网络与仓库
            item(key = "header_network_repo") {
                ExpressiveSectionTitle(text = stringResource(R.string.settings_group_repo))
            }
            item(key = "group_network_repo") {
                val count = if (state.showDoH) 2 else 1
                var idx = 0
                SegmentedListGroup {
                    if (state.showDoH) {
                        MaterialSwitchItem(
                            index = idx++,
                            count = count,
                            checked = state.dohEnabled,
                            onCheckedChange = actions.onToggleDoH,
                            title = stringResource(R.string.dns_over_http),
                            summary = stringResource(R.string.dns_over_http_summary),
                            leadingIcon = Icons.Rounded.Dns,
                        )
                    }
                    MaterialDropdownItem(
                        index = idx,
                        count = count,
                        items = state.channelTexts,
                        selectedIndex = state.selectedChannelIndex,
                        onSelectedIndexChange = actions.onSelectChannel,
                        title = stringResource(R.string.settings_update_channel),
                        leadingIcon = Icons.Rounded.Update,
                    )
                }
            }

            // 框架设置（仅 binderAlive 时显示）
            if (state.binderAlive) {
                item(key = "header_framework") {
                    ExpressiveSectionTitle(text = stringResource(R.string.settings_group_framework))
                }
                item(key = "group_framework") {
                    val showHiddenToggle = !state.isParasitic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    val count = if (showHiddenToggle) 5 else 4
                    var idx = 0
                    SegmentedListGroup {
                        MaterialArrowItem(
                            index = idx++,
                            count = count,
                            title = stringResource(R.string.inline_hooks_title),
                            summary = stringResource(R.string.inline_hooks_summary),
                            leadingIcon = Icons.Rounded.SettingsBackupRestore,
                            onClick = actions.onOpenInlineHooks,
                        )
                        MaterialSwitchItem(
                            index = idx++,
                            count = count,
                            checked = !state.verboseLogEnabled,
                            onCheckedChange = actions.onToggleDisableVerboseLog,
                            title = stringResource(R.string.settings_disable_verbose_log),
                            summary = stringResource(R.string.settings_disable_verbose_log_summary),
                            leadingIcon = Icons.Rounded.SpeakerNotes,
                            enabled = !state.isDebugBuild && state.frameworkLoaded,
                        )
                        MaterialSwitchItem(
                            index = idx++,
                            count = count,
                            checked = state.dexObfuscateEnabled,
                            onCheckedChange = actions.onToggleDexObfuscate,
                            title = stringResource(R.string.settings_xposed_api_call_protection),
                            summary = stringResource(R.string.settings_xposed_api_call_protection_summary),
                            leadingIcon = Icons.Rounded.Shield,
                            enabled = state.frameworkLoaded,
                        )
                        MaterialSwitchItem(
                            index = idx++,
                            count = count,
                            checked = state.statusNotificationEnabled,
                            onCheckedChange = actions.onToggleStatusNotification,
                            title = stringResource(R.string.settings_enable_status_notification),
                            summary = stringResource(R.string.settings_enable_status_notification_summary),
                            leadingIcon = Icons.Rounded.Notifications,
                            enabled = state.frameworkLoaded,
                        )
                        if (showHiddenToggle) {
                            MaterialSwitchItem(
                                index = idx,
                                count = count,
                                checked = state.showHiddenIconsEnabled,
                                onCheckedChange = actions.onToggleShowHiddenIcons,
                                title = stringResource(R.string.settings_show_hidden_icon_apps_enabled),
                                summary = stringResource(R.string.settings_show_hidden_icon_apps_enabled_summary),
                                leadingIcon = Icons.Rounded.Visibility,
                                enabled = state.frameworkLoaded,
                            )
                        }
                    }
                }

                // 备份与还原
                item(key = "header_backup") {
                    ExpressiveSectionTitle(text = stringResource(R.string.settings_backup_and_restore))
                }
                item(key = "group_backup") {
                    SegmentedListGroup {
                        MaterialArrowItem(
                            index = 0,
                            count = 2,
                            title = stringResource(R.string.settings_backup),
                            summary = stringResource(R.string.settings_backup_summery),
                            leadingIcon = Icons.Rounded.Backup,
                            onClick = actions.onBackup,
                        )
                        MaterialArrowItem(
                            index = 1,
                            count = 2,
                            title = stringResource(R.string.settings_restore),
                            summary = stringResource(R.string.settings_restore_summery),
                            leadingIcon = Icons.Rounded.Restore,
                            onClick = actions.onRestore,
                        )
                    }
                }
            }

            // 关于
            item(key = "header_about") {
                ExpressiveSectionTitle(text = stringResource(R.string.About))
            }
            item(key = "group_about") {
                SegmentedListGroup {
                    MaterialArrowItem(
                        index = 0,
                        count = 1,
                        title = stringResource(R.string.About),
                        summary = state.versionSubtitle,
                        leadingIcon = Icons.Rounded.Info,
                        onClick = actions.onOpenAbout,
                    )
                }
            }
        }
    }
}
