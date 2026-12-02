package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.core.security.SecurityManager
import com.example.core.security.SecuritySettings
import com.example.ui.theme.*

@Composable
fun LockScreen(
    securitySettings: SecuritySettings,
    errorMessage: String?,
    onSetupPin: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onBiometricUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricSupported = remember(activity) {
        activity != null && SecurityManager.isBiometricAvailable(activity)
    }

    var pinInput by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var setupStep by remember { mutableIntStateOf(1) } // 1 = saisir, 2 = confirmer
    var localError by remember { mutableStateOf<String?>(null) }

    val isSetupMode = !securitySettings.isPinConfigured

    LaunchedEffect(isSetupMode, securitySettings.biometricEnabled) {
        if (!isSetupMode && securitySettings.biometricEnabled && activity != null && biometricSupported) {
            SecurityManager.authenticateBiometric(
                activity = activity,
                onSuccess = onBiometricUnlock,
                onError = { /* repli sur PIN */ }
            )
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MidnightBlue900
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Identité Tangary
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(8.dp))
                Image(
                    painter = painterResource(id = R.drawable.img_tangary_emblem),
                    contentDescription = "Logo officiel TANGARY GESTION.PRO",
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(22.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "TANGARY GESTION.PRO",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite
                )
                Text(
                    text = "Observer. Organiser. Gérer. Évoluer.",
                    style = MaterialTheme.typography.labelMedium,
                    color = Gold400
                )
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightBlue700
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isSetupMode) Icons.Default.Shield else Icons.Default.Lock,
                            contentDescription = null,
                            tint = Emerald500,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                isSetupMode && setupStep == 1 -> "Créer votre code PIN propriétaire (4 à 6 chiffres)"
                                isSetupMode && setupStep == 2 -> "Confirmer votre code PIN propriétaire"
                                else -> "Accès réservé au Propriétaire Unique"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite
                        )
                    }
                }
            }

            // Indicateurs de PIN
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val activeLength = if (isSetupMode && setupStep == 2) confirmPin.length else pinInput.length
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(6) { idx ->
                        val filled = idx < activeLength
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        filled -> Gold400
                                        idx < 4 -> MidnightBlue600
                                        else -> MidnightBlue700.copy(alpha = 0.6f)
                                    }
                                )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                val displayedErr = localError ?: errorMessage
                if (displayedErr != null) {
                    Text(
                        text = displayedErr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        text = "100 % hors ligne • Chiffrement Android Keystore",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftGray200
                    )
                }
            }

            // Pavé numérique
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        row.forEach { digit ->
                            PinDigitButton(digit = digit) {
                                localError = null
                                if (isSetupMode && setupStep == 2) {
                                    if (confirmPin.length < 6) confirmPin += digit
                                } else {
                                    if (pinInput.length < 6) {
                                        pinInput += digit
                                        if (!isSetupMode && pinInput.length >= 4 && pinInput.length == 6) {
                                            if (!onVerifyPin(pinInput)) {
                                                pinInput = ""
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Biométrie ou vide
                    if (!isSetupMode && securitySettings.biometricEnabled && activity != null && biometricSupported) {
                        FilledTonalIconButton(
                            onClick = {
                                SecurityManager.authenticateBiometric(
                                    activity = activity,
                                    onSuccess = onBiometricUnlock,
                                    onError = { msg -> localError = msg }
                                )
                            },
                            modifier = Modifier.size(66.dp).testTag("biometric_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Emerald600.copy(alpha = 0.25f),
                                contentColor = Emerald500
                            )
                        ) {
                            Icon(Icons.Default.Fingerprint, contentDescription = "Déverrouiller par biométrie", modifier = Modifier.size(30.dp))
                        }
                    } else {
                        Spacer(modifier = Modifier.size(66.dp))
                    }

                    PinDigitButton(digit = "0") {
                        localError = null
                        if (isSetupMode && setupStep == 2) {
                            if (confirmPin.length < 6) confirmPin += "0"
                        } else {
                            if (pinInput.length < 6) pinInput += "0"
                        }
                    }

                    FilledTonalIconButton(
                        onClick = {
                            if (isSetupMode && setupStep == 2) {
                                if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                            } else {
                                if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                            }
                        },
                        modifier = Modifier.size(66.dp).testTag("pin_backspace_button"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MidnightBlue700,
                            contentColor = PureWhite
                        )
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Effacer")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = {
                        localError = null
                        if (isSetupMode) {
                            if (setupStep == 1) {
                                if (pinInput.length < 4) {
                                    localError = "Saisissez au moins 4 chiffres."
                                } else {
                                    setupStep = 2
                                }
                            } else {
                                if (confirmPin == pinInput) {
                                    onSetupPin(pinInput)
                                } else {
                                    localError = "Les deux codes PIN ne correspondent pas."
                                    confirmPin = ""
                                    setupStep = 1
                                    pinInput = ""
                                }
                            }
                        } else {
                            if (pinInput.length < 4) {
                                localError = "Entrez votre code PIN (4 à 6 chiffres)."
                            } else if (!onVerifyPin(pinInput)) {
                                pinInput = ""
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Emerald600,
                        contentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pin_submit_button")
                ) {
                    Text(
                        text = when {
                            isSetupMode && setupStep == 1 -> "Continuer"
                            isSetupMode && setupStep == 2 -> "Valider et accéder"
                            else -> "Déverrouiller"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun PinDigitButton(
    digit: String,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MidnightBlue700,
            contentColor = PureWhite
        ),
        modifier = Modifier
            .size(66.dp)
            .testTag("pin_digit_$digit")
    ) {
        Text(
            text = digit,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}
