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
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import org.lsposed.manager.ui.compose.components.CombinedScaffoldPaddingValues
import org.lsposed.manager.ui.compose.components.ExpressiveEmptyState
import org.lsposed.manager.ui.compose.components.ExpressiveLargeTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.ExpressiveStatusBadge
import org.lsposed.manager.ui.compose.components.ExpressiveTabRow
import org.lsposed.manager.ui.compose.components.SegmentedColumn
import org.lsposed.manager.ui.compose.components.SegmentedListItemRow
import org.lsposed.manager.ui.compose.components.TonalCard
import org.lsposed.manager.ui.compose.components.expressiveSurfaceColor
import org.lsposed.manager.ui.compose.components.scrolledTopBarBackground
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun RepositoryDetailMaterial(
    state: RepositoryDetailUiState,
    actions: RepositoryDetailUiActions,
) {
    val coroutineScope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val baseSurface = expressiveSurfaceColor()
    val scrolledSurface = MaterialTheme.colorScheme.surfaceContainerHigh
    val currentModule = state.module

    ExpressiveScaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = baseSurface,
        snackbarHost = { SnackbarHost(state.snackbarController.materialHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .scrolledTopBarBackground(
                        scrollBehavior = scrollBehavior,
                        containerColor = baseSurface,
                        scrolledContainerColor = scrolledSurface,
                    ),
            ) {
                ExpressiveLargeTopAppBar(
                    title = state.title,
                    subtitle = state.subtitle,
                    onBack = actions.onBack,
                    scrollBehavior = scrollBehavior,
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                    actions = {
                        val repoPageUrl = currentModule?.url?.takeIf { it.isNotBlank() }
                            ?: "https://modules.lsposed.org/module/${state.packageName}"
                        IconButton(onClick = { actions.onOpenUrl(repoPageUrl) }) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = stringResource(R.string.menu_open_in_browser),
                            )
                        }
                    },
                )
                if (currentModule != null) {
                    ExpressiveTabRow(
                        selectedTabIndex = state.pagerState.currentPage,
                        tabs = state.tabs,
                        onSelect = { target ->
                            coroutineScope.launch {
                                state.pagerState.animateScrollToPage(target)
                            }
                        },
                        containerColor = Color.Transparent,
                    )
                }
            }
        },
    ) { innerPadding ->
        when {
            // repo 尚未加载完成或详情正在拉取：保持页面等待，绝不提前 pop()。
            currentModule == null && (!state.repoLoaded || state.isDetailLoading) -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            currentModule == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.Info,
                        title = stringResource(R.string.list_empty),
                        subtitle = state.packageName,
                    )
                }
            }

            else -> {
                HorizontalPager(
                    state = state.pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 0,
                ) { page ->
                    when (page) {
                        TAB_README -> ModuleReadmeTabMaterial(
                            packageName = state.packageName,
                            module = currentModule,
                            isDetailLoading = state.isDetailLoading,
                            isPageVisible = state.pagerState.currentPage == TAB_README,
                            contentPadding = innerPadding,
                            nestedScrollConnection = scrollBehavior.nestedScrollConnection,
                            onOpenUrl = actions.onOpenUrl,
                        )

                        TAB_RELEASES -> ModuleReleasesTabMaterial(
                            releases = state.visibleReleases,
                            releasesLoaded = currentModule.releasesLoaded,
                            isLoading = state.isDetailLoading,
                            baseUrl = currentModule.sourceUrl?.takeIf { it.isNotBlank() },
                            contentPadding = innerPadding,
                            nestedScrollConnection = scrollBehavior.nestedScrollConnection,
                            onLoadMore = actions.onLoadMoreReleases,
                            onOpenUrl = actions.onOpenUrl,
                        )

                        TAB_INFO -> ModuleInfoTabMaterial(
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

private data class RepoLinkEntry(
    val icon: ImageVector,
    val title: String,
    val url: String,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleInfoTabMaterial(
    module: OnlineModule,
    packageName: String,
    contentPadding: PaddingValues,
    nestedScrollConnection: NestedScrollConnection,
    onOpenUrl: (String) -> Unit,
) {
    val links = buildList {
        if (!module.homepageUrl.isNullOrBlank()) {
            add(
                RepoLinkEntry(
                    icon = Icons.Filled.Language,
                    title = stringResource(R.string.module_information_homepage),
                    url = module.homepageUrl.orEmpty(),
                ),
            )
        }
        if (!module.sourceUrl.isNullOrBlank()) {
            add(
                RepoLinkEntry(
                    icon = Icons.Filled.Code,
                    title = stringResource(R.string.module_information_source_url),
                    url = module.sourceUrl.orEmpty(),
                ),
            )
        }
        val repoPageUrl = module.url?.takeIf { it.isNotBlank() }
            ?: "https://modules.lsposed.org/module/$packageName"
        if (repoPageUrl.isNotBlank()) {
            add(
                RepoLinkEntry(
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    title = stringResource(R.string.menu_open_in_browser),
                    url = repoPageUrl,
                ),
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
        contentPadding = CombinedScaffoldPaddingValues(
            scaffoldPadding = contentPadding,
            extraTop = 12.dp,
            extraBottom = 24.dp,
        ),
    ) {
        item(key = "overview") {
            TonalCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                ) {
                    Text(
                        text = module.description?.takeIf { it.isNotBlank() } ?: packageName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!module.summary.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = module.summary.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val stars = module.stargazerCount ?: 0
                    val latestRel = module.latestRelease?.split("-", limit = 2)?.getOrNull(1)
                        ?: module.latestRelease
                    if (stars > 0 || !latestRel.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!latestRel.isNullOrBlank()) {
                                ExpressiveStatusBadge(
                                    text = latestRel,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            if (stars > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = stars.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (links.isNotEmpty()) {
            item(key = "links_group") {
                Spacer(modifier = Modifier.height(12.dp))
                SegmentedColumn(
                    title = stringResource(R.string.module_information),
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    links.forEachIndexed { index, entry ->
                        SegmentedListItemRow(
                            index = index,
                            count = links.size,
                            title = entry.title,
                            summary = entry.url,
                            leadingContent = {
                                Icon(
                                    imageVector = entry.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            onClick = { onOpenUrl(entry.url) },
                        )
                    }
                }
            }
        }

        val collaborators = module.collaborators.orEmpty().filter { !it.login.isNullOrBlank() }
        if (collaborators.isNotEmpty()) {
            item(key = "collab_card") {
                Spacer(modifier = Modifier.height(12.dp))
                SegmentedColumn(
                    title = stringResource(R.string.module_information_collaborators),
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    collaborators.forEachIndexed { index, collaborator ->
                        val login = collaborator.login.orEmpty()
                        val displayName = collaborator.name?.takeIf { it.isNotBlank() } ?: login
                        SegmentedListItemRow(
                            index = index,
                            count = collaborators.size,
                            title = displayName,
                            summary = if (displayName != login) "@$login" else null,
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Filled.Group,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            onClick = { onOpenUrl("https://github.com/$login") },
                        )
                    }
                }
            }
        }

        val scopeList = module.scope.orEmpty().filter { it.isNotBlank() }
        if (scopeList.isNotEmpty()) {
            item(key = "scope_card") {
                Spacer(modifier = Modifier.height(12.dp))
                SegmentedColumn(
                    title = stringResource(R.string.requested_by_module),
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    TonalCard(modifier = Modifier.fillMaxWidth()) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            scopeList.forEach { pkg ->
                                ExpressiveStatusBadge(
                                    text = pkg,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleReadmeTabMaterial(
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
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                ExpressiveEmptyState(
                    icon = Icons.Rounded.Description,
                    title = stringResource(R.string.list_empty),
                )
            }
        }

        else -> {
            // 对齐官方 Material README 页：直接铺在洁净表面上并保留 16.dp 内边距，不额外嵌套大圆角外框。
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(nestedScrollConnection)
                    .verticalScroll(scrollState)
                    .padding(
                        CombinedScaffoldPaddingValues(
                            scaffoldPadding = contentPadding,
                            extraTop = 16.dp,
                            extraBottom = 24.dp,
                            horizontal = 16.dp,
                        ),
                    ),
            ) {
                RepoReadmeWebView(
                    moduleKey = packageName,
                    rawReadme = rawReadme,
                    scrollState = scrollState,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    linkColor = MaterialTheme.colorScheme.primary,
                    isPageVisible = isPageVisible,
                    modifier = Modifier.fillMaxWidth(),
                    baseUrl = module.sourceUrl?.takeIf { it.isNotBlank() },
                    codeBgColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    quoteColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    dividerColor = MaterialTheme.colorScheme.outlineVariant,
                    onOpenUrl = onOpenUrl,
                    fallbackContent = { annotated ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            FilledTonalButton(
                                onClick = { onOpenUrl(repoPageUrl) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInBrowser,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = stringResource(R.string.menu_open_in_browser))
                            }
                            Text(
                                text = annotated,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ModuleReleasesTabMaterial(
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
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
        contentPadding = CombinedScaffoldPaddingValues(
            scaffoldPadding = contentPadding,
            extraTop = 12.dp,
            extraBottom = 24.dp,
            horizontal = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        if (releases.isEmpty() && releasesLoaded) {
            item(key = "empty", contentType = "empty") {
                ExpressiveEmptyState(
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
                contentType = { _, _ -> "release_card" },
            ) { _, release ->
                ReleaseCardMaterial(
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
                TonalCard(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        } else {
                            FilledTonalButton(onClick = onLoadMore) {
                                Text(text = stringResource(R.string.module_release_load_more))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseCardMaterial(
    context: Context,
    release: Release,
    baseUrl: String?,
    dateTimeFormatter: DateTimeFormatter,
    noticeBg: Color,
    noticeContent: Color,
    onOpenUrl: (String) -> Unit,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeBgColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val quoteColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dividerColor = MaterialTheme.colorScheme.outlineVariant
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
    var assetsExpanded by remember(release.tagName, release.name) { mutableStateOf(true) }

    TonalCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = release.name?.takeIf { it.isNotBlank() } ?: release.tagName.orEmpty(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (release.isPrerelease == true) {
                    Spacer(modifier = Modifier.width(8.dp))
                    ExpressiveStatusBadge(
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
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (notesAnnotated != null && notesAnnotated.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = notesAnnotated,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (assets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { assetsExpanded = !assetsExpanded }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${stringResource(R.string.module_release_view_assets)} (${assets.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        imageVector = if (assetsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                AnimatedVisibility(visible = assetsExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        assets.forEach { asset ->
                            ReleaseAssetRowMaterial(
                                context = context,
                                asset = asset,
                                onOpenUrl = onOpenUrl,
                            )
                        }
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
                    TextButton(onClick = { onOpenUrl(releaseUrl) }) {
                        Icon(
                            imageVector = Icons.Filled.OpenInBrowser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.menu_open_in_browser))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseAssetRowMaterial(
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = asset.name.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$sizeStr · $countStr",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(
                onClick = { asset.downloadUrl?.let(onOpenUrl) },
                enabled = !asset.downloadUrl.isNullOrBlank(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
