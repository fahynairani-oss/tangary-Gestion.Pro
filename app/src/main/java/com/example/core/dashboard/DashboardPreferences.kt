package com.example.core.dashboard

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dashboardDataStore: DataStore<Preferences> by preferencesDataStore(name = "tangary_dashboard_prefs")

object DashboardSections {
    const val KPIS = "KPIS"
    const val TREND_CHART = "TREND_CHART"
    const val DONUT_CHART = "DONUT_CHART"
    const val BAR_CHART = "BAR_CHART"
    const val ANNUAL_BUDGET = "ANNUAL_BUDGET"
    const val PROJECTS = "PROJECTS"
    const val PRODUCTIVITY = "PRODUCTIVITY"
    const val UPCOMING = "UPCOMING"
    const val RECENT_ACTIVITY = "RECENT_ACTIVITY"

    val DEFAULT_ORDER = listOf(
        KPIS,
        TREND_CHART,
        DONUT_CHART,
        BAR_CHART,
        ANNUAL_BUDGET,
        PROJECTS,
        PRODUCTIVITY,
        UPCOMING,
        RECENT_ACTIVITY
    )

    fun labelFor(key: String): String = when (key) {
        KPIS -> "Cartes KPI Finances & Organisation"
        TREND_CHART -> "Courbe d'évolution financière (12 mois)"
        DONUT_CHART -> "Répartition des dépenses (Donut)"
        BAR_CHART -> "Comparaison mensuelle (Barres)"
        ANNUAL_BUDGET -> "Exécution du Budget Annuel"
        PROJECTS -> "Progression des Projets en cours"
        PRODUCTIVITY -> "Productivité & Statut des Tâches"
        UPCOMING -> "Rendez-vous & Tâches prioritaires"
        RECENT_ACTIVITY -> "Activités récentes"
        else -> key
    }
}

object DashboardKpis {
    const val TOTAL_BALANCE = "KPI_BALANCE"
    const val REVENUE = "KPI_REVENUE"
    const val EXPENSE = "KPI_EXPENSE"
    const val NET_RESULT = "KPI_NET"
    const val DEBTS = "KPI_DEBTS"
    const val RECEIVABLES = "KPI_RECEIVABLES"
    const val UPCOMING_EVENTS = "KPI_EVENTS"
    const val PENDING_TASKS = "KPI_PENDING_TASKS"
    const val COMPLETED_TASKS = "KPI_COMPLETED_TASKS"
    const val ACTIVE_PROJECTS = "KPI_PROJECTS"
    const val PLANNED_ACTIVITIES = "KPI_ACTIVITIES"

    val ALL_KEYS = listOf(
        TOTAL_BALANCE, REVENUE, EXPENSE, NET_RESULT, DEBTS, RECEIVABLES,
        UPCOMING_EVENTS, PENDING_TASKS, COMPLETED_TASKS, ACTIVE_PROJECTS, PLANNED_ACTIVITIES
    )

    fun labelFor(key: String): String = when (key) {
        TOTAL_BALANCE -> "Solde total"
        REVENUE -> "Revenus de la période"
        EXPENSE -> "Dépenses de la période"
        NET_RESULT -> "Résultat net"
        DEBTS -> "Dettes restantes"
        RECEIVABLES -> "Créances à recevoir"
        UPCOMING_EVENTS -> "Rendez-vous à venir"
        PENDING_TASKS -> "Tâches en attente"
        COMPLETED_TASKS -> "Tâches terminées"
        ACTIVE_PROJECTS -> "Projets en cours"
        PLANNED_ACTIVITIES -> "Activités planifiées"
        else -> key
    }
}

enum class DashboardPeriod(val key: String, val label: String) {
    TODAY("TODAY", "Aujourd'hui"),
    WEEK("WEEK", "Cette semaine"),
    MONTH("MONTH", "Ce mois"),
    QUARTER("QUARTER", "Ce trimestre"),
    YEAR("YEAR", "Cette année"),
    CUSTOM("CUSTOM", "Personnalisée");

    companion object {
        fun fromKey(key: String?): DashboardPeriod = entries.firstOrNull { it.key == key } ?: MONTH
    }
}

