package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.currency.AriaryFormatter
import com.example.core.date.TangaryDateUtil
import com.example.core.export.ReportPayload
import com.example.core.export.ReportTableSection
import com.example.data.local.entity.FinancialPlanEntity
import com.example.data.repository.PlanComparisonResult
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.TangaryUiState

@Composable
fun ReportsScreen(
    state: TangaryUiState,
    onSelectOrgFilter: (Long?) -> Unit,
    onSelectYear: (Int) -> Unit,
    computeComparisons: (List<FinancialPlanEntity>) -> List<PlanComparisonResult>,
    onExportReport: (String, ReportPayload, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var reportType by remember { mutableStateOf("MENSUEL") }
    val year = state.selectedYear
    val month = state.selectedCalendarDate.month
    val orgFilter = state.selectedOrgId
    val orgName = state.organizations.firstOrNull { it.id == orgFilter }?.name ?: "Toutes Organisations (Consolidé)"

    val filteredTx = remember(state.transactions, orgFilter, year, month, reportType) {
        val base = state.transactions.filter { orgFilter == null || it.organizationId == orgFilter }
        when (reportType) {
            "MENSUEL" -> {
                val s = TangaryDateUtil.monthStartEpochDay(year, month)
                val e = TangaryDateUtil.monthEndEpochDay(year, month)
                base.filter { it.dateEpochDay in s..e }
            }
            "TRIMESTRIEL" -> {
                val q = TangaryDateUtil.quarterOfMonth(month)
                val startM = (q - 1) * 3 + 1
                val s = TangaryDateUtil.monthStartEpochDay(year, startM)
                val e = TangaryDateUtil.monthEndEpochDay(year, startM + 2)
                base.filter { it.dateEpochDay in s..e }
            }
            else -> {
                val s = TangaryDateUtil.yearStartEpochDay(year)
                val e = TangaryDateUtil.yearEndEpochDay(year)
                base.filter { it.dateEpochDay in s..e }
            }
        }
    }

    val totalRec = filteredTx.filter { it.type == "RECETTE" }.sumOf { it.amountAr }
    val totalDep = filteredTx.filter { it.type == "DEPENSE" }.sumOf { it.amountAr }
    val netBalance = totalRec - totalDep

    val filteredAccounts = state.accounts.filter { orgFilter == null || it.organizationId == orgFilter }
    val filteredProjects = state.projects.filter { orgFilter == null || it.organizationId == orgFilter }
    val filteredPlans = state.financialPlans.filter { it.year == year && (orgFilter == null || it.organizationId == orgFilter) }
    val planComparisons = remember(filteredPlans, state.transactions) { computeComparisons(filteredPlans) }
    val filteredActions = state.actionPlans.filter { orgFilter == null || it.organizationId == orgFilter }

    // Série trimestrielle pour graphique
    val quarterlyBars = remember(state.transactions, orgFilter, year) {
        (1..4).map { q ->
            val m1 = (q - 1) * 3 + 1
            val s = TangaryDateUtil.monthStartEpochDay(year, m1)
            val e = TangaryDateUtil.monthEndEpochDay(year, m1 + 2)
            val qTx = state.transactions.filter { (orgFilter == null || it.organizationId == orgFilter) && it.dateEpochDay in s..e }
            BarSeriesItem(
                label = "T$q $year",
                primaryValue = qTx.filter { it.type == "RECETTE" }.sumOf { it.amountAr },
                secondaryValue = qTx.filter { it.type == "DEPENSE" }.sumOf { it.amountAr }
            )
        }
    }

    fun buildReportPayload(): ReportPayload {
        val txRows = filteredTx.map { tx ->
            val oName = state.organizations.firstOrNull { it.id == tx.organizationId }?.name ?: ""
            val aName = state.accounts.firstOrNull { it.id == tx.accountId }?.name ?: ""
            listOf(
                TangaryDateUtil.fromEpochDay(tx.dateEpochDay).toFrenchShort(),
                oName,
                aName,
                tx.type,
                tx.motif,
                AriaryFormatter.format(tx.amountAr)
            )
        }
        val accRows = filteredAccounts.map { acc ->
            val oName = state.organizations.firstOrNull { it.id == acc.organizationId }?.name ?: ""
            listOf(oName, acc.name, acc.accountType, AriaryFormatter.format(acc.currentBalanceAr))
        }
        val planRows = planComparisons.map { c ->
            listOf(
                c.plan.name,
                c.plan.nature,
                AriaryFormatter.format(c.plan.plannedAmountAr),
                AriaryFormatter.format(c.realizedAmountAr),
                AriaryFormatter.formatSigned(c.varianceAr),
                "${c.realizationPercent}%"
            )
        }
        val projRows = filteredProjects.map { p ->
            listOf(p.name, p.status, "${p.progressionPercent}%", AriaryFormatter.format(p.plannedBudgetAr))
        }
        val actionRows = filteredActions.map { a ->
            listOf(a.title, a.status, a.responsibleName.ifBlank { "Propriétaire" }, AriaryFormatter.format(a.budgetAr))
        }

        return ReportPayload(
            reportTitle = "Rapport $reportType — TANGARY GESTION.PRO",
            subtitle = "Année $year • Mois ${TangaryDateUtil.monthNameFrench(month)}",
            organizationScope = orgName,
            summaryMetrics = listOf(
                "Total Recettes" to AriaryFormatter.format(totalRec),
                "Total Dépenses" to AriaryFormatter.format(totalDep),
                "Résultat Net Période" to AriaryFormatter.formatSigned(netBalance),
                "Solde Cumulé Comptes" to AriaryFormatter.format(filteredAccounts.sumOf { it.currentBalanceAr })
            ),
            sections = listOf(
                ReportTableSection("Recettes & Dépenses", listOf("Date", "Org.", "Compte", "Type", "Motif", "Montant"), txRows),
                ReportTableSection("État des Comptes & Caisses", listOf("Organisation", "Compte", "Type", "Solde"), accRows),
                ReportTableSection("Prévisions vs Réalisations", listOf("Prévision", "Nature", "Prévu", "Réalisé", "Écart", "Taux"), planRows),
                ReportTableSection("Rapport des Projets", listOf("Projet", "Statut", "Avancement", "Budget"), projRows),
                ReportTableSection("Évaluation des Objectifs & Plans", listOf("Plan d'action", "Statut", "Responsable", "Budget"), actionRows)
            )
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Rapports & Statistiques", style = MaterialTheme.typography.headlineSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onSelectYear(year - 1) }) { Text("‹") }
                    Text("$year", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { onSelectYear(year + 1) }) { Text("›") }
                }
            }
            OrganizationChipRow(
                organizations = state.organizations,
                selectedOrgId = orgFilter,
                includeGlobalOption = true,
                onSelectOrg = onSelectOrgFilter
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "MENSUEL" to "Mensuel",
                    "TRIMESTRIEL" to "Trimestriel",
                    "ANNUEL" to "Bilan Annuel",
                    "ORGANISATIONS" to "Par Organisation",
                    "PROJETS" to "Par Projet",
                    "OBJECTIFS" to "Objectifs"
                ).forEach { (k, l) ->
                    FilterChip(selected = reportType == k, onClick = { reportType = k }, label = { Text(l) })
                }
            }
        }

        // Boutons Exportation PDF / XLSX / CSV
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp), colors = CardDefaults.elevatedCardColors(containerColor = MidnightBlue800)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Exporter le rapport ($reportType)", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onExportReport("PDF", buildReportPayload(), "tangary_rapport_${reportType.lowercase()}_$year") },
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PDF")
                        }
                        Button(
                            onClick = { onExportReport("XLSX", buildReportPayload(), "tangary_rapport_${reportType.lowercase()}_$year") },
                            colors = ButtonDefaults.buttonColors(containerColor = Gold600),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("XLSX")
                        }
                        Button(
                            onClick = { onExportReport("CSV", buildReportPayload(), "tangary_rapport_${reportType.lowercase()}_$year") },
                            colors = ButtonDefaults.buttonColors(containerColor = MidnightBlue600),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("CSV")
                        }
                    }
                }
            }
        }

        // Graphique Recettes vs Dépenses par trimestre
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Évolution Trimestrielle $year ($orgName)", style = MaterialTheme.typography.titleMedium)
                    TangaryDualBarChart(
                        items = quarterlyBars,
                        primaryLabel = "Recettes",
                        secondaryLabel = "Dépenses"
                    )
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Recettes période", style = MaterialTheme.typography.bodySmall)
                        Text(AriaryFormatter.format(totalRec), style = MaterialTheme.typography.labelLarge, color = Emerald600)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Dépenses période", style = MaterialTheme.typography.bodySmall)
                        Text(AriaryFormatter.format(totalDep), style = MaterialTheme.typography.labelLarge, color = SemanticError)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Solde net", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(AriaryFormatter.formatSigned(netBalance), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Synthèse Prévisions / Réalisations
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Comparaison Prévisions / Réalisations ($year)", style = MaterialTheme.typography.titleMedium)
                    if (planComparisons.isEmpty()) {
                        Text("Aucune prévision définie pour cette sélection.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        planComparisons.forEach { c ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${c.plan.name} (${c.realizationPercent}%)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text("${AriaryFormatter.format(c.realizedAmountAr)} / ${AriaryFormatter.format(c.plan.plannedAmountAr)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Synthèse Projets & Objectifs
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Projets & Évaluation des Objectifs", style = MaterialTheme.typography.titleMedium)
                    Text("Projets actifs : ${filteredProjects.size} • Plans d'action : ${filteredActions.size} • Tâches terminées : ${state.tasks.count { it.status == "TERMINE" }}/${state.tasks.size}", style = MaterialTheme.typography.bodySmall)
                    filteredProjects.forEach { p ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(p.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text("${p.progressionPercent}% • ${p.status}", style = MaterialTheme.typography.labelSmall, color = Emerald700)
                        }
                    }
                }
            }
        }
    }
}
