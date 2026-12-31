package com.yuyin.echoes

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yuyin.echoes.playback.PlayerManager
import com.yuyin.echoes.ui.AppRoot
import com.yuyin.echoes.ui.LibraryViewModel
import com.yuyin.echoes.ui.screens.SplashScreen
import com.yuyin.echoes.ui.theme.EchoesTheme
import com.yuyin.echoes.ui.theme.rememberCustomFont

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PlayerManager.init(applicationContext)
        requestNotificationPermissionIfNeeded()

        setContent {
            val libraryViewModel: LibraryViewModel = viewModel()
            val settings by libraryViewModel.settings.collectAsStateWithLifecycle()

            // 自定义字体在 IO 线程解析，路径为空就是 null（回落到宋体）
            val customFont = rememberCustomFont(settings.customFontPath)

            EchoesTheme(
                themeMode = settings.themeMode,
                fontStyle = settings.fontStyle,
                fontColor = settings.fontColor,
                customFont = customFont
            ) {
                // 启动页只走一次：曲终人不散，余音绕梁间
                var splashDone by rememberSaveable { mutableStateOf(false) }
                if (splashDone) {
                    AppRoot(libraryViewModel)
                } else {
                    SplashScreen(
                        themeMode = settings.themeMode,
                        onFinish = { splashDone = true }
                    )
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
