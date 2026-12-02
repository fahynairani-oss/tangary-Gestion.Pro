package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.date.TangaryDateUtil
import com.example.data.local.entity.TaskEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DateStepperField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OrganizationChipRow
import com.example.ui.theme.*
import com.example.ui.viewmodel.TangaryUiState

@Composable
fun TasksScreen(
    state: TangaryUiState,
    onSelectOrgFilter: (Long?) -> Unit,
    onSaveTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onConsumeDrillDown: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    var viewScope by remember { mutableStateOf("MOIS") } // JOUR, SEMAINE, MOIS, PROJET, TOUS
    var statusFilter by remember { mutableStateOf<String?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var taskToDelete by remember { mutableStateOf<TaskEntity?>(null) }

    LaunchedEffect(state.pendingTaskStatusFilter) {
        val pending = state.pendingTaskStatusFilter
        if (pending != null) {
            statusFilter = pending
            viewScope = "TOUS"
            onConsumeDrillDown()
        }
    }

    val activeDate = state.selectedCalendarDate
    val weekBounds = remember(activeDate) {
        val w = TangaryDateUtil.weekDaysFor(activeDate)
        w.first().toEpochDay() to w.last().toEpochDay()
    }
    val monthBounds = remember(activeDate) {
        TangaryDateUtil.monthStartEpochDay(activeDate.year, activeDate.month) to
            TangaryDateUtil.monthEndEpochDay(activeDate.year, activeDate.month)
    }

    val filteredTasks = remember(state.tasks, state.selectedOrgId, viewScope, statusFilter, activeDate) {
        state.tasks.filter { t ->
            val orgOk = state.selectedOrgId == null || t.organizationId == state.selectedOrgId
            val statusOk = statusFilter == null || t.status == statusFilter
            val scopeOk = when (viewScope) {
                "JOUR" -> t.dueEpochDay == activeDate.toEpochDay()
                "SEMAINE" -> t.dueEpochDay in weekBounds.first..weekBounds.second
                "MOIS" -> t.dueEpochDay in monthBounds.first..monthBounds.second
                "PROJET" -> t.projectId != null
                else -> true
            }
            orgOk && statusOk && scopeOk
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTask = null
                    showTaskDialog = true
                },
                containerColor = Emerald600,
                contentColor = PureWhite,
                modifier = Modifier.testTag("add_task_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Nouvelle tâche")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Agenda & Gestion des Tâches", style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(6.dp))
                OrganizationChipRow(
                    organizations = state.organizations,
                    selectedOrgId = state.selectedOrgId,
                    includeGlobalOption = true,
                    onSelectOrg = onSelectOrgFilter
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "JOUR" to "Jour",
                        "SEMAINE" to "Semaine",
                        "MOIS" to "Mois",
                        "PROJET" to "Par Projet",
                        "TOUS" to "Toutes"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = viewScope == key,
                            onClick = { viewScope = key },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("Tous statuts") })
                    TASK_STATUSES.forEach { (code, label) ->
                        FilterChip(
                            selected = statusFilter == code,
                            onClick = { statusFilter = code },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (filteredTasks.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Aucune tâche pour cette vue",
                        message = "Planifiez vos activités avec dates de début/fin, priorité, organisation et rappel.",
                        icon = Icons.Default.TaskAlt,
                        actionLabel = "Créer une tâche",
                        onAction = {
                            editingTask = null
                            showTaskDialog = true
                        }
                    )
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
                    val orgName = state.organizations.firstOrNull { it.id == task.organizationId }?.name ?: "Général"
                    val projName = state.projects.firstOrNull { it.id == task.projectId }?.name
                    val statusLabel = TASK_STATUSES.firstOrNull { it.first == task.status }?.second ?: task.status
                    val statusColor = when (task.status) {
                        "TERMINE" -> Emerald600
                        "EN_COURS" -> SemanticInfo
                        "EN_RETARD" -> SemanticError
                        "ANNULE" -> SoftGray500
                        else -> Gold600
                    }

                    ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                AssistChip(
                                    onClick = {
                                        val nextStatus = when (task.status) {
                                            "A_FAIRE" -> "EN_COURS"
                                            "EN_COURS" -> "TERMINE"
                                            else -> "A_FAIRE"
                                        }
                                        onSaveTask(task.copy(status = nextStatus))
                                    },
                                    label = { Text(statusLabel, color = statusColor) }
                                )
                            }
                            if (task.description.isNotBlank()) {
                                Text(task.description, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = "$orgName • Priorité ${task.priority} • Début ${TangaryDateUtil.fromEpochDay(task.startEpochDay).toFrenchShort()} • Limite ${TangaryDateUtil.fromEpochDay(task.dueEpochDay).toFrenchShort()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (task.reminderEpochMillis != null && task.status != "TERMINE" && task.status != "ANNULE") {
                                val reminderDate = TangaryDateUtil.fromEpochDay(task.startEpochDay).plusDays(-7)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        tint = Gold600,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Rappel J-7 programmé le ${reminderDate.toFrenchShort()} à 08:00",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Gold600
                                    )
                                }
                            }
                            if (projName != null || task.responsibleName.isNotBlank()) {
                                Text(
                                    text = listOfNotNull(
                                        projName?.let { "Projet : $it" },
                                        task.responsibleName.takeIf { it.isNotBlank() }?.let { "Resp. : $it" }
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald600
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = {
                                    editingTask = task
                                    showTaskDialog = true
                                }) {
                                    Text("Modifier")
                                }
                                TextButton(onClick = { taskToDelete = task }) {
                                    Text("Supprimer", color = SemanticError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTaskDialog) {
        TaskEditorDialog(
            state = state,
            existing = editingTask,
            onSave = { savedTask ->
                if (savedTask.reminderEpochMillis != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                onSaveTask(savedTask)
                showTaskDialog = false
            },
            onDismiss = { showTaskDialog = false }
        )
    }

    if (taskToDelete != null) {
        ConfirmDeleteDialog(
            message = "Supprimer la tâche « ${taskToDelete?.title} » ?",
            onConfirm = {
                taskToDelete?.let(onDeleteTask)
                taskToDelete = null
            },
            onDismiss = { taskToDelete = null }
        )
    }
}

private val TASK_STATUSES = listOf(
    "A_FAIRE" to "À faire",
    "EN_COURS" to "En cours",
    "TERMINE" to "Terminé",
    "EN_RETARD" to "En retard",
    "ANNULE" to "Annulé"
)

@Composable
private fun TaskEditorDialog(
    state: TangaryUiState,
    existing: TaskEntity?,
    onSave: (TaskEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Administration") }
    var startDate by remember {
        mutableStateOf(existing?.let { TangaryDateUtil.fromEpochDay(it.startEpochDay) } ?: state.selectedCalendarDate)
    }
    var dueDate by remember {
        mutableStateOf(existing?.let { TangaryDateUtil.fromEpochDay(it.dueEpochDay) } ?: state.selectedCalendarDate)
    }
    var priority by remember { mutableStateOf(existing?.priority ?: "MOYENNE") }
    var status by remember { mutableStateOf(existing?.status ?: "A_FAIRE") }
    var orgId by remember { mutableStateOf(existing?.organizationId ?: state.selectedOrgId ?: state.organizations.firstOrNull()?.id) }
    var projectId by remember { mutableStateOf(existing?.projectId) }
    var responsible by remember { mutableStateOf(existing?.responsibleName ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var withReminder by remember { mutableStateOf(existing?.let { it.reminderEpochMillis != null } ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouvelle tâche" else "Modifier la tâche") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Titre *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Catégorie") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                DateStepperField(label = "Date de début", date = startDate, onDateChange = { startDate = it })
                DateStepperField(label = "Date limite", date = dueDate, onDateChange = { dueDate = it })

                Text("Organisation", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.organizations.forEach { org ->
                        FilterChip(selected = orgId == org.id, onClick = { orgId = org.id }, label = { Text(org.name) })
                    }
                }

                Text("Priorité", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("BASSE", "MOYENNE", "HAUTE", "URGENTE").forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
                    }
                }

                Text("Statut", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TASK_STATUSES.forEach { (code, label) ->
                        FilterChip(selected = status == code, onClick = { status = code }, label = { Text(label) })
                    }
                }

                if (state.projects.isNotEmpty()) {
                    Text("Projet associé (optionnel)", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = projectId == null, onClick = { projectId = null }, label = { Text("Aucun") })
                        state.projects.forEach { p ->
                            FilterChip(selected = projectId == p.id, onClick = { projectId = p.id }, label = { Text(p.name) })
                        }
                    }
                }

                OutlinedTextField(value = responsible, onValueChange = { responsible = it }, label = { Text("Responsable") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = withReminder,
                        onCheckedChange = { withReminder = it },
                        modifier = Modifier.testTag("task_reminder_checkbox")
                    )
                    Column {
                        Text(
                            "Rappel 1 semaine avant l'exécution",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "Prévu le ${startDate.plusDays(-7).toFrenchShort()} à 08:00",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald600
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val remMillis = if (withReminder) {
                            TangaryDateUtil.taskOneWeekBeforeReminderMillis(startDate.toEpochDay())
                        } else null
                        onSave(
                            TaskEntity(
                                id = existing?.id ?: 0L,
                                title = title.trim(),
                                description = description.trim(),
                                category = category.trim().ifEmpty { "Général" },
                                startEpochDay = startDate.toEpochDay(),
                                dueEpochDay = dueDate.toEpochDay(),
                                priority = priority,
                                status = status,
                                organizationId = orgId,
                                projectId = projectId,
                                responsibleName = responsible.trim(),
                                notes = notes.trim(),
                                reminderEpochMillis = remMillis
                            )
                        )
                    }
                }
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
