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

import android.net.Uri
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 宿主 Activity 提供给 Compose 页面的系统交互能力。
 */
interface ActivityActions {
    fun restartActivity()
    fun launchBackup(defaultFileName: String, onPicked: (Uri) -> Unit)
    fun launchRestore(onPicked: (Uri) -> Unit)
    fun launchSaveLog(defaultFileName: String, onPicked: (Uri) -> Unit)
    fun openAppInfo(packageName: String)
    fun copyToClipboard(label: String, text: String)
    fun openUrl(url: String)
}

val LocalActivityActions = staticCompositionLocalOf<ActivityActions> {
    error("LocalActivityActions not provided")
}
