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

import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.lsposed.manager.R
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

/**
 * 界面风格枚举，支持双皮肤切换（默认 [Miuix]）。
 */
enum class UiMode(val prefValue: String) {
    Miuix("miuix"),
    Material("material");

    companion object {
        fun fromPref(value: String?): UiMode =
            entries.firstOrNull { it.prefValue.equals(value, ignoreCase = true) } ?: Miuix
    }
}

/**
 * 深浅外观模式枚举，与是否启用 Monet 动态取色解耦。
 */
enum class DarkThemeMode {
    System,
    Light,
    Dark,
}

/**
 * 官方 APK 17 色种子（默认项 + 16 个预设强调色）。
 */
enum class AccentColorOption(
    val key: Int,
    val seedColor: Color?,
    @param:StringRes val nameRes: Int,
) {
    Default(0, null, R.string.accent_default),
    Pink(1, Color(0xFFB94073), R.string.accent_pink),
    Red(2, Color(0xFFBA1A1A), R.string.accent_red),
    Orange(3, Color(0xFF944A00), R.string.accent_orange),
    Amber(4, Color(0xFF8C5300), R.string.accent_amber),
    Yellow(5, Color(0xFF795900), R.string.accent_yellow),
    Lime(6, Color(0xFF5E6400), R.string.accent_lime),
    Green(7, Color(0xFF006D39), R.string.accent_green),
    Cyan(8, Color(0xFF006A64), R.string.accent_cyan),
    Teal(9, Color(0xFF006874), R.string.accent_teal),
    LightBlue(10, Color(0xFF00639B), R.string.accent_light_blue),
    Blue(11, Color(0xFF335BBC), R.string.accent_blue),
    Indigo(12, Color(0xFF5355A9), R.string.accent_indigo),
    DeepPurple(13, Color(0xFF6750A4), R.string.accent_deep_purple),
    Purple(14, Color(0xFF7E42A4), R.string.accent_purple),
    BlueGrey(15, Color(0xFF575D7E), R.string.accent_blue_grey),
    Brown(16, Color(0xFF7D524A), R.string.accent_brown);

    companion object {
        /** 默认色板预览种子色（官方 APK 默认种子）。 */
        val DefaultSeedPreview: Color = Color(0xFF4A672D)

        fun fromKey(key: Int): AccentColorOption =
            entries.firstOrNull { it.key == key } ?: Default
    }
}

/**
 * 全局不可变主题与外观状态。
 */
@Immutable
data class AppThemeState(
    val uiMode: UiMode = UiMode.Miuix,
    val colorMode: ColorSchemeMode = ColorSchemeMode.System,
    val keyColorIndex: Int = AccentColorOption.Default.key,
    val paletteStyle: ThemePaletteStyle = ThemePaletteStyle.TonalSpot,
    val colorSpec: ThemeColorSpec = ThemeColorSpec.Spec2025,
    val pureBlack: Boolean = false,
    val enableBlur: Boolean = true,
    val glassBottomBar: Boolean = true,
    val enableNavigationBadge: Boolean = true,
    val pageScale: Float = 1.0f,
    val enableSwipeDismiss: Boolean = true,
    val enablePredictiveBack: Boolean = true,
    val navRailExpanded: Boolean = false,
) {
    val accentOption: AccentColorOption
        get() = AccentColorOption.fromKey(keyColorIndex)

    val effectiveKeyColor: Color?
        get() = accentOption.seedColor

    val isMonetMode: Boolean
        get() = colorMode == ColorSchemeMode.MonetSystem ||
            colorMode == ColorSchemeMode.MonetLight ||
            colorMode == ColorSchemeMode.MonetDark

    val darkThemeMode: DarkThemeMode
        get() = when (colorMode) {
            ColorSchemeMode.Light, ColorSchemeMode.MonetLight -> DarkThemeMode.Light
            ColorSchemeMode.Dark, ColorSchemeMode.MonetDark -> DarkThemeMode.Dark
            ColorSchemeMode.System, ColorSchemeMode.MonetSystem -> DarkThemeMode.System
        }

    /**
     * 将 Miuix 调色板风格映射到 MaterialKolor 5.0.1 枚举（Cmf 无对应项，回退到 TonalSpot）。
     */
    val materialPaletteStyle: PaletteStyle
        get() = when (paletteStyle) {
            ThemePaletteStyle.TonalSpot -> PaletteStyle.TonalSpot
            ThemePaletteStyle.Neutral -> PaletteStyle.Neutral
            ThemePaletteStyle.Vibrant -> PaletteStyle.Vibrant
            ThemePaletteStyle.Expressive -> PaletteStyle.Expressive
            ThemePaletteStyle.Rainbow -> PaletteStyle.Rainbow
            ThemePaletteStyle.FruitSalad -> PaletteStyle.FruitSalad
            ThemePaletteStyle.Monochrome -> PaletteStyle.Monochrome
            ThemePaletteStyle.Fidelity -> PaletteStyle.Fidelity
            ThemePaletteStyle.Content -> PaletteStyle.Content
            ThemePaletteStyle.Cmf -> PaletteStyle.TonalSpot
        }

    val materialColorSpec: ColorSpec.SpecVersion
        get() = when (colorSpec) {
            ThemeColorSpec.Spec2021 -> ColorSpec.SpecVersion.SPEC_2021
            ThemeColorSpec.Spec2025 -> ColorSpec.SpecVersion.SPEC_2025
        }
}

