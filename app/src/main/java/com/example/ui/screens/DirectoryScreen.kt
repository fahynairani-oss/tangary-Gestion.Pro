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
import com.example.data.local.entity.ContactEntity
import com.example.data.local.entity.LocationEntity
import com.example.data.local.entity.MeetingEntity
import com.example.ui.components.AriaryAmountField
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DateStepperField
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.TangaryUiState

@Composable
fun DirectoryScreen(
    state: TangaryUiState,
    onSaveContact: (ContactEntity) -> Unit,
    onDeleteContact: (ContactEntity) -> Unit,
    onSaveMeeting: (MeetingEntity, List<String>) -> Unit,
    onDeleteMeeting: (MeetingEntity) -> Unit,
    onSaveLocation: (LocationEntity) -> Unit,
    onDeleteLocation: (LocationEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0: Contacts, 1: Réunions, 2: Lieux & Adresses
    var search by remember { mutableStateOf("") }

    var showContactDialog by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<ContactEntity?>(null) }
    var contactToDelete by remember { mutableStateOf<ContactEntity?>(null) }

    var showMeetingDialog by remember { mutableStateOf(false) }
    var editingMeeting by remember { mutableStateOf<MeetingEntity?>(null) }
    var meetingToDelete by remember { mutableStateOf<MeetingEntity?>(null) }

    var showLocationDialog by remember { mutableStateOf(false) }
    var locationToDelete by remember { mutableStateOf<LocationEntity?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (activeTab) {
                        0 -> { editingContact = null; showContactDialog = true }
                        1 -> { editingMeeting = null; showMeetingDialog = true }
                        else -> showLocationDialog = true
                    }
                },
                containerColor = Emerald600,
                contentColor = PureWhite
            ) {
                Icon(Icons.Default.Add, contentDescription = "Ajouter")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Contacts, Réunions & Lieux", style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(8.dp))
                TabRow(selectedTabIndex = activeTab) {
                    Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Contacts (${state.contacts.size})") })
                    Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Réunions (${state.meetings.size})") })
                    Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Lieux (${state.locations.size})") })
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Rechercher...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            when (activeTab) {
                0 -> {
                    val list = state.contacts.filter {
                        search.isBlank() || it.fullName.contains(search, true) || it.roleFunction.contains(search, true)
                    }
                    if (list.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Répertoire des contacts vide",
                                message = "Enregistrez vos responsables, trésoriers, secrétaires et partenaires (sans accès compte).",
                                icon = Icons.Default.Contacts
                            )
                        }
                    } else {
                        items(list, key = { it.id }) { contact ->
                            val orgName = state.organizations.firstOrNull { it.id == contact.organizationId }?.name ?: "Général"
                            val meetingCount = state.participants.count { it.fullName.equals(contact.fullName, ignoreCase = true) }
                            ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(contact.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(orgName, style = MaterialTheme.typography.labelSmall, color = Emerald600)
                                    }
                                    if (contact.roleFunction.isNotBlank() || contact.responsibility.isNotBlank()) {
                                        Text("${contact.roleFunction} ${if (contact.responsibility.isNotBlank()) "• ${contact.responsibility}" else ""}".trim(), style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (contact.phone.isNotBlank() || contact.email.isNotBlank()) {
                                        Text("${contact.phone}  ${contact.email}".trim(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("Historique réunions : $meetingCount participation(s)", style = MaterialTheme.typography.labelSmall, color = Gold600)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(onClick = { editingContact = contact; showContactDialog = true }) { Text("Modifier") }
                                        TextButton(onClick = { contactToDelete = contact }) { Text("Supprimer", color = SemanticError) }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val list = state.meetings.filter {
                        search.isBlank() || it.title.contains(search, true) || it.objective.contains(search, true)
                    }
                    if (list.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucune réunion enregistrée",
                                message = "Planifiez ordre du jour, participants, lieu, budget, compte rendu et décisions.",
                                icon = Icons.Default.Groups
                            )
                        }
                    } else {
                        items(list, key = { it.id }) { meeting ->
                            val orgName = state.organizations.firstOrNull { it.id == meeting.organizationId }?.name ?: "Général"
                            val parts = state.participants.filter { it.meetingId == meeting.id }
                            ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(meeting.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${TangaryDateUtil.fromEpochDay(meeting.dateEpochDay).toFrenchShort()} à ${String.format("%02d:%02d", meeting.timeMinutes / 60, meeting.timeMinutes % 60)} • $orgName",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Emerald600
                                    )
                                    if (meeting.locationName.isNotBlank() || meeting.address.isNotBlank()) {
                                        Text("Lieu : ${meeting.locationName} ${meeting.address}".trim(), style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (meeting.objective.isNotBlank()) Text("Objectif : ${meeting.objective}", style = MaterialTheme.typography.bodySmall)
                                    if (meeting.agenda.isNotBlank()) Text("Ordre du jour : ${meeting.agenda}", style = MaterialTheme.typography.bodySmall)
                                    if (meeting.decisions.isNotBlank()) Text("Décisions : ${meeting.decisions}", style = MaterialTheme.typography.bodySmall, color = MidnightBlue600)
                                    if (meeting.budgetAr > 0L) Text("Budget : ${AriaryFormatter.format(meeting.budgetAr)}", style = MaterialTheme.typography.labelSmall)
                                    if (parts.isNotEmpty()) {
                                        Text("Participants : ${parts.joinToString { it.fullName }}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(onClick = { editingMeeting = meeting; showMeetingDialog = true }) { Text("Modifier / CR") }
                                        TextButton(onClick = { meetingToDelete = meeting }) { Text("Supprimer", color = SemanticError) }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val list = state.locations.filter {
                        search.isBlank() || it.name.contains(search, true) || it.address.contains(search, true)
                    }
                    if (list.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Répertoire des lieux vide",
                                message = "Enregistrez vos salles, adresses, paroisses, écoles et contacts sur place.",
                                icon = Icons.Default.LocationOn
                            )
                        }
                    } else {
                        items(list, key = { it.id }) { loc ->
                            ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(loc.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(loc.address, style = MaterialTheme.typography.bodySmall)
                                        if (loc.contactName.isNotBlank() || loc.contactPhone.isNotBlank()) {
                                            Text("Contact : ${loc.contactName} ${loc.contactPhone}".trim(), style = MaterialTheme.typography.labelSmall, color = Emerald600)
                                        }
                                    }
                                    IconButton(onClick = { locationToDelete = loc }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Supprimer lieu", tint = SemanticError)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showContactDialog) {
        ContactEditorDialog(
            state = state,
            existing = editingContact,
            onSave = { onSaveContact(it); showContactDialog = false },
            onDismiss = { showContactDialog = false }
        )
    }

    if (showMeetingDialog) {
        MeetingEditorDialog(
            state = state,
            existing = editingMeeting,
            onSave = { m, parts -> onSaveMeeting(m, parts); showMeetingDialog = false },
            onDismiss = { showMeetingDialog = false }
        )
    }

    if (showLocationDialog) {
        LocationEditorDialog(
            onSave = { onSaveLocation(it); showLocationDialog = false },
            onDismiss = { showLocationDialog = false }
        )
    }

    if (contactToDelete != null) {
        ConfirmDeleteDialog(
            message = "Supprimer le contact « ${contactToDelete?.fullName} » ?",
            onConfirm = { contactToDelete?.let(onDeleteContact); contactToDelete = null },
            onDismiss = { contactToDelete = null }
        )
    }

    if (meetingToDelete != null) {
        ConfirmDeleteDialog(
            message = "Supprimer la réunion « ${meetingToDelete?.title} » ?",
            onConfirm = { meetingToDelete?.let(onDeleteMeeting); meetingToDelete = null },
            onDismiss = { meetingToDelete = null }
        )
    }

    if (locationToDelete != null) {
        ConfirmDeleteDialog(
            message = "Supprimer le lieu « ${locationToDelete?.name} » ?",
            onConfirm = { locationToDelete?.let(onDeleteLocation); locationToDelete = null },
            onDismiss = { locationToDelete = null }
        )
    }
}

@Composable
private fun ContactEditorDialog(
    state: TangaryUiState,
    existing: ContactEntity?,
    onSave: (ContactEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var fullName by remember { mutableStateOf(existing?.fullName ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var role by remember { mutableStateOf(existing?.roleFunction ?: "") }
    var resp by remember { mutableStateOf(existing?.responsibility ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var orgId by remember { mutableStateOf(existing?.organizationId ?: state.organizations.firstOrNull()?.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouveau Contact" else "Modifier Contact") },
        text = {
            Column(modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Nom et prénoms *") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Téléphone") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Adresse") })
                OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Fonction") }, singleLine = true)
                OutlinedTextField(value = resp, onValueChange = { resp = it }, label = { Text("Responsabilité") }, singleLine = true)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.organizations.forEach { o ->
                        FilterChip(selected = orgId == o.id, onClick = { orgId = o.id }, label = { Text(o.name) })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
            }
        },
        confirmButton = {
            Button(onClick = {
                if (fullName.isNotBlank()) {
                    onSave(
                        ContactEntity(
                            id = existing?.id ?: 0L,
                            fullName = fullName.trim(),
                            phone = phone.trim(),
                            email = email.trim(),
                            address = address.trim(),
                            organizationId = orgId,
                            roleFunction = role.trim(),
                            responsibility = resp.trim(),
                            notes = notes.trim()
                        )
                    )
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun MeetingEditorDialog(
    state: TangaryUiState,
    existing: MeetingEntity?,
    onSave: (MeetingEntity, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var date by remember { mutableStateOf(existing?.let { TangaryDateUtil.fromEpochDay(it.dateEpochDay) } ?: state.selectedCalendarDate) }
    var orgId by remember { mutableStateOf(existing?.organizationId ?: state.organizations.firstOrNull()?.id) }
    var locationName by remember { mutableStateOf(existing?.locationName ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var objective by remember { mutableStateOf(existing?.objective ?: "") }
    var agenda by remember { mutableStateOf(existing?.agenda ?: "") }
    var budgetText by remember { mutableStateOf((existing?.budgetAr ?: 0L).toString()) }
    var minutes by remember { mutableStateOf(existing?.minutesReport ?: "") }
    var decisions by remember { mutableStateOf(existing?.decisions ?: "") }
    var followUp by remember { mutableStateOf(existing?.followUpActions ?: "") }
    var participantsRaw by remember {
        mutableStateOf(
            if (existing != null) state.participants.filter { it.meetingId == existing.id }.joinToString(", ") { it.fullName }
            else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouvelle Réunion" else "Modifier Réunion") },
        text = {
            Column(modifier = Modifier.heightIn(max = 450.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Titre de la réunion *") }, singleLine = true)
                DateStepperField(label = "Date de la réunion", date = date, onDateChange = { date = it })
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.organizations.forEach { o ->
                        FilterChip(selected = orgId == o.id, onClick = { orgId = o.id }, label = { Text(o.name) })
                    }
                }
                OutlinedTextField(value = locationName, onValueChange = { locationName = it }, label = { Text("Lieu") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Adresse") })
                OutlinedTextField(value = participantsRaw, onValueChange = { participantsRaw = it }, label = { Text("Participants (séparés par des virgules)") })
                OutlinedTextField(value = objective, onValueChange = { objective = it }, label = { Text("Objectif") })
                OutlinedTextField(value = agenda, onValueChange = { agenda = it }, label = { Text("Ordre du jour") })
                AriaryAmountField(valueText = budgetText, onValueChange = { budgetText = it }, label = "Budget (Ar)")
                OutlinedTextField(value = minutes, onValueChange = { minutes = it }, label = { Text("Compte rendu") })
                OutlinedTextField(value = decisions, onValueChange = { decisions = it }, label = { Text("Décisions") })
                OutlinedTextField(value = followUp, onValueChange = { followUp = it }, label = { Text("Actions de suivi") })
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank()) {
                    val parts = participantsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(
                        MeetingEntity(
                            id = existing?.id ?: 0L,
                            title = title.trim(),
                            dateEpochDay = date.toEpochDay(),
                            organizationId = orgId,
                            locationName = locationName.trim(),
                            address = address.trim(),
                            objective = objective.trim(),
                            agenda = agenda.trim(),
                            budgetAr = AriaryFormatter.parseToLong(budgetText) ?: 0L,
                            minutesReport = minutes.trim(),
                            decisions = decisions.trim(),
                            followUpActions = followUp.trim()
                        ),
                        parts
                    )
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun LocationEditorDialog(
    onSave: (LocationEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var contactName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouveau Lieu / Adresse") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom du lieu *") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Adresse complète *") })
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                OutlinedTextField(value = contactName, onValueChange = { contactName = it }, label = { Text("Nom du contact") }, singleLine = true)
                OutlinedTextField(value = contactPhone, onValueChange = { contactPhone = it }, label = { Text("Téléphone") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank() && address.isNotBlank()) {
                    onSave(
                        LocationEntity(
                            name = name.trim(),
                            address = address.trim(),
                            description = desc.trim(),
                            contactName = contactName.trim(),
                            contactPhone = contactPhone.trim()
                        )
                    )
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
