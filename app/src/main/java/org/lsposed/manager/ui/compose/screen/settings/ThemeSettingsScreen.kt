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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.theme.AccentColorOption
import org.lsposed.manager.ui.compose.theme.AppThemeManager
import org.lsposed.manager.ui.compose.theme.AppThemeState
import org.lsposed.manager.ui.compose.theme.DarkThemeMode
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.UiMode
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import kotlin.math.roundToInt

@Immutable
internal data class ThemeSettingsUiState(
    val themeState: AppThemeState,
    val uiModeLabels: List<String>,
    val selectedUiModeIndex: Int,
    val darkModeLabels: List<String>,
    val selectedDarkModeIndex: Int,
    val supportsDynamicWallpaper: Boolean,
    val blurSupported: Boolean,
    val predictiveBackSupported: Boolean,
    val showAccentGrid: Boolean,
    val showPaletteAndSpec: Boolean,
    val showWallpaperHint: Boolean,
    val defaultAccentLabelRes: Int,
    val selectedAccentLabelRes: Int,
    val paletteLabels: List<String>,
    val selectedPaletteIndex: Int,
    val colorSpecLabels: List<String>,
    val selectedSpecIndex: Int,
    val scalePercent: Int,
    val showScaleDialog: Boolean,
    val draftScale: Float,
    val showResetConfirm: Boolean,
)

@Immutable
internal class ThemeSettingsActions(
    val onBack: () -> Unit,
    val onSelectUiMode: (Int) -> Unit,
    val onSelectDarkMode: (Int) -> Unit,
    val onTogglePureBlack: (Boolean) -> Unit,
    val onToggleMonet: (Boolean) -> Unit,
    val onSelectAccentKey: (Int) -> Unit,
    val onSelectPaletteStyle: (Int) -> Unit,
    val onSelectColorSpec: (Int) -> Unit,
    val onToggleEnableBlur: (Boolean) -> Unit,
    val onToggleGlassBottomBar: (Boolean) -> Unit,
    val onToggleNavigationBadge: (Boolean) -> Unit,
    val onOpenScaleDialog: () -> Unit,
    val onDraftScaleChange: (Float) -> Unit,
    val onConfirmScale: () -> Unit,
    val onDismissScaleDialog: () -> Unit,
    val onToggleSwipeDismiss: (Boolean) -> Unit,
    val onTogglePredictiveBack: (Boolean) -> Unit,
    val onOpenResetConfirm: () -> Unit,
    val onConfirmReset: () -> Unit,
    val onDismissResetConfirm: () -> Unit,
)

/**
 * 主题设置共享状态与选项构建层：
 * 按 [UiMode] 严格对齐真实着色引擎，只展示当前皮肤下真正生效的选项。
 */
