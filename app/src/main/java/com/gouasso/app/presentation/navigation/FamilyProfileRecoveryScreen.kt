package com.gouasso.app.presentation.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gouasso.app.domain.repository.OnboardingProfile
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.PrimaryButton
import com.gouasso.app.presentation.components.SecondaryButton

@Composable
fun FamilyProfileRecoveryScreen(
    state: RoleCheckState.ProfileIncomplete,
    onRetry: (OnboardingProfile?) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val initial = state.pendingProfile
    var prenom by remember(initial) { mutableStateOf(initial?.prenom.orEmpty()) }
    var nom by remember(initial) { mutableStateOf(initial?.nom.orEmpty()) }
    var telephone by remember(initial) { mutableStateOf(initial?.telephone.orEmpty()) }
    var localisation by remember(initial) { mutableStateOf((initial?.localisation ?: initial?.bio).orEmpty()) }
    var adresse by remember(initial) { mutableStateOf(initial?.adresse.orEmpty()) }
    var localError by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.CloudSync,
                    contentDescription = "Synchronisation profil famille",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )

                Text(
                    text = state.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }

                Text(
                    text = "Votre compte d'authentification est bien conservé. Vérifiez vos informations ci-dessous puis relancez uniquement l'enregistrement du profil Firestore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                OutlinedTextField(
                    value = prenom,
                    onValueChange = {
                        prenom = it
                        localError = null
                    },
                    label = { Text("Prénom") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_prenom_input")
                )

                OutlinedTextField(
                    value = nom,
                    onValueChange = {
                        nom = it
                        localError = null
                    },
                    label = { Text("Nom") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_nom_input")
                )

                OutlinedTextField(
                    value = telephone,
                    onValueChange = { telephone = it },
                    label = { Text("Téléphone (optionnel)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_phone_input")
                )

                OutlinedTextField(
                    value = localisation,
                    onValueChange = { localisation = it },
                    label = { Text("Ville / Commune (optionnel)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_city_input")
                )

                OutlinedTextField(
                    value = adresse,
                    onValueChange = { adresse = it },
                    label = { Text("Adresse du domicile (optionnel)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_address_input")
                )

                localError?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                PrimaryButton(
                    text = "Réessayer l'enregistrement",
                    onClick = {
                        val hasAnyText = prenom.isNotBlank() || nom.isNotBlank() ||
                            telephone.isNotBlank() || localisation.isNotBlank() || adresse.isNotBlank()
                        if (hasAnyText && (prenom.isBlank() || nom.isBlank())) {
                            localError = "Veuillez renseigner à la fois votre prénom et votre nom."
                        } else {
                            val profile = if (hasAnyText) {
                                OnboardingProfile(
                                    nom = nom.trim(),
                                    prenom = prenom.trim(),
                                    telephone = telephone.trim().ifBlank { null },
                                    localisation = localisation.trim().ifBlank { null },
                                    adresse = adresse.trim().ifBlank { null }
                                )
                            } else {
                                null
                            }
                            onRetry(profile)
                        }
                    },
                    modifier = Modifier.testTag("retry_family_profile_button")
                )

                SecondaryButton(
                    text = "Changer de compte",
                    onClick = onLogout,
                    modifier = Modifier.testTag("recovery_logout_button")
                )
            }
        }
    }
}
