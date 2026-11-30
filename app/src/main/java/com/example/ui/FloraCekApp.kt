package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutUser
import com.example.data.model.Plant
import com.example.data.network.NetworkMonitor
import com.example.data.repository.FloraRepository
import com.example.notifications.NotificationScheduler
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BarcodeScannerScreen
import com.example.ui.screens.ChecklistBottomSheet
import com.example.ui.screens.FieldOperationsScreen
import com.example.ui.screens.PlantEditorDialog
import com.example.ui.theme.Forest800
import com.example.ui.theme.Mint100
import com.example.ui.viewmodel.FloraViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

object FloraRoutes {
    const val FIELD = "field"
    const val SCAN = "scan"
    const val ANALYTICS = "analytics"
    const val ADMIN = "admin"
}

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    NavDestination(
        route = FloraRoutes.FIELD,
        labelRes = R.string.nav_field,
        selectedIcon = Icons.Rounded.Eco,
        unselectedIcon = Icons.Outlined.Eco,
        testTag = "nav_field"
    ),
    NavDestination(
        route = FloraRoutes.SCAN,
        labelRes = R.string.nav_scan,
        selectedIcon = Icons.Rounded.QrCodeScanner,
        unselectedIcon = Icons.Outlined.QrCodeScanner,
        testTag = "nav_scan"
    ),
    NavDestination(
        route = FloraRoutes.ANALYTICS,
        labelRes = R.string.nav_analytics,
        selectedIcon = Icons.Rounded.Analytics,
        unselectedIcon = Icons.Outlined.Analytics,
        testTag = "nav_analytics"
    ),
    NavDestination(
        route = FloraRoutes.ADMIN,
        labelRes = R.string.nav_admin,
        selectedIcon = Icons.Rounded.AdminPanelSettings,
        unselectedIcon = Icons.Outlined.AdminPanelSettings,
        testTag = "nav_admin"
    )
)

@Composable
fun FloraCekApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            FloraAuthenticatedShell(
                currentUser = user,
                onSignOut = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}

