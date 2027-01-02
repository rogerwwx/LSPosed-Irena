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

import android.content.Context
import android.text.format.Formatter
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
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.lsposed.manager.App
import org.lsposed.manager.R
import org.lsposed.manager.repo.model.OnlineModule
import org.lsposed.manager.repo.model.Release
import org.lsposed.manager.repo.model.ReleaseAsset
import org.lsposed.manager.ui.compose.components.EmptyStateView
import org.lsposed.manager.ui.compose.components.LSPosedSmallTopAppBar
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.components.rememberSafeBackdrop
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
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun RepositoryDetailMiuix(
    state: RepositoryDetailUiState,
    actions: RepositoryDetailUiActions,
) {
    val themeState = LocalAppThemeState.current
    val coroutineScope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val localBackdrop = rememberSafeBackdrop(enabled = themeState.enableBlur)
    val currentModule = state.module

    CompositionLocalProvider(LocalAppBackdrop provides localBackdrop) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(state.snackbarController.miuixHostState) },
            topBar = {
                LSPosedSmallTopAppBar(
                    title = state.title,
                    subtitle = state.subtitle,
                    onBack = actions.onBack,
                    scrollBehavior = scrollBehavior,
                    progressiveBlur = true,
                    actions = {
                        val repoPageUrl = currentModule?.url?.takeIf { it.isNotBlank() }
                            ?: "https://modules.lsposed.org/module/${state.packageName}"
                        IconButton(onClick = { actions.onOpenUrl(repoPageUrl) }) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = stringResource(R.string.menu_open_in_browser),
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    },
                    bottomContent = {
                        if (currentModule != null) {
                            TabRow(
                                tabs = state.tabs,
                                selectedTabIndex = state.pagerState.currentPage,
                                onTabSelected = { target ->
                                    coroutineScope.launch {
                                        state.pagerState.animateScrollToPage(target)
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
                currentModule == null && (!state.repoLoaded || state.isDetailLoading) -> {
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
                            subtitle = state.packageName,
                        )
                    }
                }

                else -> {
                    HorizontalPager(
                        state = state.pagerState,
                        modifier = backdropModifier,
                        beyondViewportPageCount = 0,
                    ) { page ->
                        when (page) {
                            TAB_README -> ModuleReadmeTabMiuix(
                                packageName = state.packageName,
                                module = currentModule,
                                isDetailLoading = state.isDetailLoading,
                                isPageVisible = state.pagerState.currentPage == TAB_README,
                                contentPadding = innerPadding,
                                nestedScrollConnection = scrollBehavior.nestedScrollConnection,
                                onOpenUrl = actions.onOpenUrl,
                            )

                            TAB_RELEASES -> ModuleReleasesTabMiuix(
                                releases = state.visibleReleases,
                                releasesLoaded = currentModule.releasesLoaded,
                                isLoading = state.isDetailLoading,
                                baseUrl = currentModule.sourceUrl?.takeIf { it.isNotBlank() },
                                contentPadding = innerPadding,
                                nestedScrollConnection = scrollBehavior.nestedScrollConnection,
                                onLoadMore = actions.onLoadMoreReleases,
                                onOpenUrl = actions.onOpenUrl,
                            )

                            TAB_INFO -> ModuleInfoTabMiuix(
                                module = currentModule,
                                packageName = state.packageName,
                                contentPadding = innerPadding,
                                nestedScrollConnection = scrollBehavior.nestedScrollConnection,
                                onOpenUrl = actions.onOpenUrl,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleInfoTabMiuix(
    module: OnlineModule,
    packageName: String,
    contentPadding: PaddingValues,
    nestedScrollConnection: NestedScrollConnection,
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
                            InfoLinkRowMiuix(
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
                            InfoLinkRowMiuix(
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
                        InfoLinkRowMiuix(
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
private fun InfoLinkRowMiuix(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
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

@Composable
private fun ModuleReadmeTabMiuix(
    packageName: String,
    module: OnlineModule,
    isDetailLoading: Boolean,
    isPageVisible: Boolean,
    contentPadding: PaddingValues,
    nestedScrollConnection: NestedScrollConnection,
    onOpenUrl: (String) -> Unit,
) {
    val scrollState = rememberScrollState()
    val rawReadme = module.readmeHTML?.takeIf { it.isNotBlank() }
        ?: module.readme?.takeIf { it.isNotBlank() }
    val repoPageUrl = module.url?.takeIf { it.isNotBlank() }
        ?: "https://modules.lsposed.org/module/$packageName"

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
                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    RepoReadmeWebView(
                        moduleKey = packageName,
                        rawReadme = rawReadme,
                        scrollState = scrollState,
                        textColor = MiuixTheme.colorScheme.onSurface,
                        linkColor = MiuixTheme.colorScheme.primary,
                        isPageVisible = isPageVisible,
                        modifier = Modifier.fillMaxWidth(),
                        baseUrl = module.sourceUrl?.takeIf { it.isNotBlank() },
                        codeBgColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                        quoteColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        dividerColor = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.38f),
                        onOpenUrl = onOpenUrl,
                        fallbackContent = { annotated ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TextButton(
                                    text = stringResource(R.string.menu_open_in_browser),
                                    onClick = { onOpenUrl(repoPageUrl) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.textButtonColorsPrimary(),
                                )
                                Text(
                                    text = annotated,
                                    style = MiuixTheme.textStyles.body2.copy(lineHeight = 22.sp),
                                    color = MiuixTheme.colorScheme.onSurface,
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
private fun ModuleReleasesTabMiuix(
    releases: List<Release>,
    releasesLoaded: Boolean,
    isLoading: Boolean,
    baseUrl: String?,
    contentPadding: PaddingValues,
    nestedScrollConnection: NestedScrollConnection,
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (releases.isEmpty() && releasesLoaded) {
            item(key = "empty") {
                EmptyStateView(
                    icon = Icons.Rounded.Inventory2,
                    title = stringResource(R.string.module_release_no_more),
                )
            }
        } else {
            itemsIndexed(
                items = releases,
                key = { index, item ->
                    "${index}_${item.tagName ?: item.url ?: item.name ?: item.hashCode()}"
                },
            ) { _, release ->
                ReleaseCardMiuix(
                    context = context,
                    release = release,
                    baseUrl = baseUrl,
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
private fun ReleaseCardMiuix(
    context: Context,
    release: Release,
    baseUrl: String?,
    dateTimeFormatter: DateTimeFormatter,
    noticeBg: Color,
    noticeContent: Color,
    onOpenUrl: (String) -> Unit,
) {
    val primaryColor = MiuixTheme.colorScheme.primary
    val codeBgColor = MiuixTheme.colorScheme.surfaceContainerHigh
    val quoteColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val dividerColor = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.38f)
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
    val notesAnnotated = remember(
        release.descriptionHTML,
        release.description,
        primaryColor,
        codeBgColor,
        quoteColor,
        dividerColor,
        baseUrl,
        onOpenUrl,
    ) {
        val html = release.descriptionHTML
        when {
            !html.isNullOrBlank() -> renderGitHubHtmlToAnnotatedString(
                html = html,
                linkColor = primaryColor,
                codeBgColor = codeBgColor,
                quoteColor = quoteColor,
                dividerColor = dividerColor,
                baseUrl = baseUrl,
                onOpenUrl = onOpenUrl,
            )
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
                    style = MiuixTheme.textStyles.body2.copy(lineHeight = 21.sp),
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
                        ReleaseAssetRowMiuix(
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
private fun ReleaseAssetRowMiuix(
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
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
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
        Box(
            modifier = Modifier.size(35.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = if (!asset.downloadUrl.isNullOrBlank()) {
                    MiuixTheme.colorScheme.primary
                } else {
                    MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.38f)
                },
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
