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

package org.lsposed.manager.ui.compose.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.materialkolor.rememberDynamicColorScheme
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * 与官方 HomeMiuix 对齐的状态语义色集合。
 */
@Immutable
data class LSPosedSemanticColors(
    val errorCardBg: Color,
    val errorCardContent: Color,
    val errorAccent: Color,
    val noticeCardBg: Color,
    val noticeCardContent: Color,
    val successCardBg: Color,
    val successCardContent: Color,
    val isDark: Boolean,
)

private val LightSemanticColors = LSPosedSemanticColors(
    errorCardBg = Color(0xFFF8E2E2),
    errorCardContent = Color(0xFFF72727),
    errorAccent = Color(0xFFF72727),
    noticeCardBg = Color(0xFFFFF0DB),
    noticeCardContent = Color(0xFF663C00),
    successCardBg = Color(0xFFE3F5EA),
    successCardContent = Color(0xFF146C38),
    isDark = false,
)

private val DarkSemanticColors = LSPosedSemanticColors(
    errorCardBg = Color(0xFF310808),
    errorCardContent = Color(0xFFF72727),
    errorAccent = Color(0xFFF72727),
    noticeCardBg = Color(0xFF3E2F1B),
    noticeCardContent = Color(0xFFF5A623),
    successCardBg = Color(0xFF102A1B),
    successCardContent = Color(0xFF4ADE80),
    isDark = true,
)

val LocalAppThemeState = staticCompositionLocalOf { AppThemeState() }

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

val LocalAppBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * 应用根级双皮肤主题容器（支持 Miuix 与 Material 3 Expressive）。
 * - 共享深浅色判定、`LocalAppThemeState`、`LocalSemanticColors`、`LocalDensity` 缩放与系统栏图标同步。
 * - Miuix 皮肤：完整保留 `ThemeController` + `MiuixTheme` 与 Monet + Pure Black 表面覆写。
 * - Material 皮肤：Android 12+ 壁纸动态取色或 MaterialKolor（显式传入 `specVersion`），
 *   并在纯黑深色模式下提供清晰的 OLED 层级色槽，外层包裹 STABLE `MaterialExpressiveTheme`。
 */
@Composable
fun LSPosedTheme(
    themeState: AppThemeState,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeState.darkThemeMode) {
        DarkThemeMode.Light -> false
        DarkThemeMode.Dark -> true
        DarkThemeMode.System -> systemDark
    }

    val semanticColors = if (isDark) DarkSemanticColors else LightSemanticColors

    val baseDensity = LocalDensity.current
    val clampedScale = themeState.pageScale.coerceIn(
        AppThemeManager.MIN_PAGE_SCALE,
        AppThemeManager.MAX_PAGE_SCALE,
    )
    val scaledDensity = remember(baseDensity.density, baseDensity.fontScale, clampedScale) {
        Density(
            density = baseDensity.density * clampedScale,
            fontScale = baseDensity.fontScale,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    // 使用 movableContentOf 保持子树状态（如导航栈与滚动位置），切换 Miuix/Material 时不丢失当前页面。
    val movableContent = remember {
        movableContentOf { inner: @Composable () -> Unit -> inner() }
    }

    CompositionLocalProvider(
        LocalAppThemeState provides themeState,
        LocalSemanticColors provides semanticColors,
        LocalDensity provides scaledDensity,
    ) {
        when (themeState.uiMode) {
            UiMode.Miuix -> {
                val controller = remember(
                    themeState.colorMode,
                    themeState.effectiveKeyColor,
                    themeState.colorSpec,
                    themeState.paletteStyle,
                    isDark,
                ) {
                    ThemeController(
                        colorSchemeMode = themeState.colorMode,
                        keyColor = themeState.effectiveKeyColor,
                        colorSpec = themeState.colorSpec,
                        paletteStyle = themeState.paletteStyle,
                        isDark = isDark,
                    )
                }

                val baseColors = controller.currentColors()
                val finalColors = if (isDark && themeState.pureBlack) {
                    baseColors.copy(
                        surface = Color.Black,
                        background = Color.Black,
                        surfaceContainer = Color(0xFF141414),
                        surfaceContainerHigh = Color(0xFF1C1C1C),
                        surfaceContainerHighest = Color(0xFF242424),
                    )
                } else {
                    baseColors
                }

                if (isDark && themeState.pureBlack) {
                    MiuixTheme(colors = finalColors) {
                        movableContent(content)
                    }
                } else {
                    MiuixTheme(controller = controller) {
                        movableContent(content)
                    }
                }
            }

            UiMode.Material -> {
                val context = LocalContext.current
                val baseMaterialColors = if (
                    themeState.isMonetMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ) {
                    if (isDark) {
                        dynamicDarkColorScheme(context)
                    } else {
                        dynamicLightColorScheme(context)
                    }
                } else {
                    rememberDynamicColorScheme(
                        seedColor = themeState.effectiveKeyColor ?: AccentColorOption.DefaultSeedPreview,
                        isDark = isDark,
                        isAmoled = themeState.pureBlack,
                        style = themeState.materialPaletteStyle,
                        specVersion = themeState.materialColorSpec,
                    )
                }

                val finalMaterialColors = if (isDark && themeState.pureBlack) {
                    baseMaterialColors.copy(
                        background = Color.Black,
                        onBackground = Color.White,
                        surface = Color.Black,
                        onSurface = Color.White,
                        surfaceContainerLowest = Color.Black,
                        surfaceContainerLow = Color(0xFF0E0E0E),
                        surfaceContainer = Color(0xFF141414),
                        surfaceContainerHigh = Color(0xFF1C1C1C),
                        surfaceContainerHighest = Color(0xFF242424),
                    )
                } else {
                    baseMaterialColors
                }

                MaterialExpressiveTheme(
                    colorScheme = finalMaterialColors,
                    motionScheme = MotionScheme.expressive(),
                ) {
                    movableContent(content)
                }
            }
        }
    }
}
