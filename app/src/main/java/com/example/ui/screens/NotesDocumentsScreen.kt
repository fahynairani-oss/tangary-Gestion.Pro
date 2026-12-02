package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.date.TangaryDateUtil
import com.example.core.export.ReportExporter
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.NoteEntity
import com.example.data.repository.TangaryRepository
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.TangaryUiState
import java.io.File

@Composable
fun NotesDocumentsScreen(
    state: TangaryUiState,
    onSaveNote: (NoteEntity) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit,
    onImportDocument: (Uri, String, String, String, Long?, Long?) -> Unit,
    onDeleteDocument: (DocumentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) } // 0: Notes, 1: Documents locaux
    var showNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var noteToDelete by remember { mutableStateOf<NoteEntity?>(null) }
    var docToDelete by remember { mutableStateOf<DocumentEntity?>(null) }

    var pendingDocTitle by remember { mutableStateOf("") }
    var pendingDocType by remember { mutableStateOf("JUSTIFICATIF") }
    var pendingOrgId by remember { mutableStateOf<Long?>(state.selectedOrgId) }
    var showDocMetaDialog by remember { mutableStateOf(false) }

    // Zéro permission large : SAF OpenDocument + Android Photo Picker
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportDocument(uri, pendingDocTitle, pendingDocType, "", pendingOrgId, null)
            pendingDocTitle = ""
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportDocument(uri, pendingDocTitle.ifBlank { "Justificatif photo" }, pendingDocType, "", pendingOrgId, null)
            pendingDocTitle = ""
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (activeTab == 0) {
                        editingNote = null
                        showNoteDialog = true
                    } else {
                        showDocMetaDialog = true
                    }
                },
                containerColor = Emerald600,
                contentColor = PureWhite
            ) {
                Icon(Icons.Default.Add, contentDescription = "Ajouter une note ou un document")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Notes & Coffre Documentaire", style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(8.dp))
                TabRow(selectedTabIndex = activeTab) {
                    Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Notes (${state.notes.size})") })
                    Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Documents (${state.documents.size})") })
                }
            }

            if (activeTab == 0) {
                if (state.notes.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Aucune note enregistrée",
                            message = "Conservez vos notes personnelles, comptes rendus et mémos hors ligne.",
                            icon = Icons.Default.Description
                        )
                    }
                } else {
                    items(state.notes, key = { it.id }) { note ->
                        val orgName = state.organizations.firstOrNull { it.id == note.organizationId }?.name ?: "Personnel"
                        ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(note.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${note.category} • $orgName", style = MaterialTheme.typography.labelSmall, color = Emerald600)
                                }
                                Text(note.content, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "Mis à jour le ${TangaryDateUtil.formatTimestamp(note.updatedAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { editingNote = note; showNoteDialog = true }) { Text("Modifier") }
                                    TextButton(onClick = { noteToDelete = note }) { Text("Supprimer", color = SemanticError) }
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { showDocMetaDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importer fichier / image")
                        }
                    }
                }
                if (state.documents.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Aucun document archivé",
                            message = "Les justificatifs financiers, PDF et pièces de projets sont copiés localement dans l'appareil.",
                            icon = Icons.Default.FolderCopy
                        )
                    }
                } else {
                    items(state.documents, key = { it.id }) { doc ->
                        ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.InsertDriveFile, contentDescription = null, tint = MidnightBlue600)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(doc.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${doc.docType} • ${(doc.fileSizeBytes / 1024L).coerceAtLeast(1L)} Ko",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Emerald600
                                    )
                                }
                                IconButton(onClick = {
                                    val file = TangaryRepository.resolveLocalDocumentFile(context, doc.localFilePath)
                                    if (file.exists()) {
                                        ReportExporter.shareFile(context, file, doc.mimeType)
                                    }
                                }) {
                                    Icon(Icons.Default.Share, contentDescription = "Partager le document")
                                }
                                IconButton(onClick = { docToDelete = doc }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Supprimer document", tint = SemanticError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        NoteEditorDialog(
            state = state,
            existing = editingNote,
            onSave = { onSaveNote(it); showNoteDialog = false },
            onDismiss = { showNoteDialog = false }
        )
    }

    if (showDocMetaDialog) {
        AlertDialog(
            onDismissRequest = { showDocMetaDialog = false },
            title = { Text("Importer un document local") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pendingDocTitle, onValueChange = { pendingDocTitle = it }, label = { Text("Titre du document") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("JUSTIFICATIF", "COMPTE_RENDU", "PROJET", "DOCUMENT").forEach { t ->
                            FilterChip(selected = pendingDocType == t, onClick = { pendingDocType = t }, label = { Text(t) })
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.organizations.forEach { o ->
                            FilterChip(selected = pendingOrgId == o.id, onClick = { pendingOrgId = o.id }, label = { Text(o.name) })
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        showDocMetaDialog = false
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text("Photo") }
                    Button(onClick = {
                        showDocMetaDialog = false
                        filePickerLauncher.launch(arrayOf("*/*"))
                    }) { Text("Fichier") }
                }
            },
            dismissButton = { TextButton(onClick = { showDocMetaDialog = false }) { Text("Annuler") } }
        )
    }

    if (noteToDelete != null) {
        ConfirmDeleteDialog(
            message = "Supprimer la note « ${noteToDelete?.title} » ?",
            onConfirm = { noteToDelete?.let(onDeleteNote); noteToDelete = null },
            onDismiss = { noteToDelete = null }
        )
    }

    if (docToDelete != null) {
        ConfirmDeleteDialog(
            message = "Supprimer le document local « ${docToDelete?.title} » ?",
            onConfirm = { docToDelete?.let(onDeleteDocument); docToDelete = null },
            onDismiss = { docToDelete = null }
        )
    }
}

@Composable
private fun NoteEditorDialog(
    state: TangaryUiState,
    existing: NoteEntity?,
    onSave: (NoteEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var content by remember { mutableStateOf(existing?.content ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "PERSONNELLE") }
    var orgId by remember { mutableStateOf(existing?.organizationId ?: state.selectedOrgId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouvelle Note" else "Modifier la Note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Titre *") }, singleLine = true)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("PERSONNELLE", "COMPTE_RENDU", "PROJET", "IDEE").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.organizations.forEach { o ->
                        FilterChip(selected = orgId == o.id, onClick = { orgId = o.id }, label = { Text(o.name) })
                    }
                }
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Contenu *") },
                    minLines = 4,
                    maxLines = 8
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank() && content.isNotBlank()) {
                    onSave(
                        NoteEntity(
                            id = existing?.id ?: 0L,
                            title = title.trim(),
                            content = content.trim(),
                            category = category,
                            organizationId = orgId
                        )
                    )
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