@Composable
private fun FloraAuthenticatedShell(
    currentUser: FirebaseUser,
    onSignOut: () -> Unit
) {
    val viewModel: FloraViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val networkMonitor = NetworkMonitor(app)
                val repository = FloraRepository(app, networkMonitor)
                val notificationScheduler = NotificationScheduler(app)
                FloraViewModel(
                    repository = repository,
                    networkMonitor = networkMonitor,
                    notificationScheduler = notificationScheduler,
                    currentUser = currentUser
                )
            }
        }
    )

    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val nowMs by viewModel.tickerNowMs.collectAsStateWithLifecycle()
    val plantsState by viewModel.plantsState.collectAsStateWithLifecycle()
    val checkLogsState by viewModel.checkLogsState.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val analyticsSummary by viewModel.analyticsSummary.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeChecklistPlant by viewModel.activeChecklistPlant.collectAsStateWithLifecycle()
    val unregisteredBarcode by viewModel.unregisteredScannedBarcode.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: FloraRoutes.FIELD
    val snackbarHostState = remember { SnackbarHostState() }

    var showPlantEditor by remember { mutableStateOf(false) }
    var editingPlant by remember { mutableStateOf<Plant?>(null) }
    var prefilledBarcode by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        modifier = Modifier.navigationBarsPadding(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Forest800,
                                    selectedTextColor = Forest800,
                                    indicatorColor = Mint100
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = FloraRoutes.FIELD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(FloraRoutes.FIELD) {
                        FieldOperationsScreen(
                            userName = viewModel.currentUserName(),
                            isAdmin = isAdmin,
                            isOnline = isOnline,
                            pendingSyncCount = pendingSyncCount,
                            nowMs = nowMs,
                            plantsState = plantsState,
                            selectedFilter = selectedFilter,
                            searchQuery = searchQuery,
                            isMutating = isMutating,
                            onFilterChange = viewModel::setFilter,
                            onSearchChange = viewModel::setSearchQuery,
                            onOpenScanner = { navigateToTab(FloraRoutes.SCAN) },
                            onOpenChecklist = viewModel::openChecklistForPlant,
                            onOpenAddPlant = {
                                editingPlant = null
                                prefilledBarcode = null
                                showPlantEditor = true
                            },
                            onSeedStarterPlants = viewModel::seedStarterPlants,
                            onCheckOverdueNotifications = viewModel::checkOverdueNotificationsNow
                        )
                    }

                    composable(FloraRoutes.SCAN) {
                        BarcodeScannerScreen(
                            plantsState = plantsState,
                            unregisteredBarcode = unregisteredBarcode,
                            onBarcodeDetected = viewModel::onBarcodeScanned,
                            onDismissUnregistered = viewModel::clearUnregisteredBarcode,
                            onRegisterNewPlantWithBarcode = { code ->
                                viewModel.clearUnregisteredBarcode()
                                editingPlant = null
                                prefilledBarcode = code
                                showPlantEditor = true
                            }
                        )
                    }

                    composable(FloraRoutes.ANALYTICS) {
                        AnalyticsScreen(
                            summary = analyticsSummary,
                            isOnline = isOnline,
                            pendingSyncCount = pendingSyncCount
                        )
                    }

                    composable(FloraRoutes.ADMIN) {
                        AdminDashboardScreen(
                            userName = viewModel.currentUserName(),
                            userEmail = currentUser.email ?: "-",
                            isAdmin = isAdmin,
                            isOnline = isOnline,
                            pendingSyncCount = pendingSyncCount,
                            nowMs = nowMs,
                            plantsState = plantsState,
                            logsState = checkLogsState,
                            employeeStats = analyticsSummary.employeeStats,
                            onAddPlant = {
                                editingPlant = null
                                prefilledBarcode = null
                                showPlantEditor = true
                            },
                            onEditPlant = { plant ->
                                editingPlant = plant
                                prefilledBarcode = null
                                showPlantEditor = true
                            },
                            onDeletePlant = viewModel::deletePlant,
                            onCheckOverdueNotifications = viewModel::checkOverdueNotificationsNow,
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }

    activeChecklistPlant?.let { plant ->
        ChecklistBottomSheet(
            plant = plant,
            isOnline = isOnline,
            isMutating = isMutating,
            onDismiss = viewModel::dismissChecklist,
            onSubmit = { completed, condition, notes ->
                viewModel.submitChecklist(plant, completed, condition, notes)
            }
        )
    }

    if (showPlantEditor) {
        PlantEditorDialog(
            initialPlant = editingPlant,
            prefilledBarcode = prefilledBarcode,
            defaultAssigneeUid = viewModel.currentUserUid(),
            defaultAssigneeName = viewModel.currentUserName(),
            onDismiss = {
                showPlantEditor = false
                editingPlant = null
                prefilledBarcode = null
            },
            onSave = { barcode, name, species, zone, intervalHours, tasks, assigneeUid, assigneeName, notes ->
                val target = editingPlant
                if (target == null) {
                    viewModel.createPlant(
                        barcode = barcode,
                        name = name,
                        species = species,
                        zone = zone,
                        careIntervalHours = intervalHours,
                        checklistTemplates = tasks,
                        assignedUserId = assigneeUid,
                        assignedUserName = assigneeName,
                        notes = notes
                    )
                } else {
                    viewModel.updatePlant(
                        plantId = target.id,
                        barcode = barcode,
                        name = name,
                        species = species,
                        zone = zone,
                        careIntervalHours = intervalHours,
                        checklistTemplates = tasks,
                        assignedUserId = assigneeUid,
                        assignedUserName = assigneeName,
                        notes = notes
                    )
                }
                showPlantEditor = false
                editingPlant = null
                prefilledBarcode = null
            }
        )
    }
}
