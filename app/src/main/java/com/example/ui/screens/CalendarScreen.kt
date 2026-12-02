package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.date.TangaryDate
import com.example.core.date.TangaryDateUtil
import com.example.data.local.entity.EventEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DateStepperField
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.TangaryUiState

@Composable
fun CalendarScreen(
    state: TangaryUiState,
    onSelectDate: (TangaryDate) -> Unit,
    onSelectYear: (Int) -> Unit,
    onSaveEvent: (EventEntity) -> Unit,
    onDeleteEvent: (EventEntity) -> Unit,
    expandEvents: (Long, Long) -> List<Pair<TangaryDate, EventEntity>>,
    modifier: Modifier = Modifier
) {
    var viewMode by remember { mutableStateOf("MOIS") } // ANNUEL, MOIS, SEMAINE, JOUR
    var searchQuery by remember { mutableStateOf("") }
    var showEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<EventEntity?>(null) }
    var eventToDelete by remember { mutableStateOf<EventEntity?>(null) }

    val today = TangaryDateUtil.today()
    val selectedDate = state.selectedCalendarDate
    val isLeap = TangaryDateUtil.isLeapYear(selectedDate.year)

    val rangeBounds = remember(viewMode, selectedDate) {
        when (viewMode) {
            "ANNUEL" -> TangaryDateUtil.yearStartEpochDay(selectedDate.year) to TangaryDateUtil.yearEndEpochDay(selectedDate.year)
            "SEMAINE" -> {
                val week = TangaryDateUtil.weekDaysFor(selectedDate)
                week.first().toEpochDay() to week.last().toEpochDay()
            }
            "JOUR" -> selectedDate.toEpochDay() to selectedDate.toEpochDay()
            else -> TangaryDateUtil.monthStartEpochDay(selectedDate.year, selectedDate.month) to
                TangaryDateUtil.monthEndEpochDay(selectedDate.year, selectedDate.month)
        }
    }

    val expandedOccurrences = remember(state.events, rangeBounds, searchQuery, state.selectedOrgId) {
        expandEvents(rangeBounds.first, rangeBounds.second).filter { (_, ev) ->
            val orgMatch = state.selectedOrgId == null || ev.organizationId == state.selectedOrgId
            val queryMatch = searchQuery.isBlank() ||
                ev.title.contains(searchQuery, ignoreCase = true) ||
                ev.category.contains(searchQuery, ignoreCase = true) ||
                ev.description.contains(searchQuery, ignoreCase = true)
            orgMatch && queryMatch
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingEvent = null
                    showEventDialog = true
                },
                containerColor = Emerald600,
                contentColor = PureWhite,
                modifier = Modifier.testTag("add_event_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Nouvel événement")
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
            // En-tête Calendrier + Navigation libre entre années
            item {
                ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onSelectYear(selectedDate.year - 1) },
                                modifier = Modifier.testTag("prev_year_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Année précédente")
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${TangaryDateUtil.monthNameFrench(selectedDate.month)} ${selectedDate.year}",
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.testTag("calendar_header_title")
                                )
                                Text(
                                    text = if (isLeap) "Année bissextile (366 jours)" else "Année civile (365 jours)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLeap) Emerald600 else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (selectedDate != today) {
                                    TextButton(
                                        onClick = { onSelectDate(today) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.testTag("calendar_today_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Today,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = Emerald600
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Aujourd'hui (${today.toFrenchShort()})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Emerald600
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { onSelectYear(selectedDate.year + 1) },
                                modifier = Modifier.testTag("next_year_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Année suivante")
                            }
                        }

                        // Modes d'affichage : Annuel, Mensuel, Hebdo, Jour
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "ANNUEL" to "Année",
                                "MOIS" to "Mois",
                                "SEMAINE" to "Semaine",
                                "JOUR" to "Jour"
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = viewMode == key,
                                    onClick = { viewMode = key },
                                    label = { Text(label) },
                                    modifier = Modifier.weight(1f).testTag("cal_mode_$key")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Rechercher un événement, catégorie...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Vue Annuelle (12 mois cliquables)
            if (viewMode == "ANNUEL") {
                item {
                    ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Vue Annuelle ${selectedDate.year}", style = MaterialTheme.typography.titleMedium)
                            (1..12).chunked(3).forEach { quarterMonths ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    quarterMonths.forEach { month ->
                                        val mStart = TangaryDateUtil.monthStartEpochDay(selectedDate.year, month)
                                        val mEnd = TangaryDateUtil.monthEndEpochDay(selectedDate.year, month)
                                        val count = expandEvents(mStart, mEnd).size
                                        val isCurrentMonth = selectedDate.month == month
                                        OutlinedCard(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    onSelectDate(TangaryDate(selectedDate.year, month, 1))
                                                    viewMode = "MOIS"
                                                },
                                            colors = CardDefaults.outlinedCardColors(
                                                containerColor = if (isCurrentMonth) Emerald50 else MaterialTheme.colorScheme.surface
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = TangaryDateUtil.monthNameFrench(month),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${TangaryDateUtil.daysInMonth(selectedDate.year, month)} j.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (count > 0) {
                                                    Badge(containerColor = Emerald600) {
                                                        Text("$count", color = PureWhite)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Vue Mensuelle (Grille grégorienne complète)
            if (viewMode == "MOIS") {
                item {
                    MonthlyCalendarGrid(
                        selectedDate = selectedDate,
                        today = today,
                        eventDays = expandedOccurrences.map { it.first.day }.toSet(),
                        onSelectDate = onSelectDate,
                        onPrevMonth = { onSelectDate(selectedDate.plusMonths(-1)) },
                        onNextMonth = { onSelectDate(selectedDate.plusMonths(1)) }
                    )
                }
            }

            // Vue Hebdomadaire
            if (viewMode == "SEMAINE") {
                item {
                    val weekDays = TangaryDateUtil.weekDaysFor(selectedDate)
                    ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            weekDays.forEach { dayDate ->
                                val isSel = dayDate == selectedDate
                                val isToday = dayDate == today
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectDate(dayDate) },
                                    color = when {
                                        isSel -> MidnightBlue800
                                        isToday -> Emerald50
                                        else -> SoftGray100.copy(alpha = 0.5f)
                                    },
                                    border = if (isToday && !isSel) BorderStroke(1.dp, Emerald600) else null
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = TangaryDateUtil.dayShortFrench(TangaryDateUtil.dayOfWeekIso(dayDate.year, dayDate.month, dayDate.day)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSel) Gold400 else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${dayDate.day}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isSel) PureWhite else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Liste des événements de la période / journée
            item {
                val dayFiltered = if (viewMode == "MOIS") {
                    expandedOccurrences.filter { it.first == selectedDate }
                } else {
                    expandedOccurrences
                }
                Text(
                    text = if (viewMode == "MOIS") "Événements du ${selectedDate.toFrenchShort()} (${dayFiltered.size})"
                    else "Événements de la période (${dayFiltered.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            val displayedList = if (viewMode == "MOIS") {
                expandedOccurrences.filter { it.first == selectedDate }
            } else {
                expandedOccurrences
            }

            if (displayedList.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Aucun événement",
                        message = "Appuyez sur + pour planifier un rendez-vous, une réunion ou un rappel récurrent.",
                        icon = Icons.Default.EventAvailable,
                        actionLabel = "Ajouter un événement",
                        onAction = {
                            editingEvent = null
                            showEventDialog = true
                        }
                    )
                }
            } else {
                items(displayedList, key = { (occDate, ev) -> "${ev.id}_${occDate.toEpochDay()}" }) { (occDate, ev) ->
                    val orgName = state.organizations.firstOrNull { it.id == ev.organizationId }?.name
                    ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(ev.colorHex))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${occDate.toFrenchShort()} • ${formatTime(ev.startTimeMinutes)} - ${formatTime(ev.endTimeMinutes)} • ${ev.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (orgName != null || ev.recurrenceRule != "AUCUNE") {
                                    Text(
                                        text = listOfNotNull(orgName, if (ev.recurrenceRule != "AUCUNE") "Récurrence : ${ev.recurrenceRule}" else null).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Emerald600
                                    )
                                }
                            }
                            IconButton(onClick = {
                                editingEvent = ev
                                showEventDialog = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Modifier l'événement")
                            }
                            IconButton(onClick = { eventToDelete = ev }) {
                                Icon(Icons.Default.Delete, contentDescription = "Supprimer l'événement", tint = SemanticError)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEventDialog) {
        EventEditorDialog(
            initialDate = selectedDate,
            existing = editingEvent,
            state = state,
            onSave = {
                onSaveEvent(it)
                showEventDialog = false
            },
            onDismiss = { showEventDialog = false }
        )
    }

    if (eventToDelete != null) {
        ConfirmDeleteDialog(
            message = "Supprimer l'événement « ${eventToDelete?.title} » ?",
            onConfirm = {
                eventToDelete?.let(onDeleteEvent)
                eventToDelete = null
            },
            onDismiss = { eventToDelete = null }
        )
    }
}

@Composable
private fun MonthlyCalendarGrid(
    selectedDate: TangaryDate,
    today: TangaryDate,
    eventDays: Set<Int>,
    onSelectDate: (TangaryDate) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    val daysInMonth = TangaryDateUtil.daysInMonth(selectedDate.year, selectedDate.month)
    val firstDow = TangaryDateUtil.dayOfWeekIso(selectedDate.year, selectedDate.month, 1) // 1..7
    val leadingBlanks = firstDow - 1
    val cells = List(leadingBlanks) { null } + (1..daysInMonth).toList()

    ElevatedCard(shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onPrevMonth) { Text("Mois préc.") }
                Text(
                    text = "${TangaryDateUtil.monthNameFrench(selectedDate.month)} ${selectedDate.year}",
                    style = MaterialTheme.typography.titleSmall
                )
                TextButton(onClick = onNextMonth) { Text("Mois suiv.") }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                (1..7).forEach { dow ->
                    Text(
                        text = TangaryDateUtil.dayShortFrench(dow),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            cells.chunked(7).forEach { weekRow ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (i in 0 until 7) {
                        val dayNum = weekRow.getOrNull(i)
                        if (dayNum == null) {
                            Spacer(modifier = Modifier.weight(1f).height(42.dp))
                        } else {
                            val isSelected = dayNum == selectedDate.day
                            val isToday = selectedDate.year == today.year &&
                                selectedDate.month == today.month &&
                                dayNum == today.day
                            val hasEvent = eventDays.contains(dayNum)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isSelected -> MidnightBlue800
                                            isToday -> Emerald50
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (isToday && !isSelected) {
                                            Modifier.border(1.dp, Emerald600, RoundedCornerShape(10.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable {
                                        onSelectDate(TangaryDate(selectedDate.year, selectedDate.month, dayNum))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$dayNum",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = when {
                                            isSelected -> PureWhite
                                            isToday -> Emerald700
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (hasEvent) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) Gold400 else Emerald600)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventEditorDialog(
    initialDate: TangaryDate,
    existing: EventEntity?,
    state: TangaryUiState,
    onSave: (EventEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var date by remember {
        mutableStateOf(existing?.let { TangaryDateUtil.fromEpochDay(it.dateEpochDay) } ?: initialDate)
    }
    var startHour by remember { mutableIntStateOf((existing?.startTimeMinutes ?: 540) / 60) }
    var category by remember { mutableStateOf(existing?.category ?: "Rendez-vous") }
    var recurrence by remember { mutableStateOf(existing?.recurrenceRule ?: "AUCUNE") }
    var selectedOrgId by remember { mutableStateOf(existing?.organizationId ?: state.selectedOrgId) }
    var selectedProjectId by remember { mutableStateOf(existing?.projectId) }
    var selectedColor by remember { mutableLongStateOf(existing?.colorHex ?: 0xFF0F8B6D) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouvel événement" else "Modifier l'événement") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titre *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("event_title_input")
                )
                DateStepperField(label = "Date de l'événement", date = date, onDateChange = { date = it })
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Heure de début : ${String.format("%02d:00", startHour)}", style = MaterialTheme.typography.bodyMedium)
                    Row {
                        IconButton(onClick = { startHour = (startHour - 1).coerceAtLeast(0) }) { Text("-") }
                        IconButton(onClick = { startHour = (startHour + 1).coerceAtMost(23) }) { Text("+") }
                    }
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Catégorie") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Récurrence", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("AUCUNE", "QUOTIDIEN", "HEBDOMADAIRE", "MENSUEL", "ANNUEL").take(3).forEach { r ->
                        FilterChip(selected = recurrence == r, onClick = { recurrence = r }, label = { Text(r.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("MENSUEL", "ANNUEL").forEach { r ->
                        FilterChip(selected = recurrence == r, onClick = { recurrence = r }, label = { Text(r.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description / Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            EventEntity(
                                id = existing?.id ?: 0L,
                                title = title.trim(),
                                description = description.trim(),
                                dateEpochDay = date.toEpochDay(),
                                startTimeMinutes = startHour * 60,
                                endTimeMinutes = (startHour + 1).coerceAtMost(23) * 60,
                                category = category.trim().ifEmpty { "Général" },
                                colorHex = selectedColor,
                                recurrenceRule = recurrence,
                                organizationId = selectedOrgId,
                                projectId = selectedProjectId
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_event_button")
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

private fun formatTime(minutes: Int): String = String.format("%02d:%02d", minutes / 60, minutes % 60)
