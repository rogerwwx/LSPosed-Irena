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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 关于页 Miuix 皮肤视图（对齐官方 `AboutScreenMiuix`：
 * 动态多层氛围光晕背景 + `300.dp` 滚动视差头区 + `88.dp` 图标 + `24.dp` 圆角半透明毛玻璃感卡片）。
 */
@Composable
internal fun AboutMiuix(
    state: AboutUiState,
    actions: AboutActions,
    snackbarController: AppSnackbarController,
) {
    val isDark = LocalSemanticColors.current.isDark
    val primary = MiuixTheme.colorScheme.primary
    val baseBg = MiuixTheme.colorScheme.background
    val listState = rememberLazyListState()
    val density = LocalDensity.current

    val heroHeightPx = with(density) { 260.dp.toPx() }
    val scrollOffset by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                heroHeightPx
            }
        }
    }

    val glassCardColor = if (isDark) {
        MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f)
    } else {
        Color.White.copy(alpha = 0.62f)
    }
    val dividerColor = if (isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarController.miuixHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(baseBg),
        ) {
            // 模拟官方 BgEffectBackground 的多层径向氛围光斑
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primary.copy(alpha = if (isDark) 0.34f else 0.24f),
                                Color.Transparent,
                            ),
                            center = Offset(180f, 160f),
                            radius = 680f,
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(480.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                MiuixTheme.colorScheme.primaryContainer.copy(
                                    alpha = if (isDark) 0.42f else 0.55f,
                                ),
                                Color.Transparent,
                            ),
                            center = Offset(900f, 340f),
                            radius = 620f,
                        ),
                    ),
            )

            // 主滚动内容（300.dp 视差头区 + 24.dp 圆角半透明卡片）
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "about_parallax_hero") {
                    val progress = (scrollOffset / heroHeightPx).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .clickable(onClick = actions.onCopyVersionInfo),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(top = 32.dp)
                                .graphicsLayer {
                                    translationY = scrollOffset * 0.35f
                                    alpha = (1f - progress * 1.15f).coerceIn(0f, 1f)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(88.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(colorResource(R.color.ic_launcher_background)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_launcher_foreground),
                                    contentDescription = stringResource(R.string.app_name),
                                    modifier = Modifier.size(76.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.Bold),
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = state.versionLabel,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            if (state.buildTimeLabel.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = state.buildTimeLabel,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                }

                // 仓库与社区链接（24.dp 半透明毛玻璃感卡片）
                item(key = "card_links") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        colors = CardDefaults.defaultColors(
                            color = glassCardColor,
                            contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
                        ),
                    ) {
                        ArrowPreference(
                            title = "GitHub",
                            summary = ABOUT_REPO_URL,
                            onClick = actions.onOpenRepo,
                        )
                        HorizontalDivider(
                            color = dividerColor,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        ArrowPreference(
                            title = stringResource(R.string.module_releases),
                            summary = state.latestUrl,
                            onClick = actions.onOpenReleases,
                        )
                        HorizontalDivider(
                            color = dividerColor,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        ArrowPreference(
                            title = "Telegram",
                            summary = ABOUT_TELEGRAM_URL,
                            onClick = actions.onOpenTelegram,
                        )
                        HorizontalDivider(
                            color = dividerColor,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        ArrowPreference(
                            title = stringResource(R.string.settings_translation),
                            summary = stringResource(
                                R.string.settings_translation_summary,
                                stringResource(R.string.app_name),
                            ),
                            onClick = actions.onOpenTranslate,
                        )
                        if (state.showTranslators) {
                            HorizontalDivider(
                                color = dividerColor,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                            ArrowPreference(
                                title = stringResource(R.string.settings_translation_contributors),
                                summary = state.translatorsText,
                                onClick = actions.onCopyTranslators,
                            )
                        }
                    }
                }

                // 开源许可
                item(key = "card_license") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        colors = CardDefaults.defaultColors(
                            color = glassCardColor,
                            contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
                        ),
                    ) {
                        ArrowPreference(
                            title = "GNU General Public License v3.0",
                            summary = ABOUT_GPL_V3_URL,
                            onClick = actions.onOpenLicense,
                        )
                    }
                }
            }

            // 悬浮透明返回栏（滚过头区后淡入标题）
            val titleAlpha = ((scrollOffset - heroHeightPx * 0.6f) / (heroHeightPx * 0.3f))
                .coerceIn(0f, 1f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(baseBg.copy(alpha = titleAlpha * 0.85f))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = actions.onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = stringResource(R.string.About),
                    style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .graphicsLayer { alpha = titleAlpha },
                )
            }
        }
    }
}
