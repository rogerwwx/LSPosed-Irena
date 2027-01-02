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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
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
import org.lsposed.manager.ui.compose.components.LSPosedConfirmDialog
import org.lsposed.manager.ui.compose.components.LSPosedSmallTopAppBar
import org.lsposed.manager.ui.compose.components.rememberSafeBackdrop
import org.lsposed.manager.ui.compose.theme.AccentColorOption
import org.lsposed.manager.ui.compose.theme.AppThemeManager
import org.lsposed.manager.ui.compose.theme.DarkThemeMode
import org.lsposed.manager.ui.compose.theme.LocalAppBackdrop
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private val ClassicXiaomiBlue = Color(0xFF406EFF)

/**
 * 主题设置 Miuix 皮肤视图（严格对齐官方 `ThemeSettingsScreenMiuix` 4 分组 + 顶部双列手机插画预览，
 * 且保留「界面风格」开关）。
 */
@Composable
internal fun ThemeSettingsMiuix(
    state: ThemeSettingsUiState,
    actions: ThemeSettingsActions,
) {
    val themeState = state.themeState
    val backdrop = rememberSafeBackdrop(themeState.enableBlur)
    val scrollBehavior = MiuixScrollBehavior()
    val systemDark = isSystemInDarkTheme()

    val isDarkSelected = when (themeState.darkThemeMode) {
        DarkThemeMode.Light -> false
        DarkThemeMode.Dark -> true
        DarkThemeMode.System -> systemDark
    }
    val previewAccentColor = if (themeState.isMonetMode) {
        themeState.effectiveKeyColor ?: MiuixTheme.colorScheme.primary
    } else {
        ClassicXiaomiBlue
    }

    CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
        Scaffold(
            topBar = {
                LSPosedSmallTopAppBar(
                    title = stringResource(R.string.settings_theme_settings),
                    onBack = actions.onBack,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { innerPadding ->
            val listModifier = Modifier
                .fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                .nestedScroll(scrollBehavior.nestedScrollConnection)

            LazyColumn(
                modifier = listModifier,
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Group 1: 顶部独有双列迷你手机插画预览（浅色 / 深色）
                item(key = "themePreviews") {
                    ThemeModePreviews(
                        isDarkSelected = isDarkSelected,
                        accentColor = previewAccentColor,
                        pureBlack = themeState.pureBlack,
                        onSelectLight = { actions.onSelectDarkMode(1) },
                        onSelectDark = { actions.onSelectDarkMode(2) },
                    )
                }

                // Group 2: 色彩偏好（单张纯净无左侧图标 Miuix Card）
                item(key = "themePreferences") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        OverlayDropdownPreference(
                            items = state.uiModeLabels,
                            selectedIndex = state.selectedUiModeIndex,
                            title = stringResource(R.string.settings_ui_style),
                            summary = stringResource(R.string.settings_ui_style_summary),
                            onSelectedIndexChange = actions.onSelectUiMode,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        OverlayDropdownPreference(
                            items = state.darkModeLabels,
                            selectedIndex = state.selectedDarkModeIndex,
                            title = stringResource(R.string.settings_dark_mode),
                            onSelectedIndexChange = actions.onSelectDarkMode,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = themeState.isMonetMode,
                            onCheckedChange = actions.onToggleMonet,
                            title = stringResource(R.string.settings_enable_monet),
                            summary = stringResource(R.string.settings_enable_monet_summary),
                        )

                        // 仅当开启 Monet 时显示 17 色强调色网格
                        if (state.showAccentGrid) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_accent_color),
                                    style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                                )
                                Text(
                                    text = stringResource(state.selectedAccentLabelRes),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            }
                            MiuixAccentColorGrid(
                                selectedKey = themeState.keyColorIndex,
                                defaultLabelRes = state.defaultAccentLabelRes,
                                onSelect = actions.onSelectAccentKey,
                            )
                        }

                        if (state.showWallpaperHint) {
                            Text(
                                text = stringResource(R.string.settings_monet_wallpaper_hint),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                            )
                        }

                        // 仅当开启 Monet 且选了自定义强调色时显示调色板风格（10 种）+ 色彩规范
                        if (state.showPaletteAndSpec) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            OverlayDropdownPreference(
                                items = state.paletteLabels,
                                selectedIndex = state.selectedPaletteIndex,
                                title = stringResource(R.string.settings_palette_style),
                                onSelectedIndexChange = actions.onSelectPaletteStyle,
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            OverlayDropdownPreference(
                                items = state.colorSpecLabels,
                                selectedIndex = state.selectedSpecIndex,
                                title = stringResource(R.string.settings_color_spec),
                                onSelectedIndexChange = actions.onSelectColorSpec,
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = themeState.pureBlack,
                            onCheckedChange = actions.onTogglePureBlack,
                            title = stringResource(R.string.settings_pure_black),
                            summary = stringResource(R.string.settings_pure_black_summary),
                        )
                    }
                }

                // Group 3: 界面（模糊 + 界面缩放）
                item(key = "interfaceHeader") {
                    SmallTitle(text = stringResource(R.string.settings_group_interaction))
                }
                item(key = "interface") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        SwitchPreference(
                            checked = state.blurSupported && themeState.enableBlur,
                            onCheckedChange = actions.onToggleEnableBlur,
                            title = stringResource(R.string.settings_enable_blur),
                            summary = stringResource(R.string.settings_enable_blur_summary),
                            enabled = state.blurSupported,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = stringResource(R.string.settings_page_scale),
                            summary = stringResource(R.string.settings_page_scale_summary, state.scalePercent),
                            onClick = actions.onOpenScaleDialog,
                        )
                    }
                }

                // Group 4: 导航（液态玻璃底栏 + 导航栏角标 + 侧滑返回 + 预测性返回）
                item(key = "navigationHeader") {
                    SmallTitle(text = stringResource(R.string.settings_group_bottom_bar))
                }
                item(key = "navigation") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        SwitchPreference(
                            checked = themeState.glassBottomBar,
                            onCheckedChange = actions.onToggleGlassBottomBar,
                            title = stringResource(R.string.settings_glass_bottom_bar),
                            summary = stringResource(R.string.settings_glass_bottom_bar_summary),
                            enabled = state.blurSupported,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = themeState.enableNavigationBadge,
                            onCheckedChange = actions.onToggleNavigationBadge,
                            title = stringResource(R.string.settings_enable_navigation_badge),
                            summary = stringResource(R.string.settings_enable_navigation_badge_summary),
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = themeState.enableSwipeDismiss,
                            onCheckedChange = actions.onToggleSwipeDismiss,
                            title = stringResource(R.string.settings_swipe_dismiss),
                            summary = stringResource(R.string.settings_swipe_dismiss_summary),
                        )
                        if (state.predictiveBackSupported) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(
                                checked = themeState.enablePredictiveBack,
                                onCheckedChange = actions.onTogglePredictiveBack,
                                title = stringResource(R.string.settings_predictive_back),
                                summary = stringResource(R.string.settings_predictive_back_summary),
                            )
                        }
                    }
                }

                // 底部独立恢复默认卡
                item(key = "reset") {
                    Spacer(modifier = Modifier.height(2.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = actions.onOpenResetConfirm,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.theme_reset_default),
                                style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.Medium),
                                color = MiuixTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            // 界面缩放弹窗（80% - 110%）
            OverlayDialog(
                show = state.showScaleDialog,
                title = stringResource(R.string.settings_page_scale),
                onDismissRequest = actions.onDismissScaleDialog,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "${(state.draftScale * 100f).roundToInt()}%",
                        style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.Bold),
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Slider(
                        value = state.draftScale,
                        onValueChange = actions.onDraftScaleChange,
                        valueRange = AppThemeManager.MIN_PAGE_SCALE..AppThemeManager.MAX_PAGE_SCALE,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "80%",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Text(
                            text = "100%",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.clickable { actions.onDraftScaleChange(1.0f) },
                        )
                        Text(
                            text = "110%",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = actions.onDismissScaleDialog,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColors(),
                        )
                        TextButton(
                            text = stringResource(android.R.string.ok),
                            onClick = actions.onConfirmScale,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }

            LSPosedConfirmDialog(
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
    }
}

/**
 * 顶部双列浅色 / 深色迷你手机预览卡（对齐官方 `ThemeModePreviews`）。
 */
@Composable
private fun ThemeModePreviews(
    isDarkSelected: Boolean,
    accentColor: Color,
    pureBlack: Boolean,
    onSelectLight: () -> Unit,
    onSelectDark: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ThemeModePreviewItem(
            label = stringResource(R.string.color_mode_light),
            selected = !isDarkSelected,
            dark = false,
            accentColor = accentColor,
            pureBlack = pureBlack,
            onClick = onSelectLight,
            modifier = Modifier.weight(1f),
        )
        ThemeModePreviewItem(
            label = stringResource(R.string.color_mode_dark),
            selected = isDarkSelected,
            dark = true,
            accentColor = accentColor,
            pureBlack = pureBlack,
            onClick = onSelectDark,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ThemeModePreviewItem(
    label: String,
    selected: Boolean,
    dark: Boolean,
    accentColor: Color,
    pureBlack: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (selected) {
        MiuixTheme.colorScheme.primary
    } else {
        Color.Transparent
    }
    val labelColor = if (selected) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    }

    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .border(width = 2.5.dp, color = borderColor, shape = RoundedCornerShape(22.dp))
                .padding(4.dp),
        ) {
            ThemeModeIllustration(
                dark = dark,
                accentColor = accentColor,
                pureBlack = pureBlack,
            )
        }
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = labelColor,
        )
    }
}

