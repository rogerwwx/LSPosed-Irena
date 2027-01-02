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

package org.lsposed.manager.ui.compose.screen.repo

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.URLSpan
import android.util.Log
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import kotlinx.coroutines.launch
import okhttp3.Headers.Companion.toHeaders
import okhttp3.Request
import org.lsposed.manager.App
import org.lsposed.manager.R
import org.lsposed.manager.repo.RepoLoader
import org.lsposed.manager.repo.model.OnlineModule
import org.lsposed.manager.repo.model.Release
import org.lsposed.manager.ui.compose.components.AppSnackbarController
import org.lsposed.manager.ui.compose.components.WebViewHtmlHelper
import org.lsposed.manager.ui.compose.components.rememberAppSnackbarController
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import org.lsposed.manager.ui.compose.theme.UiMode
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.util.Locale

private const val GITHUB_BASE_URL = "https://github.com"
private const val ASSET_PREFIX = "/android_asset/"
private const val ANCHOR_SCHEME = "lsposed-anchor:"

internal const val TAB_README = 0
internal const val TAB_RELEASES = 1
internal const val TAB_INFO = 2

@Immutable
internal data class RepositoryDetailUiState(
    val packageName: String,
    val title: String,
    val subtitle: String,
    val tabs: List<String>,
    val pagerState: PagerState,
    val module: OnlineModule?,
    val repoLoaded: Boolean,
    val isDetailLoading: Boolean,
    val visibleReleases: List<Release>,
    val snackbarController: AppSnackbarController,
)

@Immutable
internal class RepositoryDetailUiActions(
    val onBack: () -> Unit,
    val onOpenUrl: (String) -> Unit,
    val onLoadMoreReleases: () -> Unit,
)

private fun hasReadme(module: OnlineModule?): Boolean {
    return module != null && (!module.readmeHTML.isNullOrEmpty() || !module.readme.isNullOrEmpty())
}

private fun pickRicherModule(current: OnlineModule?, updated: OnlineModule?): OnlineModule? {
    if (updated == null) return current
    if (current == null) return updated
    val currentHasDetail = current.releasesLoaded || hasReadme(current)
    val updatedHasDetail = updated.releasesLoaded || hasReadme(updated)
    return if (!currentHasDetail || updatedHasDetail) updated else current
}

private fun assetMimeType(path: String): Pair<String, String?> {
    return when {
        path.endsWith(".css", ignoreCase = true) -> "text/css" to "utf-8"
        path.endsWith(".js", ignoreCase = true) -> "application/javascript" to "utf-8"
        path.endsWith(".html", ignoreCase = true) -> "text/html" to "utf-8"
        path.endsWith(".svg", ignoreCase = true) -> "image/svg+xml" to "utf-8"
        path.endsWith(".otf", ignoreCase = true) -> "font/otf" to null
        path.endsWith(".ttf", ignoreCase = true) -> "font/ttf" to null
        path.endsWith(".woff2", ignoreCase = true) -> "font/woff2" to null
        path.endsWith(".woff", ignoreCase = true) -> "font/woff" to null
        path.endsWith(".png", ignoreCase = true) -> "image/png" to null
        path.endsWith(".jpg", ignoreCase = true) || path.endsWith(".jpeg", ignoreCase = true) ->
            "image/jpeg" to null
        path.endsWith(".webp", ignoreCase = true) -> "image/webp" to null
        else -> "application/octet-stream" to null
    }
}