/**
 * 全局主题状态管理器，负责偏好持久化及旧版 Irena 偏好的平滑一次性迁移。
 */
object AppThemeManager {
    // 新键名
    const val KEY_MIGRATED_V1 = "miuix_prefs_migrated_v1"
    const val KEY_UI_MODE = "ui_mode"
    const val KEY_COLOR_MODE = "color_mode"
    const val KEY_KEY_COLOR = "key_color"
    const val KEY_PALETTE_STYLE = "palette_style"
    const val KEY_COLOR_SPEC = "color_spec"
    const val KEY_PURE_BLACK = "miuix_pure_black"
    const val KEY_ENABLE_BLUR = "enable_blur"
    const val KEY_GLASS_BOTTOM_BAR = "glass_bottom_bar"
    const val KEY_ENABLE_NAVIGATION_BADGE = "enable_navigation_badge"
    const val KEY_PAGE_SCALE = "page_scale"
    const val KEY_ENABLE_SWIPE_DISMISS = "enable_swipe_dismiss"
    const val KEY_ENABLE_PREDICTIVE_BACK = "enable_predictive_back"
    const val KEY_NAV_RAIL_EXPANDED = "nav_rail_expanded"

    // 旧版 Irena 键名（仅用于迁移）
    private const val LEGACY_DARK_THEME = "dark_theme"
    private const val LEGACY_BLACK_DARK_THEME = "black_dark_theme"
    private const val LEGACY_FOLLOW_SYSTEM_ACCENT = "follow_system_accent"
    private const val LEGACY_COLOR_SOURCE = "color_source"
    private const val LEGACY_THEME_COLOR = "theme_color"
    private const val LEGACY_FLOATING_BOTTOM_BAR = "floating_bottom_bar"
    private const val LEGACY_FLOATING_BOTTOM_BAR_BLUR = "floating_bottom_bar_blur"
    private const val LEGACY_PREDICTIVE_BACK = "predictive_back"

    const val MIN_PAGE_SCALE = 0.8f
    const val MAX_PAGE_SCALE = 1.1f

    @Volatile
    private var initialized = false

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _state = MutableStateFlow(AppThemeState())
    val state: StateFlow<AppThemeState> = _state.asStateFlow()

    @JvmStatic
    fun init(preferences: SharedPreferences) {
        if (initialized && prefs === preferences) return
        synchronized(this) {
            if (initialized && prefs === preferences) return
            prefs = preferences
            migrateLegacyIfNeeded(preferences)
            _state.value = readState(preferences)
            initialized = true
        }
    }

