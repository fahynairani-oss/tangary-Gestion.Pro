package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.activation.ActivationState
import com.example.core.activation.OwnerContactConfig
import com.example.ui.theme.*

@Composable
fun ActivationScreen(
    activationState: ActivationState,
    errorMessage: String?,
    statusMessage: String?,
    onActivateWithKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var licenseInput by remember { mutableStateOf("") }
    var localFeedback by remember { mutableStateOf<String?>(null) }
    var showCallConfirm by remember { mutableStateOf(false) }

    val requestMessage = remember(activationState.installId, activationState.deviceFingerprint) {
        OwnerContactConfig.buildActivationRequestMessage(
            installId = activationState.installId,
            deviceFingerprint = activationState.deviceFingerprint,
            appId = BuildConfig.APPLICATION_ID
        )
    }

    fun copyToClipboard(label: String, text: String, feedback: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        localFeedback = feedback
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MidnightBlue900
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(MidnightBlue900, MidnightBlue800, MidnightBlue900)
                    )
                )
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // En-tête officiel Tangary
                Image(
                    painter = painterResource(id = R.drawable.img_tangary_emblem),
                    contentDescription = "Logo officiel TANGARY GESTION.PRO",
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.5.dp, Gold400.copy(alpha = 0.7f), RoundedCornerShape(22.dp)),
                    contentScale = ContentScale.Crop
                )

                Text(
                    text = "TANGARY GESTION.PRO",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Observer. Organiser. Gérer. Évoluer.",
                    style = MaterialTheme.typography.labelMedium,
                    color = Gold400,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Gold500.copy(alpha = 0.16f),
                    modifier = Modifier.border(
                        1.dp,
                        Gold400.copy(alpha = 0.45f),
                        RoundedCornerShape(14.dp)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = Gold400,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Activation requise • Licence permanente liée à ce téléphone",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = PureWhite
                        )
                    }
                }

                // Carte 1 : Identifiant d'installation + Empreinte matérielle Android Keystore
                ElevatedCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = MidnightBlue800),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "1. Votre identifiant unique d'installation",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Gold400
                        )
                        Text(
                            text = "Transmettez votre ID d'installation et l'empreinte de sécurité de ce téléphone au propriétaire afin de recevoir votre clé d'activation personnelle.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftGray200
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MidnightBlue900,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "ID D'INSTALLATION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald100
                                )
                                Text(
                                    text = activationState.installId.ifBlank { "Génération en cours…" },
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = PureWhite,
                                    modifier = Modifier.testTag("activation_install_id_text")
                                )
                                HorizontalDivider(color = MidnightBlue700)
                                Text(
                                    text = "EMPREINTE CLÉ TÉLÉPHONE (SHA-256)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald100
                                )
                                Text(
                                    text = activationState.deviceFingerprint.ifBlank { "Génération Keystore…" },
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = Gold400,
                                    modifier = Modifier.testTag("activation_device_fp_text")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    copyToClipboard(
                                        "ID Installation Tangary",
                                        activationState.installId,
                                        "ID d'installation copié : ${activationState.installId}"
                                    )
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_install_id_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copier mon ID")
                            }
                            Button(
                                onClick = {
                                    copyToClipboard(
                                        "Demande activation Tangary",
                                        requestMessage,
                                        "Demande complète (ID + empreinte) copiée."
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Emerald600,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_activation_request_button")
                            ) {
                                Icon(Icons.Default.CopyAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tout copier")
                            }
                        }
                    }
                }

                // Carte 2 : Contacter le propriétaire
                ElevatedCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = MidnightBlue800),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "2. Contacter le propriétaire officiel",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Gold400
                        )
                        Text(
                            text = "Propriétaire : ${OwnerContactConfig.DEVELOPER_NAME}\nMobile / WhatsApp : ${OwnerContactConfig.MOBILE_DISPLAY} (${OwnerContactConfig.WHATSAPP_E164_DISPLAY})",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite
                        )

                        Button(
                            onClick = {
                                val intent = OwnerContactConfig.buildWhatsAppIntent(requestMessage)
                                runCatching { context.startActivity(intent) }.onFailure {
                                    copyToClipboard(
                                        "Demande WhatsApp Tangary",
                                        requestMessage,
                                        "WhatsApp indisponible : demande copiée dans le presse-papiers."
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Emerald600,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("contact_whatsapp_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Envoyer par WhatsApp (${OwnerContactConfig.MOBILE_DISPLAY})")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    val intent = OwnerContactConfig.buildSmsIntent(requestMessage)
                                    runCatching { context.startActivity(intent) }.onFailure {
                                        copyToClipboard(
                                            "Demande SMS Tangary",
                                            requestMessage,
                                            "Application SMS indisponible : demande copiée."
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("contact_sms_button")
                            ) {
                                Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SMS")
                            }
                            FilledTonalButton(
                                onClick = { showCallConfirm = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("contact_call_button")
                            ) {
                                Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Appeler")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    copyToClipboard(
                                        "Demande Facebook Tangary",
                                        requestMessage,
                                        "Demande copiée. Collez-la sur Facebook pour ${OwnerContactConfig.FACEBOOK_DISPLAY_NAME}."
                                    )
                                    runCatching {
                                        context.startActivity(OwnerContactConfig.buildFacebookSearchIntent())
                                    }
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("contact_facebook_button")
                            ) {
                                Icon(Icons.Default.PersonSearch, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Facebook")
                            }
                            OutlinedButton(
                                onClick = {
                                    val shareIntent = OwnerContactConfig.buildShareTextIntent(
                                        context,
                                        requestMessage,
                                        "Envoyer ma demande d'activation"
                                    )
                                    runCatching { context.startActivity(shareIntent) }
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("share_install_id_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Partager")
                            }
                        }
                    }
                }

                // Carte 3 : Saisie et validation de la clé d'activation
                ElevatedCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = MidnightBlue800),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "3. Activer avec votre clé personnelle",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Gold400
                        )
                        OutlinedTextField(
                            value = licenseInput,
                            onValueChange = {
                                licenseInput = it
                                localFeedback = null
                            },
                            label = { Text("Clé d'activation signée (TNG1....)") },
                            placeholder = { Text("Collez ici la clé reçue du propriétaire") },
                            minLines = 3,
                            maxLines = 5,
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = PureWhite
                            ),
                            trailingIcon = {
                                if (licenseInput.isNotEmpty()) {
                                    IconButton(onClick = { licenseInput = "" }) {
                                        Icon(
                                            Icons.Default.Clear,
                                            contentDescription = "Effacer la clé",
                                            tint = SoftGray200
                                        )
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Emerald500,
                                unfocusedBorderColor = MidnightBlue600,
                                focusedLabelColor = Gold400,
                                unfocusedLabelColor = SoftGray200,
                                cursorColor = Gold400
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("activation_key_input")
                        )

                        val displayedError = errorMessage ?: activationState.statusMessage
                        if (!displayedError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = displayedError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.testTag("activation_error_text")
                                    )
                                }
                            }
                        }

                        val infoMsg = localFeedback ?: statusMessage
                        if (!infoMsg.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Emerald600.copy(alpha = 0.24f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Emerald500,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = infoMsg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PureWhite
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                localFeedback = null
                                onActivateWithKey(licenseInput)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Gold500,
                                contentColor = MidnightBlue900
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("activate_app_button")
                        ) {
                            Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Activer l'application",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                Text(
                    text = "Vérification 100 % hors ligne (ECDSA P-256 + Android Keystore)\nUn seul téléphone par licence • Licence permanente sans expiration",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftGray200,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        }
    }

    if (showCallConfirm) {
        AlertDialog(
            onDismissRequest = { showCallConfirm = false },
            title = { Text("Confirmation d'appel") },
            text = {
                Text("Voulez-vous appeler le propriétaire ${OwnerContactConfig.DEVELOPER_NAME} au ${OwnerContactConfig.MOBILE_DISPLAY} pour obtenir votre clé d'activation ?")
            },
            confirmButton = {
                Button(onClick = {
                    showCallConfirm = false
                    runCatching { context.startActivity(OwnerContactConfig.buildDialIntent()) }
                }) { Text("Appeler") }
            },
            dismissButton = {
                TextButton(onClick = { showCallConfirm = false }) { Text("Annuler") }
            }
        )
    }
}
