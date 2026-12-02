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
import com.example.core.date.TangaryDateUtil
import com.example.data.local.entity.ProjectActivityEntity
import com.example.data.local.entity.ProjectEntity
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.TangaryUiState

@Composable
fun ProjectsScreen(
    state: TangaryUiState,
    onSelectOrgFilter: (Long?) -> Unit,
    onSaveProject: (ProjectEntity) -> Unit,
    onDeleteProject: (ProjectEntity) -> Unit,
    onSaveActivity: (ProjectActivityEntity) -> Unit,
    onToggleActivity: (ProjectActivityEntity) -> Unit,
    onDeleteActivity: (ProjectActivityEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var showProjectDialog by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var activityTargetProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var projectToDelete by remember { mutableStateOf<ProjectEntity?>(null) }

    val filteredProjects = remember(state.projects, state.selectedOrgId) {
        if (state.selectedOrgId == null) state.projects
        else state.projects.filter { it.organizationId == state.selectedOrgId }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProject = null
                    showProjectDialog = true
                },
                containerColor = Emerald600,
                contentColor = PureWhite
            ) {
                Icon(Icons.Default.Add, contentDescription = "Nouveau projet")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Gestion des Projets", style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(6.dp))
                OrganizationChipRow(
                    organizations = state.organizations,
                    selectedOrgId = state.selectedOrgId,
                    includeGlobalOption = true,
                    onSelectOrg = onSelectOrgFilter
                )
            }

            if (filteredProjects.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Aucun projet actif",
                        message = "Centralisez objectifs, budget prévisionnel, financement, activités et rapport final.",
                        icon = Icons.Default.FolderSpecial,
                        actionLabel = "Créer un projet",
                        onAction = {
                            editingProject = null
                            showProjectDialog = true
                        }
                    )
                }
            } else {
                items(filteredProjects, key = { it.id }) { proj ->
                    val orgName = state.organizations.firstOrNull { it.id == proj.organizationId }?.name ?: ""
                    val activities = state.projectActivities.filter { it.projectId == proj.id }
                    val realizedExpenses = state.transactions
                        .filter { it.projectId == proj.id && it.type == "DEPENSE" }
                        .sumOf { it.amountAr } + activities.sumOf { it.realizedCostAr }

                    ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("$orgName • ${proj.status} • Resp. : ${proj.responsibleName.ifBlank { "Propriétaire" }}", style = MaterialTheme.typography.labelSmall, color = Emerald600)
                                }
                                Text("${proj.progressionPercent}%", style = MaterialTheme.typography.titleMedium, color = Emerald700, fontWeight = FontWeight.Bold)
                            }
                            LinearProgressIndicator(
                                progress = { (proj.progressionPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(7.dp),
                                color = Emerald600
                            )
                            if (proj.description.isNotBlank()) {
                                Text(proj.description, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = "Budget prévu : ${AriaryFormatter.format(proj.plannedBudgetAr)} • Dépenses réalisées : ${AriaryFormatter.format(realizedExpenses)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                            Text(
                                text = "Du ${TangaryDateUtil.fromEpochDay(proj.startEpochDay).toFrenchShort()} au ${TangaryDateUtil.fromEpochDay(proj.endEpochDay).toFrenchShort()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (activities.isNotEmpty()) {
                                HorizontalDivider()
                                Text("Activités (${activities.count { it.isCompleted }}/${activities.size})", style = MaterialTheme.typography.labelLarge)
                                activities.forEach { act ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = act.isCompleted,
                                            onCheckedChange = { onToggleActivity(act) }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(act.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                            if (act.budgetAllocatedAr > 0L) {
                                                Text("Alloué : ${AriaryFormatter.format(act.budgetAllocatedAr)}", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        IconButton(onClick = { onDeleteActivity(act) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Close, contentDescription = "Supprimer activité", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            if (proj.finalReport.isNotBlank()) {
                                Text("Rapport final : ${proj.finalReport}", style = MaterialTheme.typography.bodySmall, color = MidnightBlue600)
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                TextButton(onClick = { activityTargetProject = proj }) {
                                    Text("+ Activité")
                                }
                                Row {
                                    TextButton(onClick = {
                                        editingProject = proj
                                        showProjectDialog = true
                                    }) { Text("Modifier") }
                                    TextButton(onClick = { projectToDelete = proj }) {
                                        Text("Supprimer", color = SemanticError)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProjectDialog) {
        ProjectEditorDialog(
            state = state,
            existing = editingProject,
            onSave = {
                onSaveProject(it)
                showProjectDialog = false
            },
            onDismiss = { showProjectDialog = false }
        )
    }

    if (activityTargetProject != null) {
        AddProjectActivityDialog(
            project = activityTargetProject!!,
            onSave = {
                onSaveActivity(it)
                activityTargetProject = null
            },
            onDismiss = { activityTargetProject = null }
        )
    }

    if (projectToDelete != null) {
        ConfirmDeleteDialog(
            message = "Supprimer le projet « ${projectToDelete?.name} » et ses activités associées ?",
            onConfirm = {
                projectToDelete?.let(onDeleteProject)
                projectToDelete = null
            },
            onDismiss = { projectToDelete = null }
        )
    }
}

@Composable
private fun ProjectEditorDialog(
    state: TangaryUiState,
    existing: ProjectEntity?,
    onSave: (ProjectEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var objectives by remember { mutableStateOf(existing?.objectives ?: "") }
    var justification by remember { mutableStateOf(existing?.justification ?: "") }
    var budgetText by remember { mutableStateOf((existing?.plannedBudgetAr ?: 0L).toString()) }
    var funding by remember { mutableStateOf(existing?.fundingSource ?: "") }
    var responsible by remember { mutableStateOf(existing?.responsibleName ?: "") }
    var status by remember { mutableStateOf(existing?.status ?: "EN_COURS") }
    var finalReport by remember { mutableStateOf(existing?.finalReport ?: "") }
    var orgId by remember { mutableStateOf(existing?.organizationId ?: state.selectedOrgId ?: state.organizations.firstOrNull()?.id ?: 1L) }
    var startDate by remember { mutableStateOf(existing?.let { TangaryDateUtil.fromEpochDay(it.startEpochDay) } ?: state.selectedCalendarDate) }
    var endDate by remember { mutableStateOf(existing?.let { TangaryDateUtil.fromEpochDay(it.endEpochDay) } ?: state.selectedCalendarDate.plusMonths(3)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouveau Projet" else "Modifier le Projet") },
        text = {
            Column(modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom du projet *") }, singleLine = true)
                Text("Organisation", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.organizations.forEach { org ->
                        FilterChip(selected = orgId == org.id, onClick = { orgId = org.id }, label = { Text(org.name) })
                    }
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") })
                OutlinedTextField(value = objectives, onValueChange = { objectives = it }, label = { Text("Objectifs") })
                OutlinedTextField(value = justification, onValueChange = { justification = it }, label = { Text("Justification") })
                AriaryAmountField(valueText = budgetText, onValueChange = { budgetText = it }, label = "Budget prévisionnel (Ar)")
                OutlinedTextField(value = funding, onValueChange = { funding = it }, label = { Text("Source de financement") })
                OutlinedTextField(value = responsible, onValueChange = { responsible = it }, label = { Text("Responsable") })
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("PLANIFIE", "EN_COURS", "EN_PAUSE", "TERMINE", "ANNULE").forEach { s ->
                        FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s) })
                    }
                }
                DateStepperField(label = "Date de début", date = startDate, onDateChange = { startDate = it })
                DateStepperField(label = "Date de fin prévue", date = endDate, onDateChange = { endDate = it })
                OutlinedTextField(value = finalReport, onValueChange = { finalReport = it }, label = { Text("Résultats / Rapport final") })
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    onSave(
                        ProjectEntity(
                            id = existing?.id ?: 0L,
                            organizationId = orgId,
                            name = name.trim(),
                            description = description.trim(),
                            objectives = objectives.trim(),
                            justification = justification.trim(),
                            plannedBudgetAr = AriaryFormatter.parseToLong(budgetText) ?: 0L,
                            fundingSource = funding.trim(),
                            responsibleName = responsible.trim(),
                            startEpochDay = startDate.toEpochDay(),
                            endEpochDay = endDate.toEpochDay(),
                            status = status,
                            progressionPercent = existing?.progressionPercent ?: if (status == "TERMINE") 100 else 0,
                            finalReport = finalReport.trim()
                        )
                    )
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun AddProjectActivityDialog(
    project: ProjectEntity,
    onSave: (ProjectActivityEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var budgetText by remember { mutableStateOf("0") }
    var responsible by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Activité • ${project.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Nom de l'activité *") }, singleLine = true)
                AriaryAmountField(valueText = budgetText, onValueChange = { budgetText = it }, label = "Budget alloué (Ar)")
                OutlinedTextField(value = responsible, onValueChange = { responsible = it }, label = { Text("Responsable") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank()) {
                    onSave(
                        ProjectActivityEntity(
                            projectId = project.id,
                            title = title.trim(),
                            budgetAllocatedAr = AriaryFormatter.parseToLong(budgetText) ?: 0L,
                            responsibleName = responsible.trim()
                        )
                    )
                }
            }) { Text("Ajouter") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
