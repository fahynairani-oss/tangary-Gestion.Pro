package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.activation.OwnerContactConfig
import com.example.ui.components.TangaryChameleonEmblem
import com.example.ui.components.TangaryLogoVariant
import com.example.ui.theme.*

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCallConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                }
                Text("À PROPOS DE TANGARY GESTION.PRO", style = MaterialTheme.typography.titleLarge)
            }
        }

        // Identité visuelle Tangary + Déclinaisons
        item {
            ElevatedCard(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MidnightBlue800)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_tangary_emblem),
                        contentDescription = "Logo officiel TANGARY GESTION.PRO",
                        modifier = Modifier.size(92.dp).clip(RoundedCornerShape(22.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Text("TANGARY GESTION.PRO", style = MaterialTheme.typography.headlineSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                    Text("TANGARY GESTION.PRO – Observer. Organiser. Gérer. Évoluer.", style = MaterialTheme.typography.labelMedium, color = Gold400)
                    Text(
                        "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) • TANGARY GESTION.PRO",
                        style = MaterialTheme.typography.bodySmall,
                        color = Emerald100
                    )

                    HorizontalDivider(color = MidnightBlue600)
                    Text("Déclinaisons officielles du logo Tangary", style = MaterialTheme.typography.labelSmall, color = SoftGray200)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        TangaryChameleonEmblem(size = 42.dp, variant = TangaryLogoVariant.PRINCIPAL)
                        TangaryChameleonEmblem(size = 42.dp, variant = TangaryLogoVariant.LIGHT_BG)
                        TangaryChameleonEmblem(size = 42.dp, variant = TangaryLogoVariant.DARK_BG)
                        TangaryChameleonEmblem(size = 42.dp, variant = TangaryLogoVariant.MONOCHROME)
                    }
                }
            }
        }

        // Coordonnées du développeur (exactes selon cahier des charges)
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Identité du Développeur", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Nom de l'application : ${OwnerContactConfig.APP_DISPLAY_NAME}", style = MaterialTheme.typography.bodyMedium)
                    Text("Développeur : ${OwnerContactConfig.DEVELOPER_NAME}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MidnightBlue800)

                    HorizontalDivider()

                    // Email
                    FilledTonalButton(
                        onClick = {
                            val intent = OwnerContactConfig.buildEmailIntent("${OwnerContactConfig.APP_DISPLAY_NAME} - Contact")
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Email : ${OwnerContactConfig.EMAIL_ADDRESS}")
                    }

                    // Facebook (sans inventer d'URL de profil)
                    FilledTonalButton(
                        onClick = {
                            runCatching { context.startActivity(OwnerContactConfig.buildFacebookSearchIntent()) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Facebook : ${OwnerContactConfig.FACEBOOK_DISPLAY_NAME}")
                    }

                    // Téléphone (confirmation utilisateur obligatoire)
                    FilledTonalButton(
                        onClick = { showCallConfirm = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Téléphone mobile : ${OwnerContactConfig.MOBILE_DISPLAY}")
                    }

                    // WhatsApp (+261341922397)
                    Button(
                        onClick = {
                            runCatching { context.startActivity(OwnerContactConfig.buildWhatsAppIntent()) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = PureWhite),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("WhatsApp : ${OwnerContactConfig.MOBILE_DISPLAY} (${OwnerContactConfig.WHATSAPP_E164_DISPLAY})")
                    }
                }
            }
        }

        // Instructions d'installation & de sauvegarde/restauration
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Guide d'installation, Sauvegarde & Restauration", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "• Installation : Installez l'APK signé sur Android 7.0+ (API 24+). Aucune connexion Internet n'est requise.\n" +
                            "• Sauvegarde : Ouvrez Plus → Paramètres & Sécurité → Sauvegarde locale ou Exporter (.tangary), définissez un mot de passe robuste (AES-256-GCM).\n" +
                            "• Restauration : Choisissez « Restaurer depuis un fichier .tangary », sélectionnez l'archive et saisissez le mot de passe pour restaurer l'intégralité des 23 tables SQLite.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Mentions légales & Politique de confidentialité
        item {
            ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mentions légales & Confidentialité", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "TANGARY GESTION.PRO fonctionne à 100 % hors ligne sur l'appareil de son propriétaire unique. " +
                            "Aucune donnée financière, personnelle ou organisationnelle n'est transmise à un serveur distant ni partagée avec des tiers. " +
                            "Les codes PIN sont hachés via PBKDF2WithHmacSHA256 et les sauvegardes sont chiffrées localement en AES-256-GCM.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }

    if (showCallConfirm) {
        AlertDialog(
            onDismissRequest = { showCallConfirm = false },
            title = { Text("Confirmation d'appel") },
            text = { Text("Voulez-vous appeler le développeur ${OwnerContactConfig.DEVELOPER_NAME} au ${OwnerContactConfig.MOBILE_DISPLAY} ?") },
            confirmButton = {
                Button(onClick = {
                    showCallConfirm = false
                    runCatching { context.startActivity(OwnerContactConfig.buildDialIntent()) }
                }) { Text("Appeler") }
            },
            dismissButton = { TextButton(onClick = { showCallConfirm = false }) { Text("Annuler") } }
        )
    }
}
