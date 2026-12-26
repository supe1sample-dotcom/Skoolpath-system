package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ThemeMode
import com.example.ui.components.LocalReducedMotion
import com.example.ui.screens.AddStudentScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.BusDetailsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.NotificationSettingsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StopSelectionScreen
import com.example.ui.theme.SafeRideParentTheme
import com.example.ui.viewmodel.SafeRideViewModel

private val DrillDownRoutes = setOf(
    "stop_selection",
    "add_student",
    "notification_settings",
    "notifications"
)

class MainActivity : ComponentActivity() {

    private val openAlerts=androidx.compose.runtime.mutableStateOf(false)
    private val askAlerts=registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()){
        if(it)viewModel.refreshAllEtas()
    }
    override fun onNewIntent(intent:android.content.Intent){
        super.onNewIntent(intent)
        openAlerts.value=intent.action=="com.example.OPEN_ALERTS"
    }
    private val viewModel: SafeRideViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openAlerts.value=savedInstanceState==null && intent.action=="com.example.OPEN_ALERTS"
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            val darkTheme = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val view = LocalView.current
            LaunchedEffect(uiState.isSignedOut, darkTheme) {
                if (!view.isInEditMode) {
                    val window = this@MainActivity.window
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = uiState.isSignedOut && !darkTheme
                        isAppearanceLightNavigationBars = !darkTheme
                    }
                }
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> viewModel.setAppInForeground(true)
                        Lifecycle.Event.ON_STOP -> viewModel.setAppInForeground(false)
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            SafeRideParentTheme(darkTheme = darkTheme) {
                var currentRoute by rememberSaveable { mutableStateOf("home") }
                var previousNonNotifRoute by rememberSaveable { mutableStateOf("home") }
                val reducedMotion = LocalReducedMotion.current

                // Hoisted LazyListStates preserve scroll positions across tab switches and configuration changes
                val homeListState = rememberLazyListState()
                val busDetailsListState = rememberLazyListState()
                val attendanceListState = rememberLazyListState()
                val settingsListState = rememberLazyListState()

                val navigateTo = remember {
                    { route: String ->
                        if (route != "notifications") {
                            previousNonNotifRoute = route
                        }
                        currentRoute = route
                    }
                }

                

                LaunchedEffect(uiState.isSignedOut,openAlerts.value){
                    if(!uiState.isSignedOut){
                        if(openAlerts.value){navigateTo("notifications");openAlerts.value=false}
                        val permission=getSharedPreferences("permissions",MODE_PRIVATE)
                        if(android.os.Build.VERSION.SDK_INT>=33 && !permission.getBoolean("asked",false)){
                            permission.edit().putBoolean("asked",true).apply()
                            askAlerts.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }
                LaunchedEffect(uiState.message) {
                    if(!uiState.isSignedOut && uiState.message.isNotBlank()) android.widget.Toast.makeText(this@MainActivity,uiState.message,android.widget.Toast.LENGTH_LONG).show()
                }
                if (uiState.isSignedOut) {
                    LoginScreen(
                        isSubmitting=uiState.busy, message=uiState.message,
                        onLogin = { schoolCode, admissionNumber, code ->
                            currentRoute = "home"
                            previousNonNotifRoute = "home"
                            viewModel.login(schoolCode, admissionNumber, code)
                        }
                    )
                } else {
                    val selectedChild = remember(uiState.children, uiState.selectedChildId) {
                        uiState.getChild(uiState.selectedChildId)
                    }
                    val attendanceRecords = remember(uiState.attendanceByChild, uiState.attendanceChildId) {
                        uiState.attendanceByChild[uiState.attendanceChildId].orEmpty()
                    }

                    @Composable
                    fun HomeTabContent() {
                        HomeScreen(
                            parentName = uiState.parentName, parentInitials = uiState.parentInitials,
                            unreadCount = uiState.unreadNotificationCount,
                            activeBusCount = uiState.activeBusCount,
                            nextArrivalMinutes = uiState.nextArrivalMinutes,
                            children = uiState.children,
                            isRefreshing = uiState.isRefreshingHome,
                            listState = homeListState,
                            onRefreshAll = viewModel::refreshAllEtas,
                            onSelectChild = viewModel::selectChild,
                            onSelectStopClick = { childId ->
                                viewModel.selectChild(childId)
                                navigateTo("stop_selection")
                            },
                            onNavigate = navigateTo
                        )
                    }

                    AnimatedContent(
                        targetState = currentRoute,
                        transitionSpec = {
                            if (reducedMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                val enteringDrillDown =
                                    targetState in DrillDownRoutes && initialState !in DrillDownRoutes
                                val exitingDrillDown =
                                    initialState in DrillDownRoutes && targetState !in DrillDownRoutes
                                when {
                                    enteringDrillDown -> {
                                        (slideInHorizontally(
                                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                                            initialOffsetX = { it }
                                        ) + fadeIn(tween(220))) togetherWith
                                            (slideOutHorizontally(
                                                animationSpec = tween(260, easing = FastOutSlowInEasing),
                                                targetOffsetX = { -it / 4 }
                                            ) + fadeOut(tween(180)))
                                    }
                                    exitingDrillDown -> {
                                        (slideInHorizontally(
                                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                                            initialOffsetX = { -it / 4 }
                                        ) + fadeIn(tween(220))) togetherWith
                                            (slideOutHorizontally(
                                                animationSpec = tween(260, easing = FastOutSlowInEasing),
                                                targetOffsetX = { it }
                                            ) + fadeOut(tween(200)))
                                    }
                                    else -> {
                                        fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                                            fadeOut(tween(180, easing = FastOutSlowInEasing))
                                    }
                                }
                            }
                        },
                        label = "screen_transition"
                    ) { route ->
                        when (route) {
                            "home" -> HomeTabContent()
                            "bus_details" -> if (selectedChild != null) {
                                BusDetailsScreen(
                                    children = uiState.children,
                                    child = selectedChild,
                                    unreadCount = uiState.unreadNotificationCount,
                                    isRefreshingEta = uiState.isRefreshingEta,
                                    lastSavedStopName = uiState.lastSavedStopName,
                                    listState = busDetailsListState,
                                    onConsumeSavedStopFeedback = viewModel::clearSavedStopFeedback,
                                    onSelectChild = viewModel::selectChild,
                                    onRefreshEta = { viewModel.refreshEta(selectedChild.id) },
                                    onNavigate = navigateTo
                                )
                            } else {
                                HomeTabContent()
                            }
                            "stop_selection" -> if (selectedChild != null) {
                                androidx.compose.runtime.key(selectedChild.id, selectedChild.template, selectedChild.runningBusId) {
                                    StopSelectionScreen(
                                    routeMap=selectedChild.routeMap, stops=selectedChild.stops, currentSelectedStop = selectedChild.selectedStop,
                                    onSaveStop = { stopName ->
                                        viewModel.saveStopForChild(selectedChild.id, selectedChild.template, stopName)
                                        navigateTo("bus_details")
                                    },
                                    onNavigate = navigateTo
                                )
                                }
                            } else {
                                HomeTabContent()
                            }
                            "attendance" -> AttendanceScreen(
                                children = uiState.children,
                                currentAttendanceChildId = uiState.attendanceChildId,
                                attendanceRecords = attendanceRecords,
                                isAttendanceLoading = uiState.isAttendanceLoading,
                                unreadCount = uiState.unreadNotificationCount,
                                listState = attendanceListState,
                                onSelectChild = viewModel::selectAttendanceChild,
                                onNavigate = navigateTo
                            )
                            "notifications" -> NotificationsScreen(
                                children = uiState.children,
                                notifications = uiState.notifications,
                                unreadCount = uiState.unreadNotificationCount,
                                backRoute = previousNonNotifRoute,
                                onMarkAllRead = viewModel::markAllNotificationsRead,
                                onMarkRead = viewModel::markNotificationRead,
                                onDismissNotification = viewModel::dismissNotification,
                                onClearAll = viewModel::clearAllNotifications,
                                onUndoClear = viewModel::undoClearNotifications,
                                onRestoreSample = viewModel::restoreNotifications,
                                onOpenNotification = { notifId, childId ->
                                    viewModel.markNotificationRead(notifId)
                                    viewModel.selectChild(childId)
                                    navigateTo("bus_details")
                                },
                                onNavigate = navigateTo
                            )
                            "settings" -> SettingsScreen(
                                parentPhone = uiState.parentPhone,
                                parentName = uiState.parentName, parentInitials = uiState.parentInitials,
                                themeMode = uiState.themeMode,
                                unreadCount = uiState.unreadNotificationCount,
                                lastAddedStudentName = uiState.lastAddedStudentName,
                                listState = settingsListState,
                                onConsumeAddedStudentFeedback = viewModel::clearAddedStudentFeedback,
                                onThemeModeChange = viewModel::setThemeMode,
                                onOpenNotificationSettings = { navigateTo("notification_settings") },
                                onOpenAddStudent = { navigateTo("add_student") },
                                onLogOut = viewModel::logOut,
                                onNavigate = navigateTo
                            )
                            "add_student" -> AddStudentScreen(
                                onAddStudent = viewModel::addStudentByVerification,
                                onNavigate = navigateTo
                            )
                            "notification_settings" -> NotificationSettingsScreen(
                                children = uiState.children,
                                childPrefsMap = uiState.prefsByChild,
                                onTogglePref = viewModel::toggleNotificationPref,
                                onIntervalChange = viewModel::setNearStopInterval,
                                onNavigate = navigateTo
                            )
                        }
                    }
                }
            }
        }
    }
}


