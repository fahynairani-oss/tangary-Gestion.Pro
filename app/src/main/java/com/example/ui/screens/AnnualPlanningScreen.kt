package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.currency.AriaryFormatter
import com.example.data.local.entity.ActionPlanEntity
import com.example.data.local.entity.AnnualBudgetEntity
import com.example.data.local.entity.FinancialPlanEntity
import com.example.data.repository.PlanComparisonResult
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.TangaryUiState

@Composable
fun AnnualPlanningScreen(
    state: TangaryUiState,
    onSelectFinanceOrg: (Long) -> Unit,
    onSelectYear: (Int) -> Unit,
    onUpsertAnnualBudget: (AnnualBudgetEntity) -> Unit,
    onSaveFinancialPlan: (FinancialPlanEntity) -> Unit,
    onDeleteFinancialPlan: (FinancialPlanEntity) -> Unit,
    onSaveActionPlan: (ActionPlanEntity) -> Unit,
    onDeleteActionPlan: (ActionPlanEntity) -> Unit,
    computeComparisons: (List<FinancialPlanEntity>) -> List<PlanComparisonResult>,
    modifier: Modifier = Modifier
) {
    val activeOrgId = state.activeFinanceOrgId ?: state.organizations.firstOrNull()?.id ?: 1L
    val activeOrg = state.organizations.firstOrNull { it.id == activeOrgId }
    val year = state.selectedYear

    var activeTab by remember { mutableIntStateOf(0) } // 0: Budget & Prévisions, 1: Plans d'action
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showPlanDialog by remember { mutableStateOf(false) }
    var showActionPlanDialog by remember { mutableStateOf(false) }
    var planToDelete by remember { mutableStateOf<FinancialPlanEntity?>(null) }
    var actionToDelete by remember { mutableStateOf<ActionPlanEntity?>(null) }

    val orgBudget = remember(state.annualBudgets, activeOrgId, year) {
        state.annualBudgets.firstOrNull { it.organizationId == activeOrgId && it.year == year }
    }
    val orgPlans = remember(state.financialPlans, activeOrgId, year) {
        state.financialPlans.filter { it.organizationId == activeOrgId && it.year == year }
    }
    val comparisons = remember(orgPlans, state.transactions) {
        computeComparisons(orgPlans)
    }
    val orgActionPlans = remember(state.actionPlans, activeOrgId) {
        state.actionPlans.filter { it.organizationId == activeOrgId }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (activeTab == 0) showPlanDialog = true else showActionPlanDialog = true
                },
                containerColor = Emerald600,
                contentColor = PureWhite
            ) {
                Icon(Icons.Default.Add, contentDescription = "Ajouter une prévision ou un plan d'action")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Planification & Plans d'Action", style = MaterialTheme.typography.headlineSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onSelectYear(year - 1) }) { Text("‹") }
                        Text("$year", style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { onSelectYear(year + 1) }) { Text("›") }
                    }
                }
                OrganizationChipRow(
                    organizations = state.organizations,
                    selectedOrgId = activeOrgId,
                    includeGlobalOption = false,
                    onSelectOrg = { id -> if (id != null) onSelectFinanceOrg(id) }
                )
            }

            item {
                TabRow(selectedTabIndex = activeTab) {
                    Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Budget & Prévisions $year") })
                    Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Plans d'Action (${orgActionPlans.size})") })
                }
            }

            if (activeTab == 0) {
                // Carte Budget Annuel de l'organisation
                item {
                    ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Budget Annuel $year • ${activeOrg?.name ?: ""}", style = MaterialTheme.typography.titleMedium)
                                TextButton(onClick = { showBudgetDialog = true }) {
                                    Text(if (orgBudget == null) "Définir" else "Modifier")
                                }
                            }
                            if (orgBudget == null) {
                                Text("Aucun budget global défini pour $year.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                Text("Recettes prévues : ${AriaryFormatter.format(orgBudget.plannedRevenueAr)}", style = MaterialTheme.typography.bodyMedium, color = Emerald700)
                                Text("Dépenses prévues : ${AriaryFormatter.format(orgBudget.plannedExpenseAr)}", style = MaterialTheme.typography.bodyMedium, color = SemanticError)
                                Text("Investissements : ${AriaryFormatter.format(orgBudget.plannedInvestmentAr)} • Économies : ${AriaryFormatter.format(orgBudget.plannedSavingsAr)}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // Comparaison Prévisions vs Réalisations
                if (comparisons.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Aucune prévision financière en $year",
                            message = "Ajoutez des prévisions (recettes, dépenses, investissements, économies) avec répartition mensuelle/trimestrielle.",
                            icon = Icons.Default.RequestQuote
                        )
                    }
                } else {
                    items(comparisons, key = { it.plan.id }) { comp ->
                        val p = comp.plan
                        ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${p.nature} • Motif : ${p.motif}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("${comp.realizationPercent}%", style = MaterialTheme.typography.titleSmall, color = Emerald600)
                                }
                                LinearProgressIndicator(
                                    progress = { (comp.realizationPercent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = Emerald600
                                )
                                Text(
                                    text = "Prévu : ${AriaryFormatter.format(p.plannedAmountAr)}  •  Réalisé : ${AriaryFormatter.format(comp.realizedAmountAr)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                                )
                                Text(
                                    text = "Écart : ${AriaryFormatter.formatSigned(comp.varianceAr)}  •  T1:${AriaryFormatter.format(p.q1PlannedAr)} T2:${AriaryFormatter.format(p.q2PlannedAr)} T3:${AriaryFormatter.format(p.q3PlannedAr)} T4:${AriaryFormatter.format(p.q4PlannedAr)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { planToDelete = p }) { Text("Supprimer", color = SemanticError) }
                                }
                            }
                        }
                    }
                }
            } else {
                if (orgActionPlans.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Aucun plan d'action",
                            message = "Transformez chaque objectif en actions concrètes avec indicateurs, moyens, budget et évaluation.",
                            icon = Icons.Default.Flag
                        )
                    }
                } else {
                    items(orgActionPlans, key = { it.id }) { ap ->
                        ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(ap.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    AssistChip(onClick = {}, label = { Text(ap.status) })
                                }
                                if (ap.generalObjective.isNotBlank()) {
                                    Text("Objectif : ${ap.generalObjective}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (ap.activities.isNotBlank()) {
                                    Text("Activités : ${ap.activities}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    "Budget : ${AriaryFormatter.format(ap.budgetAr)} • Resp. : ${ap.responsibleName.ifBlank { "Propriétaire" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald700
                                )
                                if (ap.evaluationNotes.isNotBlank()) {
                                    Text("Évaluation : ${ap.evaluationNotes}", style = MaterialTheme.typography.bodySmall)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { actionToDelete = ap }) { Text("Supprimer", color = SemanticError) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBudgetDialog) {
        AnnualBudgetDialog(
            orgId = activeOrgId,
            year = year,
            existing = orgBudget,
            onSave = {
                onUpsertAnnualBudget(it)
                showBudgetDialog = false
            },
            onDismiss = { showBudgetDialog = false }
        )
    }

    if (showPlanDialog) {
        FinancialPlanDialog(
            orgId = activeOrgId,
            year = year,
            onSave = {
                onSaveFinancialPlan(it)
                showPlanDialog = false
            },
            onDismiss = { showPlanDialog = false }
        )
    }

    if (showActionPlanDialog) {
        ActionPlanDialog(
            state = state,
            orgId = activeOrgId,
            onSave = {
                onSaveActionPlan(it)
                showActionPlanDialog = false
            },
            onDismiss = { showActionPlanDialog = false }
        )
    }

    if (planToDelete != null) {
        ConfirmDeleteDialog(
            message = "Supprimer la prévision « ${planToDelete?.name} » ?",
            onConfirm = {
                planToDelete?.let(onDeleteFinancialPlan)
                planToDelete = null
            },
            onDismiss = { planToDelete = null }
        )
    }

    if (actionToDelete != null) {
        ConfirmDeleteDialog(
            message = "Supprimer le plan d'action « ${actionToDelete?.title} » ?",
            onConfirm = {
                actionToDelete?.let(onDeleteActionPlan)
                actionToDelete = null
            },
            onDismiss = { actionToDelete = null }
        )
    }
}

@Composable
private fun AnnualBudgetDialog(
    orgId: Long,
    year: Int,
    existing: AnnualBudgetEntity?,
    onSave: (AnnualBudgetEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "Budget Annuel $year") }
    var rev by remember { mutableStateOf((existing?.plannedRevenueAr ?: 0L).toString()) }
    var exp by remember { mutableStateOf((existing?.plannedExpenseAr ?: 0L).toString()) }
    var inv by remember { mutableStateOf((existing?.plannedInvestmentAr ?: 0L).toString()) }
    var sav by remember { mutableStateOf((existing?.plannedSavingsAr ?: 0L).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Budget Annuel $year") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Intitulé") })
                AriaryAmountField(valueText = rev, onValueChange = { rev = it }, label = "Recettes prévues (Ar)")
                AriaryAmountField(valueText = exp, onValueChange = { exp = it }, label = "Dépenses prévues (Ar)")
                AriaryAmountField(valueText = inv, onValueChange = { inv = it }, label = "Investissements (Ar)")
                AriaryAmountField(valueText = sav, onValueChange = { sav = it }, label = "Économies visées (Ar)")
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    AnnualBudgetEntity(
                        id = existing?.id ?: 0L,
                        organizationId = orgId,
                        year = year,
                        title = title.trim().ifEmpty { "Budget $year" },
                        plannedRevenueAr = AriaryFormatter.parseToLong(rev) ?: 0L,
                        plannedExpenseAr = AriaryFormatter.parseToLong(exp) ?: 0L,
                        plannedInvestmentAr = AriaryFormatter.parseToLong(inv) ?: 0L,
                        plannedSavingsAr = AriaryFormatter.parseToLong(sav) ?: 0L
                    )
                )
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun FinancialPlanDialog(
    orgId: Long,
    year: Int,
    onSave: (FinancialPlanEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var nature by remember { mutableStateOf("DEPENSE") }
    var motif by remember { mutableStateOf("") }
    var objective by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var actions by remember { mutableStateOf("") }
    var responsible by remember { mutableStateOf("") }
    var expectedResult by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvelle prévision $year") },
        text = {
            Column(modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom de la prévision *") })
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("RECETTE", "DEPENSE", "INVESTISSEMENT", "ECONOMIE", "FINANCEMENT").forEach { n ->
                        FilterChip(selected = nature == n, onClick = { nature = n }, label = { Text(n) })
                    }
                }
                AriaryAmountField(valueText = amountText, onValueChange = { amountText = it }, label = "Montant annuel prévu (réparti sur 12 mois)")
                OutlinedTextField(value = motif, onValueChange = { motif = it }, label = { Text("Motif & Justification *") })
                OutlinedTextField(value = objective, onValueChange = { objective = it }, label = { Text("Objectif") })
                OutlinedTextField(value = actions, onValueChange = { actions = it }, label = { Text("Actions à entreprendre") })
                OutlinedTextField(value = responsible, onValueChange = { responsible = it }, label = { Text("Responsable") })
                OutlinedTextField(value = expectedResult, onValueChange = { expectedResult = it }, label = { Text("Résultat attendu") })
            }
        },
        confirmButton = {
            Button(onClick = {
                val total = AriaryFormatter.parseToLong(amountText) ?: 0L
                if (name.isNotBlank() && total > 0L) {
                    val baseMonthly = total / 12L
                    val remainder = total % 12L
                    onSave(
                        FinancialPlanEntity(
                            organizationId = orgId,
                            year = year,
                            name = name.trim(),
                            nature = nature,
                            motif = motif.trim().ifEmpty { name.trim() },
                            objective = objective.trim(),
                            plannedAmountAr = total,
                            m01 = baseMonthly + remainder,
                            m02 = baseMonthly, m03 = baseMonthly, m04 = baseMonthly,
                            m05 = baseMonthly, m06 = baseMonthly, m07 = baseMonthly,
                            m08 = baseMonthly, m09 = baseMonthly, m10 = baseMonthly,
                            m11 = baseMonthly, m12 = baseMonthly,
                            actionsToTake = actions.trim(),
                            responsibleName = responsible.trim(),
                            expectedResult = expectedResult.trim()
                        )
                    )
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun ActionPlanDialog(
    state: TangaryUiState,
    orgId: Long,
    onSave: (ActionPlanEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var contextText by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf("") }
    var objective by remember { mutableStateOf("") }
    var activities by remember { mutableStateOf("") }
    var resources by remember { mutableStateOf("") }
    var budgetText by remember { mutableStateOf("0") }
    var responsible by remember { mutableStateOf("") }
    var indicators by remember { mutableStateOf("") }
    var expected by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(state.selectedCalendarDate.plusMonths(1)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouveau Plan d'Action") },
        text = {
            Column(modifier = Modifier.heightIn(max = 450.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Titre du plan *") })
                OutlinedTextField(value = contextText, onValueChange = { contextText = it }, label = { Text("Contexte & Problématique") })
                OutlinedTextField(value = problem, onValueChange = { problem = it }, label = { Text("Motif & Justification") })
                OutlinedTextField(value = objective, onValueChange = { objective = it }, label = { Text("Objectif général & spécifiques") })
                OutlinedTextField(value = activities, onValueChange = { activities = it }, label = { Text("Activités prévues") })
                OutlinedTextField(value = resources, onValueChange = { resources = it }, label = { Text("Moyens nécessaires") })
                AriaryAmountField(valueText = budgetText, onValueChange = { budgetText = it }, label = "Budget estimé (Ar)")
                OutlinedTextField(value = responsible, onValueChange = { responsible = it }, label = { Text("Responsable") })
                OutlinedTextField(value = indicators, onValueChange = { indicators = it }, label = { Text("Indicateurs de réussite") })
                OutlinedTextField(value = expected, onValueChange = { expected = it }, label = { Text("Résultats attendus") })
                DateStepperField(label = "Échéance", date = dueDate, onDateChange = { dueDate = it })
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank()) {
                    onSave(
                        ActionPlanEntity(
                            organizationId = orgId,
                            title = title.trim(),
                            context = contextText.trim(),
                            motif = problem.trim(),
                            generalObjective = objective.trim(),
                            activities = activities.trim(),
                            requiredResources = resources.trim(),
                            budgetAr = AriaryFormatter.parseToLong(budgetText) ?: 0L,
                            responsibleName = responsible.trim(),
                            startEpochDay = state.selectedCalendarDate.toEpochDay(),
                            dueEpochDay = dueDate.toEpochDay(),
                            successIndicators = indicators.trim(),
                            expectedResults = expected.trim()
                        )
                    )
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
