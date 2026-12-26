package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.ConductorViewModel
import com.example.ui.components.AppRoute
import com.example.ui.components.ConductorBottomNavBar
import com.example.ui.screens.ConductorLoginScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.OfflineSyncScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudentAttendanceScreen
import com.example.ui.screens.TripDetailsScreen
import com.example.ui.screens.TripLogsScreen
import com.example.ui.theme.SkoolColors
import com.example.ui.theme.SkoolPathTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: ConductorViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            SkoolPathTheme(darkTheme = state.prefs.darkMode) {
                SkoolPathConductorApp(state = state, viewModel = viewModel)
            }
        }
    }
}

@Composable
fun SkoolPathConductorApp(
    state: com.example.ui.ConductorUiState,
    viewModel: ConductorViewModel
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (!state.isReady) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(SkoolColors.Background)
        ) {
            CircularProgressIndicator(color = SkoolColors.Primary)
        }
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRouteStr = navBackStackEntry?.destination?.route
    val currentRoute = AppRoute.entries.find { it.route == currentRouteStr }

    val startDestination = if (state.prefs.isLoggedIn) AppRoute.Home.route else AppRoute.Login.route

    // Enforce authentication gate: never permit authenticated screens when logged out
    LaunchedEffect(state.prefs.isLoggedIn, currentRouteStr) {
        if (!state.prefs.isLoggedIn && currentRouteStr != null && currentRouteStr != AppRoute.Login.route) {
            navController.navigate(AppRoute.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    fun navigateTopTab(target: AppRoute) {
        if (!state.prefs.isLoggedIn) return
        if (currentRoute == target) return
        navController.navigate(target.route) {
            popUpTo(AppRoute.Home.route) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val showBottomBar = state.prefs.isLoggedIn && currentRoute != null && currentRoute != AppRoute.Login

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SkoolColors.Background)
    ) {
        Box(modifier = Modifier.weight(1f)) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                enterTransition = { fadeIn(animationSpec = tween(160)) },
                exitTransition = { fadeOut(animationSpec = tween(140)) },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None }
            ) {
                composable(AppRoute.Login.route) {
                    ConductorLoginScreen(
                        isProcessing = state.isProcessing,
                        errorMessage = state.statusMessage,
                        onClearError = { viewModel.clearStatusMessage() },
                        onLogin = { school, user, pass ->
                            viewModel.login(school,user, pass) {
                                navController.navigate(AppRoute.Home.route) {
                                    popUpTo(AppRoute.Login.route) { inclusive = true }
                                }
                            }
                        },
                    )
                }

                composable(AppRoute.Home.route) {
                    HomeDashboardScreen(
                        state = state,
                        onToggleConnectivity = { viewModel.toggleConnectivity() },
                        onOpenSettings = {
                            navController.navigate(AppRoute.Settings.route) {
                                launchSingleTop = true
                            }
                        },
                        onOpenSync = { navigateTopTab(AppRoute.Sync) },
                        onOpenTripDetails = { tripId ->
                            viewModel.selectTrip(tripId)
                            navigateTopTab(AppRoute.TripDetails)
                        },
                        onOpenAttendance = { tripId ->
                            viewModel.selectTrip(tripId)
                            navigateTopTab(AppRoute.Attendance)
                        }
                    )
                }

                composable(AppRoute.TripDetails.route) {
                    TripDetailsScreen(
                        state = state,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navigateTopTab(AppRoute.Home)
                            }
                        },
                        onToggleConnectivity = { viewModel.toggleConnectivity() },
                        onSelectTrip = { viewModel.selectTrip(it) },
                        onOpenAttendance = { navigateTopTab(AppRoute.Attendance) },
                        onStartTrip = { tripId -> viewModel.startTrip(tripId) },
                        onEndTrip = { tripId, onDone -> viewModel.endTrip(tripId, onDone) },
                        onSelectRoutePath = { tripId, pathId -> viewModel.selectRoutePath(tripId, pathId) },
                        onAddRoutePath = { tripId, name, stops, dist ->
                            viewModel.addRoutePath(tripId, name, stops, dist)
                        },
                        onLocationPermissionResult = { viewModel.onLocationPermissionResult() },
                        onAfterTripEndedNavigateHome = {
                            navController.navigate(AppRoute.Home.route) {
                                popUpTo(AppRoute.Home.route) { inclusive = true }
                            }
                        }
                    )
                }

                composable(AppRoute.Attendance.route) {
                    StudentAttendanceScreen(
                        state = state,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navigateTopTab(AppRoute.TripDetails)
                            }
                        },
                        onMarkAttendance = { tripId, student, status, forceOverride ->
                            viewModel.markAttendance(tripId, student, status, forceOverride)
                        },
                        onUndo = { viewModel.undoLastAttendanceAction() },
                        onSaveStudentOrder = { viewModel.saveStudentOrder(it) },
                        onClearMessage = { viewModel.clearStatusMessage() }
                    )
                }

                composable(AppRoute.Logs.route) {
                    TripLogsScreen(
                        state = state,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navigateTopTab(AppRoute.TripDetails)
                            }
                        },
                        onToggleConnectivity = { viewModel.toggleConnectivity() }
                    )
                }

                composable(AppRoute.Sync.route) {
                    OfflineSyncScreen(
                        state = state,
                        onToggleConnectivity = { viewModel.toggleConnectivity() },
                        onSynchronizeNow = { viewModel.synchronizeNow() },
                        onReview = { viewModel.reviewRejected(it) }
                    )
                }

                composable(AppRoute.Settings.route) {
                    SettingsScreen(
                        state = state,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navigateTopTab(AppRoute.Home)
                            }
                        },
                        onToggleConfirmEndTrip = { viewModel.updateSettings(confirmEndTrip = it) },
                        onToggleLockMarkedAttendance = { viewModel.updateSettings(lockMarkedAttendance = it) },
                        onTogglePendingReminder = { viewModel.updateSettings(pendingReminder = it) },
                        onToggleDarkMode = { viewModel.updateSettings(darkMode = it) },
                        onResetDemoData = { viewModel.resetDemoData() },
                        onSignOut = {
                            viewModel.signOut {
                                navController.navigate(AppRoute.Login.route) {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        }
                    )
                }
            }
        }

        if (showBottomBar && currentRoute != null) {
            ConductorBottomNavBar(
                currentRoute = currentRoute,
                pendingSyncCount = state.pendingSyncCount,
                onNavigate = { navigateTopTab(it) }
            )
        }
    }
}
