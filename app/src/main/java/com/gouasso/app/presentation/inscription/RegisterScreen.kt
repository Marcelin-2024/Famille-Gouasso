package com.gouasso.app.presentation.inscription

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.PrimaryButton
import com.gouasso.app.presentation.components.SecondaryButton
import com.gouasso.app.presentation.connexion.AuthUiEvent
import com.gouasso.app.presentation.connexion.AuthViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    onNavigateToNextStep: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler(onBack = onNavigateBack)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Inscription Famille (1/2)") },
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Créez votre profil parent pour enregistrer vos enfants, trouver un encadreur qualifié et suivre les séances.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = state.nom,
                    onValueChange = { viewModel.onEvent(AuthUiEvent.OnNomChanged(it)) },
                    label = { Text("Nom du parent *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_nom_input")
                )

                OutlinedTextField(
                    value = state.prenom,
                    onValueChange = { viewModel.onEvent(AuthUiEvent.OnPrenomChanged(it)) },
                    label = { Text("Prénom du parent *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_prenom_input")
                )

                OutlinedTextField(
                    value = state.telephone,
                    onValueChange = { viewModel.onEvent(AuthUiEvent.OnTelephoneChanged(it)) },
                    label = { Text("Téléphone (optionnel)") },
                    placeholder = { Text("Ex: +225 07 00 00 00 00") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_phone_input")
                )

                OutlinedTextField(
                    value = state.localisation,
                    onValueChange = { viewModel.onEvent(AuthUiEvent.OnLocalisationChanged(it)) },
                    label = { Text("Ville / Commune (optionnel)") },
                    placeholder = { Text("Ex: Abidjan, Cocody") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_location_input")
                )

                OutlinedTextField(
                    value = state.adresse,
                    onValueChange = { viewModel.onEvent(AuthUiEvent.OnAdresseChanged(it)) },
                    label = { Text("Adresse du domicile (optionnel)") },
                    placeholder = { Text("Ex: Riviera Palmeraie, Rue des Jardins") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_address_input")
                )

                state.errorMessage?.let { err ->
                    AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                PrimaryButton(
                    text = "Continuer",
                    onClick = { viewModel.onEvent(AuthUiEvent.OnValidateStep1(onNavigateToNextStep)) },
                    enabled = !state.isLoading,
                    modifier = Modifier.testTag("register_next_button")
                )

                SecondaryButton(
                    text = "Déjà un compte ? Connexion",
                    onClick = onNavigateBack,
                    enabled = !state.isLoading
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
