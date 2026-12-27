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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import org.lsposed.manager.ui.compose.components.ExpressiveConfirmDialog
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.ExpressiveSectionTitle
import org.lsposed.manager.ui.compose.components.ExpressiveSmallTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveStatusBadge
import org.lsposed.manager.ui.compose.components.MaterialArrowItem
import org.lsposed.manager.ui.compose.components.MaterialDropdownItem
import org.lsposed.manager.ui.compose.components.MaterialSwitchItem
import org.lsposed.manager.ui.compose.components.SegmentedListGroup
import org.lsposed.manager.ui.compose.components.SegmentedListItemRow
import org.lsposed.manager.ui.compose.components.TonalCard
import org.lsposed.manager.ui.compose.theme.AccentColorOption
import org.lsposed.manager.ui.compose.theme.AppThemeManager
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import kotlin.math.roundToInt

/**
 * 主题设置 Material 3 Expressive 皮肤视图。
 * 隐藏 Miuix 专属的模糊与液态玻璃底栏项，并在 API 31+ 动态壁纸模式下自动收起手动色板与风格选项。
 */
@Composable
internal fun ThemeSettingsMaterial(
    state: ThemeSettingsUiState,
    actions: ThemeSettingsActions,
) {
    val themeState = state.themeState
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    ExpressiveScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            ExpressiveSmallTopAppBar(
                title = stringResource(R.string.settings_theme_settings),
                onBack = actions.onBack,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // 顶部实时预览区
            item(key = "header_preview") {
                ExpressiveSectionTitle(text = stringResource(R.string.theme_preview_title))
            }
            item(key = "card_preview") {
                MaterialThemeLivePreviewCard(modifier = Modifier.padding(horizontal = 16.dp))
            }

            // 界面风格（最顶部独立设置项）
            item(key = "spacer_ui_style") {
                Spacer(modifier = Modifier.height(10.dp))
            }
            item(key = "group_ui_style") {
                SegmentedListGroup {
                    MaterialDropdownItem(
                        index = 0,
                        count = 1,
                        items = state.uiModeLabels,
                        selectedIndex = state.selectedUiModeIndex,
                        onSelectedIndexChange = actions.onSelectUiMode,
                        title = stringResource(R.string.settings_ui_style),
                        summary = stringResource(R.string.settings_ui_style_summary),
                        leadingIcon = Icons.Rounded.Style,
                    )
                }
            }

            // 深浅与色彩分组
            item(key = "header_colors") {
                ExpressiveSectionTitle(text = stringResource(R.string.settings_group_theme))
            }
            item(key = "group_colors") {
                val count = if (state.supportsDynamicWallpaper) 3 else 2
                SegmentedListGroup {
                    MaterialDropdownItem(
                        index = 0,
                        count = count,
                        items = state.darkModeLabels,
                        selectedIndex = state.selectedDarkModeIndex,
                        onSelectedIndexChange = actions.onSelectDarkMode,
                        title = stringResource(R.string.settings_dark_mode),
                        leadingIcon = Icons.Rounded.ColorLens,
                    )
                    MaterialSwitchItem(
                        index = 1,
                        count = count,
                        checked = themeState.pureBlack,
                        onCheckedChange = actions.onTogglePureBlack,
                        title = stringResource(R.string.settings_pure_black),
                        summary = stringResource(R.string.settings_pure_black_summary),
                        leadingIcon = Icons.Rounded.DarkMode,
                    )
                    if (state.supportsDynamicWallpaper) {
                        MaterialSwitchItem(
                            index = 2,
                            count = count,
                            checked = themeState.isMonetMode,
                            onCheckedChange = actions.onToggleMonet,
                            title = stringResource(R.string.settings_dynamic_wallpaper_color),
                            summary = stringResource(R.string.settings_dynamic_wallpaper_color_summary),
                            leadingIcon = Icons.Rounded.Palette,
                        )
                    }
                }
            }

            // 开启系统壁纸取色（API 31+）时隐藏手动色板与调色板风格，仅显示简洁提示
            if (state.showWallpaperHint) {
                item(key = "wallpaper_hint") {
                    Text(
                        text = stringResource(R.string.settings_monet_wallpaper_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
            }

            // 17 色强调色网格选择器
            if (state.showAccentGrid) {
                item(key = "header_accent") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 24.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        ExpressiveSectionTitle(
                            text = stringResource(R.string.settings_accent_color),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(state.selectedAccentLabelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                }
                item(key = "card_accent") {
                    TonalCard(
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

            // 调色板风格（MaterialKolor 支持的 9 项，排除 Cmf）与色彩规范
            if (state.showPaletteAndSpec) {
                item(key = "header_advanced") {
                    ExpressiveSectionTitle(text = stringResource(R.string.theme_advanced_colors))
                }
                item(key = "group_advanced") {
                    SegmentedListGroup {
                        MaterialDropdownItem(
                            index = 0,
                            count = 2,
                            items = state.paletteLabels,
                            selectedIndex = state.selectedPaletteIndex,
                            onSelectedIndexChange = actions.onSelectPaletteStyle,
                            title = stringResource(R.string.settings_palette_style),
                            leadingIcon = Icons.Rounded.AutoAwesome,
                        )
                        MaterialDropdownItem(
                            index = 1,
                            count = 2,
                            items = state.colorSpecLabels,
                            selectedIndex = state.selectedSpecIndex,
                            onSelectedIndexChange = actions.onSelectColorSpec,
                            title = stringResource(R.string.settings_color_spec),
                            leadingIcon = Icons.Rounded.Tune,
                        )
                    }
                }
            }

            // 显示与交互分组（隐藏 Miuix 专属的模糊与液态玻璃底栏）
            item(key = "header_interaction") {
                ExpressiveSectionTitle(text = stringResource(R.string.settings_group_interaction))
            }
            item(key = "group_interaction") {
                val count = if (state.predictiveBackSupported) 4 else 3
                var idx = 0
                SegmentedListGroup {
                    MaterialSwitchItem(
                        index = idx++,
                        count = count,
                        checked = themeState.enableNavigationBadge,
                        onCheckedChange = actions.onToggleNavigationBadge,
                        title = stringResource(R.string.settings_enable_navigation_badge),
                        summary = stringResource(R.string.settings_enable_navigation_badge_summary),
                        leadingIcon = Icons.Rounded.NotificationsActive,
                    )
                    MaterialArrowItem(
                        index = idx++,
                        count = count,
                        title = stringResource(R.string.settings_page_scale),
                        summary = stringResource(R.string.settings_page_scale_summary, state.scalePercent),
                        leadingIcon = Icons.Rounded.ZoomIn,
                        onClick = actions.onOpenScaleDialog,
                    )
                    MaterialSwitchItem(
                        index = idx++,
                        count = count,
                        checked = themeState.enableSwipeDismiss,
                        onCheckedChange = actions.onToggleSwipeDismiss,
                        title = stringResource(R.string.settings_swipe_dismiss),
                        summary = stringResource(R.string.settings_swipe_dismiss_summary),
                        leadingIcon = Icons.Rounded.Swipe,
                    )
                    if (state.predictiveBackSupported) {
                        MaterialSwitchItem(
                            index = idx,
                            count = count,
                            checked = themeState.enablePredictiveBack,
                            onCheckedChange = actions.onTogglePredictiveBack,
                            title = stringResource(R.string.settings_predictive_back),
                            summary = stringResource(R.string.settings_predictive_back_summary),
                            leadingIcon = Icons.Rounded.Gesture,
                        )
                    }
                }
            }

            // 恢复默认
            item(key = "spacer_reset") {
                Spacer(modifier = Modifier.height(14.dp))
            }
            item(key = "group_reset") {
                SegmentedListGroup {
                    SegmentedListItemRow(
                        index = 0,
                        count = 1,
                        title = stringResource(R.string.theme_reset_default),
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = actions.onOpenResetConfirm,
                    )
                }
            }
        }
    }

    // 页面缩放弹窗（使用 STABLE rememberSliderState + Slider(state = ...) 避免废弃警告）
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
private fun MaterialThemeLivePreviewCard(modifier: Modifier = Modifier) {
    val semantic = LocalSemanticColors.current
    var sampleChecked by remember { mutableStateOf(true) }

    TonalCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ColorLens,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_preview_sample_card),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.theme_preview_sample_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = sampleChecked,
                    onCheckedChange = { sampleChecked = it },
                )
            }

            // 容器层级色块条
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MaterialPreviewColorBar(MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MaterialPreviewColorBar(MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
                MaterialPreviewColorBar(MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f))
                MaterialPreviewColorBar(MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f))
                MaterialPreviewColorBar(MaterialTheme.colorScheme.surfaceContainerHighest, Modifier.weight(1f))
            }

            // 徽章与按钮预览
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveStatusBadge(
                        text = stringResource(R.string.activated),
                        containerColor = semantic.successCardBg,
                        contentColor = semantic.successCardContent,
                    )
                    ExpressiveStatusBadge(
                        text = "LSPosed",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                FilledTonalButton(onClick = { sampleChecked = !sampleChecked }) {
                    Text(text = stringResource(R.string.enabled))
                }
            }
        }
    }
}

@Composable
private fun MaterialPreviewColorBar(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(24.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color),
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
                                    imageVector = Icons.Rounded.Check,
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
