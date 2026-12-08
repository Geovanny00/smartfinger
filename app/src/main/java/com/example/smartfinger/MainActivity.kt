package com.example.smartfinger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.smartfinger.ui.screens.DashboardScreen
import com.example.smartfinger.ui.screens.OnboardingScreen
import com.example.smartfinger.viewmodel.OnboardingMode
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
                val state by viewModel.uiState.collectAsState()
                AnimatedContent(
                    targetState = state.onboarding,
                    transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(300)) },
                    label = "screen",
                ) { mode ->
                    when (mode) {
                        OnboardingMode.HIDDEN -> DashboardScreen(viewModel = viewModel)
                        else -> OnboardingScreen(
                            showWelcome = mode == OnboardingMode.FIRST_RUN,
                            onFinish = viewModel::finishOnboarding,
                        )
                    }
                }
            }
        }
    }
}
