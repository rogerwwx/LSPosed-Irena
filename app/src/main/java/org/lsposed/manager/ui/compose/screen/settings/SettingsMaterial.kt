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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.CombinedScaffoldPaddingValues
import org.lsposed.manager.ui.compose.components.ExpressiveLargeTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.MaterialArrowItem
import org.lsposed.manager.ui.compose.components.MaterialDropdownItem
import org.lsposed.manager.ui.compose.components.MaterialSwitchItem
import org.lsposed.manager.ui.compose.components.SegmentedColumn
import org.lsposed.manager.ui.compose.components.SegmentedListGroup

/**
 * 设置页 Material 3 Expressive 皮肤视图（对齐官方 `SettingsScreenMaterial`：
 * `LargeFlexibleTopAppBar` + `SegmentedColumn` 分段列表 + 全量 `Icons.Filled.*` 左侧图标）。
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
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ExpressiveLargeTopAppBar(
                title = stringResource(R.string.nav_settings),
                subtitle = state.versionSubtitle,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = CombinedScaffoldPaddingValues(
                scaffoldPadding = innerPadding,
                extraTop = 4.dp,
                bottomPadding = contentPadding,
                extraBottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 主题与语言
            item(key = "group_appearance") {
                SegmentedColumn(title = stringResource(R.string.settings_group_theme)) {
                    val count = if (state.showTranslators) 4 else 3
                    var idx = 0
                    SegmentedListGroup {
                        MaterialArrowItem(
                            index = idx++,
                            count = count,
                            title = stringResource(R.string.settings_theme_settings),
                            summary = stringResource(R.string.settings_theme_settings_summary),
                            leadingIcon = Icons.Filled.Palette,
                            onClick = actions.onOpenThemeSettings,
                        )
                        MaterialDropdownItem(
                            index = idx++,
                            count = count,
                            items = state.languageLabels,
                            selectedIndex = state.selectedLangIndex,
                            onSelectedIndexChange = actions.onSelectLanguage,
                            title = stringResource(R.string.settings_language),
                            leadingIcon = Icons.Filled.Language,
                        )
                        if (state.showTranslators) {
                            MaterialArrowItem(
                                index = idx++,
                                count = count,
                                title = stringResource(R.string.settings_translation_contributors),
                                summary = state.translatorsText,
                                leadingIcon = Icons.Filled.Groups,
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
                            leadingIcon = Icons.Filled.Translate,
                            onClick = actions.onOpenTranslation,
                        )
                    }
                }
            }

            // 网络与仓库
            item(key = "group_network_repo") {
                SegmentedColumn(title = stringResource(R.string.settings_group_repo)) {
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
                                leadingIcon = Icons.Filled.Dns,
                            )
                        }
                        MaterialDropdownItem(
                            index = idx,
                            count = count,
                            items = state.channelTexts,
                            selectedIndex = state.selectedChannelIndex,
                            onSelectedIndexChange = actions.onSelectChannel,
                            title = stringResource(R.string.settings_update_channel),
                            leadingIcon = Icons.Filled.Update,
                        )
                    }
                }
            }

            // 框架设置（仅 binderAlive 时显示）
            if (state.binderAlive) {
                item(key = "group_framework") {
                    SegmentedColumn(title = stringResource(R.string.settings_group_framework)) {
                        val showHiddenToggle = !state.isParasitic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                        val count = if (showHiddenToggle) 5 else 4
                        var idx = 0
                        SegmentedListGroup {
                            MaterialArrowItem(
                                index = idx++,
                                count = count,
                                title = stringResource(R.string.inline_hooks_title),
                                summary = stringResource(R.string.inline_hooks_summary),
                                leadingIcon = Icons.Filled.CleaningServices,
                                onClick = actions.onOpenInlineHooks,
                            )
                            MaterialSwitchItem(
                                index = idx++,
                                count = count,
                                checked = !state.verboseLogEnabled,
                                onCheckedChange = actions.onToggleDisableVerboseLog,
                                title = stringResource(R.string.settings_disable_verbose_log),
                                summary = stringResource(R.string.settings_disable_verbose_log_summary),
                                leadingIcon = Icons.Filled.Description,
                                enabled = !state.isDebugBuild && state.frameworkLoaded,
                            )
                            MaterialSwitchItem(
                                index = idx++,
                                count = count,
                                checked = state.dexObfuscateEnabled,
                                onCheckedChange = actions.onToggleDexObfuscate,
                                title = stringResource(R.string.settings_xposed_api_call_protection),
                                summary = stringResource(R.string.settings_xposed_api_call_protection_summary),
                                leadingIcon = Icons.Filled.Lock,
                                enabled = state.frameworkLoaded,
                            )
                            MaterialSwitchItem(
                                index = idx++,
                                count = count,
                                checked = state.statusNotificationEnabled,
                                onCheckedChange = actions.onToggleStatusNotification,
                                title = stringResource(R.string.settings_enable_status_notification),
                                summary = stringResource(R.string.settings_enable_status_notification_summary),
                                leadingIcon = Icons.Filled.Notifications,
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
                                    leadingIcon = Icons.Filled.Visibility,
                                    enabled = state.frameworkLoaded,
                                )
                            }
                        }
                    }
                }

                // 备份与还原
                item(key = "group_backup") {
                    SegmentedColumn(title = stringResource(R.string.settings_backup_and_restore)) {
                        SegmentedListGroup {
                            MaterialArrowItem(
                                index = 0,
                                count = 2,
                                title = stringResource(R.string.settings_backup),
                                summary = stringResource(R.string.settings_backup_summery),
                                leadingIcon = Icons.Filled.Save,
                                onClick = actions.onBackup,
                            )
                            MaterialArrowItem(
                                index = 1,
                                count = 2,
                                title = stringResource(R.string.settings_restore),
                                summary = stringResource(R.string.settings_restore_summery),
                                leadingIcon = Icons.Filled.Restore,
                                onClick = actions.onRestore,
                            )
                        }
                    }
                }
            }

            // 关于
            item(key = "group_about") {
                SegmentedColumn(title = stringResource(R.string.About)) {
                    SegmentedListGroup {
                        MaterialArrowItem(
                            index = 0,
                            count = 1,
                            title = stringResource(R.string.About),
                            summary = state.versionSubtitle,
                            leadingIcon = Icons.Filled.Info,
                            onClick = actions.onOpenAbout,
                        )
                    }
                }
            }
        }
    }
}
