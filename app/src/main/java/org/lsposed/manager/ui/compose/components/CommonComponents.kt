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

package org.lsposed.manager.ui.compose.components

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.os.Build
import android.util.LruCache
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState as MaterialSnackbarHostState
import androidx.compose.material3.SnackbarResult as MaterialSnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.zhanghai.android.appiconloader.AppIconLoader
import org.lsposed.manager.App
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.theme.LocalAppBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.UiMode
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.SnackbarHostState as MiuixSnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult as MiuixSnackbarResult
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 双皮肤统一 Snackbar 控制器：同时持有 Miuix 与 Material 3 的 `SnackbarHostState`，
 * 并在 `show` 时按当前 `UiMode` 分发。
 */
@Stable
class AppSnackbarController internal constructor(
    val miuixHostState: MiuixSnackbarHostState,
    val materialHostState: MaterialSnackbarHostState,
    private val isMaterialProvider: () -> Boolean,
) {
    /**
     * 展示一条 Snackbar，返回用户是否点击了操作按钮。
     */
    suspend fun show(message: String, actionLabel: String? = null): Boolean {
        return if (isMaterialProvider()) {
            val result = materialHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
            )
            result == MaterialSnackbarResult.ActionPerformed
        } else {
            val result = miuixHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
            )
            result == MiuixSnackbarResult.ActionPerformed
        }
    }
}

/**
 * 创建并记住跨皮肤分发的 [AppSnackbarController]。
 */
@Composable
fun rememberAppSnackbarController(
    miuixHostState: MiuixSnackbarHostState = remember { MiuixSnackbarHostState() },
    materialHostState: MaterialSnackbarHostState = remember { MaterialSnackbarHostState() },
): AppSnackbarController {
    val isMaterial by rememberUpdatedState(LocalAppThemeState.current.uiMode == UiMode.Material)
    return remember(miuixHostState, materialHostState) {
        AppSnackbarController(
            miuixHostState = miuixHostState,
            materialHostState = materialHostState,
            isMaterialProvider = { isMaterial },
        )
    }
}

/**
 * 返回本地化的 Miuix `PullToRefresh` 四态提示文案（下拉/松开/刷新中/刷新成功）。
 */
@Composable
fun rememberMiuixRefreshTexts(): List<String> {
    val pull = stringResource(R.string.pull_to_refresh_pull)
    val release = stringResource(R.string.pull_to_refresh_release)
    val refreshing = stringResource(R.string.pull_to_refresh_refreshing)
    val complete = stringResource(R.string.pull_to_refresh_complete)
    return remember(pull, release, refreshing, complete) {
        listOf(pull, release, refreshing, complete)
    }
}

/**
 * 安全创建 AGSL `LayerBackdrop`：在不支持 `RuntimeShader`（API < 33）或未启用模糊时返回 `null`，避免离屏渲染开销。
 */
@Composable
fun rememberSafeBackdrop(enabled: Boolean): LayerBackdrop? {
    if (!enabled || !isRuntimeShaderSupported()) return null
    return rememberLayerBackdrop()
}

/**
 * 自适应顶栏：当启用模糊、设备支持 AGSL 且提供了 `LocalAppBackdrop` 时使用 `GlassTopAppBar`，
 * 否则回退到纯色 `TopAppBar`。
 */
