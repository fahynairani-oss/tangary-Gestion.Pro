package com.example.core.dashboard

import com.example.core.date.TangaryDate
import com.example.core.date.TangaryDateUtil
import com.example.data.local.entity.*

data class PeriodBounds(
    val startEpochDay: Long,
    val endEpochDay: Long,
    val prevStartEpochDay: Long,
    val prevEndEpochDay: Long,
    val displayLabel: String
)

data class MonthlyCashflowPoint(
    val month: Int, // 1..12
    val shortLabel: String,
    val revenueAr: Long,
    val expenseAr: Long
) {
    val netAr: Long get() = revenueAr - expenseAr
}

data class ExpenseCategorySlice(
    val category: String,
    val amountAr: Long,
    val percentage: Float,
    val colorHex: Long
)

data class AnnualBudgetSummary(
    val year: Int,
    val plannedRevenueAr: Long,
    val plannedExpenseAr: Long,
    val actualRevenueAr: Long,
    val actualExpenseAr: Long,
    val remainingExpenseBudgetAr: Long,
    val executionPercent: Float,
    val hasPlannedBudget: Boolean
)

data class TaskProductivitySummary(
    val completed: Int,
    val inProgress: Int,
    val pending: Int,
    val overdue: Int
) {
    val total: Int get() = completed + inProgress + pending + overdue
}

data class DashboardMetrics(
    val periodBounds: PeriodBounds,
    val totalBalanceAr: Long,
    val accountsCount: Int,
    val periodRevenueAr: Long,
    val prevPeriodRevenueAr: Long,
    val periodExpenseAr: Long,
    val prevPeriodExpenseAr: Long,
    val netResultAr: Long,
    val prevNetResultAr: Long,
    val remainingDebtsAr: Long,
    val activeDebtsCount: Int,
    val remainingReceivablesAr: Long,
    val activeReceivablesCount: Int,
    val upcomingEventsCount: Int,
    val pendingTasksCount: Int,
    val completedTasksCount: Int,
    val activeProjectsCount: Int,
    val plannedActivitiesCount: Int,
    val monthlySeries: List<MonthlyCashflowPoint>,
    val expenseSlices: List<ExpenseCategorySlice>,
    val annualBudgetSummary: AnnualBudgetSummary,
    val taskProductivity: TaskProductivitySummary
)

object DashboardAnalytics {
    private val categoryPalette = listOf(
        0xFF1B3B5A, // Bleu marine
        0xFF0F8B6D, // Émeraude
        0xFFD4AF37, // Or
        0xFF2563EB, // Bleu info
        0xFFD97706, // Ambre
        0xFF0A6650, // Émeraude foncé
        0xFFDC2626  // Rouge alerte
    )

    fun resolvePeriodBounds(
        period: DashboardPeriod,
        anchorDate: TangaryDate,
        selectedYear: Int,
        customStartEpochDay: Long? = null,
        customEndEpochDay: Long? = null
    ): PeriodBounds {
        return when (period) {
            DashboardPeriod.TODAY -> {
                val d = anchorDate.toEpochDay()
                PeriodBounds(d, d, d - 1L, d - 1L, "Aujourd'hui (${anchorDate.toFrenchShort()})")
            }
            DashboardPeriod.WEEK -> {
                val week = TangaryDateUtil.weekDaysFor(anchorDate)
                val s = week.first().toEpochDay()
                val e = week.last().toEpochDay()
                PeriodBounds(s, e, s - 7L, e - 7L, "Semaine du ${week.first().toFrenchShort()}")
            }
            DashboardPeriod.MONTH -> {
                val s = TangaryDateUtil.monthStartEpochDay(selectedYear, anchorDate.month)
                val e = TangaryDateUtil.monthEndEpochDay(selectedYear, anchorDate.month)
                val prevMonth = TangaryDate(selectedYear, anchorDate.month, 1).plusMonths(-1)
                val ps = TangaryDateUtil.monthStartEpochDay(prevMonth.year, prevMonth.month)
                val pe = TangaryDateUtil.monthEndEpochDay(prevMonth.year, prevMonth.month)
                PeriodBounds(s, e, ps, pe, "${TangaryDateUtil.monthNameFrench(anchorDate.month)} $selectedYear")
            }
            DashboardPeriod.QUARTER -> {
                val q = TangaryDateUtil.quarterOfMonth(anchorDate.month)
                val mStart = (q - 1) * 3 + 1
                val s = TangaryDateUtil.monthStartEpochDay(selectedYear, mStart)
                val e = TangaryDateUtil.monthEndEpochDay(selectedYear, mStart + 2)
                val prevStartAnchor = TangaryDate(selectedYear, mStart, 1).plusMonths(-3)
                val ps = TangaryDateUtil.monthStartEpochDay(prevStartAnchor.year, prevStartAnchor.month)
                val pe = TangaryDateUtil.monthEndEpochDay(prevStartAnchor.plusMonths(2).year, prevStartAnchor.plusMonths(2).month)
                PeriodBounds(s, e, ps, pe, "T$q $selectedYear")
            }
            DashboardPeriod.YEAR -> {
                val s = TangaryDateUtil.yearStartEpochDay(selectedYear)
                val e = TangaryDateUtil.yearEndEpochDay(selectedYear)
                val ps = TangaryDateUtil.yearStartEpochDay(selectedYear - 1)
                val pe = TangaryDateUtil.yearEndEpochDay(selectedYear - 1)
                PeriodBounds(s, e, ps, pe, "Année $selectedYear")
            }
            DashboardPeriod.CUSTOM -> {
                val defaultStart = TangaryDateUtil.monthStartEpochDay(selectedYear, anchorDate.month)
                val defaultEnd = TangaryDateUtil.monthEndEpochDay(selectedYear, anchorDate.month)
                val rawS = customStartEpochDay ?: defaultStart
                val rawE = customEndEpochDay ?: defaultEnd
                val s = minOf(rawS, rawE)
                val e = maxOf(rawS, rawE)
                val span = (e - s + 1L).coerceAtLeast(1L)
                val sDate = TangaryDateUtil.fromEpochDay(s)
                val eDate = TangaryDateUtil.fromEpochDay(e)
                PeriodBounds(s, e, s - span, s - 1L, "${sDate.toFrenchShort()} – ${eDate.toFrenchShort()}")
            }
        }
    }