private fun interceptRepoWebRequest(
    context: Context,
    request: WebResourceRequest,
): WebResourceResponse? {
    val uri = request.url ?: return null
    val path = uri.path.orEmpty()
    // 代理本地 /android_asset/ 资源，确保新版 CSS/JS/Inter 字体在 https://github.com 源下正常加载。
    if (path.startsWith(ASSET_PREFIX)) {
        val assetPath = path.removePrefix(ASSET_PREFIX)
        return runCatching {
            val stream = context.assets.open(assetPath)
            val (mime, charset) = assetMimeType(assetPath)
            val headers = mapOf("Access-Control-Allow-Origin" to "*")
            WebResourceResponse(mime, charset, 200, "OK", headers, stream)
        }.getOrElse { e ->
            Log.w(App.TAG, "Missing webview asset: $assetPath", e)
            WebResourceResponse(
                "text/plain",
                "utf-8",
                404,
                "Not Found",
                emptyMap(),
                ByteArrayInputStream(ByteArray(0)),
            )
        }
    }

    val scheme = uri.scheme ?: return null
    if (!scheme.startsWith("http")) return null

    return try {
        val reqBuilder = Request.Builder()
            .url(uri.toString())
            .method(request.method, null)
        val requestHeaders = request.requestHeaders
        if (requestHeaders != null) {
            reqBuilder.headers(requestHeaders.toHeaders())
        }
        val response = App.getOkHttpClient().newCall(reqBuilder.build()).execute()
        val body = response.body ?: run {
            response.close()
            return null
        }
        val contentTypeHeader = response.header("content-type", "image/*;charset=utf-8").orEmpty()
        val parts = contentTypeHeader.split(Regex(";\\s*"))
        val mimeType = parts.firstOrNull()?.takeIf { it.isNotBlank() } ?: "image/*"
        val charset = parts.getOrNull(1)
            ?.split(Regex("=\\s*"), limit = 2)
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: "utf-8"
        WebResourceResponse(mimeType, charset, body.byteStream())
    } catch (e: Throwable) {
        Log.w(App.TAG, "Proxy webview request failed: $uri", e)
        WebResourceResponse(
            "text/html",
            "utf-8",
            ByteArrayInputStream(Log.getStackTraceString(e).toByteArray(StandardCharsets.UTF_8)),
        )
    }
}

internal fun buildStyledHtmlAnnotatedString(
    html: String,
    linkColor: androidx.compose.ui.graphics.Color,
    onOpenUrl: (String) -> Unit,
): AnnotatedString {
    val spanned: Spanned = HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT)
    val text = spanned.toString().trimEnd()
    return buildAnnotatedString {
        append(text)
        val length = text.length
        spanned.getSpans(0, length, StyleSpan::class.java).forEach { span ->
            val start = spanned.getSpanStart(span).coerceIn(0, length)
            val end = spanned.getSpanEnd(span).coerceIn(start, length)
            if (start < end) {
                when (span.style) {
                    Typeface.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, end)
                    Typeface.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, end)
                    Typeface.BOLD_ITALIC -> addStyle(
                        SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic),
                        start,
                        end,
                    )
                }
            }
        }
        spanned.getSpans(0, length, URLSpan::class.java).forEach { span ->
            val start = spanned.getSpanStart(span).coerceIn(0, length)
            val end = spanned.getSpanEnd(span).coerceIn(start, length)
            val url = span.url
            if (start < end && !url.isNullOrBlank()) {
                addLink(
                    url = LinkAnnotation.Url(
                        url = url,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ),
                        linkInteractionListener = { onOpenUrl(url) },
                    ),
                    start = start,
                    end = end,
                )
            }
        }
    }
}

private fun filterReleasesByChannel(
    releases: List<Release>?,
    channel: String,
    channelValues: Array<String>,
): List<Release> {
    if (releases.isNullOrEmpty()) return emptyList()
    if (channel == channelValues.getOrNull(2)) {
        return releases
    }
    val stableOnly = channel == channelValues.getOrNull(0)
    return releases.filter { release ->
        if (stableOnly && release.isPrerelease == true) return@filter false
        val name = release.name?.lowercase(Locale.getDefault()) ?: ""
        !name.startsWith("snapshot") && !name.startsWith("nightly")
    }
}

private fun androidx.compose.ui.graphics.Color.toCssHex(): String {
    val argb = toArgb()
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    return String.format(Locale.US, "#%02X%02X%02X", r, g, b)
}