@Composable
fun ThemeSettingsScreen() {
    val themeState = LocalAppThemeState.current
    val navController = LocalNavController.current
    val isMaterial = themeState.uiMode == UiMode.Material
    val supportsDynamicWallpaper = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val predictiveBackSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    var showScaleDialog by remember { mutableStateOf(false) }
    var draftScale by remember { mutableFloatStateOf(themeState.pageScale) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val uiModes = remember { listOf(UiMode.Miuix, UiMode.Material) }
    val uiModeLabels = listOf(
        stringResource(R.string.ui_mode_miuix),
        stringResource(R.string.ui_mode_material),
    )
    val selectedUiModeIndex = uiModes.indexOf(themeState.uiMode).coerceAtLeast(0)

    val darkModes = remember { listOf(DarkThemeMode.System, DarkThemeMode.Light, DarkThemeMode.Dark) }
    val darkModeLabels = listOf(
        stringResource(R.string.color_mode_system),
        stringResource(R.string.color_mode_light),
        stringResource(R.string.color_mode_dark),
    )
    val selectedDarkModeIndex = darkModes.indexOf(themeState.darkThemeMode).coerceAtLeast(0)

    // Miuix 支持全部 10 种调色板；MaterialKolor 5.0.1 仅支持 9 种（不含 Cmf）
    val paletteStyles = remember(isMaterial) {
        if (isMaterial) {
            ThemePaletteStyle.entries.filter { it != ThemePaletteStyle.Cmf }
        } else {
            ThemePaletteStyle.entries.toList()
        }
    }
    val paletteLabels = remember(paletteStyles) {
        paletteStyles.map(::paletteDisplayLabel)
    }
    val effectivePaletteForHighlight = if (isMaterial && themeState.paletteStyle == ThemePaletteStyle.Cmf) {
        ThemePaletteStyle.TonalSpot
    } else {
        themeState.paletteStyle
    }
    val selectedPaletteIndex = paletteStyles.indexOf(effectivePaletteForHighlight).coerceAtLeast(0)

    val colorSpecs = remember { listOf(ThemeColorSpec.Spec2021, ThemeColorSpec.Spec2025) }
    val colorSpecLabels = listOf(
        stringResource(R.string.theme_spec_2021),
        stringResource(R.string.theme_spec_2025),
    )
    val selectedSpecIndex = colorSpecs.indexOf(themeState.colorSpec).coerceAtLeast(0)

    // 严格按各皮肤真实着色引擎控制可见性，避免无效选项
    val showAccentGrid: Boolean
    val showPaletteAndSpec: Boolean
    val showWallpaperHint: Boolean
    val defaultAccentLabelRes: Int

    if (isMaterial) {
        val usingSystemWallpaper = themeState.isMonetMode && supportsDynamicWallpaper
        showAccentGrid = !usingSystemWallpaper
        showPaletteAndSpec = !usingSystemWallpaper
        showWallpaperHint = usingSystemWallpaper
        defaultAccentLabelRes = R.string.accent_default
    } else {
        showAccentGrid = themeState.isMonetMode
        showPaletteAndSpec = themeState.isMonetMode && themeState.effectiveKeyColor != null
        showWallpaperHint = themeState.isMonetMode && themeState.effectiveKeyColor == null
        defaultAccentLabelRes = R.string.accent_default_wallpaper
    }

    val selectedAccentLabelRes = if (themeState.keyColorIndex == AccentColorOption.Default.key) {
        defaultAccentLabelRes
    } else {
        themeState.accentOption.nameRes
    }

    val uiState = ThemeSettingsUiState(
        themeState = themeState,
        uiModeLabels = uiModeLabels,
        selectedUiModeIndex = selectedUiModeIndex,
        darkModeLabels = darkModeLabels,
        selectedDarkModeIndex = selectedDarkModeIndex,
        supportsDynamicWallpaper = supportsDynamicWallpaper,
        blurSupported = blurSupported,
        predictiveBackSupported = predictiveBackSupported,
        showAccentGrid = showAccentGrid,
        showPaletteAndSpec = showPaletteAndSpec,
        showWallpaperHint = showWallpaperHint,
        defaultAccentLabelRes = defaultAccentLabelRes,
        selectedAccentLabelRes = selectedAccentLabelRes,
        paletteLabels = paletteLabels,
        selectedPaletteIndex = selectedPaletteIndex,
        colorSpecLabels = colorSpecLabels,
        selectedSpecIndex = selectedSpecIndex,
        scalePercent = (themeState.pageScale * 100f).roundToInt(),
        showScaleDialog = showScaleDialog,
        draftScale = draftScale,
        showResetConfirm = showResetConfirm,
    )

    val actions = remember(uiModes, darkModes, paletteStyles, colorSpecs, themeState.pageScale, draftScale) {
        ThemeSettingsActions(
            onBack = { navController.pop() },
            onSelectUiMode = { index ->
                uiModes.getOrNull(index)?.let { AppThemeManager.setUiMode(it) }
            },
            onSelectDarkMode = { index ->
                darkModes.getOrNull(index)?.let { AppThemeManager.setDarkThemeMode(it) }
            },
            onTogglePureBlack = { AppThemeManager.setPureBlack(it) },
            onToggleMonet = { AppThemeManager.setMonetEnabled(it) },
            onSelectAccentKey = { AppThemeManager.setKeyColorIndex(it) },
            onSelectPaletteStyle = { index ->
                paletteStyles.getOrNull(index)?.let { AppThemeManager.setPaletteStyle(it) }
            },
            onSelectColorSpec = { index ->
                colorSpecs.getOrNull(index)?.let { AppThemeManager.setColorSpec(it) }
            },
            onToggleEnableBlur = { AppThemeManager.setEnableBlur(it) },
            onToggleGlassBottomBar = { AppThemeManager.setGlassBottomBar(it) },
            onToggleNavigationBadge = { AppThemeManager.setEnableNavigationBadge(it) },
            onOpenScaleDialog = {
                draftScale = themeState.pageScale
                showScaleDialog = true
            },
            onDraftScaleChange = { value ->
                draftScale = ((value * 100f).roundToInt() / 100f)
                    .coerceIn(AppThemeManager.MIN_PAGE_SCALE, AppThemeManager.MAX_PAGE_SCALE)
            },
            onConfirmScale = {
                AppThemeManager.setPageScale(draftScale)
                showScaleDialog = false
            },
            onDismissScaleDialog = { showScaleDialog = false },
            onToggleSwipeDismiss = { AppThemeManager.setEnableSwipeDismiss(it) },
            onTogglePredictiveBack = { AppThemeManager.setEnablePredictiveBack(it) },
            onOpenResetConfirm = { showResetConfirm = true },
            onConfirmReset = {
                AppThemeManager.resetToDefaults()
                showResetConfirm = false
            },
            onDismissResetConfirm = { showResetConfirm = false },
        )
    }

    when (themeState.uiMode) {
        UiMode.Miuix -> ThemeSettingsMiuix(state = uiState, actions = actions)
        UiMode.Material -> ThemeSettingsMaterial(state = uiState, actions = actions)
    }
}

private fun paletteDisplayLabel(style: ThemePaletteStyle): String = when (style) {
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