    private fun migrateLegacyIfNeeded(preferences: SharedPreferences) {
        if (preferences.getBoolean(KEY_MIGRATED_V1, false)) return

        val editor = preferences.edit()

        // 色彩模式：结合旧版 dark_theme + follow_system_accent + color_source
        if (!preferences.contains(KEY_COLOR_MODE)) {
            val legacyDark = preferences.getString(LEGACY_DARK_THEME, "MODE_NIGHT_FOLLOW_SYSTEM")
            val followAccent = preferences.getBoolean(LEGACY_FOLLOW_SYSTEM_ACCENT, true)
            val colorSource = preferences.getString(LEGACY_COLOR_SOURCE, null)
            val useMonet = followAccent && !"FIXED".equals(colorSource, ignoreCase = true)
            val migratedMode = when (legacyDark) {
                "MODE_NIGHT_NO" -> if (useMonet) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
                "MODE_NIGHT_YES" -> if (useMonet) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
                else -> if (useMonet) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
            }
            editor.putString(KEY_COLOR_MODE, migratedMode.name)
        }

        // 纯黑模式
        if (!preferences.contains(KEY_PURE_BLACK) && preferences.contains(LEGACY_BLACK_DARK_THEME)) {
            editor.putBoolean(KEY_PURE_BLACK, preferences.getBoolean(LEGACY_BLACK_DARK_THEME, false))
        }

        // 固定强调色
        if (!preferences.contains(KEY_KEY_COLOR) && preferences.contains(LEGACY_THEME_COLOR)) {
            val legacyColor = preferences.getString(LEGACY_THEME_COLOR, null)
            editor.putInt(KEY_KEY_COLOR, mapLegacyColorToKey(legacyColor))
        }

        // 调色板风格（兼容旧大写枚举名）
        if (preferences.contains(KEY_PALETTE_STYLE)) {
            val raw = preferences.getString(KEY_PALETTE_STYLE, null)
            editor.putString(KEY_PALETTE_STYLE, parsePaletteStyle(raw).name)
        }

        // 色彩规范（兼容旧 SPEC_2021 / SPEC_2025）
        if (preferences.contains(KEY_COLOR_SPEC)) {
            val raw = preferences.getString(KEY_COLOR_SPEC, null)
            editor.putString(KEY_COLOR_SPEC, parseColorSpec(raw).name)
        }

        // 液态玻璃底栏（继承旧 floating_bottom_bar / floating_bottom_bar_blur）
        if (!preferences.contains(KEY_GLASS_BOTTOM_BAR)) {
            val hasFloating = preferences.contains(LEGACY_FLOATING_BOTTOM_BAR)
            val hasFloatingBlur = preferences.contains(LEGACY_FLOATING_BOTTOM_BAR_BLUR)
            if (hasFloating || hasFloatingBlur) {
                val floating = preferences.getBoolean(LEGACY_FLOATING_BOTTOM_BAR, true)
                val floatingBlur = preferences.getBoolean(LEGACY_FLOATING_BOTTOM_BAR_BLUR, true)
                editor.putBoolean(KEY_GLASS_BOTTOM_BAR, floating && floatingBlur)
            }
        }

        // 预测性返回
        if (!preferences.contains(KEY_ENABLE_PREDICTIVE_BACK) && preferences.contains(LEGACY_PREDICTIVE_BACK)) {
            editor.putBoolean(
                KEY_ENABLE_PREDICTIVE_BACK,
                preferences.getBoolean(LEGACY_PREDICTIVE_BACK, true),
            )
        }

        editor.putBoolean(KEY_MIGRATED_V1, true)
        editor.apply()
    }

    private fun readState(preferences: SharedPreferences): AppThemeState {
        return AppThemeState(
            uiMode = UiMode.fromPref(preferences.getString(KEY_UI_MODE, UiMode.Miuix.prefValue)),
            colorMode = parseColorSchemeMode(preferences.getString(KEY_COLOR_MODE, null)),
            keyColorIndex = AccentColorOption.fromKey(
                preferences.getInt(KEY_KEY_COLOR, AccentColorOption.Default.key),
            ).key,
            paletteStyle = parsePaletteStyle(preferences.getString(KEY_PALETTE_STYLE, null)),
            colorSpec = parseColorSpec(preferences.getString(KEY_COLOR_SPEC, null)),
            pureBlack = preferences.getBoolean(KEY_PURE_BLACK, false),
            enableBlur = preferences.getBoolean(KEY_ENABLE_BLUR, true),
            glassBottomBar = preferences.getBoolean(KEY_GLASS_BOTTOM_BAR, true),
            enableNavigationBadge = preferences.getBoolean(KEY_ENABLE_NAVIGATION_BADGE, true),
            pageScale = preferences.getFloat(KEY_PAGE_SCALE, 1.0f)
                .coerceIn(MIN_PAGE_SCALE, MAX_PAGE_SCALE),
            enableSwipeDismiss = preferences.getBoolean(KEY_ENABLE_SWIPE_DISMISS, true),
            enablePredictiveBack = preferences.getBoolean(KEY_ENABLE_PREDICTIVE_BACK, true),
            navRailExpanded = preferences.getBoolean(KEY_NAV_RAIL_EXPANDED, false),
        )
    }

