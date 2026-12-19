package com.gouasso.app.presentation.session

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.FamilyTopBar
import com.gouasso.app.presentation.components.PrimaryButton
import com.gouasso.app.presentation.components.SecondaryButton

@Composable
fun FamilySessionOtpScreen(
    viewModel: FamilySessionOtpViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BackHandler(onBack = onNavigateBack)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FamilyTopBar(
                title = "Validation OTP",
                subtitle = "Confirmation sécurisée de la séance",
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (state.isValidated) {
                        AppCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Séance validée",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Séance validée !",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = state.infoMessage ?: "Merci d'avoir confirmé la réalisation de cette séance.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                PrimaryButton(
                                    text = "Retour au suivi",
                                    onClick = onNavigateBack,
                                    modifier = Modifier.testTag("otp_validated_back_button")
                                )
                            }
                        }
                    } else {
                        state.session?.let { session ->
                            AppCard {
                                Text(
                                    text = "${session.matiere} • ${session.nomEnfant}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${session.dateSession.take(10)} • ${session.heureDebut} - ${session.heureFin}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        AppCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Sécurité renforcée côté serveur",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Le code à 6 chiffres est vérifié par le serveur sécurisé (SHA-256), expire après 15 minutes, est à usage unique et limité à 5 tentatives.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        state.infoMessage?.let { msg ->
                            AppCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(
                                    text = msg,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        state.errorMessage?.let { err ->
                            AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                                Text(
                                    text = err,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        OutlinedTextField(
                            value = state.otpCode,
                            onValueChange = viewModel::onOtpChanged,
                            label = { Text("Code OTP à 6 chiffres") },
                            placeholder = { Text("123456") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("family_otp_code_input")
                        )

                        PrimaryButton(
                            text = "Valider la séance",
                            icon = Icons.Default.VerifiedUser,
                            isLoading = state.isValidating,
                            onClick = viewModel::validateOtp,
                            modifier = Modifier.testTag("family_otp_validate_button")
                        )

                        SecondaryButton(
                            text = if (state.isSendingOtp) "Envoi en cours..." else "Recevoir / renvoyer le code par e-mail",
                            icon = Icons.Default.MarkEmailRead,
                            enabled = !state.isSendingOtp && !state.isValidating,
                            onClick = viewModel::sendOtpCode,
                            modifier = Modifier.testTag("family_otp_resend_button")
                        )
                    }
                }
            }
        }
    }
}