private fun injectDynamicThemeCss(
    html: String,
    isDark: Boolean,
    textColor: androidx.compose.ui.graphics.Color,
    linkColor: androidx.compose.ui.graphics.Color,
): String {
    val colorScheme = if (isDark) "dark" else "light"
    val themeStyle = """
        <style id="lsposed-theme-override">
            :root {
                color-scheme: $colorScheme;
                --background: transparent;
                --textPrimary: ${textColor.toCssHex()};
                --link: ${linkColor.toCssHex()};
            }
            html, body {
                background: transparent !important;
                background-color: transparent !important;
                color: var(--textPrimary);
            }
        </style>
    """.trimIndent()
    val headCloseIdx = html.indexOf("</head>", ignoreCase = true)
    return if (headCloseIdx >= 0) {
        html.substring(0, headCloseIdx) + "\n" + themeStyle + "\n" + html.substring(headCloseIdx)
    } else {
        themeStyle + "\n" + html
    }
}

private fun destroyWebViewSafely(webView: WebView?) {
    if (webView == null) return
    runCatching {
        webView.stopLoading()
        webView.webViewClient = WebViewClient()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.removeAllViews()
        webView.destroy()
    }
}

/**
 * Miuix 与 Material 双皮肤共用的 README WebView 渲染组件。
 *
 * 三重防护：
 * 1. 仅在页面可见时创建 WebView，并强制最小高度 `240.dp`，避免离屏 `0px` 渲染进程被回收；
 * 2. 覆写 [WebViewClient.onRenderProcessGone] 并始终返回 `true`，销毁失效实例后最多重建 1 次；
 * 3. 构造异常或第 2 次崩溃时永久降级为原生富文本与“在浏览器中打开”按钮。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun RepoReadmeWebView(
    moduleKey: String,
    rawReadme: String,
    scrollState: ScrollState,
    textColor: androidx.compose.ui.graphics.Color,
    linkColor: androidx.compose.ui.graphics.Color,
    isPageVisible: Boolean,
    modifier: Modifier = Modifier,
    onOpenUrl: (String) -> Unit,
    fallbackContent: @Composable (AnnotatedString) -> Unit,
) {
    val context = LocalContext.current
    val isDark = LocalSemanticColors.current.isDark
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val coroutineScope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val currentIsPageVisible by rememberUpdatedState(isPageVisible)

    // 以 moduleKey 为作用域记录崩溃次数与降级状态，避免 README 内容刷新后重置保护计数。
    var renderCrashCount by remember(moduleKey) { mutableIntStateOf(0) }
    var fallbackMode by remember(moduleKey) { mutableStateOf(false) }
    var webViewKey by remember(moduleKey) { mutableIntStateOf(0) }

    if (fallbackMode) {
        val fallbackAnnotated = remember(rawReadme, linkColor, onOpenUrl) {
            buildStyledHtmlAnnotatedString(rawReadme, linkColor, onOpenUrl)
        }
        fallbackContent(fallbackAnnotated)
        return
    }

    if (!isPageVisible) {
        return
    }

    // 将 file:///android_asset/ 映射为同源 https://github.com/android_asset/ 并由 shouldInterceptRequest 本地代理，
    // 同时注入当前皮肤动态文字色与链接色 CSS 变量。
    val renderedHtml = remember(rawReadme, isDark, isRtl, textColor, linkColor) {
        val baseHtml = WebViewHtmlHelper.renderHtml(rawReadme, isDark, isRtl)
            .replace("file:///android_asset/", "$GITHUB_BASE_URL$ASSET_PREFIX")
        injectDynamicThemeCss(
            html = baseHtml,
            isDark = isDark,
            textColor = textColor,
            linkColor = linkColor,
        )
    }

    key(webViewKey) {
        var lastLoadedHtml by remember(webViewKey) { mutableStateOf<String?>(null) }
        var webViewRef by remember(webViewKey) { mutableStateOf<WebView?>(null) }

        DisposableEffect(webViewKey) {
            onDispose {
                val toDestroy = webViewRef
                webViewRef = null
                destroyWebViewSafely(toDestroy)
            }
        }

        AndroidView(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp),
            factory = { ctx ->
                try {
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        )
                        setBackgroundColor(Color.TRANSPARENT)
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        settings.apply {
                            // 仅用于 markdown.js 锚点回调与页面交互，禁用窗口打开及本地文件直读。
                            javaScriptEnabled = true
                            javaScriptCanOpenWindowsAutomatically = false
                            offscreenPreRaster = true
                            domStorageEnabled = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            allowContentAccess = false
                            allowFileAccess = false
                            setGeolocationEnabled(false)
                            cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
                            textZoom = 80
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val urlStr = request?.url?.toString() ?: return false
                                if (urlStr.startsWith(ANCHOR_SCHEME)) {
                                    val yPx = urlStr.removePrefix(ANCHOR_SCHEME).toIntOrNull()
                                    if (yPx != null) {
                                        coroutineScope.launch {
                                            scrollState.animateScrollTo(yPx.coerceAtLeast(0))
                                        }
                                    }
                                    return true
                                }
                                onOpenUrl(urlStr)
                                return true
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): WebResourceResponse? {
                                return request?.let { interceptRepoWebRequest(context, it) }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?,
                            ): Boolean {
                                Log.w(
                                    App.TAG,
                                    "RepoReadme WebView render process gone (didCrash=${detail?.didCrash()}, priority=${detail?.rendererPriorityAtExit()})",
                                )
                                val dead = view ?: webViewRef
                                if (dead === webViewRef) {
                                    webViewRef = null
                                }
                                // 严格按 Android 官方规范移除并销毁已崩溃的 WebView，防止宿主被连带杀死。
                                destroyWebViewSafely(dead)
                                lastLoadedHtml = null
                                mainHandler.post {
                                    val nextCount = renderCrashCount + 1
                                    renderCrashCount = nextCount
                                    if (nextCount == 1 && currentIsPageVisible) {
                                        webViewKey++
                                    } else {
                                        fallbackMode = true
                                    }
                                }
                                return true
                            }
                        }
                        webViewRef = this
                    }
                } catch (t: Throwable) {
                    Log.e(App.TAG, "Failed to construct RepoReadme WebView", t)
                    mainHandler.post { fallbackMode = true }
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        )
                    }
                }
            },
            update = { view ->
                val webView = view as? WebView ?: return@AndroidView
                if (webView !== webViewRef) return@AndroidView
                if (lastLoadedHtml != renderedHtml) {
                    lastLoadedHtml = renderedHtml
                    runCatching {
                        webView.loadDataWithBaseURL(
                            GITHUB_BASE_URL,
                            renderedHtml,
                            "text/html",
                            StandardCharsets.UTF_8.name(),
                            null,
                        )
                    }.onFailure { t ->
                        Log.e(App.TAG, "Failed to load README HTML into WebView", t)
                        fallbackMode = true
                    }
                }
            },
        )
    }
}

@Composable
fun RepositoryDetailScreen(packageName: String) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val activityActions = LocalActivityActions.current
    val themeState = LocalAppThemeState.current
    val coroutineScope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val repoLoader = remember { RepoLoader.getInstance() }
    val channelValues = stringArrayResource(R.array.update_channel_values)

    val snackbarController = rememberAppSnackbarController()

    // 对齐官方 v2.2.3 标签顺序：自述文件 -> 版本 -> 信息。
    val tabs = listOf(
        stringResource(R.string.module_readme),
        stringResource(R.string.module_releases),
        stringResource(R.string.module_information),
    )
    val pagerState = rememberPagerState(initialPage = TAB_README, pageCount = { tabs.size })

    var module by remember(packageName) { mutableStateOf(repoLoader.getOnlineModule(packageName)) }
    var repoLoaded by remember { mutableStateOf(repoLoader.isRepoLoaded) }
    var isDetailLoading by remember { mutableStateOf(false) }
    var remoteLoadRequested by remember(packageName) { mutableStateOf(false) }
    var releaseLoadRequestedByUser by remember(packageName) { mutableStateOf(false) }
    var releaseVersion by remember { mutableIntStateOf(0) }

    val triggerDetailFetch: (Boolean) -> Unit = { userInitiated ->
        val current = module
        if (userInitiated || (!remoteLoadRequested && current != null && (!current.releasesLoaded || !hasReadme(current)))) {
            remoteLoadRequested = true
            isDetailLoading = true
            if (userInitiated) {
                releaseLoadRequestedByUser = true
            }
            repoLoader.loadRemoteReleases(packageName)
        }
    }

    // 先订阅 RepoListener 再检查，防止 repo 尚未加载完成时误判为空并提前 pop。
    DisposableEffect(packageName, repoLoader) {
        val listener = object : RepoLoader.RepoListener {
            override fun onRepoLoaded() {
                mainHandler.post {
                    repoLoaded = repoLoader.isRepoLoaded
                    val updated = pickRicherModule(module, repoLoader.getOnlineModule(packageName))
                    module = updated
                    releaseVersion++
                    if (updated != null && !remoteLoadRequested && (!updated.releasesLoaded || !hasReadme(updated))) {
                        remoteLoadRequested = true
                        isDetailLoading = true
                        repoLoader.loadRemoteReleases(packageName)
                    }
                }
            }

            override fun onModuleReleasesLoaded(loadedModule: OnlineModule?) {
                if (loadedModule == null || loadedModule.name != packageName) return
                mainHandler.post {
                    module = loadedModule
                    isDetailLoading = false
                    remoteLoadRequested = false
                    releaseVersion++
                    val list = repoLoader.getReleases(packageName)
                    if (releaseLoadRequestedByUser && (list?.size ?: 1) == 1) {
                        coroutineScope.launch {
                            snackbarController.show(
                                context.getString(R.string.module_release_no_more),
                            )
                        }
                    }
                    releaseLoadRequestedByUser = false
                }
            }

            override fun onThrowable(t: Throwable?) {
                val errMsg = t?.localizedMessage ?: t?.message ?: ""
                mainHandler.post {
                    isDetailLoading = false
                    remoteLoadRequested = false
                    releaseLoadRequestedByUser = false
                    releaseVersion++
                    coroutineScope.launch {
                        snackbarController.show(
                            context.getString(R.string.repo_load_failed, errMsg),
                        )
                    }
                }
            }
        }
        repoLoader.addListener(listener)
        val initial = pickRicherModule(module, repoLoader.getOnlineModule(packageName))
        module = initial
        repoLoaded = repoLoader.isRepoLoaded
        if (initial != null && (!initial.releasesLoaded || !hasReadme(initial))) {
            remoteLoadRequested = true
            isDetailLoading = true
            repoLoader.loadRemoteReleases(packageName)
        }
        onDispose {
            repoLoader.removeListener(listener)
        }
    }

    // 进入 Releases 标签时主动触发远端发布版本加载。
    LaunchedEffect(pagerState.currentPage, packageName) {
        if (pagerState.currentPage == TAB_RELEASES && module?.releasesLoaded != true && !isDetailLoading) {
            triggerDetailFetch(false)
        }
    }

    val currentModule = module
    val title = currentModule?.description?.takeIf { it.isNotBlank() } ?: packageName
    val subtitle = if (currentModule == null && (!repoLoaded || isDetailLoading)) {
        stringResource(R.string.loading)
    } else {
        packageName
    }

    val channel = remember(releaseVersion) {
        App.getPreferences().getString(
            "update_channel",
            channelValues[0],
        ) ?: channelValues[0]
    }
    val rawReleases = remember(currentModule, releaseVersion) {
        if (currentModule == null) {
            null
        } else if (currentModule.releasesLoaded) {
            currentModule.releases
        } else {
            repoLoader.getReleases(packageName) ?: currentModule.releases
        }
    }
    val visibleReleases = remember(rawReleases, channel) {
        filterReleasesByChannel(rawReleases, channel, channelValues)
    }

    val uiState = RepositoryDetailUiState(
        packageName = packageName,
        title = title,
        subtitle = subtitle,
        tabs = tabs,
        pagerState = pagerState,
        module = currentModule,
        repoLoaded = repoLoaded,
        isDetailLoading = isDetailLoading,
        visibleReleases = visibleReleases,
        snackbarController = snackbarController,
    )

    val actions = remember(navController, activityActions, packageName) {
        RepositoryDetailUiActions(
            onBack = { navController.pop() },
            onOpenUrl = activityActions::openUrl,
            onLoadMoreReleases = { triggerDetailFetch(true) },
        )
    }

    when (themeState.uiMode) {
        UiMode.Miuix -> RepositoryDetailMiuix(state = uiState, actions = actions)
        UiMode.Material -> RepositoryDetailMaterial(state = uiState, actions = actions)
    }
}
