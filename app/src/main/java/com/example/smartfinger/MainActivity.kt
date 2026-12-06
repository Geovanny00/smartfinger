package com.example.smartfinger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.smartfinger.ui.screens.DashboardScreen
import com.example.smartfinger.ui.theme.SmartfingerTheme
import com.example.smartfinger.viewmodel.GloveViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: GloveViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            SmartfingerTheme {
                DashboardScreen(viewModel = viewModel)
            }
        }
    }
}
