package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.currency.AriaryFormatter
import com.example.core.dashboard.*
import com.example.core.date.TangaryDate
import com.example.core.date.TangaryDateUtil
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.TangaryUiState
import kotlinx.coroutines.delay

private data class DashboardKpiTile(
    val key: String,
    val title: String,
    val value: String,
    val deltaText: String,
    val trendDirection: Int, // -1, 0, +1
    val icon: ImageVector,
    val accentColor: Color,
    val onClick: () -> Unit
)

@Composable
fun DashboardScreen(
    state: TangaryUiState,
    onSelectOrgFilter: (Long?) -> Unit,
    onSelectFinanceOrg: (Long) -> Unit,
    onSelectYear: (Int) -> Unit,
    onSetPeriod: (DashboardPeriod, Long?, Long?) -> Unit,
    onSetConsolidation: (Boolean) -> Unit,
    onToggleKpi: (String) -> Unit,
    onToggleSection: (String) -> Unit,
    onMoveSection: (String, Int) -> Unit,
    onResetCustomization: () -> Unit,
    onFinanceDrillDown: (Int, String?, Long?) -> Unit,
    onTasksDrillDown: (String?) -> Unit,
    onNavigateTo: (String) -> Unit,
    onDismissReminder: (Long) -> Unit,
    onDismissUpdateBanner: () -> Unit,
    onLockApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentTime by remember { mutableStateOf(TangaryDateUtil.currentTimeFormatted()) }
    var phoneToday by remember { mutableStateOf(TangaryDateUtil.today()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = TangaryDateUtil.currentTimeFormatted()
            phoneToday = TangaryDateUtil.today()
            delay(15_000L)
        }
    }

    var showRemindersDialog by remember { mutableStateOf(false) }
    var showCustomizeDialog by remember { mutableStateOf(false) }
    var showCustomDateDialog by remember { mutableStateOf(false) }

    val config = state.dashboardConfig
    // Isolation financière stricte par défaut ; consolidation uniquement si activée explicitement
    val activeOrgId = state.selectedOrgId ?: state.activeFinanceOrgId ?: state.organizations.firstOrNull()?.id
    val orgScopeId: Long? = if (config.consolidateAllOrgs) null else activeOrgId
    val selectedOrgName = if (orgScopeId == null) {
        "Consolidation Globale (Sur demande)"
    } else {
        state.organizations.firstOrNull { it.id == orgScopeId }?.name ?: "Organisation"
    }

    val metrics = remember(
        orgScopeId,
        state.selectedYear,
        state.selectedCalendarDate,
        phoneToday,
        config.selectedPeriod,
        config.customStartEpochDay,
        config.customEndEpochDay,
        state.accounts,
        state.transactions,
        state.debts,
        state.receivables,
        state.annualBudgets,
        state.events,
        state.tasks,
        state.projects,
        state.projectActivities,
        state.meetings
    ) {
        DashboardAnalytics.computeMetrics(
            orgScopeId = orgScopeId,
            selectedYear = state.selectedYear,
            anchorDate = state.selectedCalendarDate,
            today = phoneToday,
            period = config.selectedPeriod,
            customStartEpochDay = config.customStartEpochDay,
            customEndEpochDay = config.customEndEpochDay,
            accounts = state.accounts,
            transactions = state.transactions,
            debts = state.debts,
            receivables = state.receivables,
            annualBudgets = state.annualBudgets,
            events = state.events,
            tasks = state.tasks,
            projects = state.projects,
            projectActivities = state.projectActivities,
            meetings = state.meetings
        )
    }

    val scopedProjects = remember(state.projects, orgScopeId) {
        state.projects.filter {
            !it.isArchived && it.status != "TERMINE" && it.status != "ANNULE" &&
                (orgScopeId == null || it.organizationId == orgScopeId)
        }
    }
    val scopedUpcomingEvents = remember(state.events, orgScopeId, phoneToday) {
        val t = phoneToday.toEpochDay()
        state.events
            .filter { (orgScopeId == null || it.organizationId == orgScopeId) && it.dateEpochDay >= t }
            .sortedBy { it.dateEpochDay }
            .take(3)
    }
    val scopedPriorityTasks = remember(state.tasks, orgScopeId) {
        state.tasks
            .filter {
                (orgScopeId == null || it.organizationId == orgScopeId) &&
                    it.status != "TERMINE" && it.status != "ANNULE"
            }
            .sortedWith(
                compareBy<com.example.data.local.entity.TaskEntity> {
                    when (it.priority) {
                        "URGENTE" -> 0
                        "HAUTE" -> 1
                        "MOYENNE" -> 2
                        else -> 3
                    }
                }.thenBy { it.dueEpochDay }
            )
            .take(3)
    }

    val revDelta = remember(metrics) {
        DashboardAnalytics.formatComparisonDelta(metrics.periodRevenueAr, metrics.prevPeriodRevenueAr)
    }
    val expDelta = remember(metrics) {
        DashboardAnalytics.formatComparisonDelta(metrics.periodExpenseAr, metrics.prevPeriodExpenseAr)
    }
    val netDelta = remember(metrics) {
        DashboardAnalytics.formatComparisonDelta(metrics.netResultAr, metrics.prevNetResultAr)
    }

    val allKpis = remember(metrics, revDelta, expDelta, netDelta, orgScopeId, activeOrgId) {
        val targetOrgForDrill = orgScopeId ?: activeOrgId
        listOf(
            DashboardKpiTile(
                key = DashboardKpis.TOTAL_BALANCE,
                title = "Solde total",
                value = AriaryFormatter.format(metrics.totalBalanceAr),
                deltaText = "${metrics.accountsCount} compte(s)",
                trendDirection = metrics.totalBalanceAr.compareTo(0L),
                icon = Icons.Default.AccountBalanceWallet,
                accentColor = MidnightBlue600,
                onClick = { onFinanceDrillDown(1, null, targetOrgForDrill) }
            ),
            DashboardKpiTile(
                key = DashboardKpis.REVENUE,
                title = "Revenus",
                value = AriaryFormatter.format(metrics.periodRevenueAr),
                deltaText = revDelta.first,
                trendDirection = revDelta.second,
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                accentColor = Emerald600,
                onClick = { onFinanceDrillDown(0, "RECETTE", targetOrgForDrill) }
            ),
            DashboardKpiTile(
                key = DashboardKpis.EXPENSE,
                title = "Dépenses",
                value = AriaryFormatter.format(metrics.periodExpenseAr),
                deltaText = expDelta.first,
                trendDirection = -expDelta.second, // moins de dépenses = positif
                icon = Icons.AutoMirrored.Filled.TrendingDown,
                accentColor = SemanticError,
                onClick = { onFinanceDrillDown(0, "DEPENSE", targetOrgForDrill) }
            ),
            DashboardKpiTile(
                key = DashboardKpis.NET_RESULT,
                title = "Résultat net",
                value = AriaryFormatter.format(metrics.netResultAr),
                deltaText = netDelta.first,
                trendDirection = netDelta.second,
                icon = Icons.Default.Savings,
                accentColor = if (metrics.netResultAr >= 0L) Emerald700 else SemanticError,
                onClick = { onFinanceDrillDown(0, null, targetOrgForDrill) }
            ),
            DashboardKpiTile(
                key = DashboardKpis.DEBTS,
                title = "Dettes restantes",
                value = AriaryFormatter.format(metrics.remainingDebtsAr),
                deltaText = "${metrics.activeDebtsCount} dette(s) active(s)",
                trendDirection = if (metrics.remainingDebtsAr > 0L) -1 else 0,
                icon = Icons.Default.CreditCard,
                accentColor = Gold600,
                onClick = { onFinanceDrillDown(3, null, targetOrgForDrill) }
            ),
            DashboardKpiTile(
                key = DashboardKpis.RECEIVABLES,
                title = "Créances à recevoir",
                value = AriaryFormatter.format(metrics.remainingReceivablesAr),
                deltaText = "${metrics.activeReceivablesCount} créance(s)",
                trendDirection = if (metrics.remainingReceivablesAr > 0L) 1 else 0,
                icon = Icons.Default.RequestQuote,
                accentColor = SemanticInfo,
                onClick = { onFinanceDrillDown(3, null, targetOrgForDrill) }
            ),
            DashboardKpiTile(
                key = DashboardKpis.UPCOMING_EVENTS,
                title = "Rendez-vous à venir",
                value = "${metrics.upcomingEventsCount}",
                deltaText = "Agenda & échéances",
                trendDirection = 0,
                icon = Icons.Default.Event,
                accentColor = Emerald600,
                onClick = { onNavigateTo("calendar") }
            ),
            DashboardKpiTile(
                key = DashboardKpis.PENDING_TASKS,
                title = "Tâches en attente",
                value = "${metrics.pendingTasksCount}",
                deltaText = "${metrics.taskProductivity.overdue} en retard",
                trendDirection = if (metrics.taskProductivity.overdue > 0) -1 else 0,
                icon = Icons.Default.PendingActions,
                accentColor = Gold600,
                onClick = { onTasksDrillDown("A_FAIRE") }
            ),
            DashboardKpiTile(
                key = DashboardKpis.COMPLETED_TASKS,
                title = "Tâches terminées",
                value = "${metrics.completedTasksCount}",
                deltaText = "Exécution",
                trendDirection = if (metrics.completedTasksCount > 0) 1 else 0,
                icon = Icons.Default.TaskAlt,
                accentColor = Emerald600,
                onClick = { onTasksDrillDown("TERMINE") }
            ),
            DashboardKpiTile(
                key = DashboardKpis.ACTIVE_PROJECTS,
                title = "Projets en cours",
                value = "${metrics.activeProjectsCount}",
                deltaText = "Suivi avancement",
                trendDirection = 0,
                icon = Icons.Default.FolderSpecial,
                accentColor = MidnightBlue600,
                onClick = { onNavigateTo("projects") }
            ),
            DashboardKpiTile(
                key = DashboardKpis.PLANNED_ACTIVITIES,
                title = "Activités planifiées",
                value = "${metrics.plannedActivitiesCount}",
                deltaText = "Actions & réunions",
                trendDirection = 0,
                icon = Icons.Default.Timeline,
                accentColor = SemanticInfo,
                onClick = { onNavigateTo("projects") }
            )
        )
    }

    val visibleKpis = remember(allKpis, config.hiddenKpiKeys) {
        allKpis.filterNot { it.key in config.hiddenKpiKeys }
    }

    val orderedVisibleSections = remember(config.sectionOrder, config.hiddenSectionKeys) {
        config.sectionOrder.filterNot { it in config.hiddenSectionKeys }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("dashboard_lazy_column"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. En-tête premium compact
        item(key = "header_compact") {
            CompactDashboardHeader(
                ownerName = state.owner?.fullName ?: "Administrateur",
                dateText = "${phoneToday.toFrenchLong()} • $currentTime",
                remindersCount = state.reminders.size,
                onOpenReminders = { showRemindersDialog = true },
                onOpenUpdates = { onNavigateTo("updates") },
                onOpenSettings = { onNavigateTo("settings") },
                onLockApp = onLockApp
            )
        }

        // Bannière notification discrète si une mise à jour en ligne est détectée
        val availUpd = state.availableAutoUpdate
        if (availUpd != null) {
            item(key = "auto_update_banner") {
                ElevatedCard(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = Emerald50)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = Emerald700)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Mise à jour v${availUpd.versionName} disponible",
                                style = MaterialTheme.typography.titleSmall,
                                color = Emerald700,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Touchez pour vérifier la signature et installer sans perte de données.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MidnightBlue800
                            )
                        }
                        TextButton(onClick = { onNavigateTo("updates") }) {
                            Text("Ouvrir")
                        }
                        IconButton(onClick = onDismissUpdateBanner, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Fermer", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // 2. Sélecteur d'organisation + Année + Période + Personnaliser
        item(key = "filters_bar") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedOrgName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (config.consolidateAllOrgs) {
                                "Lecture multi-organisations (comptabilités séparées préservées)"
                            } else {
                                "Espace isolé • ${metrics.periodBounds.displayLabel}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (config.consolidateAllOrgs) Gold600 else Emerald600,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { showCustomizeDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("dashboard_customize_button")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Personnaliser")
                    }
                }

                // Sélecteur strict d'organisation + bouton consolidation explicite
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    state.organizations.forEach { org ->
                        val selected = !config.consolidateAllOrgs && activeOrgId == org.id
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onSetConsolidation(false)
                                onSelectFinanceOrg(org.id)
                                onSelectOrgFilter(org.id)
                            },
                            label = { Text(org.name) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(org.colorHex))
                                )
                            },
                            modifier = Modifier.testTag("dash_org_${org.code.lowercase()}")
                        )
                    }
                    FilterChip(
                        selected = config.consolidateAllOrgs,
                        onClick = {
                            val next = !config.consolidateAllOrgs
                            onSetConsolidation(next)
                            onSelectOrgFilter(if (next) null else activeOrgId)
                        },
                        label = { Text("Consolidation globale") },
                        leadingIcon = {
                            Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("dash_org_consolidation")
                    )
                }

                // Périodes + Sélecteur d'année
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onSelectYear(state.selectedYear - 1) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Année précédente", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "${state.selectedYear}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                            )
                            IconButton(onClick = { onSelectYear(state.selectedYear + 1) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Année suivante", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    DashboardPeriod.entries.forEach { period ->
                        FilterChip(
                            selected = config.selectedPeriod == period,
                            onClick = {
                                if (period == DashboardPeriod.CUSTOM) {
                                    showCustomDateDialog = true
                                } else {
                                    onSetPeriod(period, null, null)
                                }
                            },
                            label = { Text(period.label) },
                            modifier = Modifier.testTag("dash_period_${period.key.lowercase()}")
                        )
                    }
                }
            }
        }

        // Sections BI dynamiquement ordonnées
        orderedVisibleSections.forEach { sectionKey ->
            when (sectionKey) {
                DashboardSections.KPIS -> {
                    if (visibleKpis.isNotEmpty()) {
                        item(key = DashboardSections.KPIS) {
                            ResponsiveKpiGrid(kpis = visibleKpis)
                        }
                    }
                }

                DashboardSections.TREND_CHART -> {
                    item(key = DashboardSections.TREND_CHART) {
                        FinancialEvolutionLineChart(
                            year = state.selectedYear,
                            series = metrics.monthlySeries,
                            onOpenFinance = { onFinanceDrillDown(0, null, orgScopeId ?: activeOrgId) }
                        )
                    }
                }

                DashboardSections.DONUT_CHART -> {
                    item(key = DashboardSections.DONUT_CHART) {
                        ExpenseCategoryDonutChart(
                            periodLabel = metrics.periodBounds.displayLabel,
                            slices = metrics.expenseSlices,
                            onInspectExpenses = { onFinanceDrillDown(0, "DEPENSE", orgScopeId ?: activeOrgId) }
                        )
                    }
                }

                DashboardSections.BAR_CHART -> {
                    item(key = DashboardSections.BAR_CHART) {
                        MonthlyComparisonBarChart(
                            year = state.selectedYear,
                            series = metrics.monthlySeries,
                            onOpenFinance = { onFinanceDrillDown(0, null, orgScopeId ?: activeOrgId) }
                        )
                    }
                }

                DashboardSections.ANNUAL_BUDGET -> {
                    item(key = DashboardSections.ANNUAL_BUDGET) {
                        AnnualBudgetCard(
                            summary = metrics.annualBudgetSummary,
                            onOpenPlanning = { onNavigateTo("planning") }
                        )
                    }
                }

                DashboardSections.PROJECTS -> {
                    item(key = DashboardSections.PROJECTS) {
                        ProjectsProgressSection(
                            projects = scopedProjects,
                            onOpenProjects = { onNavigateTo("projects") }
                        )
                    }
                }

                DashboardSections.PRODUCTIVITY -> {
                    item(key = DashboardSections.PRODUCTIVITY) {
                        TaskProductivityCard(
                            summary = metrics.taskProductivity,
                            onSelectStatus = { status -> onTasksDrillDown(status) }
                        )
                    }
                }

                DashboardSections.UPCOMING -> {
                    item(key = DashboardSections.UPCOMING) {
                        UpcomingAgendaSection(
                            events = scopedUpcomingEvents,
                            tasks = scopedPriorityTasks,
                            onOpenCalendar = { onNavigateTo("calendar") },
                            onOpenTasks = { onTasksDrillDown(null) }
                        )
                    }
                }

                DashboardSections.RECENT_ACTIVITY -> {
                    item(key = DashboardSections.RECENT_ACTIVITY) {
                        RecentActivitySection(
                            logs = state.auditLogs.take(5),
                            onOpenSettings = { onNavigateTo("settings") }
                        )
                    }
                }
            }
        }
    }

    if (showRemindersDialog) {
        AlertDialog(
            onDismissRequest = { showRemindersDialog = false },
            title = { Text("Rappels actifs (${state.reminders.size})") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.reminders.isEmpty()) {
                        Text("Aucun rappel en attente pour le moment.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        state.reminders.forEach { rem ->
                            OutlinedCard(shape = RoundedCornerShape(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rem.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(rem.message, style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(onClick = { onDismissReminder(rem.id) }) {
                                        Icon(Icons.Default.Close, contentDescription = "Ignorer ce rappel")
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRemindersDialog = false }) { Text("Fermer") }
            }
        )
    }

    if (showCustomDateDialog) {
        CustomDateRangeDialog(
            initialStart = TangaryDateUtil.fromEpochDay(config.customStartEpochDay ?: phoneToday.toEpochDay()),
            initialEnd = TangaryDateUtil.fromEpochDay(config.customEndEpochDay ?: phoneToday.toEpochDay()),
            onApply = { start, end ->
                onSetPeriod(DashboardPeriod.CUSTOM, start.toEpochDay(), end.toEpochDay())
                showCustomDateDialog = false
            },
            onDismiss = { showCustomDateDialog = false }
        )
    }

    if (showCustomizeDialog) {
        DashboardCustomizeDialog(
            config = config,
            onToggleKpi = onToggleKpi,
            onToggleSection = onToggleSection,
            onMoveSection = onMoveSection,
            onReset = onResetCustomization,
            onDismiss = { showCustomizeDialog = false }
        )
    }
}

@Composable
private fun CompactDashboardHeader(
    ownerName: String,
    dateText: String,
    remindersCount: Int,
    onOpenReminders: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockApp: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightBlue800,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isCompactWidth = maxWidth < 380.dp
            val isWideWidth = maxWidth >= 460.dp
            val horizontalPad = if (isCompactWidth) 12.dp else 16.dp
            val verticalPad = if (isCompactWidth) 14.dp else 16.dp
            val logoSize = if (isCompactWidth) 34.dp else 42.dp
            val iconTouchWidth = if (isCompactWidth) 30.dp else if (isWideWidth) 42.dp else 36.dp
            val iconGlyphSize = if (isCompactWidth) 19.dp else 21.dp
            val initialTitleSizeSp = when {
                isWideWidth -> 16f
                isCompactWidth -> 13f
                else -> 14f
            }
            var titleSizeSp by remember(maxWidth) { mutableFloatStateOf(initialTitleSizeSp) }

            Image(
                painter = painterResource(id = R.drawable.img_tangary_banner),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.32f
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MidnightBlue900.copy(alpha = 0.94f),
                                MidnightBlue800.copy(alpha = 0.80f),
                                Emerald700.copy(alpha = 0.48f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad, vertical = verticalPad),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ZONE A : Ligne supérieure horizontale (Logo + TANGARY GESTION.PRO + 4 icônes)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_tangary_emblem),
                        contentDescription = "Logo officiel Tangary",
                        modifier = Modifier
                            .size(logoSize)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(if (isCompactWidth) 6.dp else 10.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = PureWhite, fontWeight = FontWeight.Bold)) {
                                append("TANGARY ")
                            }
                            withStyle(SpanStyle(color = Gold400, fontWeight = FontWeight.Bold)) {
                                append("GESTION.PRO")
                            }
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = titleSizeSp.sp,
                            letterSpacing = if (isCompactWidth) 0.sp else 0.4.sp
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { layoutResult ->
                            if (layoutResult.didOverflowWidth && titleSizeSp > 10.5f) {
                                titleSizeSp = (titleSizeSp - 0.5f).coerceAtLeast(10.5f)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (isWideWidth) 4.dp else 0.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeaderActionIconButton(
                            width = iconTouchWidth,
                            onClick = onOpenReminders,
                            modifier = Modifier.testTag("header_reminders_btn")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (remindersCount > 0) {
                                        Badge { Text("$remindersCount") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Notifications et rappels",
                                    tint = PureWhite,
                                    modifier = Modifier.size(iconGlyphSize)
                                )
                            }
                        }
                        HeaderActionIconButton(
                            width = iconTouchWidth,
                            onClick = onOpenUpdates,
                            modifier = Modifier.testTag("header_updates_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = "Mises à jour",
                                tint = Emerald100,
                                modifier = Modifier.size(iconGlyphSize)
                            )
                        }
                        HeaderActionIconButton(
                            width = iconTouchWidth,
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("header_settings_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Paramètres",
                                tint = SoftGray200,
                                modifier = Modifier.size(iconGlyphSize)
                            )
                        }
                        HeaderActionIconButton(
                            width = iconTouchWidth,
                            onClick = onLockApp,
                            modifier = Modifier.testTag("lock_app_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isCompactWidth) 28.dp else 32.dp)
                                    .clip(CircleShape)
                                    .background(MidnightBlue700.copy(alpha = 0.85f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Verrouiller",
                                    tint = Gold400,
                                    modifier = Modifier.size(if (isCompactWidth) 16.dp else 18.dp)
                                )
                            }
                        }
                    }
                }

                // ZONE B : Informations personnelles + Date et heure
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Bonjour, $ownerName",
                        style = if (isCompactWidth) {
                            MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 26.sp
                            )
                        } else {
                            MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 28.sp
                            )
                        },
                        color = PureWhite
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Emerald100,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderActionIconButton(
    width: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .width(width)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun ResponsiveKpiGrid(kpis: List<DashboardKpiTile>) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 720.dp) 3 else 2
        val rows = kpis.chunked(columns)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { tile ->
                        InteractiveKpiCard(
                            tile = tile,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveKpiCard(
    tile: DashboardKpiTile,
    modifier: Modifier = Modifier
) {
    val trendColor = when {
        tile.trendDirection > 0 -> Emerald600
        tile.trendDirection < 0 -> SemanticError
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val trendIcon = when {
        tile.trendDirection > 0 -> Icons.AutoMirrored.Filled.TrendingUp
        tile.trendDirection < 0 -> Icons.AutoMirrored.Filled.TrendingDown
        else -> Icons.Default.Remove
    }

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .clickable { tile.onClick() }
            .testTag("kpi_card_${tile.key.lowercase()}")
    ) {
        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(tile.accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(tile.icon, contentDescription = tile.title, tint = tile.accentColor, modifier = Modifier.size(16.dp))
                }
            }
            Text(
                text = tile.value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(trendIcon, contentDescription = null, tint = trendColor, modifier = Modifier.size(14.dp))
                Text(
                    text = tile.deltaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = trendColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UpcomingAgendaSection(
    events: List<com.example.data.local.entity.EventEntity>,
    tasks: List<com.example.data.local.entity.TaskEntity>,
    onOpenCalendar: () -> Unit,
    onOpenTasks: () -> Unit
) {
    ElevatedCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Rendez-vous & Tâches prioritaires", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (events.isEmpty() && tasks.isEmpty()) {
                Text(
                    "Aucun rendez-vous ni tâche urgente en attente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                events.forEach { ev ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenCalendar() }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Event, contentDescription = null, tint = Emerald600, modifier = Modifier.size(18.dp))
                            Column {
                                Text(ev.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(TangaryDateUtil.fromEpochDay(ev.dateEpochDay).toFrenchShort(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                tasks.forEach { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenTasks() }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.TaskAlt, contentDescription = null, tint = Gold600, modifier = Modifier.size(18.dp))
                            Column {
                                Text(t.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${t.priority} • Limite ${TangaryDateUtil.fromEpochDay(t.dueEpochDay).toFrenchShort()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentActivitySection(
    logs: List<com.example.data.local.entity.AuditLogEntity>,
    onOpenSettings: () -> Unit
) {
    ElevatedCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Activités récentes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = onOpenSettings) { Text("Journal") }
            }
            if (logs.isEmpty()) {
                Text(
                    "Aucune activité récente enregistrée.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                logs.forEach { log ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${log.actionType} • ${log.entityName}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(log.summary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            TangaryDateUtil.formatTimestamp(log.timestampMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomDateRangeDialog(
    initialStart: TangaryDate,
    initialEnd: TangaryDate,
    onApply: (TangaryDate, TangaryDate) -> Unit,
    onDismiss: () -> Unit
) {
    var start by remember { mutableStateOf(initialStart) }
    var end by remember { mutableStateOf(initialEnd) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Période personnalisée") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DateStepperField(label = "Date de début", date = start, onDateChange = { start = it })
                DateStepperField(label = "Date de fin", date = end, onDateChange = { end = it })
            }
        },
        confirmButton = {
            Button(onClick = { onApply(start, end) }) { Text("Appliquer") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
private fun DashboardCustomizeDialog(
    config: DashboardConfig,
    onToggleKpi: (String) -> Unit,
    onToggleSection: (String) -> Unit,
    onMoveSection: (String, Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Personnaliser le Dashboard") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Ordre et visibilité des sections", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                config.sectionOrder.forEachIndexed { idx, key ->
                    val visible = key !in config.hiddenSectionKeys
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = visible, onCheckedChange = { onToggleSection(key) })
                        Text(
                            text = DashboardSections.labelFor(key),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onMoveSection(key, -1) },
                            enabled = idx > 0,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Monter", modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { onMoveSection(key, 1) },
                            enabled = idx < config.sectionOrder.lastIndex,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Descendre", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                HorizontalDivider()
                Text("Cartes KPI affichées", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                DashboardKpis.ALL_KEYS.forEach { kpiKey ->
                    val visible = kpiKey !in config.hiddenKpiKeys
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onToggleKpi(kpiKey) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = visible, onCheckedChange = { onToggleKpi(kpiKey) })
                        Text(DashboardKpis.labelFor(kpiKey), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Terminer") }
        },
        dismissButton = {
            TextButton(onClick = onReset) { Text("Réinitialiser") }
        }
    )
}
