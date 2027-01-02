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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.lsposed.lspd.models.UserInfo
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import org.lsposed.manager.adapters.AppHelper
import org.lsposed.manager.ui.compose.components.AppIconImage
import org.lsposed.manager.ui.compose.components.ExpressiveConfirmDialog
import org.lsposed.manager.ui.compose.components.ExpressiveLargeTopAppBar
import org.lsposed.manager.ui.compose.components.ExpressiveScaffold
import org.lsposed.manager.ui.compose.components.ExpressiveSearchBar
import org.lsposed.manager.ui.compose.components.ExpressiveStatusBadge
import org.lsposed.manager.ui.compose.components.ExpressiveTabRow
import org.lsposed.manager.ui.compose.components.TonalCard
import org.lsposed.manager.ui.compose.components.TopOnlyPaddingValues
import org.lsposed.manager.ui.compose.components.expressiveSurfaceColor
import org.lsposed.manager.ui.compose.components.scrolledTopBarBackground
import org.lsposed.manager.ui.compose.theme.LocalSemanticColors

/**
 * Material 3 Expressive 皮肤下的 dexopt `speed` 编译弹窗。
 */
@Composable
internal fun CompileSpeedDialogMaterial(
    show: Boolean,
    lastTarget: CompileDialogTarget?,
    state: CompileUiState,
    onDismiss: () -> Unit,
) {
    if (!show) return
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = {
            if (state !is CompileUiState.Running) {
                onDismiss()
            }
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = lastTarget?.appName ?: stringResource(R.string.compile_speed),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val pkg = lastTarget?.packageName
                if (!pkg.isNullOrBlank()) {
                    Text(
                        text = pkg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        text = {
            when (state) {
                CompileUiState.Running -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Text(
                            text = stringResource(R.string.compile_speed_msg),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                CompileUiState.Success -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = LocalSemanticColors.current.successCardContent,
                        )
                        Text(
                            text = stringResource(R.string.compile_done),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                is CompileUiState.Failed -> {
                    val message = if (state.detail == null) {
                        context.getString(R.string.compile_failed)
                    } else {
                        context.getString(R.string.compile_failed_with_info) + state.detail
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Error,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (state !is CompileUiState.Running) {
                Button(onClick = onDismiss) {
                    Text(text = stringResource(android.R.string.ok))
                }
            }
        },
    )
}

/**
 * Material 3 Expressive 皮肤下的模块列表页视图（对齐官方 `ModulesScreenMaterial`：
 * `ExpressiveLargeTopAppBar` + 弹簧动画 `ExpressiveSearchBar` + 无底部 FAB + `TonalCard`）。
 */
@Composable
internal fun ModulesMaterial(
    contentPadding: PaddingValues,
    state: ModulesUiState,
    callbacks: ModulesUiCallbacks,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val users = state.users
    val showUserTabs = state.showUserTabs
    val activeUser = state.activeUser
    val sortFieldLabels = state.texts.sortFieldLabels
    val baseSurface = expressiveSurfaceColor()
    val scrolledSurface = MaterialTheme.colorScheme.surfaceContainerHigh

    ExpressiveScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = baseSurface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .scrolledTopBarBackground(scrollBehavior, baseSurface, scrolledSurface),
            ) {
                ExpressiveLargeTopAppBar(
                    title = stringResource(R.string.Modules),
                    subtitle = state.texts.subtitle,
                    scrollBehavior = scrollBehavior,
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                    actions = {
                        IconButton(onClick = callbacks.onToggleSearch) {
                            Icon(
                                imageVector = if (state.searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = null,
                            )
                        }

                        if (showUserTabs && activeUser != null) {
                            IconButton(onClick = callbacks.onOpenPickUserModuleDialog) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = stringResource(R.string.add_module_to_user),
                                )
                            }
                        }

                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = stringResource(R.string.menu_sort),
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                            ) {
                                val currentField = (state.sortMode / 2).coerceIn(0, 3)
                                val isReversed = state.sortMode % 2 != 0
                                sortFieldLabels.forEachIndexed { index, label ->
                                    DropdownMenuItem(
                                        text = { Text(text = label) },
                                        trailingIcon = if (currentField == index) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            val next = index * 2 + if (isReversed) 1 else 0
                                            callbacks.onSortModeChange(next)
                                            showSortMenu = false
                                        },
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.sort_reverse)) },
                                    trailingIcon = if (isReversed) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        val next = if (state.sortMode % 2 == 0) state.sortMode + 1 else state.sortMode - 1
                                        callbacks.onSortModeChange(next)
                                        showSortMenu = false
                                    },
                                )
                            }
                        }

                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = null,
                                )
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                            ) {
                                if (showUserTabs && activeUser != null) {
                                    DropdownMenuItem(
                                        text = { Text(text = stringResource(R.string.add_module_to_user)) },
                                        onClick = {
                                            showMoreMenu = false
                                            callbacks.onOpenPickUserModuleDialog()
                                        },
                                    )
                                    HorizontalDivider()
                                }
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.menuReload)) },
                                    onClick = {
                                        showMoreMenu = false
                                        callbacks.onRefresh()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = state.texts.disableAllLabel) },
                                    onClick = {
                                        showMoreMenu = false
                                        callbacks.onRequestDisableAll()
                                    },
                                )
                            }
                        }
                    },
                )

                ExpressiveSearchBar(
                    visible = state.searchExpanded,
                    query = state.searchQuery,
                    onQueryChange = callbacks.onSearchQueryChange,
                    onClose = callbacks.onToggleSearch,
                    placeholder = stringResource(R.string.Modules),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp),
                )

                if (showUserTabs) {
                    ExpressiveTabRow(
                        selectedTabIndex = state.selectedUserIndex.coerceIn(0, (users.size - 1).coerceAtLeast(0)),
                        tabs = users.map { it.name ?: "User ${it.id}" },
                        onSelect = callbacks.onSelectUserIndex,
                    )
                }
            }
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing || !state.snapshot.isLoaded,
            onRefresh = callbacks.onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(TopOnlyPaddingValues(innerPadding)),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                if (state.snapshot.isLoaded && state.displayModules.isEmpty()) {
                    item(key = "empty", contentType = "empty") {
                        // list_empty 已自带官方 "¯\\_(ツ)_/¯" 颜文字与空空如也文案
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 72.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.list_empty),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    items(
                        items = state.displayModules,
                        key = { "${it.module.packageName}!${it.module.userId}" },
                        contentType = { "module_card" },
                    ) { item ->
                        ModuleCardMaterial(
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
    ExpressiveConfirmDialog(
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
    ExpressiveConfirmDialog(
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
    ExpressiveConfirmDialog(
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
    if (state.showPickUserModuleDialog && activeUser != null) {
        AlertDialog(
            onDismissRequest = callbacks.onDismissPickUserModuleDialog,
            title = {
                Text(text = stringResource(R.string.install_to_user, activeUser.name ?: "User ${activeUser.id}"))
            },
            text = {
                if (state.pickableModulesForActiveUser.isEmpty()) {
                    Text(
                        text = stringResource(R.string.list_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(
                            items = state.pickableModulesForActiveUser,
                            key = { "${it.module.packageName}!${it.module.userId}" },
                            contentType = { "pickable_module" },
                        ) { candidate ->
                            Surface(
                                onClick = { callbacks.onPickModuleForActiveUser(candidate) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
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
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = candidate.module.packageName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = callbacks.onDismissPickUserModuleDialog) {
                    Text(text = stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleCardMaterial(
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

    TonalCard(
        onClick = onOpenDetail,
        onLongClick = openMenu,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIconImage(
                    packageInfo = module.pkg,
                    packageName = module.packageName,
                    modifier = Modifier
                        .size(48.dp)
                        .alpha(contentAlpha),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .alpha(contentAlpha),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.app_version, versionPart),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alpha(0.7f),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        if (moduleApi > 0) {
                            ExpressiveStatusBadge(
                                text = "API $moduleApi",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (item.isOutdatedModernApi) {
                            ExpressiveStatusBadge(
                                text = outdatedApiBadge,
                                containerColor = semantic.noticeCardBg,
                                contentColor = semantic.noticeCardContent,
                            )
                        }
                        if (showUserBadge) {
                            val userName = users.firstOrNull { it.id == module.userId }?.name ?: "User ${module.userId}"
                            ExpressiveStatusBadge(
                                text = userName,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        if (item.updatableVersion != null) {
                            ExpressiveStatusBadge(
                                text = stringResource(R.string.update_available, item.updatableVersion),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = item.enabled,
                    onCheckedChange = onToggleEnabled,
                )
                Box {
                    IconButton(onClick = openMenu) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        if (hasLaunchIntent) {
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.app_launch)) },
                                onClick = {
                                    showMenu = false
                                    onLaunch()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.modules_other_app)) },
                            onClick = {
                                showMenu = false
                                onOtherApp()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.module_app_info)) },
                            onClick = {
                                showMenu = false
                                onAppInfo()
                            },
                        )
                        if (item.hasOnlineRepo) {
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.view_in_repo)) },
                                onClick = {
                                    showMenu = false
                                    onViewInRepo()
                                },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.compile_speed)) },
                            onClick = {
                                showMenu = false
                                onCompileSpeed()
                            },
                        )
                        if (!module.legacy) {
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.reset_scope_request_setting)) },
                                onClick = {
                                    showMenu = false
                                    onResetScopeRequest()
                                },
                            )
                        }
                        for (u in installableUsers) {
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.install_to_user, u.name ?: "User ${u.id}")) },
                                onClick = {
                                    showMenu = false
                                    onRequestInstallToUser(u)
                                },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.module_uninstall),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                showMenu = false
                                onRequestUninstall()
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = item.description.ifBlank { stringResource(R.string.module_empty_description) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.alpha(contentAlpha),
            )

            if (item.warningText != null) {
                Spacer(modifier = Modifier.height(10.dp))
                val warningTint = if (item.isOutdatedModernApi) {
                    semantic.noticeCardContent
                } else {
                    semantic.errorCardContent
                }
                val warningIcon = if (item.isOutdatedModernApi) {
                    Icons.Filled.RemoveCircle
                } else {
                    Icons.Filled.Error
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = warningIcon,
                        contentDescription = null,
                        tint = warningTint,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(top = 2.dp),
                    )
                    Text(
                        text = item.warningText,
                        style = MaterialTheme.typography.bodySmall,
                        color = warningTint,
                    )
                }
            }
        }
    }
}