@Composable
fun LSPosedTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    largeTitle: String = title,
    subtitle: String = "",
    expandable: Boolean = true,
    onBack: (() -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: ScrollBehavior? = null,
    progressiveBlur: Boolean = false,
    bottomContent: @Composable () -> Unit = {},
) {
    val themeState = LocalAppThemeState.current
    val backdrop = LocalAppBackdrop.current
    val useGlass = themeState.enableBlur && isRuntimeShaderSupported() && backdrop != null

    val navIcon: @Composable () -> Unit = navigationIcon ?: if (onBack != null) {
        {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
        }
    } else {
        {}
    }

    if (useGlass) {
        GlassTopAppBar(
            title = title,
            modifier = modifier,
            expandable = expandable,
            progressiveBlur = progressiveBlur,
            backdrop = backdrop,
            largeTitle = largeTitle,
            subtitle = subtitle,
            scrollBehavior = scrollBehavior,
            navigationIcon = navIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    } else {
        TopAppBar(
            title = title,
            modifier = modifier,
            expandable = expandable,
            largeTitle = largeTitle,
            subtitle = subtitle,
            navigationIcon = navIcon,
            actions = actions,
            scrollBehavior = scrollBehavior,
            bottomContent = bottomContent,
        )
    }
}

/**
 * 紧凑型自适应顶栏（二级页面常用），支持自动切换 `GlassTopAppBar` 与 `SmallTopAppBar`。
 */
@Composable
fun LSPosedSmallTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    onBack: (() -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: ScrollBehavior? = null,
    progressiveBlur: Boolean = false,
    bottomContent: @Composable () -> Unit = {},
) {
    val themeState = LocalAppThemeState.current
    val backdrop = LocalAppBackdrop.current
    val useGlass = themeState.enableBlur && isRuntimeShaderSupported() && backdrop != null

    val navIcon: @Composable () -> Unit = navigationIcon ?: if (onBack != null) {
        {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
        }
    } else {
        {}
    }

    if (useGlass) {
        GlassTopAppBar(
            title = title,
            modifier = modifier,
            expandable = false,
            progressiveBlur = progressiveBlur,
            backdrop = backdrop,
            subtitle = subtitle,
            scrollBehavior = scrollBehavior,
            navigationIcon = navIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    } else {
        SmallTopAppBar(
            title = title,
            modifier = modifier,
            subtitle = subtitle,
            navigationIcon = navIcon,
            actions = actions,
            scrollBehavior = scrollBehavior,
            bottomContent = bottomContent,
        )
    }
}

private val appIconCache = LruCache<String, ImageBitmap>(256)
private val appIconLoaders = ConcurrentHashMap<Int, AppIconLoader>()

private fun getAppIconLoader(context: Context, iconSizePx: Int): AppIconLoader {
    return appIconLoaders.computeIfAbsent(iconSizePx) {
        AppIconLoader(it, false, context.applicationContext)
    }
}

private fun packageVersionKey(packageInfo: PackageInfo?): Long {
    if (packageInfo == null) return 0L
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        packageInfo.longVersionCode
    } else {
        @Suppress("DEPRECATION")
        packageInfo.versionCode.toLong()
    }
}

/**
 * 基于 `AppIconLoader` 与内存 `LruCache` 的异步应用图标组件。
 */
@Composable
fun AppIconImage(
    packageInfo: PackageInfo?,
    packageName: String,
    modifier: Modifier = Modifier.size(40.dp),
) {
    val context = LocalContext.current.applicationContext
    val iconSizePx = with(LocalDensity.current) { 48.dp.roundToPx() }.coerceAtLeast(64)
    val cacheKey = remember(packageName, packageInfo?.applicationInfo?.uid, packageInfo) {
        "$packageName:${packageInfo?.applicationInfo?.uid ?: -1}:${packageVersionKey(packageInfo)}"
    }

    var bitmap by remember(cacheKey) { mutableStateOf(appIconCache.get(cacheKey)) }

    LaunchedEffect(cacheKey) {
        if (bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            appIconCache.get(cacheKey)?.let { return@withContext it }
            runCatching {
                val appInfo: ApplicationInfo = packageInfo?.applicationInfo?.let { info ->
                    ApplicationInfo(info).apply {
                        uid %= App.PER_USER_RANGE
                    }
                } ?: context.packageManager.getApplicationInfo(packageName, 0)
                val loader = getAppIconLoader(context, iconSizePx)
                val image = loader.loadIcon(appInfo).asImageBitmap()
                appIconCache.put(cacheKey, image)
                image
            }.getOrNull()
        }
        if (loaded != null) {
            bitmap = loaded
        }
    }

    val currentBitmap = bitmap
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.clip(RoundedCornerShape(10.dp)),
        )
    } else {
        val isMaterial = LocalAppThemeState.current.uiMode == UiMode.Material
        val placeholderBg = if (isMaterial) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MiuixTheme.colorScheme.surfaceContainerHigh
        }
        val placeholderTint = if (isMaterial) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MiuixTheme.colorScheme.onSurfaceVariantSummary
        }
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(10.dp))
                .background(placeholderBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Android,
                contentDescription = null,
                tint = placeholderTint,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * 简洁状态标签徽章（对齐官方 Miuix `StatusTag`：`6.dp` 圆角、`4.dp / 2.dp` 内距）。
 */
@Composable
fun StatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 列表空状态占位视图。
 */
@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 基于 `OverlayDialog` 的统一确认对话框（必须在 `Scaffold` 内调用以挂载 `MiuixPopupHost`）。
 */
@Composable
fun LSPosedConfirmDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    confirmText: String,
    dismissText: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismiss,
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(
                text = dismissText,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColors(),
            )
            TextButton(
                text = confirmText,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                colors = if (isDestructive) {
                    ButtonDefaults.textButtonColorsPrimary(
                        color = MiuixTheme.colorScheme.error,
                        textColor = MiuixTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.textButtonColorsPrimary()
                },
            )
        }
    }
}