/**
 * 迷你手机界面矢量插画：包含状态栏、顶栏、Hero 状态卡、列表卡片行与悬浮胶囊底栏。
 */
@Composable
private fun ThemeModeIllustration(
    dark: Boolean,
    accentColor: Color,
    pureBlack: Boolean,
) {
    val screenBg = when {
        dark && pureBlack -> Color.Black
        dark -> Color(0xFF101012)
        else -> Color(0xFFF3F4F6)
    }
    val cardBg = when {
        dark && pureBlack -> Color(0xFF141414)
        dark -> Color(0xFF1E1E22)
        else -> Color.White
    }
    val inkPrimary = if (dark) Color.White.copy(alpha = 0.85f) else Color(0xFF1A1C1E)
    val inkSecondary = if (dark) Color.White.copy(alpha = 0.25f) else Color(0xFF1A1C1E).copy(alpha = 0.16f)
    val statusCardBg = if (dark) {
        Color(0xFF1A3825)
    } else {
        Color(0xFFDFFAE4)
    }
    val statusAccent = if (dark) Color(0xFF4ADE80) else Color(0xFF146C38)
    val navBarBg = when {
        dark && pureBlack -> Color(0xFF1C1C1C).copy(alpha = 0.92f)
        dark -> Color(0xFF28282E).copy(alpha = 0.92f)
        else -> Color.White.copy(alpha = 0.92f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.72f)
            .clip(RoundedCornerShape(18.dp))
            .background(screenBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            // 模拟状态栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(inkSecondary),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(inkSecondary),
                    )
                    Box(
                        modifier = Modifier
                            .width(10.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(inkSecondary),
                    )
                }
            }

            // 模拟顶栏标题
            Box(
                modifier = Modifier
                    .padding(top = 4.dp, bottom = 2.dp)
                    .width(46.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(inkPrimary.copy(alpha = 0.78f)),
            )

            // 模拟 Hero 状态卡
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(statusCardBg)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(statusAccent.copy(alpha = 0.8f)),
                    )
                    Box(
                        modifier = Modifier
                            .width(52.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(statusAccent.copy(alpha = 0.4f)),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(statusAccent.copy(alpha = 0.18f)),
                )
            }

            // 模拟列表卡片
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(cardBg)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(2) { rowIdx ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (rowIdx == 0) accentColor.copy(alpha = 0.85f)
                                        else inkSecondary,
                                    ),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(if (rowIdx == 0) 40.dp else 32.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(inkPrimary.copy(alpha = 0.55f)),
                                )
                                Box(
                                    modifier = Modifier
                                        .width(26.dp)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(inkSecondary),
                                )
                            }
                        }
                        if (rowIdx == 0) {
                            // 模拟高亮开关
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(accentColor),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(end = 2.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color.White),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 模拟底部悬浮胶囊导航栏
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.92f)
                .height(18.dp)
                .clip(CircleShape)
                .background(navBarBg)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(4) { idx ->
                    Box(
                        modifier = Modifier
                            .width(if (idx == 0) 14.dp else 6.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(if (idx == 0) accentColor else inkSecondary),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixAccentColorGrid(
    selectedKey: Int,
    defaultLabelRes: Int,
    onSelect: (Int) -> Unit,
) {
    val rows = remember { AccentColorOption.entries.chunked(6) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            .size(40.dp)
                            .clip(CircleShape)
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        width = 2.5.dp,
                                        color = MiuixTheme.colorScheme.primary,
                                        shape = CircleShape,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { onSelect(option.key) }
                            .padding(3.5.dp),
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
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
                repeat(6 - rowItems.size) {
                    Spacer(modifier = Modifier.size(40.dp))
                }
            }
        }
    }
}
