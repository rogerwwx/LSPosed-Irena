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

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import kotlinx.coroutines.launch
import org.lsposed.manager.BuildConfig
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.LSPosedSmallTopAppBar
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.components.rememberSafeBackdrop
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.theme.LocalAppBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val REPO_URL = "https://github.com/re-zero001/LSPosed-Irena"
private const val TELEGRAM_URL = "https://t.me/lsposed-irena"
private const val TRANSLATE_URL = "https://lsposed.crowdin.com/lsposed"
private const val GPL_V3_URL = "https://www.gnu.org/licenses/gpl-3.0.html"

@Composable
fun AboutScreen() {
    val context = LocalContext.current
    val themeState = LocalAppThemeState.current
    val navController = LocalNavController.current
    val activityActions = LocalActivityActions.current
    val backdrop = rememberSafeBackdrop(themeState.enableBlur)
    val scrollBehavior = MiuixScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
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
    val translatorsText = remember {
        HtmlCompat.fromHtml(context.getString(R.string.translators), HtmlCompat.FROM_HTML_MODE_LEGACY)
            .toString()
    }
    val showTranslators = translatorsText.isNotBlank() && translatorsText != "null"

    CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
        Scaffold(
            topBar = {
                LSPosedSmallTopAppBar(
                    title = stringResource(R.string.About),
                    onBack = { navController.pop() },
                    scrollBehavior = scrollBehavior,
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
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
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 应用标识头图卡片
                item(key = "about_hero") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val copyText = if (buildTimeLabel.isNotEmpty()) {
                                        "LSPosed-Irena $versionLabel ($buildTimeLabel)"
                                    } else {
                                        "LSPosed-Irena $versionLabel"
                                    }
                                    activityActions.copyToClipboard(
                                        context.getString(R.string.About),
                                        copyText,
                                    )
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.copied_to_clipboard),
                                        )
                                    }
                                }
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(colorResource(R.color.ic_launcher_background)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_launcher_foreground),
                                    contentDescription = stringResource(R.string.app_name),
                                    modifier = Modifier.size(64.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "LSPosed-Irena",
                                style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.Bold),
                                color = MiuixTheme.colorScheme.onSurfaceContainer,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            StatusBadge(
                                text = versionLabel,
                                containerColor = MiuixTheme.colorScheme.primaryContainer,
                                contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                            )
                            if (buildTimeLabel.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = buildTimeLabel,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }

                // 仓库与社区链接
                item(key = "header_links") {
                    SmallTitle(text = stringResource(R.string.About))
                }
                item(key = "card_links") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = "GitHub",
                            summary = REPO_URL,
                            startAction = {
                                AboutItemIcon(Icons.Rounded.Code)
                            },
                            onClick = { activityActions.openUrl(REPO_URL) },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = stringResource(R.string.module_releases),
                            summary = latestUrl,
                            startAction = {
                                AboutItemIcon(Icons.Rounded.NewReleases)
                            },
                            onClick = { activityActions.openUrl(latestUrl) },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = "Telegram",
                            summary = TELEGRAM_URL,
                            startAction = {
                                AboutItemIcon(Icons.Rounded.Send)
                            },
                            onClick = { activityActions.openUrl(TELEGRAM_URL) },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = stringResource(R.string.settings_translation),
                            summary = stringResource(
                                R.string.settings_translation_summary,
                                stringResource(R.string.app_name),
                            ),
                            startAction = {
                                AboutItemIcon(Icons.Rounded.Translate)
                            },
                            onClick = { activityActions.openUrl(TRANSLATE_URL) },
                        )
                        if (showTranslators) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            ArrowPreference(
                                title = stringResource(R.string.settings_translation_contributors),
                                summary = translatorsText,
                                startAction = {
                                    AboutItemIcon(Icons.Rounded.Groups)
                                },
                                onClick = {
                                    activityActions.copyToClipboard(
                                        context.getString(R.string.settings_translation_contributors),
                                        translatorsText,
                                    )
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.copied_to_clipboard),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }

                // 开源许可
                item(key = "card_license") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = "GNU General Public License v3.0",
                            summary = GPL_V3_URL,
                            startAction = {
                                AboutItemIcon(Icons.Rounded.Gavel)
                            },
                            onClick = { activityActions.openUrl(GPL_V3_URL) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutItemIcon(imageVector: androidx.compose.ui.graphics.vector.ImageVector) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = MiuixTheme.colorScheme.primary,
        modifier = Modifier
            .padding(end = 12.dp)
            .size(22.dp),
    )
}