    fun computeMetrics(
        orgScopeId: Long?, // null uniquement si consolidation explicite demandée
        selectedYear: Int,
        anchorDate: TangaryDate,
        today: TangaryDate,
        period: DashboardPeriod,
        customStartEpochDay: Long?,
        customEndEpochDay: Long?,
        accounts: List<FinancialAccountEntity>,
        transactions: List<TransactionEntity>,
        debts: List<DebtEntity>,
        receivables: List<ReceivableEntity>,
        annualBudgets: List<AnnualBudgetEntity>,
        events: List<EventEntity>,
        tasks: List<TaskEntity>,
        projects: List<ProjectEntity>,
        projectActivities: List<ProjectActivityEntity>,
        meetings: List<MeetingEntity>
    ): DashboardMetrics {
        val bounds = resolvePeriodBounds(period, anchorDate, selectedYear, customStartEpochDay, customEndEpochDay)
        val scopedAccounts = accounts.filter { !it.isArchived && (orgScopeId == null || it.organizationId == orgScopeId) }
        val totalBalance = scopedAccounts.sumOf { it.currentBalanceAr }

        val scopedTx = transactions.filter { !it.isArchived && (orgScopeId == null || it.organizationId == orgScopeId) }
        val periodTx = scopedTx.filter { it.dateEpochDay in bounds.startEpochDay..bounds.endEpochDay }
        val prevTx = scopedTx.filter { it.dateEpochDay in bounds.prevStartEpochDay..bounds.prevEndEpochDay }

        val periodRev = periodTx.filter { it.type == "RECETTE" }.sumOf { it.amountAr }
        val periodExp = periodTx.filter { it.type == "DEPENSE" }.sumOf { it.amountAr }
        val prevRev = prevTx.filter { it.type == "RECETTE" }.sumOf { it.amountAr }
        val prevExp = prevTx.filter { it.type == "DEPENSE" }.sumOf { it.amountAr }

        val scopedDebts = debts.filter { (orgScopeId == null || it.organizationId == orgScopeId) && it.remainingAr > 0L }
        val scopedRecs = receivables.filter { (orgScopeId == null || it.organizationId == orgScopeId) && it.remainingAr > 0L }

        val todayEpoch = today.toEpochDay()
        val scopedEvents = events.filter { (orgScopeId == null || it.organizationId == orgScopeId) && it.dateEpochDay >= todayEpoch }
        val scopedMeetings = meetings.filter { (orgScopeId == null || it.organizationId == orgScopeId) && it.dateEpochDay >= todayEpoch }

        val scopedTasks = tasks.filter { orgScopeId == null || it.organizationId == orgScopeId }
        val completedTasks = scopedTasks.count { it.status == "TERMINE" }
        val inProgressTasks = scopedTasks.count { it.status == "EN_COURS" }
        val overdueTasks = scopedTasks.count {
            it.status == "EN_RETARD" || (it.status in setOf("A_FAIRE", "EN_COURS") && it.dueEpochDay < todayEpoch)
        }
        val pendingTasks = scopedTasks.count {
            it.status == "A_FAIRE" && it.dueEpochDay >= todayEpoch
        }

        val scopedProjects = projects.filter { !it.isArchived && (orgScopeId == null || it.organizationId == orgScopeId) }
        val activeProjects = scopedProjects.count { it.status != "TERMINE" && it.status != "ANNULE" }
        val scopedProjectIds = scopedProjects.map { it.id }.toSet()
        val openActivities = projectActivities.count { it.projectId in scopedProjectIds && !it.isCompleted } + scopedMeetings.size

        // Série 12 mois sur selectedYear
        val monthlySeries = (1..12).map { m ->
            val ms = TangaryDateUtil.monthStartEpochDay(selectedYear, m)
            val me = TangaryDateUtil.monthEndEpochDay(selectedYear, m)
            val mTx = scopedTx.filter { it.dateEpochDay in ms..me }
            MonthlyCashflowPoint(
                month = m,
                shortLabel = TangaryDateUtil.monthNameShortFrench(m),
                revenueAr = mTx.filter { it.type == "RECETTE" }.sumOf { it.amountAr },
                expenseAr = mTx.filter { it.type == "DEPENSE" }.sumOf { it.amountAr }
            )
        }

        // Donut dépenses par catégorie sur la période sélectionnée
        val expenseTx = periodTx.filter { it.type == "DEPENSE" }
        val totalPeriodExp = expenseTx.sumOf { it.amountAr }
        val groupedExp = expenseTx
            .groupBy { it.category.ifBlank { "Autres dépenses" } }
            .mapValues { (_, list) -> list.sumOf { it.amountAr } }
            .entries
            .sortedByDescending { it.value }

        val slices = if (totalPeriodExp <= 0L) {
            emptyList()
        } else {
            val top = groupedExp.take(6)
            val restSum = groupedExp.drop(6).sumOf { it.value }
            val combined = if (restSum > 0L) {
                top.map { it.key to it.value } + ("Autres" to restSum)
            } else {
                top.map { it.key to it.value }
            }
            combined.mapIndexed { idx, (cat, amt) ->
                ExpenseCategorySlice(
                    category = cat,
                    amountAr = amt,
                    percentage = (amt.toFloat() / totalPeriodExp.toFloat()) * 100f,
                    colorHex = categoryPalette[idx % categoryPalette.size]
                )
            }
        }

        // Budget annuel sur selectedYear
        val yearBudgets = annualBudgets.filter { it.year == selectedYear && (orgScopeId == null || it.organizationId == orgScopeId) }
        val plannedRev = yearBudgets.sumOf { it.plannedRevenueAr }
        val plannedExp = yearBudgets.sumOf { it.plannedExpenseAr }
        val yearStart = TangaryDateUtil.yearStartEpochDay(selectedYear)
        val yearEnd = TangaryDateUtil.yearEndEpochDay(selectedYear)
        val yearTx = scopedTx.filter { it.dateEpochDay in yearStart..yearEnd }
        val actualYearRev = yearTx.filter { it.type == "RECETTE" }.sumOf { it.amountAr }
        val actualYearExp = yearTx.filter { it.type == "DEPENSE" }.sumOf { it.amountAr }
        val execPct = if (plannedExp > 0L) (actualYearExp.toFloat() / plannedExp.toFloat()) * 100f else 0f

        val budgetSummary = AnnualBudgetSummary(
            year = selectedYear,
            plannedRevenueAr = plannedRev,
            plannedExpenseAr = plannedExp,
            actualRevenueAr = actualYearRev,
            actualExpenseAr = actualYearExp,
            remainingExpenseBudgetAr = plannedExp - actualYearExp,
            executionPercent = execPct,
            hasPlannedBudget = yearBudgets.isNotEmpty() && (plannedExp > 0L || plannedRev > 0L)
        )

        return DashboardMetrics(
            periodBounds = bounds,
            totalBalanceAr = totalBalance,
            accountsCount = scopedAccounts.size,
            periodRevenueAr = periodRev,
            prevPeriodRevenueAr = prevRev,
            periodExpenseAr = periodExp,
            prevPeriodExpenseAr = prevExp,
            netResultAr = periodRev - periodExp,
            prevNetResultAr = prevRev - prevExp,
            remainingDebtsAr = scopedDebts.sumOf { it.remainingAr },
            activeDebtsCount = scopedDebts.size,
            remainingReceivablesAr = scopedRecs.sumOf { it.remainingAr },
            activeReceivablesCount = scopedRecs.size,
            upcomingEventsCount = scopedEvents.size,
            pendingTasksCount = pendingTasks + inProgressTasks + overdueTasks,
            completedTasksCount = completedTasks,
            activeProjectsCount = activeProjects,
            plannedActivitiesCount = openActivities,
            monthlySeries = monthlySeries,
            expenseSlices = slices,
            annualBudgetSummary = budgetSummary,
            taskProductivity = TaskProductivitySummary(
                completed = completedTasks,
                inProgress = inProgressTasks,
                pending = pendingTasks,
                overdue = overdueTasks
            )
        )
    }

    fun formatComparisonDelta(current: Long, previous: Long): Pair<String, Int> {
        if (previous == 0L && current == 0L) return "Stable (0 Ar)" to 0
        if (previous == 0L) {
            return (if (current > 0L) "Nouvelle activité" else "En baisse") to current.compareTo(0L)
        }
        val diff = current - previous
        val pct = ((diff.toDouble() / kotlin.math.abs(previous).toDouble()) * 100.0).toInt()
        val sign = if (pct > 0) "+" else ""
        return "$sign$pct% vs préc." to diff.compareTo(0L)
    }
}
