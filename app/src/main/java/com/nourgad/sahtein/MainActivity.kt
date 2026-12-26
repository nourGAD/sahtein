package com.nourgad.sahtein

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import com.nourgad.sahtein.ui.bentoDark
import com.nourgad.sahtein.notify.Alarms
import com.nourgad.sahtein.ui.AppRoot
import com.nourgad.sahtein.ui.AppVM
import com.nourgad.sahtein.ui.SahteinTheme

class MainActivity : ComponentActivity() {
    private val vm: AppVM by viewModels()
    private val openRequest = mutableStateOf<String?>(null)

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openRequest.value = intent?.getStringExtra(Alarms.EXTRA_OPEN) ?: deepLinkRoute(intent)
        setContent {
            SahteinTheme(vm.themeMode.value) {
                val dark = bentoDark()
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                androidx.compose.material3.Surface { AppRoot(
                    vm = vm,
                    openRequest = openRequest.value,
                    onOpenHandled = { openRequest.value = null },
                    requestNotifications = {
                        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                ) }
            }
        }
    }

    /** sahtein://calories | workout | plan (e.g. tapped inside Qetaatak). */
    private fun deepLinkRoute(intent: Intent?): String? {
        val data = intent?.data ?: return null
        if (data.scheme != "sahtein") return null
        return data.host?.takeIf { it in setOf("calories", "workout", "plan") }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        (intent.getStringExtra(Alarms.EXTRA_OPEN) ?: deepLinkRoute(intent))?.let { openRequest.value = it }
    }
}
