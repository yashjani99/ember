package ca.yashjani.ember

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.security.promptUnlock
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.navigation.EmberApp
import ca.yashjani.ember.work.Notifications
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var settings: SettingsRepository

    /** Screen requested by a notification or by Health Connect's privacy-policy link. */
    private var openRequest by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        openRequest = requestFrom(intent)

        // Hide app content in Recents and screenshots while app lock is on (plan §10).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                settings.settings.collect { s ->
                    if (s.appLockEnabled) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            }
        }

        setContent {
            EmberTheme {
                EmberApp(
                    openRequest = openRequest,
                    onOpenRequestHandled = { openRequest = null },
                    onRequestUnlock = { onSuccess -> promptUnlock(onSuccess) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRequest = requestFrom(intent)
    }

    private fun requestFrom(intent: Intent?): String? = when {
        intent == null -> null

        intent.getStringExtra(Notifications.EXTRA_OPEN) != null -> intent.getStringExtra(Notifications.EXTRA_OPEN)

        intent.action == "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE" ||
            intent.action == Intent.ACTION_VIEW_PERMISSION_USAGE -> OPEN_PRIVACY

        else -> null
    }

    companion object {
        const val OPEN_PRIVACY = "privacy"
    }
}
