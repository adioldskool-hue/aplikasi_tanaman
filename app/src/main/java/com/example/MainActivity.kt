package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.notifications.NotificationHelper
import com.example.ui.FloraCekApp
import com.example.ui.theme.FloraCekTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(applicationContext)
        setContent {
            FloraCekTheme {
                FloraCekApp()
            }
        }
    }
}
