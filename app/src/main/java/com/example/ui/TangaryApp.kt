package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.*
import com.example.ui.theme.TangaryTheme
import com.example.ui.viewmodel.TangaryViewModel
import kotlinx.serialization.Serializable

@Serializable object RouteDashboard
@Serializable object RouteCalendar
@Serializable object RouteTasks
@Serializable object RouteFinance
@Serializable object RouteMore
@Serializable object RoutePlanning
@Serializable object RouteProjects
@Serializable object RouteDirectory
@Serializable object RouteNotes
@Serializable object RouteReports
@Serializable object RouteSettings
@Serializable object RouteUpdates
@Serializable object RouteAbout

private data class BottomNavDest<T : Any>(
    val route: T,
    val label: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun TangaryApp(
    viewModel: TangaryViewModel,
    isDarkSystem: Boolean
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val useDark = state.securitySettings.darkThemeOverride ?: isDarkSystem
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage, state.errorMessage) {
        val msg = state.errorMessage ?: state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    TangaryTheme(darkTheme = useDark) {
        if (!state.activationState.isInitialized) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = com.example.ui.theme.MidnightBlue900
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    CircularProgressIndicator(color = com.example.ui.theme.Gold400)
                }
            }
            return@TangaryTheme
        }

        if (!state.activationState.isActivated) {
            ActivationScreen(
                activationState = state.activationState,
                errorMessage = state.errorMessage,
                statusMessage = state.statusMessage,
                onActivateWithKey = viewModel::activateWithLicenseKey
            )
            return@TangaryTheme
        }

        if (!state.isUnlocked) {
            LockScreen(
                securitySettings = state.securitySettings,
                errorMessage = state.errorMessage,
                onSetupPin = viewModel::setupInitialPin,
                onVerifyPin = viewModel::verifyPinAndUnlock,
                onBiometricUnlock = viewModel::unlockWithBiometric
            )
            return@TangaryTheme
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        val topDestinations = listOf(
            BottomNavDest(RouteDashboard, "Accueil", Icons.Default.Dashboard, "nav_dashboard"),
            BottomNavDest(RouteCalendar, "Calendrier", Icons.Default.CalendarMonth, "nav_calendar"),
            BottomNavDest(RouteTasks, "Tâches", Icons.Default.TaskAlt, "nav_tasks"),
            BottomNavDest(RouteFinance, "Finances", Icons.Default.AccountBalance, "nav_finance"),
            BottomNavDest(RouteMore, "Modules", Icons.Default.Apps, "nav_more")
        )

        LaunchedEffect(Unit) {
            viewModel.runStartupUpdateCheckIfDue()
        }

        fun navigateByKey(key: String) {
            val target: Any = when (key) {
                "dashboard" -> RouteDashboard
                "calendar" -> RouteCalendar
                "tasks" -> RouteTasks
                "finance" -> RouteFinance
                "planning" -> RoutePlanning
                "projects" -> RouteProjects
                "directory" -> RouteDirectory
                "notes" -> RouteNotes
                "reports" -> RouteReports
                "settings" -> RouteSettings
                "updates" -> RouteUpdates
                "about" -> RouteAbout
                else -> RouteMore
            }
            navController.navigate(target) {
                launchSingleTop = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            topDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(dest.route) {
                                            popUpTo(RouteDashboard) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag(dest.tag)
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
                        NavigationRail {
                            topDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(dest.route) {
                                            popUpTo(RouteDashboard) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) }
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = RouteDashboard,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable<RouteDashboard> {
                            DashboardScreen(
                                state = state,
                                onSelectOrgFilter = viewModel::selectGlobalOrgFilter,
                                onSelectFinanceOrg = viewModel::selectActiveFinanceOrg,
                                onSelectYear = viewModel::selectYear,
                                onSetPeriod = viewModel::setDashboardPeriod,
                                onSetConsolidation = viewModel::setDashboardConsolidation,
                                onToggleKpi = viewModel::toggleDashboardKpi,
                                onToggleSection = viewModel::toggleDashboardSection,
                                onMoveSection = viewModel::moveDashboardSection,
                                onResetCustomization = viewModel::resetDashboardCustomization,
                                onFinanceDrillDown = { tab, txFilter, orgId ->
                                    viewModel.prepareFinanceDrillDown(tab, txFilter, orgId)
                                    navigateByKey("finance")
                                },
                                onTasksDrillDown = { statusFilter ->
                                    viewModel.prepareTasksDrillDown(statusFilter)
                                    navigateByKey("tasks")
                                },
                                onNavigateTo = ::navigateByKey,
                                onDismissReminder = viewModel::dismissReminder,
                                onDismissUpdateBanner = viewModel::dismissAutoUpdateBanner,
                                onLockApp = viewModel::lockNow
                            )
                        }
                        composable<RouteCalendar> {
                            CalendarScreen(
                                state = state,
                                onSelectDate = viewModel::selectCalendarDate,
                                onSelectYear = viewModel::selectYear,
                                onSaveEvent = viewModel::saveEvent,
                                onDeleteEvent = viewModel::deleteEvent,
                                expandEvents = viewModel::expandEventsForRange
                            )
                        }
                        composable<RouteTasks> {
                            TasksScreen(
                                state = state,
                                onSelectOrgFilter = viewModel::selectGlobalOrgFilter,
                                onSaveTask = viewModel::saveTask,
                                onDeleteTask = viewModel::deleteTask,
                                onConsumeDrillDown = viewModel::consumeTasksDrillDown
                            )
                        }
                        composable<RouteFinance> {
                            FinanceScreen(
                                state = state,
                                onSelectFinanceOrg = viewModel::selectActiveFinanceOrg,
                                onCreateOrganization = viewModel::createOrganization,
                                onCreateAccount = viewModel::createAccount,
                                onRecordTransaction = viewModel::recordTransaction,
                                onDeleteTransaction = viewModel::deleteTransaction,
                                onExecuteTransfer = viewModel::executeTransfer,
                                onSaveDebt = viewModel::saveDebt,
                                onPayDebt = viewModel::payDebt,
                                onDeleteDebt = viewModel::deleteDebt,
                                onSaveReceivable = viewModel::saveReceivable,
                                onCollectReceivable = viewModel::collectReceivable,
                                onDeleteReceivable = viewModel::deleteReceivable,
                                onConsumeDrillDown = viewModel::consumeFinanceDrillDown
                            )
                        }
                        composable<RouteMore> {
                            MoreHubScreen(
                                state = state,
                                onNavigate = ::navigateByKey,
                                onLockNow = viewModel::lockNow
                            )
                        }
                        composable<RoutePlanning> {
                            AnnualPlanningScreen(
                                state = state,
                                onSelectFinanceOrg = viewModel::selectActiveFinanceOrg,
                                onSelectYear = viewModel::selectYear,
                                onUpsertAnnualBudget = viewModel::upsertAnnualBudget,
                                onSaveFinancialPlan = viewModel::saveFinancialPlan,
                                onDeleteFinancialPlan = viewModel::deleteFinancialPlan,
                                onSaveActionPlan = viewModel::saveActionPlan,
                                onDeleteActionPlan = viewModel::deleteActionPlan,
                                computeComparisons = viewModel::computePlanComparisons
                            )
                        }
                        composable<RouteProjects> {
                            ProjectsScreen(
                                state = state,
                                onSelectOrgFilter = viewModel::selectGlobalOrgFilter,
                                onSaveProject = viewModel::saveProject,
                                onDeleteProject = viewModel::deleteProject,
                                onSaveActivity = viewModel::saveProjectActivity,
                                onToggleActivity = viewModel::toggleProjectActivity,
                                onDeleteActivity = viewModel::deleteProjectActivity
                            )
                        }
                        composable<RouteDirectory> {
                            DirectoryScreen(
                                state = state,
                                onSaveContact = viewModel::saveContact,
                                onDeleteContact = viewModel::deleteContact,
                                onSaveMeeting = viewModel::saveMeeting,
                                onDeleteMeeting = viewModel::deleteMeeting,
                                onSaveLocation = viewModel::saveLocation,
                                onDeleteLocation = viewModel::deleteLocation
                            )
                        }
                        composable<RouteNotes> {
                            NotesDocumentsScreen(
                                state = state,
                                onSaveNote = viewModel::saveNote,
                                onDeleteNote = viewModel::deleteNote,
                                onImportDocument = viewModel::importLocalDocument,
                                onDeleteDocument = viewModel::deleteDocument
                            )
                        }
                        composable<RouteReports> {
                            ReportsScreen(
                                state = state,
                                onSelectOrgFilter = viewModel::selectGlobalOrgFilter,
                                onSelectYear = viewModel::selectYear,
                                computeComparisons = viewModel::computePlanComparisons,
                                onExportReport = viewModel::exportReport
                            )
                        }
                        composable<RouteSettings> {
                            SettingsSecurityScreen(
                                state = state,
                                onUpdateOwner = viewModel::updateOwner,
                                onSetupNewPin = viewModel::setupInitialPin,
                                onToggleBiometric = viewModel::setBiometricEnabled,
                                onSetAutoLockSeconds = viewModel::setAutoLockSeconds,
                                onSetThemeMode = viewModel::setThemeMode,
                                onCreateLocalBackup = viewModel::createLocalEncryptedBackup,
                                onExportBackupUri = viewModel::exportBackupToUri,
                                onRestoreBackupUri = viewModel::restoreBackupFromUri,
                                onRestoreLocalBackup = viewModel::restoreBackupFromLocalFile,
                                onVerifyLocalBackup = viewModel::verifyLocalBackupIntegrity,
                                onVerifyBackupUri = viewModel::verifyBackupIntegrityFromUri,
                                listLocalBackups = viewModel::listLocalBackups,
                                onTriggerNotificationTest = viewModel::triggerNotificationTest,
                                onOpenUpdates = { navigateByKey("updates") },
                                onOpenAbout = { navigateByKey("about") }
                            )
                        }
                        composable<RouteUpdates> {
                            UpdateScreen(
                                state = state,
                                onSaveManifestUrl = viewModel::saveUpdateManifestUrl,
                                onSetAutoCheck = viewModel::setUpdateAutoCheck,
                                onRecordCheckResult = viewModel::recordUpdateCheckResult,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<RouteAbout> {
                            AboutScreen(onBack = { navController.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}