/**
 * 基于 Miuix `TextField` 的搜索输入框（含搜索与清除图标）。
 */
@Composable
fun MiuixSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp),
        cornerRadius = 22.dp,
        label = placeholder,
        useLabelAsPlaceholder = true,
        singleLine = true,
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier
                    .padding(start = 12.dp, end = 6.dp)
                    .size(20.dp),
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.collapse),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            null
        },
    )
}

/**
 * WebView HTML 模板辅助类：安全读取预加载的 `App.HTML_TEMPLATE*`（避免主线程阻塞死锁），
 * 并回退到引用全部官方 CSS/JS 与 Inter 字体的最新模板。
 */
object WebViewHtmlHelper {
    private fun fallbackTemplate(isDark: Boolean): String {
        val colorsCss = if (isDark) "colors_dark.css" else "colors_light.css"
        val syntaxCss = if (isDark) "syntax_dark.css" else "syntax.css"
        return """
            <!DOCTYPE html>
            <html dir="@dir@">
            <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=0">
                <meta name="HandheldFriendly" content="true">
                <link rel="stylesheet" type="text/css" href="file:///android_asset/webview/$colorsCss"/>
                <link rel="stylesheet" type="text/css" href="file:///android_asset/webview/markdown.css"/>
                <link rel="stylesheet" type="text/css" href="file:///android_asset/webview/suggested_changes.css"/>
                <link rel="stylesheet" type="text/css" href="file:///android_asset/webview/$syntaxCss"/>
                <style>
                    @font-face {
                        font-family: "Inter";
                        src: url("file:///android_asset/font/inter_regular.otf") format("opentype");
                        font-weight: 400;
                        font-style: normal;
                        font-display: swap;
                    }
                    body { font-family: "Inter", -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif; }
                </style>
            </head>
            <body>
                <main id="content" class="markdown-body">@body@</main>
                <script src="file:///android_asset/webview/markdown.js"></script>
            </body>
            </html>
        """.trimIndent()
    }

    fun renderHtml(bodyHtml: String, isDark: Boolean, isRtl: Boolean): String {
        val task = if (isDark) App.HTML_TEMPLATE_DARK else App.HTML_TEMPLATE
        val template = if (task.isDone) {
            runCatching { task.get() }.getOrElse { fallbackTemplate(isDark) }
        } else {
            fallbackTemplate(isDark)
        }
        val dir = if (isRtl) "rtl" else "ltr"
        return template
            .replace("@dir@", dir)
            .replace("@body@", bodyHtml)
    }
}