data class DashboardConfig(
    val hiddenKpiKeys: Set<String> = emptySet(),
    val hiddenSectionKeys: Set<String> = emptySet(),
    val sectionOrder: List<String> = DashboardSections.DEFAULT_ORDER,
    val selectedPeriod: DashboardPeriod = DashboardPeriod.MONTH,
    val customStartEpochDay: Long? = null,
    val customEndEpochDay: Long? = null,
    val consolidateAllOrgs: Boolean = false
)

class DashboardPreferences(private val context: Context) {
    private object Keys {
        val HIDDEN_KPIS = stringPreferencesKey("hidden_kpis")
        val HIDDEN_SECTIONS = stringPreferencesKey("hidden_sections")
        val SECTION_ORDER = stringPreferencesKey("section_order")
        val SELECTED_PERIOD = stringPreferencesKey("selected_period")
        val CUSTOM_START_DAY = longPreferencesKey("custom_start_day")
        val CUSTOM_END_DAY = longPreferencesKey("custom_end_day")
        val CONSOLIDATE_ORGS = booleanPreferencesKey("consolidate_all_orgs")
    }

    val configFlow: Flow<DashboardConfig> = context.dashboardDataStore.data.map { prefs ->
        val rawOrder = prefs[Keys.SECTION_ORDER]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it in DashboardSections.DEFAULT_ORDER }
            .orEmpty()
        val fullOrder = (rawOrder + DashboardSections.DEFAULT_ORDER.filterNot { it in rawOrder })
            .ifEmpty { DashboardSections.DEFAULT_ORDER }

        DashboardConfig(
            hiddenKpiKeys = prefs[Keys.HIDDEN_KPIS]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            hiddenSectionKeys = prefs[Keys.HIDDEN_SECTIONS]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            sectionOrder = fullOrder,
            selectedPeriod = DashboardPeriod.fromKey(prefs[Keys.SELECTED_PERIOD]),
            customStartEpochDay = prefs[Keys.CUSTOM_START_DAY],
            customEndEpochDay = prefs[Keys.CUSTOM_END_DAY],
            consolidateAllOrgs = prefs[Keys.CONSOLIDATE_ORGS] ?: false
        )
    }

    suspend fun toggleKpiVisibility(key: String) {
        context.dashboardDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_KPIS]?.split(",")?.filter { it.isNotBlank() }?.toMutableSet() ?: mutableSetOf()
            if (!current.add(key)) current.remove(key)
            prefs[Keys.HIDDEN_KPIS] = current.joinToString(",")
        }
    }

    suspend fun toggleSectionVisibility(key: String) {
        context.dashboardDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_SECTIONS]?.split(",")?.filter { it.isNotBlank() }?.toMutableSet() ?: mutableSetOf()
            if (!current.add(key)) current.remove(key)
            prefs[Keys.HIDDEN_SECTIONS] = current.joinToString(",")
        }
    }

    suspend fun moveSection(key: String, direction: Int) {
        context.dashboardDataStore.edit { prefs ->
            val rawOrder = prefs[Keys.SECTION_ORDER]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it in DashboardSections.DEFAULT_ORDER }
                .orEmpty()
            val list = (rawOrder + DashboardSections.DEFAULT_ORDER.filterNot { it in rawOrder }).toMutableList()
            val idx = list.indexOf(key)
            val targetIdx = idx + direction
            if (idx >= 0 && targetIdx in 0 until list.size) {
                val item = list.removeAt(idx)
                list.add(targetIdx, item)
                prefs[Keys.SECTION_ORDER] = list.joinToString(",")
            }
        }
    }

    suspend fun setSelectedPeriod(period: DashboardPeriod, customStart: Long? = null, customEnd: Long? = null) {
        context.dashboardDataStore.edit { prefs ->
            prefs[Keys.SELECTED_PERIOD] = period.key
            if (customStart != null && customEnd != null) {
                prefs[Keys.CUSTOM_START_DAY] = minOf(customStart, customEnd)
                prefs[Keys.CUSTOM_END_DAY] = maxOf(customStart, customEnd)
            }
        }
    }

    suspend fun setConsolidateAllOrgs(consolidate: Boolean) {
        context.dashboardDataStore.edit { prefs ->
            prefs[Keys.CONSOLIDATE_ORGS] = consolidate
        }
    }

    suspend fun resetCustomization() {
        context.dashboardDataStore.edit { prefs ->
            prefs.remove(Keys.HIDDEN_KPIS)
            prefs.remove(Keys.HIDDEN_SECTIONS)
            prefs.remove(Keys.SECTION_ORDER)
        }
    }
}