    private fun update(
        persist: SharedPreferences.Editor.() -> Unit,
        transform: (AppThemeState) -> AppThemeState,
    ) {
        prefs?.edit()?.apply(persist)?.apply()
        _state.value = transform(_state.value)
    }

    fun setUiMode(mode: UiMode) = update(
        persist = { putString(KEY_UI_MODE, mode.prefValue) },
        transform = { it.copy(uiMode = mode) },
    )

    fun setColorMode(mode: ColorSchemeMode) = update(
        persist = { putString(KEY_COLOR_MODE, mode.name) },
        transform = { it.copy(colorMode = mode) },
    )

    fun setDarkThemeMode(mode: DarkThemeMode) {
        val currentMonet = _state.value.isMonetMode
        val nextColorMode = combineColorSchemeMode(mode, currentMonet)
        setColorMode(nextColorMode)
    }

    fun setMonetEnabled(enabled: Boolean) {
        val currentDark = _state.value.darkThemeMode
        val nextColorMode = combineColorSchemeMode(currentDark, enabled)
        setColorMode(nextColorMode)
    }

    private fun combineColorSchemeMode(darkMode: DarkThemeMode, monetEnabled: Boolean): ColorSchemeMode =
        when (darkMode) {
            DarkThemeMode.Light -> if (monetEnabled) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
            DarkThemeMode.Dark -> if (monetEnabled) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
            DarkThemeMode.System -> if (monetEnabled) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
        }

    fun setKeyColorIndex(index: Int) {
        val validKey = AccentColorOption.fromKey(index).key
        update(
            persist = { putInt(KEY_KEY_COLOR, validKey) },
            transform = { it.copy(keyColorIndex = validKey) },
        )
    }

    fun setPaletteStyle(style: ThemePaletteStyle) = update(
        persist = { putString(KEY_PALETTE_STYLE, style.name) },
        transform = { it.copy(paletteStyle = style) },
    )

    fun setColorSpec(spec: ThemeColorSpec) = update(
        persist = { putString(KEY_COLOR_SPEC, spec.name) },
        transform = { it.copy(colorSpec = spec) },
    )

    fun setPureBlack(enabled: Boolean) = update(
        persist = { putBoolean(KEY_PURE_BLACK, enabled) },
        transform = { it.copy(pureBlack = enabled) },
    )

    fun setEnableBlur(enabled: Boolean) = update(
        persist = { putBoolean(KEY_ENABLE_BLUR, enabled) },
        transform = { it.copy(enableBlur = enabled) },
    )

    fun setGlassBottomBar(enabled: Boolean) = update(
        persist = { putBoolean(KEY_GLASS_BOTTOM_BAR, enabled) },
        transform = { it.copy(glassBottomBar = enabled) },
    )

    fun setEnableNavigationBadge(enabled: Boolean) = update(
        persist = { putBoolean(KEY_ENABLE_NAVIGATION_BADGE, enabled) },
        transform = { it.copy(enableNavigationBadge = enabled) },
    )

    fun setPageScale(scale: Float) {
        val clamped = scale.coerceIn(MIN_PAGE_SCALE, MAX_PAGE_SCALE)
        update(
            persist = { putFloat(KEY_PAGE_SCALE, clamped) },
            transform = { it.copy(pageScale = clamped) },
        )
    }

    fun setEnableSwipeDismiss(enabled: Boolean) = update(
        persist = { putBoolean(KEY_ENABLE_SWIPE_DISMISS, enabled) },
        transform = { it.copy(enableSwipeDismiss = enabled) },
    )

    fun setEnablePredictiveBack(enabled: Boolean) = update(
        persist = {
            putBoolean(KEY_ENABLE_PREDICTIVE_BACK, enabled)
            putBoolean(LEGACY_PREDICTIVE_BACK, enabled)
        },
        transform = { it.copy(enablePredictiveBack = enabled) },
    )

    fun setNavRailExpanded(expanded: Boolean) = update(
        persist = { putBoolean(KEY_NAV_RAIL_EXPANDED, expanded) },
        transform = { it.copy(navRailExpanded = expanded) },
    )

