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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.text.HtmlCompat
import kotlinx.coroutines.launch
import org.lsposed.manager.BuildConfig
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.components.rememberAppSnackbarController
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.UiMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val ABOUT_REPO_URL = "https://github.com/re-zero001/LSPosed-Irena"
internal const val ABOUT_TELEGRAM_URL = "https://t.me/lsposed-irena"
internal const val ABOUT_TRANSLATE_URL = "https://lsposed.crowdin.com/lsposed"
internal const val ABOUT_GPL_V3_URL = "https://www.gnu.org/licenses/gpl-3.0.html"

@Immutable
internal data class AboutUiState(
    val versionLabel: String,
    val buildTimeLabel: String,
    val latestUrl: String,
    val translatorsText: String,
    val showTranslators: Boolean,
)

@Immutable
internal class AboutActions(
    val onBack: () -> Unit,
    val onCopyVersionInfo: () -> Unit,
    val onCopyTranslators: () -> Unit,
    val onOpenRepo: () -> Unit,
    val onOpenReleases: () -> Unit,
    val onOpenTelegram: () -> Unit,
    val onOpenTranslate: () -> Unit,
    val onOpenLicense: () -> Unit,
)

/**
 * 关于页共享状态与业务层：使用统一 [rememberAppSnackbarController]，按 [UiMode] 分发到双皮肤视图。
 */
@Composable
fun AboutScreen() {
    val context = LocalContext.current
    val themeState = LocalAppThemeState.current
    val navController = LocalNavController.current
    val activityActions = LocalActivityActions.current
    val snackbarController: AppSnackbarController = rememberAppSnackbarController()
    val coroutineScope = rememberCoroutineScope()

    val versionLabel = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    val buildTimeLabel = remember {
        runCatching {
            val instant = Instant.ofEpochSecond(BuildConfig.BUILD_TIME)
            val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.getDefault())
                .withZone(ZoneId.systemDefault())
            formatter.format(instant)
        }.getOrDefault("")
    }
    val latestUrl = stringResource(R.string.latest_url)
    val translatorsText = remember(context) {
        HtmlCompat.fromHtml(context.getString(R.string.translators), HtmlCompat.FROM_HTML_MODE_LEGACY)
            .toString()
    }
    val showTranslators = translatorsText.isNotBlank() && translatorsText != "null"

    val uiState = AboutUiState(
        versionLabel = versionLabel,
        buildTimeLabel = buildTimeLabel,
        latestUrl = latestUrl,
        translatorsText = translatorsText,
        showTranslators = showTranslators,
    )

    val actions = remember(context, versionLabel, buildTimeLabel, latestUrl, translatorsText) {
        AboutActions(
            onBack = { navController.pop() },
            onCopyVersionInfo = {
                val copyText = if (buildTimeLabel.isNotEmpty()) {
                    "LSPosed-Irena $versionLabel ($buildTimeLabel)"
                } else {
                    "LSPosed-Irena $versionLabel"
                }
                activityActions.copyToClipboard(context.getString(R.string.About), copyText)
                coroutineScope.launch {
                    snackbarController.show(context.getString(R.string.copied_to_clipboard))
                }
            },
            onCopyTranslators = {
                activityActions.copyToClipboard(
                    context.getString(R.string.settings_translation_contributors),
                    translatorsText,
                )
                coroutineScope.launch {
                    snackbarController.show(context.getString(R.string.copied_to_clipboard))
                }
            },
            onOpenRepo = { activityActions.openUrl(ABOUT_REPO_URL) },
            onOpenReleases = { activityActions.openUrl(latestUrl) },
            onOpenTelegram = { activityActions.openUrl(ABOUT_TELEGRAM_URL) },
            onOpenTranslate = { activityActions.openUrl(ABOUT_TRANSLATE_URL) },
            onOpenLicense = { activityActions.openUrl(ABOUT_GPL_V3_URL) },
        )
    }

    when (themeState.uiMode) {
        UiMode.Miuix -> AboutMiuix(
            state = uiState,
            actions = actions,
            snackbarController = snackbarController,
        )
        UiMode.Material -> AboutMaterial(
            state = uiState,
            actions = actions,
            snackbarController = snackbarController,
        )
    }
}
