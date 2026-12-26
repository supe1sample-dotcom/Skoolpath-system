package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.ThemeMode
import com.example.ui.FleetApp
import com.example.ui.theme.FleetDarkHeaderContainer
import com.example.ui.theme.FleetDarkSurfaceCard
import com.example.ui.theme.FleetManagerTheme
import com.example.ui.theme.FleetPrimary
import com.example.ui.theme.FleetSurfaceCard
import com.example.ui.viewmodel.FleetViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(FleetDarkHeaderContainer.toArgb())
        )
        setContent {
            val fleetViewModel: FleetViewModel = viewModel()
            val themeMode by fleetViewModel.themeMode.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(
                        if (darkTheme) FleetDarkHeaderContainer.toArgb() else FleetPrimary.toArgb()
                    ),
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(FleetDarkSurfaceCard.toArgb())
                    } else {
                        SystemBarStyle.light(
                            FleetSurfaceCard.toArgb(),
                            FleetPrimary.toArgb()
                        )
                    }
                )
            }

            FleetManagerTheme(darkTheme = darkTheme) {
                FleetApp(viewModel = fleetViewModel)
            }
        }
    }
}
