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
import android.text.format.Formatter
import android.text.style.StyleSpan
import android.text.style.URLSpan
import android.util.Log
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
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
import androidx.compose.ui.text.style.TextOverflow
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
import org.lsposed.manager.repo.model.ReleaseAsset
import org.lsposed.manager.ui.compose.components.EmptyStateView
import org.lsposed.manager.ui.compose.components.LSPosedSmallTopAppBar
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.components.WebViewHtmlHelper
import org.lsposed.manager.ui.compose.components.rememberSafeBackdrop
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.LocalNavController
import org.lsposed.manager.ui.compose.theme.LocalAppBackdrop
import org.lsposed.manager.ui.compose.theme.LocalAppThemeState
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private const val GITHUB_BASE_URL = "https://github.com"
private const val ASSET_PREFIX = "/android_asset/"
private const val ANCHOR_SCHEME = "lsposed-anchor:"

private const val TAB_INFO = 0
private const val TAB_README = 1
private const val TAB_RELEASES = 2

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

private fun buildStyledHtmlAnnotatedString(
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

    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val localBackdrop = rememberSafeBackdrop(enabled = themeState.enableBlur)

    val tabs = listOf(
        stringResource(R.string.module_information),
        stringResource(R.string.module_readme),
        stringResource(R.string.module_releases),
    )
    val pagerState = rememberPagerState(initialPage = TAB_INFO, pageCount = { tabs.size })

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
                            snackbarHostState.showSnackbar(
                                message = context.getString(R.string.module_release_no_more),
                                duration = SnackbarDuration.Short,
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
                        snackbarHostState.showSnackbar(
                            message = context.getString(R.string.repo_load_failed, errMsg),
                            duration = SnackbarDuration.Short,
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

    CompositionLocalProvider(LocalAppBackdrop provides localBackdrop) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                LSPosedSmallTopAppBar(
                    title = title,
                    subtitle = subtitle,
                    onBack = { navController.pop() },
                    scrollBehavior = scrollBehavior,
                    progressiveBlur = true,
                    actions = {
                        IconButton(
                            onClick = {
                                activityActions.openUrl("https://modules.lsposed.org/module/$packageName")
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInBrowser,
                                contentDescription = stringResource(R.string.menu_open_in_browser),
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    },
                    bottomContent = {
                        if (currentModule != null) {
                            TabRow(
                                tabs = tabs,
                                selectedTabIndex = pagerState.currentPage,
                                onTabSelected = { target ->
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(target)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    },
                )
            },
        ) { innerPadding ->
            val backdropModifier = if (localBackdrop != null) {
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(localBackdrop)
            } else {
                Modifier.fillMaxSize()
            }

            when {
                // repo 尚未加载完成或详情正在拉取：保持页面等待，绝不提前 pop()。
                currentModule == null && (!repoLoaded || isDetailLoading) -> {
                    Box(
                        modifier = backdropModifier.padding(innerPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            InfiniteProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.loading),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }

                currentModule == null -> {
                    Box(
                        modifier = backdropModifier.padding(innerPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyStateView(
                            icon = Icons.Rounded.Info,
                            title = stringResource(R.string.list_empty),
                            subtitle = packageName,
                        )
                    }
                }

                else -> {
                    HorizontalPager(
                        state = pagerState,
                        modifier = backdropModifier,
                        beyondViewportPageCount = 1,
                    ) { page ->
                        when (page) {
                            TAB_INFO -> ModuleInfoTab(
                                module = currentModule,
                                packageName = packageName,
                                contentPadding = innerPadding,
                                nestedScrollConnection = scrollBehavior.nestedScrollConnection,
                                onOpenUrl = activityActions::openUrl,
                            )

                            TAB_README -> ModuleReadmeTab(
                                module = currentModule,
                                isDetailLoading = isDetailLoading,
                                contentPadding = innerPadding,
                                nestedScrollConnection = scrollBehavior.nestedScrollConnection,
                                onOpenUrl = activityActions::openUrl,
                            )

                            TAB_RELEASES -> {
                                val channel = remember(releaseVersion) {
                                    App.getPreferences().getString(
                                        "update_channel",
                                        channelValues[0],
                                    ) ?: channelValues[0]
                                }
                                val rawReleases = remember(currentModule, releaseVersion) {
                                    if (currentModule.releasesLoaded) {
                                        currentModule.releases
                                    } else {
                                        repoLoader.getReleases(packageName) ?: currentModule.releases
                                    }
                                }
                                val visibleReleases = remember(rawReleases, channel) {
                                    filterReleasesByChannel(rawReleases, channel, channelValues)
                                }
                                ModuleReleasesTab(
                                    releases = visibleReleases,
                                    releasesLoaded = currentModule.releasesLoaded,
                                    isLoading = isDetailLoading,
                                    contentPadding = innerPadding,
                                    nestedScrollConnection = scrollBehavior.nestedScrollConnection,
                                    onLoadMore = { triggerDetailFetch(true) },
                                    onOpenUrl = activityActions::openUrl,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleInfoTab(
    module: OnlineModule,
    packageName: String,
    contentPadding: PaddingValues,
    nestedScrollConnection: androidx.compose.ui.input.nestedscroll.NestedScrollConnection,
    onOpenUrl: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 12.dp,
            end = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "overview") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = module.description?.takeIf { it.isNotBlank() } ?: packageName,
                        style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = packageName,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    if (!module.summary.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = module.summary.orEmpty(),
                            style = MiuixTheme.textStyles.body1,
                            color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        )
                    }
                    val stars = module.stargazerCount ?: 0
                    val latestRel = module.latestRelease?.split("-", limit = 2)?.getOrNull(1)
                        ?: module.latestRelease
                    if (stars > 0 || !latestRel.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!latestRel.isNullOrBlank()) {
                                StatusBadge(
                                    text = latestRel,
                                    containerColor = MiuixTheme.colorScheme.primaryContainer,
                                    contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            if (stars > 0) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = stars.toString(),
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val hasHomepage = !module.homepageUrl.isNullOrBlank()
        val hasSource = !module.sourceUrl.isNullOrBlank()
        val repoPageUrl = module.url?.takeIf { it.isNotBlank() }
            ?: "https://modules.lsposed.org/module/$packageName"
        if (hasHomepage || hasSource || repoPageUrl.isNotBlank()) {
            item(key = "links_title") {
                SmallTitle(text = stringResource(R.string.module_information))
            }
            item(key = "links_card") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        var needDivider = false
                        if (hasHomepage) {
                            val url = module.homepageUrl.orEmpty()
                            InfoLinkRow(
                                icon = Icons.Rounded.Language,
                                title = stringResource(R.string.module_information_homepage),
                                value = url,
                                onClick = { onOpenUrl(url) },
                            )
                            needDivider = true
                        }
                        if (hasSource) {
                            if (needDivider) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                            val url = module.sourceUrl.orEmpty()
                            InfoLinkRow(
                                icon = Icons.Rounded.Code,
                                title = stringResource(R.string.module_information_source_url),
                                value = url,
                                onClick = { onOpenUrl(url) },
                            )
                            needDivider = true
                        }
                        if (needDivider) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                        InfoLinkRow(
                            icon = Icons.Rounded.OpenInBrowser,
                            title = stringResource(R.string.menu_open_in_browser),
                            value = repoPageUrl,
                            onClick = { onOpenUrl(repoPageUrl) },
                        )
                    }
                }
            }
        }

        val collaborators = module.collaborators.orEmpty().filter { !it.login.isNullOrBlank() }
        if (collaborators.isNotEmpty()) {
            item(key = "collab_title") {
                SmallTitle(text = stringResource(R.string.module_information_collaborators))
            }
            item(key = "collab_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.module_information_collaborators),
                            style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.Medium),
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        collaborators.forEach { collaborator ->
                            val login = collaborator.login.orEmpty()
                            val displayName = collaborator.name?.takeIf { it.isNotBlank() } ?: login
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { onOpenUrl("https://github.com/$login") }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = displayName,
                                    style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }

        val scopeList = module.scope.orEmpty().filter { it.isNotBlank() }
        if (scopeList.isNotEmpty()) {
            item(key = "scope_title") {
                SmallTitle(text = stringResource(R.string.requested_by_module))
            }
            item(key = "scope_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(16.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        scopeList.forEach { pkg ->
                            StatusBadge(
                                text = pkg,
                                containerColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MiuixTheme.colorScheme.onSurfaceSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoLinkRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ModuleReadmeTab(
    module: OnlineModule,
    isDetailLoading: Boolean,
    contentPadding: PaddingValues,
    nestedScrollConnection: androidx.compose.ui.input.nestedscroll.NestedScrollConnection,
    onOpenUrl: (String) -> Unit,
) {
    val context = LocalContext.current
    val isDark = LocalSemanticColors.current.isDark
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    val rawReadme = module.readmeHTML?.takeIf { it.isNotBlank() }
        ?: module.readme?.takeIf { it.isNotBlank() }

    when {
        rawReadme == null && isDetailLoading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    InfiniteProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.loading),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        rawReadme == null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStateView(
                    icon = Icons.Rounded.Description,
                    title = stringResource(R.string.list_empty),
                )
            }
        }

        else -> {
            // 将 file:///android_asset/ 映射为同源 https://github.com/android_asset/ 并由 shouldInterceptRequest 本地代理。
            val renderedHtml = remember(rawReadme, isDark, isRtl) {
                WebViewHtmlHelper.renderHtml(rawReadme, isDark, isRtl)
                    .replace("file:///android_asset/", "$GITHUB_BASE_URL$ASSET_PREFIX")
            }
            var lastLoadedHtml by remember { mutableStateOf<String?>(null) }
            var webViewRef by remember { mutableStateOf<WebView?>(null) }

            DisposableEffect(Unit) {
                onDispose {
                    webViewRef?.let { wv ->
                        wv.stopLoading()
                        wv.webViewClient = WebViewClient()
                        (wv.parent as? ViewGroup)?.removeView(wv)
                        wv.removeAllViews()
                        wv.destroy()
                    }
                    webViewRef = null
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(nestedScrollConnection)
                    .verticalScroll(scrollState)
                    .padding(
                        top = contentPadding.calculateTopPadding() + 8.dp,
                        bottom = contentPadding.calculateBottomPadding() + 24.dp,
                        start = 12.dp,
                        end = 12.dp,
                    ),
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth(),
                        factory = { ctx ->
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
                                }
                                webViewRef = this
                            }
                        },
                        update = { webView ->
                            if (lastLoadedHtml != renderedHtml) {
                                lastLoadedHtml = renderedHtml
                                webView.loadDataWithBaseURL(
                                    GITHUB_BASE_URL,
                                    renderedHtml,
                                    "text/html",
                                    StandardCharsets.UTF_8.name(),
                                    null,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ModuleReleasesTab(
    releases: List<Release>,
    releasesLoaded: Boolean,
    isLoading: Boolean,
    contentPadding: PaddingValues,
    nestedScrollConnection: androidx.compose.ui.input.nestedscroll.NestedScrollConnection,
    onLoadMore: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val context = LocalContext.current
    val semanticColors = LocalSemanticColors.current
    val dateTimeFormatter = remember {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
            .withLocale(App.getLocale())
            .withZone(ZoneId.systemDefault())
    }

    if (releases.isEmpty() && isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                InfiniteProgressIndicator()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.loading),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 12.dp,
            end = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (releases.isEmpty() && releasesLoaded) {
            item(key = "empty") {
                EmptyStateView(
                    icon = Icons.Rounded.Inventory2,
                    title = stringResource(R.string.list_empty),
                )
            }
        } else {
            itemsIndexed(
                items = releases,
                key = { index, item ->
                    "${index}_${item.tagName ?: item.url ?: item.name ?: item.hashCode()}"
                },
            ) { _, release ->
                ReleaseCard(
                    context = context,
                    release = release,
                    dateTimeFormatter = dateTimeFormatter,
                    noticeBg = semanticColors.noticeCardBg,
                    noticeContent = semanticColors.noticeCardContent,
                    onOpenUrl = onOpenUrl,
                )
            }
        }

        if (!releasesLoaded) {
            item(key = "load_more") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(14.dp),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLoading) {
                            InfiniteProgressIndicator()
                        } else {
                            TextButton(
                                text = stringResource(R.string.module_release_load_more),
                                onClick = onLoadMore,
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseCard(
    context: Context,
    release: Release,
    dateTimeFormatter: DateTimeFormatter,
    noticeBg: androidx.compose.ui.graphics.Color,
    noticeContent: androidx.compose.ui.graphics.Color,
    onOpenUrl: (String) -> Unit,
) {
    val primaryColor = MiuixTheme.colorScheme.primary
    val publishedText = remember(release.publishedAt) {
        val raw = release.publishedAt
        if (raw.isNullOrBlank()) {
            ""
        } else {
            runCatching {
                dateTimeFormatter.format(Instant.parse(raw))
            }.getOrDefault(raw)
        }
    }
    val notesAnnotated = remember(release.descriptionHTML, release.description, primaryColor) {
        val html = release.descriptionHTML
        when {
            !html.isNullOrBlank() -> buildStyledHtmlAnnotatedString(html, primaryColor, onOpenUrl)
            !release.description.isNullOrBlank() -> AnnotatedString(release.description.orEmpty().trim())
            else -> null
        }
    }
    val assets = release.releaseAssets.orEmpty()

    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = release.name?.takeIf { it.isNotBlank() } ?: release.tagName.orEmpty(),
                    style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (release.isPrerelease == true) {
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge(
                        text = stringResource(R.string.update_channel_bate),
                        containerColor = noticeBg,
                        contentColor = noticeContent,
                    )
                }
            }

            if (publishedText.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.module_repo_published_time, publishedText),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            if (notesAnnotated != null && notesAnnotated.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = notesAnnotated,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                )
            }

            if (assets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.module_release_view_assets),
                    style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    assets.forEach { asset ->
                        ReleaseAssetRow(
                            context = context,
                            asset = asset,
                            onOpenUrl = onOpenUrl,
                        )
                    }
                }
            }

            val releaseUrl = release.url
            if (!releaseUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        text = stringResource(R.string.menu_open_in_browser),
                        onClick = { onOpenUrl(releaseUrl) },
                        colors = ButtonDefaults.textButtonColors(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReleaseAssetRow(
    context: Context,
    asset: ReleaseAsset,
    onOpenUrl: (String) -> Unit,
) {
    val sizeStr = remember(asset.size) {
        Formatter.formatShortFileSize(context, asset.size.toLong())
    }
    val countStr = pluralStringResource(
        R.plurals.module_release_assets_download_count,
        asset.downloadCount,
        asset.downloadCount,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = !asset.downloadUrl.isNullOrBlank()) {
                asset.downloadUrl?.let(onOpenUrl)
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Download,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = asset.name.orEmpty(),
                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$sizeStr · $countStr",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
