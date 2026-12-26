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
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import org.lsposed.manager.ui.compose.components.LSPosedConfirmDialog
import org.lsposed.manager.ui.compose.components.LSPosedSmallTopAppBar
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.components.rememberSafeBackdrop
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.theme.AccentColorOption
import org.lsposed.manager.ui.compose.theme.AppThemeManager
import org.lsposed.manager.ui.compose.theme.LocalAppBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import kotlin.math.roundToInt

@Composable
fun ThemeSettingsScreen() {
    val themeState = LocalAppThemeState.current
    val navController = LocalNavController.current
    val backdrop = rememberSafeBackdrop(themeState.enableBlur)
    val scrollBehavior = MiuixScrollBehavior()
    val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    var showScaleDialog by remember { mutableStateOf(false) }
    var draftScale by remember { mutableFloatStateOf(themeState.pageScale) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val colorModes = remember {
        listOf(
            ColorSchemeMode.System,
            ColorSchemeMode.Light,
            ColorSchemeMode.Dark,
            ColorSchemeMode.MonetSystem,
            ColorSchemeMode.MonetLight,
            ColorSchemeMode.MonetDark,
        )
    }
    val colorModeLabels = listOf(
        stringResource(R.string.color_mode_system),
        stringResource(R.string.color_mode_light),
        stringResource(R.string.color_mode_dark),
        stringResource(R.string.color_mode_monet_system),
        stringResource(R.string.color_mode_monet_light),
        stringResource(R.string.color_mode_monet_dark),
    )
    val selectedColorModeIndex = colorModes.indexOf(themeState.colorMode).coerceAtLeast(0)

    val paletteStyles = remember { ThemePaletteStyle.entries.toList() }
    val paletteLabels = remember(paletteStyles) {
        paletteStyles.map { style ->
            when (style) {
                ThemePaletteStyle.TonalSpot -> "Tonal Spot"
                ThemePaletteStyle.Neutral -> "Neutral"
                ThemePaletteStyle.Vibrant -> "Vibrant"
                ThemePaletteStyle.Expressive -> "Expressive"
                ThemePaletteStyle.Rainbow -> "Rainbow"
                ThemePaletteStyle.FruitSalad -> "Fruit Salad"
                ThemePaletteStyle.Monochrome -> "Monochrome"
                ThemePaletteStyle.Fidelity -> "Fidelity"
                ThemePaletteStyle.Content -> "Content"
                ThemePaletteStyle.Cmf -> "CMF"
            }
        }
    }
    val selectedPaletteIndex = paletteStyles.indexOf(themeState.paletteStyle).coerceAtLeast(0)

    val colorSpecs = remember { listOf(ThemeColorSpec.Spec2021, ThemeColorSpec.Spec2025) }
    val colorSpecLabels = listOf(
        stringResource(R.string.theme_spec_2021),
        stringResource(R.string.theme_spec_2025),
    )
    val selectedSpecIndex = colorSpecs.indexOf(themeState.colorSpec).coerceAtLeast(0)

    val scalePercent = (themeState.pageScale * 100f).roundToInt()

    CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
        Scaffold(
            topBar = {
                LSPosedSmallTopAppBar(
                    title = stringResource(R.string.settings_theme_settings),
                    onBack = { navController.pop() },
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 实时主题预览区
                item(key = "header_preview") {
                    SmallTitle(text = stringResource(R.string.theme_preview_title))
                }
                item(key = "card_preview") {
                    ThemeLivePreviewCard()
                }

                // 色彩模式与纯黑背景
                item(key = "header_colors") {
                    SmallTitle(text = stringResource(R.string.settings_group_theme))
                }
                item(key = "card_colors") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        OverlayDropdownPreference(
                            items = colorModeLabels,
                            selectedIndex = selectedColorModeIndex,
                            title = stringResource(R.string.settings_color_mode),
                            startAction = {
                                ThemeItemIcon(Icons.Rounded.ColorLens)
                            },
                            onSelectedIndexChange = { index ->
                                colorModes.getOrNull(index)?.let { AppThemeManager.setColorMode(it) }
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = themeState.pureBlack,
                            onCheckedChange = { AppThemeManager.setPureBlack(it) },
                            title = stringResource(R.string.settings_pure_black),
                            summary = stringResource(R.string.settings_pure_black_summary),
                            startAction = {
                                ThemeItemIcon(Icons.Rounded.DarkMode)
                            },
                        )
                    }
                }

                // 官方 17 色强调色网格选择器
                item(key = "header_accent") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SmallTitle(
                            text = stringResource(R.string.settings_accent_color),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(themeState.accentOption.nameRes),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
                item(key = "card_accent") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        AccentColorGrid(
                            selectedKey = themeState.keyColorIndex,
                            onSelect = { AppThemeManager.setKeyColorIndex(it) },
                        )
                    }
                }

                // 高级 Monet 配色（动态模式或自定义种子色时展示）
                if (themeState.isMonetMode || themeState.effectiveKeyColor != null) {
                    item(key = "header_advanced") {
                        SmallTitle(text = stringResource(R.string.theme_advanced_colors))
                    }
                    item(key = "card_advanced") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            OverlayDropdownPreference(
                                items = paletteLabels,
                                selectedIndex = selectedPaletteIndex,
                                title = stringResource(R.string.settings_palette_style),
                                startAction = {
                                    ThemeItemIcon(Icons.Rounded.AutoAwesome)
                                },
                                onSelectedIndexChange = { index ->
                                    paletteStyles.getOrNull(index)?.let { AppThemeManager.setPaletteStyle(it) }
                                },
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            OverlayDropdownPreference(
                                items = colorSpecLabels,
                                selectedIndex = selectedSpecIndex,
                                title = stringResource(R.string.settings_color_spec),
                                startAction = {
                                    ThemeItemIcon(Icons.Rounded.Tune)
                                },
                                onSelectedIndexChange = { index ->
                                    colorSpecs.getOrNull(index)?.let { AppThemeManager.setColorSpec(it) }
                                },
                            )
                        }
                    }
                }

                // 视觉与交互
                item(key = "header_visual") {
                    SmallTitle(text = stringResource(R.string.settings_group_bottom_bar))
                }
                item(key = "card_visual") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        SwitchPreference(
                            checked = blurSupported && themeState.enableBlur,
                            onCheckedChange = { AppThemeManager.setEnableBlur(it) },
                            title = stringResource(R.string.settings_enable_blur),
                            summary = stringResource(R.string.settings_enable_blur_summary),
                            enabled = blurSupported,
                            startAction = {
                                ThemeItemIcon(Icons.Rounded.BlurOn)
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = themeState.glassBottomBar,
                            onCheckedChange = { AppThemeManager.setGlassBottomBar(it) },
                            title = stringResource(R.string.settings_glass_bottom_bar),
                            summary = stringResource(R.string.settings_glass_bottom_bar_summary),
                            enabled = blurSupported,
                            startAction = {
                                ThemeItemIcon(Icons.Rounded.ViewCarousel)
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = themeState.enableNavigationBadge,
                            onCheckedChange = { AppThemeManager.setEnableNavigationBadge(it) },
                            title = stringResource(R.string.settings_enable_navigation_badge),
                            summary = stringResource(R.string.settings_enable_navigation_badge_summary),
                            startAction = {
                                ThemeItemIcon(Icons.Rounded.NotificationsActive)
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = stringResource(R.string.settings_page_scale),
                            summary = stringResource(R.string.settings_page_scale_summary, scalePercent),
                            startAction = {
                                ThemeItemIcon(Icons.Rounded.ZoomIn)
                            },
                            onClick = {
                                draftScale = themeState.pageScale
                                showScaleDialog = true
                            },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            checked = themeState.enableSwipeDismiss,
                            onCheckedChange = { AppThemeManager.setEnableSwipeDismiss(it) },
                            title = stringResource(R.string.settings_swipe_dismiss),
                            summary = stringResource(R.string.settings_swipe_dismiss_summary),
                            startAction = {
                                ThemeItemIcon(Icons.Rounded.Swipe)
                            },
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(
                                checked = themeState.enablePredictiveBack,
                                onCheckedChange = { AppThemeManager.setEnablePredictiveBack(it) },
                                title = stringResource(R.string.settings_predictive_back),
                                summary = stringResource(R.string.settings_predictive_back_summary),
                                startAction = {
                                    ThemeItemIcon(Icons.Rounded.Gesture)
                                },
                            )
                        }
                    }
                }

                // 恢复默认
                item(key = "spacer_reset") {
                    Spacer(modifier = Modifier.height(4.dp))
                }
                item(key = "card_reset") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = stringResource(R.string.theme_reset_default),
                            startAction = {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.error,
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .size(22.dp),
                                )
                            },
                            onClick = { showResetConfirm = true },
                        )
                    }
                }
            }

            // 页面缩放弹窗
            OverlayDialog(
                show = showScaleDialog,
                title = stringResource(R.string.settings_page_scale),
                onDismissRequest = { showScaleDialog = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "${(draftScale * 100f).roundToInt()}%",
                        style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.Bold),
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Slider(
                        value = draftScale,
                        onValueChange = { value ->
                            draftScale = ((value * 100f).roundToInt() / 100f)
                                .coerceIn(AppThemeManager.MIN_PAGE_SCALE, AppThemeManager.MAX_PAGE_SCALE)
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
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Text(
                            text = "100%",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.clickable { draftScale = 1.0f },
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
                            onClick = { showScaleDialog = false },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColors(),
                        )
                        TextButton(
                            text = stringResource(android.R.string.ok),
                            onClick = {
                                AppThemeManager.setPageScale(draftScale)
                                showScaleDialog = false
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }

            LSPosedConfirmDialog(
                show = showResetConfirm,
                title = stringResource(R.string.theme_reset_default),
                summary = stringResource(R.string.settings_theme_settings_summary),
                confirmText = stringResource(android.R.string.ok),
                dismissText = stringResource(android.R.string.cancel),
                isDestructive = true,
                onConfirm = {
                    AppThemeManager.resetToDefaults()
                    showResetConfirm = false
                },
                onDismiss = { showResetConfirm = false },
            )
        }
    }
}

@Composable
private fun ThemeLivePreviewCard() {
    val semantic = LocalSemanticColors.current
    var sampleChecked by remember { mutableStateOf(true) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MiuixTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ColorLens,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_preview_sample_card),
                        style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onSurfaceContainer,
                    )
                    Text(
                        text = stringResource(R.string.theme_preview_sample_summary),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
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
                PreviewColorBar(MiuixTheme.colorScheme.primary, Modifier.weight(1f))
                PreviewColorBar(MiuixTheme.colorScheme.primaryContainer, Modifier.weight(1f))
                PreviewColorBar(MiuixTheme.colorScheme.secondaryContainer, Modifier.weight(1f))
                PreviewColorBar(MiuixTheme.colorScheme.tertiaryContainer, Modifier.weight(1f))
                PreviewColorBar(MiuixTheme.colorScheme.surfaceContainerHighest, Modifier.weight(1f))
            }

            // 徽章与按钮预览
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadge(
                        text = stringResource(R.string.activated),
                        containerColor = semantic.successCardBg,
                        contentColor = semantic.successCardContent,
                    )
                    StatusBadge(
                        text = "LSPosed",
                        containerColor = MiuixTheme.colorScheme.primaryContainer,
                        contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                    )
                }
                TextButton(
                    text = stringResource(R.string.enabled),
                    onClick = { sampleChecked = !sampleChecked },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
private fun PreviewColorBar(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(color),
    )
}

@Composable
private fun AccentColorGrid(
    selectedKey: Int,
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
                    Box(
                        modifier = Modifier
                            .size(44.dp)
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
                                    contentDescription = stringResource(option.nameRes),
                                    tint = checkTint,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                // 补齐最后一行占位，保持左对齐均匀分布
                repeat(6 - rowItems.size) {
                    Spacer(modifier = Modifier.size(44.dp))
                }
            }
        }
    }
}

@Composable
private fun ThemeItemIcon(imageVector: androidx.compose.ui.graphics.vector.ImageVector) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = MiuixTheme.colorScheme.primary,
        modifier = Modifier
            .padding(end = 12.dp)
            .size(22.dp),
    )
}
