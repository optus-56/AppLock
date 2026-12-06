package com.lockly.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.lockly.app.ui.LocklyApp
import com.lockly.app.ui.theme.LocklyTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            LocklyTheme {
                LocklyApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val container = (application as LocklyApplication).container
        container.accessRepository.refresh()
        lifecycleScope.launch {
            // Restarts a service the OS killed, and stops one that should be off.
            container.protectionController.ensureState()
        }
    }
}
