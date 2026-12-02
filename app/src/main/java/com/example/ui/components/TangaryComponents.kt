package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.currency.AriaryFormatter
import com.example.core.date.TangaryDate
import com.example.core.date.TangaryDateUtil
import com.example.data.local.entity.OrganizationEntity
import com.example.ui.theme.*

@Composable
fun OrganizationChipRow(
    organizations: List<OrganizationEntity>,
    selectedOrgId: Long?,
    includeGlobalOption: Boolean,
    onSelectOrg: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (includeGlobalOption) {
            FilterChip(
                selected = selectedOrgId == null,
                onClick = { onSelectOrg(null) },
                label = { Text("Vue Globale Consolidée") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Business,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("org_filter_global")
            )
        }
        organizations.forEach { org ->
            val selected = selectedOrgId == org.id
            FilterChip(
                selected = selected,
                onClick = { onSelectOrg(org.id) },
                label = { Text(org.name) },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(org.colorHex))
                    )
                },
                modifier = Modifier.testTag("org_filter_${org.code.lowercase()}")
            )
        }
    }
}

@Composable
fun StatKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String = "Confirmer la suppression",
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = SemanticError) },
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = SemanticError),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text("Supprimer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@Composable
fun EmptyStateCard(
    title: String,
    message: String,
    icon: ImageVector = Icons.Outlined.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                FilledTonalButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun AriaryAmountField(
    valueText: String,
    onValueChange: (String) -> Unit,
    label: String = "Montant (Ar / MGA)",
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = valueText,
        onValueChange = { raw ->
            val filtered = raw.filter { it.isDigit() }
            onValueChange(filtered)
        },
        label = { Text(label) },
        suffix = { Text("Ar") },
        supportingText = {
            val parsed = AriaryFormatter.parseToLong(valueText)
            if (parsed != null) {
                Text(AriaryFormatter.format(parsed))
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun DateStepperField(
    label: String,
    date: TangaryDate,
    onDateChange: (TangaryDate) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = Emerald600)
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = date.toFrenchLong(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Année
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onDateChange(date.plusYears(-1)) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Remove, contentDescription = "Année précédente", modifier = Modifier.size(16.dp))
                    }
                    Text("${date.year}", style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { onDateChange(date.plusYears(1)) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "Année suivante", modifier = Modifier.size(16.dp))
                    }
                }
                // Mois
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onDateChange(date.plusMonths(-1)) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Remove, contentDescription = "Mois précédent", modifier = Modifier.size(16.dp))
                    }
                    Text(TangaryDateUtil.monthNameShortFrench(date.month), style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { onDateChange(date.plusMonths(1)) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "Mois suivant", modifier = Modifier.size(16.dp))
                    }
                }
                // Jour
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onDateChange(date.plusDays(-1)) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Remove, contentDescription = "Jour précédent", modifier = Modifier.size(16.dp))
                    }
                    Text("${date.day}", style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { onDateChange(date.plusDays(1)) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "Jour suivant", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

data class BarSeriesItem(
    val label: String,
    val primaryValue: Long,
    val secondaryValue: Long
)

@Composable
fun TangaryDualBarChart(
    items: List<BarSeriesItem>,
    primaryLabel: String,
    secondaryLabel: String,
    primaryColor: Color = Emerald600,
    secondaryColor: Color = Gold500,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(primaryColor))
                Text(primaryLabel, style = MaterialTheme.typography.labelMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(secondaryColor))
                Text(secondaryLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (items.isEmpty()) {
            Text("Aucune donnée graphique.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return
        }

        val maxVal = items.maxOf { maxOf(it.primaryValue, it.secondaryValue) }.coerceAtLeast(1L)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val count = items.size
            val groupWidth = size.width / count
            val barWidth = (groupWidth * 0.28f).coerceAtMost(28.dp.toPx())
            val chartHeight = size.height - 12f

            items.forEachIndexed { idx, item ->
                val centerX = idx * groupWidth + groupWidth / 2f
                val h1 = (item.primaryValue.toFloat() / maxVal.toFloat()) * chartHeight
                val h2 = (item.secondaryValue.toFloat() / maxVal.toFloat()) * chartHeight

                drawRoundRect(
                    color = primaryColor,
                    topLeft = Offset(centerX - barWidth - 3f, size.height - h1),
                    size = Size(barWidth, h1.coerceAtLeast(3f)),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = secondaryColor,
                    topLeft = Offset(centerX + 3f, size.height - h2),
                    size = Size(barWidth, h2.coerceAtLeast(3f)),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            items.forEach { item ->
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
