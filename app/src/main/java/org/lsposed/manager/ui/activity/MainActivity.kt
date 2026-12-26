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

package org.lsposed.manager.ui.activity

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.MutableStateFlow
import org.lsposed.manager.App
import org.lsposed.manager.ConfigManager
import org.lsposed.manager.R
import org.lsposed.manager.ui.compose.navigation.ActivityActions
import org.lsposed.manager.ui.compose.navigation.AppNavigation
import org.lsposed.manager.ui.compose.navigation.LocalActivityActions
import org.lsposed.manager.ui.compose.navigation.MainTab
import org.lsposed.manager.ui.compose.navigation.Route
import org.lsposed.manager.ui.compose.theme.AppThemeManager
import org.lsposed.manager.ui.compose.theme.LSPosedTheme
import org.lsposed.manager.util.NavUtil

class MainActivity : ComponentActivity() {
    private var restarting = false
    private val pendingRouteFlow = MutableStateFlow<Route?>(null)

    private var pendingBackupCallback: ((Uri) -> Unit)? = null
    private var pendingRestoreCallback: ((Uri) -> Unit)? = null
    private var pendingSaveLogCallback: ((Uri) -> Unit)? = null

    private lateinit var backupLauncher: ActivityResultLauncher<String>
    private lateinit var restoreLauncher: ActivityResultLauncher<Array<String>>
    private lateinit var saveLogLauncher: ActivityResultLauncher<String>

    override fun attachBaseContext(base: Context) {
        val localized = runCatching {
            if (App.getInstance() != null) {
                val locale = App.getLocale()
                val config = Configuration(base.resources.configuration)
                config.setLocale(locale)
                base.createConfigurationContext(config)
            } else {
                base
            }
        }.getOrDefault(base)
        super.attachBaseContext(localized)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        runCatching {
            if (App.getInstance() != null) {
                AppThemeManager.init(App.getPreferences())
            }
        }

        if (App.isParasitic) {
            applyParasiticTaskDescription()
        }

        backupLauncher = registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/gzip"),
        ) { uri ->
            val cb = pendingBackupCallback
            pendingBackupCallback = null
            if (uri != null && cb != null) cb(uri)
        }

