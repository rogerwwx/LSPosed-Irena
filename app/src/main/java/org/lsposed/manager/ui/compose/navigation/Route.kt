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

package org.lsposed.manager.ui.compose.navigation

import top.yukonga.miuix.kmp.nav.core.NavKey

enum class MainTab {
    Home,
    Modules,
    Repository,
    Settings,
}

sealed interface Route : NavKey {
    data class Main(val initialTab: MainTab = MainTab.Home) : Route
    data object Repository : Route
    data class ModuleDetail(val packageName: String, val userId: Int) : Route
    data class RepositoryDetail(val packageName: String) : Route
    data object Logs : Route
    data object About : Route
    data object ThemeSettings : Route
    data object InlineHookApps : Route
}
