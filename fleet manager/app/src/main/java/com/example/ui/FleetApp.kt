package com.example.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.components.FleetBottomNavBar
import com.example.ui.components.FleetNavigationRail
import com.example.ui.navigation.BottomNavTab
import com.example.ui.navigation.FleetRoutes
import com.example.ui.screens.AddTripScreen
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.BusDetailScreen
import com.example.ui.screens.BusManagementScreen
import com.example.ui.screens.ConductorManagementScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EditTripScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TripManagementScreen
import com.example.ui.screens.ViewConductorScreen
import com.example.ui.screens.ViewTripScreen
import com.example.ui.theme.fleetColors
import com.example.ui.viewmodel.FleetViewModel

@Composable
fun FleetApp(
    viewModel: FleetViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val buses by viewModel.buses.collectAsStateWithLifecycle()
    val conductors by viewModel.conductors.collectAsStateWithLifecycle()
    val trips by viewModel.trips.collectAsStateWithLifecycle()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val notificationSettings by viewModel.notificationSettings.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isActionProcessing.collectAsStateWithLifecycle()

    LaunchedEffect(session.isLoggedIn, currentRoute) {
        if (!session.isLoggedIn && currentRoute!=null && currentRoute!=FleetRoutes.LOGIN) {
            navController.navigate(FleetRoutes.LOGIN){ popUpTo(0){ inclusive=true } }
        }
        if (session.isLoggedIn && currentRoute == FleetRoutes.LOGIN) {
            navController.navigate(FleetRoutes.DASHBOARD) {
                popUpTo(FleetRoutes.LOGIN) { inclusive = true }
            }
        }
    }

    val activeBottomTab: BottomNavTab? = when {
        currentRoute == null ||
            currentRoute == FleetRoutes.LOGIN ||
            currentRoute.startsWith(FleetRoutes.ADD_TRIP_BASE) ||
            currentRoute.startsWith(FleetRoutes.EDIT_TRIP_BASE) -> null
        currentRoute == FleetRoutes.DASHBOARD -> BottomNavTab.Dashboard
        currentRoute.startsWith(FleetRoutes.MAP_BASE) -> BottomNavTab.Map
        currentRoute.startsWith(FleetRoutes.RECORDS_BASE) -> BottomNavTab.Records
        else -> BottomNavTab.More
    }

    fun navigateToTab(tab: BottomNavTab) {
        val targetRoute = when (tab) {
            BottomNavTab.Dashboard -> FleetRoutes.DASHBOARD
            BottomNavTab.Map -> FleetRoutes.mapRoute()
            BottomNavTab.Records -> FleetRoutes.recordsRoute()
            BottomNavTab.More -> FleetRoutes.MORE
        }
        navController.navigate(targetRoute) {
            popUpTo(navController.graph.findStartDestination().id) {
                inclusive = false
                saveState = false
            }
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedWidth = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isExpandedWidth && activeBottomTab != null) {
                FleetNavigationRail(
                    selectedTab = activeBottomTab,
                    onSelectTab = ::navigateToTab
                )
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    color = MaterialTheme.fleetColors.border
                )
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                if(notice.isNotBlank()) androidx.compose.material3.Text(notice, color=MaterialTheme.colorScheme.primary)
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    NavHost(
                        navController = navController,
                        startDestination = FleetRoutes.LOGIN,
                        enterTransition = { fadeIn(animationSpec = tween(160)) },
                        exitTransition = { fadeOut(animationSpec = tween(120)) },
                        popEnterTransition = { fadeIn(animationSpec = tween(160)) },
                        popExitTransition = { fadeOut(animationSpec = tween(120)) }
                    ) {
                        composable(FleetRoutes.LOGIN) {
                            LoginScreen(
                                isProcessing = isProcessing,
                                login = viewModel.login.collectAsStateWithLifecycle().value,
                                onLogin = viewModel::login
                            )
                        }

                        composable(FleetRoutes.DASHBOARD) {
                            DashboardScreen(
                                session = session,
                                buses = buses,
                                trips = trips,
                                alerts = alerts,
                                onToggleOffline = { viewModel.toggleOfflineMode() },
                                onRetrySync = { viewModel.setOnlineMode() },
                                onViewAllAlerts = { navController.navigate(FleetRoutes.ALERTS) },
                                onAlertClick = { alert ->
                                    viewModel.markAlertRead(alert)
                                    navController.navigate(FleetRoutes.ALERTS)
                                },
                                onOpenBusManagement = { navController.navigate(FleetRoutes.BUS_MANAGEMENT) },
                                onOpenTripManagement = { navController.navigate(FleetRoutes.tripManagementRoute()) },
                                onTripClick = { trip ->
                                    navController.navigate(FleetRoutes.viewTripRoute(trip.id))
                                }
                            )
                        }

                        composable(
                            route = FleetRoutes.MAP,
                            arguments = listOf(
                                navArgument("busNum") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { entry ->
                            val busNum = entry.arguments?.getString("busNum")
                            MapScreen(
                                buses = buses,
                                initialBusNum = busNum,
                                lastSyncText = session.refreshedAt,
                                onRefreshLocations = { ts -> viewModel.refreshAllLocations(ts) },
                                onStepSimulatedTelemetry = { ts -> viewModel.stepSimulatedTelemetry(ts) }
                            )
                        }

                        composable(
                            route = FleetRoutes.RECORDS,
                            arguments = listOf(
                                navArgument("busNum") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                                navArgument("tripType") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { entry ->
                            val busNum = entry.arguments?.getString("busNum")
                            val tripType = entry.arguments?.getString("tripType")
                            RecordsScreen(
                                records = records,
                                initialBusFilter = busNum,
                                initialTypeFilter = tripType
                            )
                        }

                        composable(FleetRoutes.MORE) {
                            MoreScreen(
                                unreadAlertsCount = alerts.count { !it.isRead },
                                onOpenBusManagement = { navController.navigate(FleetRoutes.BUS_MANAGEMENT) },
                                onOpenTripManagement = { navController.navigate(FleetRoutes.tripManagementRoute()) },
                                onOpenConductorManagement = { navController.navigate(FleetRoutes.CONDUCTOR_MANAGEMENT) },
                                onOpenAlerts = { navController.navigate(FleetRoutes.ALERTS) },
                                onOpenSettings = { navController.navigate(FleetRoutes.SETTINGS) },
                                onSignOut = {
                                    viewModel.signOut {}
                                }
                            )
                        }

                        composable(FleetRoutes.BUS_MANAGEMENT) {
                            BusManagementScreen(
                                schoolId = session.schoolDisplayCode,
                                buses = buses,
                                trips = trips,
                                isProcessing = isProcessing,
                                onBackClick = { navController.popBackStack() },
                                onBusClick = { bus ->
                                    navController.navigate(FleetRoutes.busDetailRoute(bus.id))
                                },
                                onAddBus = { busNum, regNum, status, tripType, capacity, onResult ->
                                    viewModel.addBus(busNum, regNum, status, tripType, capacity, onResult)
                                },
                                onUpdateBus = { bus, busNum, regNum, status, tripType, capacity, onResult ->
                                    viewModel.updateBus(bus, busNum, regNum, status, tripType, capacity, onResult)
                                },
                                onDeleteBus = { busId, onResult ->
                                    viewModel.deleteBus(busId, onResult)
                                },
                                onRefreshEta = { busId, ts ->
                                    viewModel.refreshBusTelemetry(busId, ts)
                                },
                                onOpenLiveLocation = { busNum ->
                                    navController.navigate(FleetRoutes.mapRoute(busNum = busNum))
                                },
                                onOpenTripsForBus = { busNum ->
                                    navController.navigate(FleetRoutes.tripManagementRoute(busNum = busNum))
                                }
                            )
                        }

                        composable(
                            route = FleetRoutes.BUS_DETAIL,
                            arguments = listOf(navArgument("busId") { type = NavType.LongType })
                        ) { entry ->
                            val busId = entry.arguments?.getLong("busId") ?: 0L
                            val bus by viewModel.observeBus(busId)
                                .collectAsStateWithLifecycle(initialValue = null)
                            val assignedTrips = bus?.let { b ->
                                trips.filter { it.busNumber == b.busNumber }
                            }.orEmpty()
                            BusDetailScreen(
                                schoolDisplayCode = session.schoolDisplayCode,
                                bus = bus,
                                assignedTrips = assignedTrips,
                                onBackClick = { navController.popBackStack() },
                                onAddTripClick = { busNum ->
                                    navController.navigate(FleetRoutes.addTripRoute(presetBus = busNum))
                                },
                                onTripClick = { trip ->
                                    navController.navigate(FleetRoutes.viewTripRoute(trip.id))
                                },
                                onViewOnMapClick = { busNum ->
                                    navController.navigate(FleetRoutes.mapRoute(busNum = busNum))
                                }
                            )
                        }

                        composable(FleetRoutes.CONDUCTOR_MANAGEMENT) {
                            ConductorManagementScreen(
                                conductors = conductors,
                                buses = buses,
                                trips = trips,
                                isProcessing = isProcessing,
                                onBackClick = { navController.popBackStack() },
                                onConductorClick = { conductor ->
                                    navController.navigate(FleetRoutes.viewConductorRoute(conductor.id))
                                },
                                onGenerateTempPassword = { viewModel.generateTempPassword() },
                                onAddConductor = { name, phone, user, onResult ->
                                    viewModel.addConductor(name, phone, user, onResult)
                                },
                                onUpdateConductor = { target, newName, newPhone, onResult ->
                                    viewModel.updateConductor(target, newName, newPhone, onResult)
                                },
                                onToggleConductorStatus = { target, onComplete ->
                                    viewModel.toggleConductorStatus(target, onComplete)
                                }
                            )
                        }

                        composable(
                            route = FleetRoutes.VIEW_CONDUCTOR,
                            arguments = listOf(navArgument("conductorId") { type = NavType.LongType })
                        ) { entry ->
                            val conductorId = entry.arguments?.getLong("conductorId") ?: 0L
                            val conductor by viewModel.observeConductor(conductorId)
                                .collectAsStateWithLifecycle(initialValue = null)
                            ViewConductorScreen(
                                conductor = conductor,
                                isProcessing = isProcessing,
                                onBackClick = { navController.popBackStack() },
                                onUpdateConductor = { target, newName, newPhone, onResult ->
                                    viewModel.updateConductor(target, newName, newPhone, onResult)
                                },
                                onGenerateTempPassword = { viewModel.generateTempPassword() },
                                onToggleConductorStatus = { target, onComplete ->
                                    viewModel.toggleConductorStatus(target, onComplete)
                                },
                                onDeleteConductor = { conductorIdToDelete ->
                                    viewModel.deleteConductor(conductorIdToDelete) {
                                        navController.popBackStack()
                                    }
                                }
                            )
                        }

                        composable(
                            route = FleetRoutes.TRIP_MANAGEMENT,
                            arguments = listOf(
                                navArgument("busNum") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { entry ->
                            val busNum = entry.arguments?.getString("busNum")
                            TripManagementScreen(
                                trips = trips,
                                buses = buses,
                                conductors = conductors,
                                initialBusFilter = busNum,
                                isProcessing = isProcessing,
                                onBackClick = { navController.popBackStack() },
                                onTripClick = { trip ->
                                    navController.navigate(FleetRoutes.viewTripRoute(trip.id))
                                },
                                onAddTrip = { name, type, bus, cond, status, onResult ->
                                    viewModel.addTrip(
                                        name = name,
                                        tripType = type,
                                        busNumber = bus,
                                        conductorName = cond,
                                        status = status,
                                        onResult = onResult
                                    )
                                },
                                onUpdateTrip = { target, newName, newType, newBus, newCond, newStatus, onResult ->
                                    viewModel.updateTrip(
                                        trip = target,
                                        newName = newName,
                                        newType = newType,
                                        newBus = newBus,
                                        newConductor = newCond,
                                        newStatus = newStatus,
                                        onResult = onResult
                                    )
                                },
                                onSetTripStatus = { trip, nextStatus, onResult ->
                                    viewModel.setTripStatus(trip, nextStatus, onResult)
                                }
                            )
                        }


                        composable(
                            route = FleetRoutes.ADD_TRIP,
                            arguments = listOf(
                                navArgument("presetBus") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { entry ->
                            val presetBus = entry.arguments?.getString("presetBus")
                            AddTripScreen(
                                buses = buses,
                                conductors = conductors,
                                existingTrips = trips,
                                presetBus = presetBus,
                                isProcessing = isProcessing,
                                onCancel = { navController.popBackStack() },
                                onSaveTrip = { name, type, busNum, condName, onResult ->
                                    viewModel.addTrip(name, type, busNum, condName) { result ->
                                        result.onSuccess { newTripId ->
                                            navController.navigate(FleetRoutes.viewTripRoute(newTripId)) {
                                                popUpTo(FleetRoutes.ADD_TRIP) { inclusive = true }
                                            }
                                        }
                                        onResult(result)
                                    }
                                }
                            )
                        }

                        composable(
                            route = FleetRoutes.EDIT_TRIP,
                            arguments = listOf(navArgument("tripId") { type = NavType.LongType })
                        ) { entry ->
                            val tripId = entry.arguments?.getLong("tripId") ?: 0L
                            val trip by viewModel.observeTrip(tripId)
                                .collectAsStateWithLifecycle(initialValue = null)
                            EditTripScreen(
                                trip = trip,
                                buses = buses,
                                conductors = conductors,
                                existingTrips = trips,
                                isProcessing = isProcessing,
                                onCancel = { navController.popBackStack() },
                                onSaveChanges = { target, newName, newType, newBus, newCond, onResult ->
                                    viewModel.updateTrip(target, newName, newType, newBus, newCond) { result ->
                                        result.onSuccess {
                                            navController.popBackStack()
                                        }
                                        onResult(result)
                                    }
                                }
                            )
                        }

                        composable(
                            route = FleetRoutes.VIEW_TRIP,
                            arguments = listOf(navArgument("tripId") { type = NavType.LongType })
                        ) { entry ->
                            val tripId = entry.arguments?.getLong("tripId") ?: 0L
                            val trip by viewModel.observeTrip(tripId)
                                .collectAsStateWithLifecycle(initialValue = null)
                            ViewTripScreen(
                                trip = trip,
                                isProcessing = isProcessing,
                                onBackClick = { navController.popBackStack() },
                                onEditClick = { t ->
                                    navController.navigate(FleetRoutes.editTripRoute(t.id))
                                },
                                onViewOnMapClick = { busNum ->
                                    navController.navigate(FleetRoutes.mapRoute(busNum = busNum))
                                },
                                onViewRecordsClick = { busNum, tripType ->
                                    navController.navigate(FleetRoutes.recordsRoute(busNum = busNum, tripType = tripType))
                                },
                                onToggleTripStatus = { target, onComplete ->
                                    viewModel.toggleTripStatus(target, onComplete)
                                },
                                onDeleteTrip = { id ->
                                    viewModel.deleteTrip(id) {
                                        navController.popBackStack()
                                    }
                                }
                            )
                        }

                        composable(FleetRoutes.ALERTS) {
                            AlertsScreen(
                                alerts = alerts,
                                onBackClick = { navController.popBackStack() },
                                onRead = viewModel::markAlertRead,
                                onDeleteAlert = { alertId -> viewModel.deleteAlert(alertId) }
                            )
                        }

                        composable(FleetRoutes.SETTINGS) {
                            SettingsScreen(
                                settings = notificationSettings,
                                onBackClick = { navController.popBackStack() },
                                onToggleSetting = { key, enabled ->
                                    viewModel.updateNotificationSetting(key, enabled)
                                },
                                themeMode = themeMode,
                                onThemeModeChange = { mode ->
                                    viewModel.setThemeMode(mode)
                                }
                            )
                        }
                    }
                }

                if (!isExpandedWidth && activeBottomTab != null) {
                    FleetBottomNavBar(
                        selectedTab = activeBottomTab,
                        onSelectTab = ::navigateToTab
                    )
                }
            }
        }
    }
}