    fun resetToDefaults() {
        val defaults = AppThemeState()
        update(
            persist = {
                putString(KEY_UI_MODE, defaults.uiMode.prefValue)
                putString(KEY_COLOR_MODE, defaults.colorMode.name)
                putInt(KEY_KEY_COLOR, defaults.keyColorIndex)
                putString(KEY_PALETTE_STYLE, defaults.paletteStyle.name)
                putString(KEY_COLOR_SPEC, defaults.colorSpec.name)
                putBoolean(KEY_PURE_BLACK, defaults.pureBlack)
                putBoolean(KEY_ENABLE_BLUR, defaults.enableBlur)
                putBoolean(KEY_GLASS_BOTTOM_BAR, defaults.glassBottomBar)
                putBoolean(KEY_ENABLE_NAVIGATION_BADGE, defaults.enableNavigationBadge)
                putFloat(KEY_PAGE_SCALE, defaults.pageScale)
                putBoolean(KEY_ENABLE_SWIPE_DISMISS, defaults.enableSwipeDismiss)
                putBoolean(KEY_ENABLE_PREDICTIVE_BACK, defaults.enablePredictiveBack)
                putBoolean(LEGACY_PREDICTIVE_BACK, defaults.enablePredictiveBack)
            },
            transform = { defaults.copy(navRailExpanded = it.navRailExpanded) },
        )
    }

    private fun parseColorSchemeMode(raw: String?): ColorSchemeMode =
        ColorSchemeMode.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: ColorSchemeMode.System

    private fun parsePaletteStyle(raw: String?): ThemePaletteStyle = when (raw?.uppercase()) {
        "TONAL_SPOT", "TONALSPOT", "SYSTEM" -> ThemePaletteStyle.TonalSpot
        "NEUTRAL" -> ThemePaletteStyle.Neutral
        "VIBRANT" -> ThemePaletteStyle.Vibrant
        "EXPRESSIVE" -> ThemePaletteStyle.Expressive
        "RAINBOW" -> ThemePaletteStyle.Rainbow
        "FRUIT_SALAD", "FRUITSALAD" -> ThemePaletteStyle.FruitSalad
        "MONOCHROME" -> ThemePaletteStyle.Monochrome
        "FIDELITY" -> ThemePaletteStyle.Fidelity
        "CONTENT" -> ThemePaletteStyle.Content
        "CMF" -> ThemePaletteStyle.Cmf
        else -> ThemePaletteStyle.TonalSpot
    }

    private fun parseColorSpec(raw: String?): ThemeColorSpec = when (raw?.uppercase()) {
        "SPEC_2021", "SPEC2021", "SYSTEM" -> ThemeColorSpec.Spec2021
        "SPEC_2025", "SPEC2025" -> ThemeColorSpec.Spec2025
        else -> ThemeColorSpec.Spec2025
    }

    private fun mapLegacyColorToKey(legacy: String?): Int = when (legacy) {
        "SAKURA", "MATERIAL_PINK" -> AccentColorOption.Pink.key
        "MATERIAL_RED" -> AccentColorOption.Red.key
        "MATERIAL_ORANGE", "MATERIAL_DEEP_ORANGE" -> AccentColorOption.Orange.key
        "MATERIAL_AMBER" -> AccentColorOption.Amber.key
        "MATERIAL_YELLOW" -> AccentColorOption.Yellow.key
        "MATERIAL_LIME" -> AccentColorOption.Lime.key
        "MATERIAL_GREEN", "MATERIAL_LIGHT_GREEN" -> AccentColorOption.Green.key
        "MATERIAL_CYAN" -> AccentColorOption.Cyan.key
        "MATERIAL_TEAL" -> AccentColorOption.Teal.key
        "MATERIAL_LIGHT_BLUE" -> AccentColorOption.LightBlue.key
        "MATERIAL_BLUE" -> AccentColorOption.Blue.key
        "MATERIAL_INDIGO" -> AccentColorOption.Indigo.key
        "MATERIAL_DEEP_PURPLE" -> AccentColorOption.DeepPurple.key
        "MATERIAL_PURPLE" -> AccentColorOption.Purple.key
        "MATERIAL_BLUE_GREY" -> AccentColorOption.BlueGrey.key
        "MATERIAL_BROWN" -> AccentColorOption.Brown.key
        else -> AccentColorOption.Default.key
    }
}
