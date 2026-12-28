package com.arnonnut.fintrack

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import com.arnonnut.fintrack.ui.theme.FinTrackTheme

class MainActivity : ComponentActivity() {
    private var accessGranted by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val rules = Rules(this)
        val inbox = Inbox.get(this)
        setContent {
            FinTrackTheme {
                FinTrackApp(
                    rules = rules,
                    inbox = inbox,
                    accessGranted = accessGranted,
                    onOpenAccessSettings = {
                        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                )
            }
        }
    }

    // also runs when coming back from Android's settings
    override fun onResume() {
        super.onResume()
        accessGranted = packageName in NotificationManagerCompat.getEnabledListenerPackages(this)
    }
}
