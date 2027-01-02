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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SwipeLeft
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.CombinedScaffoldPaddingValues
import org.lsposed.manager.ui.compose.components.ExpressiveConfirmDialog
import org.lsposed.manager.ui.compose.components.ExpressiveLargeTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.MaterialArrowItem
import org.lsposed.manager.ui.compose.components.MaterialDropdownItem
import org.lsposed.manager.ui.compose.components.MaterialSwitchItem
import org.lsposed.manager.ui.compose.components.SegmentedColumn
import org.lsposed.manager.ui.compose.components.SegmentedListGroup
import org.lsposed.manager.ui.compose.components.SegmentedListItemRow
import org.lsposed.manager.ui.compose.components.TonalCard
import org.lsposed.manager.ui.compose.theme.AccentColorOption
import org.lsposed.manager.ui.compose.theme.AppThemeManager
import kotlin.math.roundToInt

/**
 * 主题设置 Material 3 Expressive 皮肤视图（严格对齐官方 `ThemeSettingsScreenMaterial`：
 * 无插画预览卡，紧凑 `SegmentedColumn` + `Icons.Filled.*` 左侧图标；
 * 按用户确认保留「界面风格」与「纯黑深色主题」开关）。
 */
@Composable
internal fun ThemeSettingsMaterial(
    state: ThemeSettingsUiState,
    actions: ThemeSettingsActions,
) {
    val themeState = state.themeState
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var accentGridExpanded by remember { mutableStateOf(true) }

    ExpressiveScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            ExpressiveLargeTopAppBar(
                title = stringResource(R.string.settings_theme_settings),
                onBack = actions.onBack,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = CombinedScaffoldPaddingValues(
                scaffoldPadding = innerPadding,
                extraTop = 8.dp,
                extraBottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 主体紧凑分段列表（无插画预览卡）
            item(key = "group_theme_core") {
                val count = 3 +
                    (if (state.supportsDynamicWallpaper) 1 else 0) +
                    (if (state.showAccentGrid) 1 else 0)
                var idx = 0

                SegmentedColumn {
                    SegmentedListGroup {
                        MaterialDropdownItem(
                            index = idx++,
                            count = count,
                            items = state.uiModeLabels,
                            selectedIndex = state.selectedUiModeIndex,
                            onSelectedIndexChange = actions.onSelectUiMode,
                            title = stringResource(R.string.settings_ui_style),
                            summary = stringResource(R.string.settings_ui_style_summary),
                            leadingIcon = Icons.Filled.Dashboard,
                        )
                        MaterialDropdownItem(
                            index = idx++,
                            count = count,
                            items = state.darkModeLabels,
                            selectedIndex = state.selectedDarkModeIndex,
                            onSelectedIndexChange = actions.onSelectDarkMode,
                            title = stringResource(R.string.settings_dark_mode),
                            leadingIcon = Icons.Filled.Bedtime,
                        )
                        MaterialSwitchItem(
                            index = idx++,
                            count = count,
                            checked = themeState.pureBlack,
                            onCheckedChange = actions.onTogglePureBlack,
                            title = stringResource(R.string.settings_pure_black),
                            summary = stringResource(R.string.settings_pure_black_summary),
                            leadingIcon = Icons.Filled.DarkMode,
                        )
                        if (state.supportsDynamicWallpaper) {
                            MaterialSwitchItem(
                                index = idx++,
                                count = count,
                                checked = themeState.isMonetMode,
                                onCheckedChange = actions.onToggleMonet,
                                title = stringResource(R.string.settings_dynamic_wallpaper_color),
                                summary = stringResource(R.string.settings_dynamic_wallpaper_color_summary),
                                leadingIcon = Icons.Filled.ColorLens,
                            )
                        }
                        if (state.showAccentGrid) {
                            MaterialArrowItem(
                                index = idx,
                                count = count,
                                title = stringResource(R.string.settings_accent_color),
                                summary = stringResource(state.selectedAccentLabelRes),
                                leadingIcon = Icons.Filled.Palette,
                                onClick = { accentGridExpanded = !accentGridExpanded },
                            )
                        }
                    }
                }
            }

            // 17 色强调色板网格（16.dp 圆角 TonalCard）
            if (state.showAccentGrid) {
                item(key = "accent_grid_card") {
                    AnimatedVisibility(visible = accentGridExpanded) {
                        TonalCard(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            MaterialAccentColorGrid(
                                selectedKey = themeState.keyColorIndex,
                                defaultLabelRes = state.defaultAccentLabelRes,
                                onSelect = actions.onSelectAccentKey,
                            )
                        }
                    }
                }
            }

            // 开启壁纸动态取色（API 31+）时的简洁提示
            if (state.showWallpaperHint) {
                item(key = "wallpaper_hint") {
                    Text(
                        text = stringResource(R.string.settings_monet_wallpaper_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            }

            // 调色板风格（9 种排除 Cmf）、色彩规范与显示/导航交互项
            item(key = "group_theme_options") {
                val count = (if (state.showPaletteAndSpec) 2 else 0) +
                    3 +
                    (if (state.predictiveBackSupported) 1 else 0)
                var idx = 0

                SegmentedColumn {
                    SegmentedListGroup {
                        if (state.showPaletteAndSpec) {
                            MaterialDropdownItem(
                                index = idx++,
                                count = count,
                                items = state.paletteLabels,
                                selectedIndex = state.selectedPaletteIndex,
                                onSelectedIndexChange = actions.onSelectPaletteStyle,
                                title = stringResource(R.string.settings_palette_style),
                                leadingIcon = Icons.Filled.AutoAwesome,
                            )
                            MaterialDropdownItem(
                                index = idx++,
                                count = count,
                                items = state.colorSpecLabels,
                                selectedIndex = state.selectedSpecIndex,
                                onSelectedIndexChange = actions.onSelectColorSpec,
                                title = stringResource(R.string.settings_color_spec),
                                leadingIcon = Icons.Filled.Tune,
                            )
                        }
                        MaterialArrowItem(
                            index = idx++,
                            count = count,
                            title = stringResource(R.string.settings_page_scale),
                            summary = stringResource(R.string.settings_page_scale_summary, state.scalePercent),
                            leadingIcon = Icons.Filled.ZoomIn,
                            onClick = actions.onOpenScaleDialog,
                        )
                        MaterialSwitchItem(
                            index = idx++,
                            count = count,
                            checked = themeState.enableNavigationBadge,
                            onCheckedChange = actions.onToggleNavigationBadge,
                            title = stringResource(R.string.settings_enable_navigation_badge),
                            summary = stringResource(R.string.settings_enable_navigation_badge_summary),
                            leadingIcon = Icons.Filled.Notifications,
                        )
                        MaterialSwitchItem(
                            index = idx++,
                            count = count,
                            checked = themeState.enableSwipeDismiss,
                            onCheckedChange = actions.onToggleSwipeDismiss,
                            title = stringResource(R.string.settings_swipe_dismiss),
                            summary = stringResource(R.string.settings_swipe_dismiss_summary),
                            leadingIcon = Icons.Filled.SwipeLeft,
                        )
                        if (state.predictiveBackSupported) {
                            MaterialSwitchItem(
                                index = idx,
                                count = count,
                                checked = themeState.enablePredictiveBack,
                                onCheckedChange = actions.onTogglePredictiveBack,
                                title = stringResource(R.string.settings_predictive_back),
                                summary = stringResource(R.string.settings_predictive_back_summary),
                                leadingIcon = Icons.Filled.Gesture,
                            )
                        }
                    }
                }
            }

            // 底部独立恢复默认项（isError = true）
            item(key = "group_reset") {
                SegmentedColumn {
                    SegmentedListGroup {
                        SegmentedListItemRow(
                            index = 0,
                            count = 1,
                            title = stringResource(R.string.theme_reset_default),
                            isError = true,
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Filled.RestartAlt,
                                    contentDescription = null,
                                )
                            },
                            onClick = actions.onOpenResetConfirm,
                        )
                    }
                }
            }
        }
    }

    // 页面缩放弹窗（保留已验证编译通过的 Slider 实现）
    if (state.showScaleDialog) {
        MaterialScaleDialog(
            initialScale = state.draftScale,
            onDraftScaleChange = actions.onDraftScaleChange,
            onConfirm = actions.onConfirmScale,
            onDismiss = actions.onDismissScaleDialog,
        )
    }

    ExpressiveConfirmDialog(
        show = state.showResetConfirm,
        title = stringResource(R.string.theme_reset_default),
        summary = stringResource(R.string.settings_theme_settings_summary),
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = actions.onConfirmReset,
        onDismiss = actions.onDismissResetConfirm,
    )
}

@Composable
private fun MaterialScaleDialog(
    initialScale: Float,
    onDraftScaleChange: (Float) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var currentScale by remember(initialScale) {
        mutableFloatStateOf(
            initialScale.coerceIn(AppThemeManager.MIN_PAGE_SCALE, AppThemeManager.MAX_PAGE_SCALE),
        )
    }

    val percent = ((currentScale * 100f).roundToInt())
        .coerceIn(
            (AppThemeManager.MIN_PAGE_SCALE * 100f).roundToInt(),
            (AppThemeManager.MAX_PAGE_SCALE * 100f).roundToInt(),
        )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.settings_page_scale)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Spacer(modifier = Modifier.height(12.dp))
                @Suppress("DEPRECATION")
                Slider(
                    value = currentScale,
                    onValueChange = { value ->
                        val snapped = ((value * 100f).roundToInt() / 100f)
                            .coerceIn(AppThemeManager.MIN_PAGE_SCALE, AppThemeManager.MAX_PAGE_SCALE)
                        currentScale = snapped
                        onDraftScaleChange(snapped)
                    },
                    valueRange = AppThemeManager.MIN_PAGE_SCALE..AppThemeManager.MAX_PAGE_SCALE,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "80%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "100%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            currentScale = 1.0f
                            onDraftScaleChange(1.0f)
                        },
                    )
                    Text(
                        text = "110%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(text = stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun MaterialAccentColorGrid(
    selectedKey: Int,
    defaultLabelRes: Int,
    onSelect: (Int) -> Unit,
) {
    val rows = remember { AccentColorOption.entries.chunked(6) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                rowItems.forEach { option ->
                    val swatchColor = option.seedColor ?: AccentColorOption.DefaultSeedPreview
                    val isSelected = option.key == selectedKey
                    val checkTint = if (swatchColor.luminance() > 0.5f) Color.Black else Color.White
                    val labelRes = if (option.key == AccentColorOption.Default.key) {
                        defaultLabelRes
                    } else {
                        option.nameRes
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        width = 2.5.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { onSelect(option.key) }
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(swatchColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = stringResource(labelRes),
                                    tint = checkTint,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                repeat(6 - rowItems.size) {
                    Spacer(modifier = Modifier.size(44.dp))
                }
            }
        }
    }
}