        restoreLauncher = registerForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            val cb = pendingRestoreCallback
            pendingRestoreCallback = null
            if (uri != null && cb != null) cb(uri)
        }

        saveLogLauncher = registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/zip"),
        ) { uri ->
            val cb = pendingSaveLogCallback
            pendingSaveLogCallback = null
            if (uri != null && cb != null) cb(uri)
        }

        val initialRoute = resolveRouteFromIntent(intent)

        setContent {
            val themeState by AppThemeManager.state.collectAsState()
            val actions = remember { createActivityActions() }
            LSPosedTheme(themeState = themeState) {
                CompositionLocalProvider(LocalActivityActions provides actions) {
                    AppNavigation(
                        initialRoute = initialRoute,
                        pendingRouteFlow = pendingRouteFlow,
                        onConsumePendingRoute = { pendingRouteFlow.value = null },
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!App.isParasitic) return
        val am = getSystemService(ActivityManager::class.java) ?: return
        for (task in am.appTasks) {
            task.setExcludeFromRecents(false)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val route = resolveRouteFromIntent(intent)
        pendingRouteFlow.value = route
    }

    private fun applyParasiticTaskDescription() {
        if (parasiticIcon == null) {
            val drawable = applicationInfo.loadIcon(packageManager)
            parasiticIcon = when (drawable) {
                is BitmapDrawable -> drawable.bitmap
                is AdaptiveIconDrawable -> {
                    val width = drawable.intrinsicWidth.coerceAtLeast(1)
                    val height = drawable.intrinsicHeight.coerceAtLeast(1)
                    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
                        val canvas = Canvas(bmp)
                        drawable.setBounds(0, 0, canvas.width, canvas.height)
                        drawable.draw(canvas)
                    }
                }

                else -> null
            }
        }
        @Suppress("DEPRECATION")
        setTaskDescription(
            ActivityManager.TaskDescription(
                title.toString(),
                parasiticIcon,
                getColor(R.color.ic_launcher_background),
            ),
        )
    }

    private fun createActivityActions(): ActivityActions = object : ActivityActions {
        override fun restartActivity() {
            window.decorView.post { restart() }
        }

        override fun launchBackup(defaultFileName: String, onPicked: (Uri) -> Unit) {
            pendingBackupCallback = onPicked
            backupLauncher.launch(defaultFileName)
        }

        override fun launchRestore(onPicked: (Uri) -> Unit) {
            pendingRestoreCallback = onPicked
            restoreLauncher.launch(arrayOf("*/*"))
        }

        override fun launchSaveLog(defaultFileName: String, onPicked: (Uri) -> Unit) {
            pendingSaveLogCallback = onPicked
            saveLogLauncher.launch(defaultFileName)
        }

        override fun openAppInfo(packageName: String) {
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
            }
        }

        override fun copyToClipboard(label: String, text: String) {
            val cm = getSystemService(ClipboardManager::class.java) ?: return
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
        }

        override fun openUrl(url: String) {
            NavUtil.startURL(this@MainActivity, url)
        }
    }

    private fun resolveRouteFromIntent(intent: Intent?): Route {
        if (intent == null) return Route.Main(MainTab.Home)
        if (intent.action == "android.intent.action.APPLICATION_PREFERENCES") {
            return Route.Main(MainTab.Settings)
        }

        val dataString = intent.dataString
        if (dataString.isNullOrEmpty()) return Route.Main(MainTab.Home)

        val binderAlive = ConfigManager.isBinderAlive()
        val magiskInstalled = ConfigManager.isMagiskInstalled()

        return when (dataString) {
            "modules" -> if (binderAlive) Route.Main(MainTab.Modules) else Route.Main(MainTab.Home)
            "logs" -> if (binderAlive) Route.Logs else Route.Main(MainTab.Home)
            // 修复原实现仅检查 isBinderAlive && isMagiskInstalled 的不一致问题，改为与 Tab 可见性一致
            "repo" -> if (binderAlive || magiskInstalled) Route.Main(MainTab.Repository) else Route.Main(MainTab.Home)
            "settings" -> Route.Main(MainTab.Settings)
            else -> {
                val data = intent.data ?: return Route.Main(MainTab.Home)
                when {
                    data.scheme == "module" && binderAlive -> {
                        val pkg = data.host.orEmpty()
                        val userId = data.port.coerceAtLeast(0)
                        if (pkg.isNotEmpty()) Route.ModuleDetail(pkg, userId) else Route.Main(MainTab.Home)
                    }

                    data.scheme == "lsposed" && data.authority == "module" && binderAlive -> {
                        val pkg = data.getQueryParameter("modulePackageName").orEmpty()
                        val userId = data.getQueryParameter("moduleUserId")?.toIntOrNull() ?: 0
                        if (pkg.isNotEmpty()) Route.ModuleDetail(pkg, userId) else Route.Main(MainTab.Home)
                    }

                    data.scheme == "lsposed" && data.authority == "repo" && (binderAlive || magiskInstalled) -> {
                        val pkg = data.getQueryParameter("modulePackageName").orEmpty()
                        if (pkg.isNotEmpty()) Route.RepositoryDetail(pkg) else Route.Main(MainTab.Home)
                    }

                    else -> Route.Main(MainTab.Home)
                }
            }
        }
    }

    fun restart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S || App.isParasitic) {
            recreate()
        } else {
            try {
                finish()
                startActivity(newIntent(this))
                @Suppress("DEPRECATION")
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                restarting = true
            } catch (_: Throwable) {
                recreate()
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        restarting || super.dispatchKeyEvent(event)

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyShortcutEvent(event: KeyEvent): Boolean =
        restarting || super.dispatchKeyShortcutEvent(event)

    override fun dispatchTouchEvent(event: MotionEvent): Boolean =
        restarting || super.dispatchTouchEvent(event)

    override fun dispatchTrackballEvent(event: MotionEvent): Boolean =
        restarting || super.dispatchTrackballEvent(event)

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        restarting || super.dispatchGenericMotionEvent(event)

    companion object {
        private var parasiticIcon: Bitmap? = null

        @JvmStatic
        fun newIntent(context: Context): Intent = Intent(context, MainActivity::class.java)
    }
}
