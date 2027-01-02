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

package org.lsposed.manager.ui.compose.screen.modules

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.lsposed.lspd.models.UserInfo
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import org.lsposed.manager.adapters.AppHelper
import org.lsposed.manager.ui.compose.components.AppIconImage
import org.lsposed.manager.ui.compose.components.EmptyStateView
import org.lsposed.manager.ui.compose.components.LSPosedConfirmDialog
import org.lsposed.manager.ui.compose.components.LSPosedTopAppBar
import org.lsposed.manager.ui.compose.components.MiuixSearchField
import org.lsposed.manager.ui.compose.components.StatusBadge
import org.lsposed.manager.ui.compose.components.rememberMiuixRefreshTexts
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val WarningBarColor = Color(0xFFF5A623)
private val WarningBarLightText = Color(0xFF8C5300)

/**
 * Miuix 皮肤下的 dexopt `speed` 编译弹窗。
 */
@Composable
internal fun CompileSpeedDialogMiuix(
    show: Boolean,
    lastTarget: CompileDialogTarget?,
    state: CompileUiState,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    OverlayDialog(
        show = show,
        title = lastTarget?.appName ?: stringResource(R.string.compile_speed),
        summary = lastTarget?.packageName,
        onDismissRequest = {
            if (state !is CompileUiState.Running) {
                onDismiss()
            }
        },
    ) {
        when (state) {
            CompileUiState.Running -> {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    InfiniteProgressIndicator()
                    Text(
                        text = stringResource(R.string.compile_speed_msg),
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            CompileUiState.Success -> {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = LocalSemanticColors.current.successCardContent,
                    )
                    Text(
                        text = stringResource(R.string.compile_done),
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(
                    text = stringResource(android.R.string.ok),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }

            is CompileUiState.Failed -> {
                val message = if (state.detail == null) {
                    context.getString(R.string.compile_failed)
                } else {
                    context.getString(R.string.compile_failed_with_info) + state.detail
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.error,
                    )
                    Text(
                        text = message,
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(
                    text = stringResource(android.R.string.ok),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

/**
 * Miuix 皮肤下的模块列表页视图（对齐官方 `ModulesScreenMiuix`：内嵌搜索栏、无悬浮 FAB、`50.dp` 图标 / `16.dp` 卡片内距）。
 */
@Composable
internal fun ModulesMiuix(
    contentPadding: PaddingValues,
    state: ModulesUiState,
    callbacks: ModulesUiCallbacks,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val users = state.users
    val showUserTabs = state.showUserTabs
    val activeUser = state.activeUser
    val sortFieldLabels = state.texts.sortFieldLabels

    Column(modifier = Modifier.fillMaxSize()) {
        LSPosedTopAppBar(
            title = stringResource(R.string.Modules),
            subtitle = state.texts.subtitle,
            scrollBehavior = scrollBehavior,
            actions = {
                // 多用户安装入口放在顶栏（遵循官方无悬浮底部 FAB）
                if (showUserTabs && activeUser != null) {
                    IconButton(onClick = callbacks.onOpenPickUserModuleDialog) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.add_module_to_user),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }

                IconButton(onClick = callbacks.onToggleSearch) {
                    Icon(
                        imageVector = if (state.searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }

                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Sort,
                            contentDescription = stringResource(R.string.menu_sort),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                    OverlayListPopup(
                        show = showSortMenu,
                        alignment = PopupPositionProvider.Align.End,
                        onDismissRequest = { showSortMenu = false },
                    ) {
                        ListPopupColumn {
                            val currentField = (state.sortMode / 2).coerceIn(0, 3)
                            val isReversed = state.sortMode % 2 != 0
                            sortFieldLabels.forEachIndexed { index, label ->
                                DropdownImpl(
                                    text = label,
                                    optionSize = sortFieldLabels.size + 1,
                                    isSelected = currentField == index,
                                    index = index,
                                    onSelectedIndexChange = {
                                        val next = index * 2 + if (isReversed) 1 else 0
                                        callbacks.onSortModeChange(next)
                                        showSortMenu = false
                                    },
                                )
                            }
                            DropdownImpl(
                                text = stringResource(R.string.sort_reverse),
                                optionSize = sortFieldLabels.size + 1,
                                isSelected = isReversed,
                                index = sortFieldLabels.size,
                                onSelectedIndexChange = {
                                    val next = if (state.sortMode % 2 == 0) state.sortMode + 1 else state.sortMode - 1
                                    callbacks.onSortModeChange(next)
                                    showSortMenu = false
                                },
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = { showMoreMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                    OverlayListPopup(
                        show = showMoreMenu,
                        alignment = PopupPositionProvider.Align.End,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        val moreEntries = buildList<Pair<String, () -> Unit>> {
                            if (showUserTabs && activeUser != null) {
                                add(stringResource(R.string.add_module_to_user) to callbacks.onOpenPickUserModuleDialog)
                            }
                            add(stringResource(R.string.menuReload) to callbacks.onRefresh)
                            add(state.texts.disableAllLabel to callbacks.onRequestDisableAll)
                        }
                        ListPopupColumn {
                            moreEntries.forEachIndexed { index, (label, action) ->
                                DropdownImpl(
                                    text = label,
                                    optionSize = moreEntries.size,
                                    isSelected = false,
                                    index = index,
                                    onSelectedIndexChange = {
                                        showMoreMenu = false
                                        action()
                                    },
                                )
                            }
                        }
                    }
                }
            },
            bottomContent = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (state.searchExpanded) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            MiuixSearchField(
                                query = state.searchQuery,
                                onQueryChange = callbacks.onSearchQueryChange,
                                placeholder = stringResource(R.string.Modules),
                            )
                        }
                    }
                    if (showUserTabs) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            TabRow(
                                tabs = users.map { it.name ?: "User ${it.id}" },
                                selectedTabIndex = state.selectedUserIndex.coerceIn(0, (users.size - 1).coerceAtLeast(0)),
                                onTabSelected = callbacks.onSelectUserIndex,
                            )
                        }
                    }
                }
            },
        )

        PullToRefresh(
            isRefreshing = state.isRefreshing || !state.snapshot.isLoaded,
            onRefresh = callbacks.onRefresh,
            topAppBarScrollBehavior = scrollBehavior,
            refreshTexts = rememberMiuixRefreshTexts(),
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 12.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.snapshot.isLoaded && state.displayModules.isEmpty()) {
                    item(key = "empty") {
                        EmptyStateView(
                            icon = Icons.Rounded.Extension,
                            title = stringResource(R.string.list_empty),
                        )
                    }
                } else {
                    items(
                        items = state.displayModules,
                        key = { "${it.module.packageName}!${it.module.userId}" },
                    ) { item ->
                        ModuleCardMiuix(
                            item = item,
                            users = users,
                            showUserBadge = showUserTabs || item.module.userId != 0,
                            outdatedApiBadge = state.texts.outdatedApiBadge,
                            onOpenDetail = { callbacks.onOpenDetail(item) },
                            onToggleEnabled = { checked -> callbacks.onToggleEnabled(item, checked) },
                            onLaunch = { callbacks.onLaunch(item) },
                            onOtherApp = { callbacks.onOtherApp(item) },
                            onAppInfo = { callbacks.onAppInfo(item) },
                            onViewInRepo = { callbacks.onViewInRepo(item) },
                            onCompileSpeed = { callbacks.onCompileSpeed(item) },
                            onResetScopeRequest = { callbacks.onResetScopeRequest(item) },
                            onRequestInstallToUser = { user -> callbacks.onRequestInstallToUser(item, user) },
                            onRequestUninstall = { callbacks.onRequestUninstall(item) },
                            canInstallToUser = { user -> callbacks.canInstallToUser(item, user) },
                        )
                    }
                }
            }
        }
    }

    // 卸载确认弹窗
    val uninstallTarget = state.pendingUninstall
    LSPosedConfirmDialog(
        show = uninstallTarget != null,
        title = uninstallTarget?.appName.orEmpty(),
        summary = stringResource(R.string.module_uninstall_message),
        confirmText = stringResource(R.string.module_uninstall),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = callbacks.onConfirmUninstall,
        onDismiss = callbacks.onDismissUninstall,
    )

    // 全部禁用确认弹窗
    LSPosedConfirmDialog(
        show = state.pendingDisableAll,
        title = state.texts.disableAllTitle,
        summary = state.texts.disableAllSummary,
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        isDestructive = true,
        onConfirm = callbacks.onConfirmDisableAll,
        onDismiss = callbacks.onDismissDisableAll,
    )

    // 安装到其他用户确认弹窗
    val installTarget = state.pendingInstallToUser
    LSPosedConfirmDialog(
        show = installTarget != null,
        title = installTarget?.let { stringResource(R.string.install_to_user, it.user.name ?: "User ${it.user.id}") }.orEmpty(),
        summary = installTarget?.let {
            stringResource(R.string.install_to_user_message, it.appName, it.user.name ?: "User ${it.user.id}")
        },
        confirmText = stringResource(android.R.string.ok),
        dismissText = stringResource(android.R.string.cancel),
        onConfirm = callbacks.onConfirmInstallToUser,
        onDismiss = callbacks.onDismissInstallToUser,
    )

    // 多用户场景选择安装到当前用户弹窗
    OverlayDialog(
        show = state.showPickUserModuleDialog && activeUser != null,
        title = activeUser?.let { stringResource(R.string.install_to_user, it.name ?: "User ${it.id}") }.orEmpty(),
        onDismissRequest = callbacks.onDismissPickUserModuleDialog,
    ) {
        if (state.pickableModulesForActiveUser.isEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.list_empty),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(modifier = Modifier.height(12.dp))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(
                    items = state.pickableModulesForActiveUser,
                    key = { "${it.module.packageName}!${it.module.userId}" },
                ) { candidate ->
                    Card(
                        onClick = { callbacks.onPickModuleForActiveUser(candidate) },
                        showIndication = true,
                        insideMargin = PaddingValues(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AppIconImage(
                                packageInfo = candidate.module.pkg,
                                packageName = candidate.module.packageName,
                                modifier = Modifier.size(36.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = candidate.appName,
                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = candidate.module.packageName,
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        TextButton(
            text = stringResource(android.R.string.cancel),
            onClick = callbacks.onDismissPickUserModuleDialog,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.textButtonColors(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleCardMiuix(
    item: ModuleListItem,
    users: List<UserInfo>,
    showUserBadge: Boolean,
    outdatedApiBadge: String,
    onOpenDetail: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onLaunch: () -> Unit,
    onOtherApp: () -> Unit,
    onAppInfo: () -> Unit,
    onViewInRepo: () -> Unit,
    onCompileSpeed: () -> Unit,
    onResetScopeRequest: () -> Unit,
    onRequestInstallToUser: (UserInfo) -> Unit,
    onRequestUninstall: () -> Unit,
    canInstallToUser: (UserInfo) -> Boolean,
) {
    val semantic = LocalSemanticColors.current
    var showMenu by remember { mutableStateOf(false) }
    var descriptionExpanded by remember { mutableStateOf(false) }
    var hasLaunchIntent by remember { mutableStateOf(false) }
    var installableUsers by remember { mutableStateOf<List<UserInfo>>(emptyList()) }

    val openMenu: () -> Unit = {
        showMenu = true
    }

    LaunchedEffect(showMenu, item.module.packageName, item.module.userId, users) {
        if (!showMenu) return@LaunchedEffect
        val (launchable, targets) = withContext(Dispatchers.IO) {
            val intent = AppHelper.getSettingsIntent(item.module.packageName, item.module.userId)
            val availableUsers = if (item.module.userId == 0) {
                (ConfigManager.getUsers() ?: users).filter { canInstallToUser(it) }
            } else {
                emptyList()
            }
            (intent != null) to availableUsers
        }
        hasLaunchIntent = launchable
        installableUsers = targets
    }

    val module = item.module
    val titleText = if (module.userId != 0) "${item.appName} (${module.userId})" else item.appName
    val versionPart = "${module.versionName ?: ""} (${module.versionCode})".trim()
    val moduleApi = if (module.targetVersion > 0) module.targetVersion else module.minVersion
    val contentAlpha = if (item.enabled) 1f else 0.62f
    val warningContentColor = if (semantic.isDark) WarningBarColor else WarningBarLightText

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        insideMargin = PaddingValues(16.dp),
        showIndication = true,
        onClick = onOpenDetail,
        onLongPress = openMenu,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIconImage(
                    packageInfo = module.pkg,
                    packageName = module.packageName,
                    modifier = Modifier
                        .size(50.dp)
                        .alpha(contentAlpha),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .alpha(contentAlpha),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = titleText,
                        style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.app_version, versionPart),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        if (moduleApi > 0) {
                            StatusBadge(
                                text = "API $moduleApi",
                                containerColor = MiuixTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (item.isOutdatedModernApi) {
                            StatusBadge(
                                text = outdatedApiBadge,
                                containerColor = WarningBarColor.copy(alpha = 0.15f),
                                contentColor = warningContentColor,
                            )
                        }
                        if (showUserBadge) {
                            val userName = users.firstOrNull { it.id == module.userId }?.name ?: "User ${module.userId}"
                            StatusBadge(
                                text = userName,
                                containerColor = MiuixTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
                            )
                        }
                        if (item.updatableVersion != null) {
                            StatusBadge(
                                text = stringResource(R.string.update_available, item.updatableVersion),
                                containerColor = MiuixTheme.colorScheme.primaryContainer,
                                contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Switch(
                    checked = item.enabled,
                    onCheckedChange = onToggleEnabled,
                )
                Box {
                    IconButton(onClick = openMenu) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        )
                    }
                    OverlayListPopup(
                        show = showMenu,
                        alignment = PopupPositionProvider.Align.End,
                        onDismissRequest = { showMenu = false },
                    ) {
                        val entries = buildList<Pair<String, () -> Unit>> {
                            if (hasLaunchIntent) {
                                add(stringResource(R.string.app_launch) to onLaunch)
                            }
                            add(stringResource(R.string.modules_other_app) to onOtherApp)
                            add(stringResource(R.string.module_app_info) to onAppInfo)
                            if (item.hasOnlineRepo) {
                                add(stringResource(R.string.view_in_repo) to onViewInRepo)
                            }
                            add(stringResource(R.string.compile_speed) to onCompileSpeed)
                            if (!module.legacy) {
                                add(stringResource(R.string.reset_scope_request_setting) to onResetScopeRequest)
                            }
                            for (u in installableUsers) {
                                add(stringResource(R.string.install_to_user, u.name ?: "User ${u.id}") to {
                                    onRequestInstallToUser(u)
                                })
                            }
                            add(stringResource(R.string.module_uninstall) to onRequestUninstall)
                        }
                        ListPopupColumn {
                            entries.forEachIndexed { index, (label, action) ->
                                DropdownImpl(
                                    text = label,
                                    optionSize = entries.size,
                                    isSelected = false,
                                    index = index,
                                    onSelectedIndexChange = {
                                        showMenu = false
                                        action()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 可展开描述（对齐官方 ExpandableModuleDescription 2.dp / 6.dp 间距）
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.description.ifBlank { stringResource(R.string.module_empty_description) },
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = if (descriptionExpanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(contentAlpha)
                    .clickable { descriptionExpanded = !descriptionExpanded }
                    .padding(vertical = 2.dp),
            )

            // 过时/警告提示条（圆角 8.dp，背景 #F5A623 alpha 0.15f，文字 #8C5300 / 深色 #F5A623）
            if (item.warningText != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(WarningBarColor.copy(alpha = 0.15f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = warningContentColor,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(top = 1.dp),
                    )
                    Text(
                        text = item.warningText,
                        style = MiuixTheme.textStyles.footnote1,
                        color = warningContentColor,
                    )
                }
            }
        }
    }
}
