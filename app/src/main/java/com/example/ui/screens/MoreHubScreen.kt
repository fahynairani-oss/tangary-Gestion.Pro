package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.TangaryHorizontalLogo
import com.example.ui.theme.*
import com.example.ui.viewmodel.TangaryUiState

private data class MoreMenuItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun MoreHubScreen(
    state: TangaryUiState,
    onNavigate: (String) -> Unit,
    onLockNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        MoreMenuItem(
            route = "planning",
            title = "Planification Financière & Plans d'Action",
            subtitle = "${state.annualBudgets.size} budget(s) • ${state.financialPlans.size} prévision(s) • ${state.actionPlans.size} plan(s)",
            icon = Icons.Default.RequestQuote,
            accent = Emerald600
        ),
        MoreMenuItem(
            route = "projects",
            title = "Gestion des Projets",
            subtitle = "${state.projects.size} projet(s) actif(s) • Activités & budgets",
            icon = Icons.Default.FolderSpecial,
            accent = MidnightBlue600
        ),
        MoreMenuItem(
            route = "directory",
            title = "Contacts, Réunions & Lieux",
            subtitle = "${state.contacts.size} contacts • ${state.meetings.size} réunions • ${state.locations.size} lieux",
            icon = Icons.Default.Groups,
            accent = Gold600
        ),
        MoreMenuItem(
            route = "notes",
            title = "Notes & Coffre Documentaire",
            subtitle = "${state.notes.size} notes • ${state.documents.size} documents locaux",
            icon = Icons.Default.Description,
            accent = Emerald700
        ),
        MoreMenuItem(
            route = "reports",
            title = "Rapports & Statistiques (PDF, XLSX, CSV)",
            subtitle = "Bilans mensuels, trimestriels, annuels & graphiques",
            icon = Icons.Default.BarChart,
            accent = MidnightBlue800
        ),
        MoreMenuItem(
            route = "settings",
            title = "Paramètres, Sécurité & Sauvegardes",
            subtitle = "Code PIN, biométrie, chiffrement AES-256, audit",
            icon = Icons.Default.Security,
            accent = SemanticInfo
        ),
        MoreMenuItem(
            route = "updates",
            title = "Mises à jour de l'application",
            subtitle = "Vérification en ligne configurable, APK local & continuité des données",
            icon = Icons.Default.SystemUpdate,
            accent = Emerald600
        ),
        MoreMenuItem(
            route = "about",
            title = "À propos de TANGARY GESTION.PRO",
            subtitle = "Développeur HERILANTO TIANA RAKOTONDRAY • Guide & Mentions",
            icon = Icons.Default.Info,
            accent = Gold500
        )
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MidnightBlue800)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TangaryHorizontalLogo(darkBackground = true, showMotto = true)
                    FilledTonalIconButton(onClick = onLockNow) {
                        Icon(Icons.Default.Lock, contentDescription = "Verrouiller", tint = Gold400)
                    }
                }
            }
        }

        items(items, key = { it.route }) { item ->
            ElevatedCard(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(item.route) }
                    .testTag("more_item_${item.route}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = item.accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(item.icon, contentDescription = null, tint = item.accent)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        }
    }
}
