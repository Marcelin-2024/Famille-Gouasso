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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.PrimaryButton
import com.gouasso.app.presentation.components.SecondaryButton
import com.gouasso.app.presentation.connexion.AuthUiEvent
import com.gouasso.app.presentation.connexion.AuthViewModel
import com.gouasso.app.presentation.connexion.GoogleTokenResult
import com.gouasso.app.presentation.connexion.requestInteractiveGoogleIdToken
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreenSuivante(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    onNavigateToLogin: () -> Unit = {},
    onRegisterSuccess: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onNavigateBack)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Inscription Famille (2/2)") },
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
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Finalisez la création de votre espace Famille en liant votre compte Google.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                AppCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Text(
                        text = "Récapitulatif de votre profil",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Parent : ${state.prenom} ${state.nom}".trim(),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (state.telephone.isNotBlank()) {
                        Text(
                            text = "Téléphone : ${state.telephone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.localisation.isNotBlank()) {
                        Text(
                            text = "Ville / Commune : ${state.localisation}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.adresse.isNotBlank()) {
                        Text(
                            text = "Adresse : ${state.adresse}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

                PrimaryButton(
                    text = "Créer mon espace avec Google",
                    onClick = {
                        viewModel.onEvent(AuthUiEvent.OnClearMessages)
                        viewModel.onEvent(AuthUiEvent.OnAuthLoading(true))
                        scope.launch {
                            when (val res = requestInteractiveGoogleIdToken(context)) {
                                is GoogleTokenResult.Success -> {
                                    viewModel.onEvent(
                                        AuthUiEvent.OnCompleteRegistrationWithGoogleToken(
                                            idToken = res.idToken,
                                            onSuccess = onRegisterSuccess
                                        )
                                    )
                                }
                                is GoogleTokenResult.Cancelled -> {
                                    viewModel.onEvent(AuthUiEvent.OnAuthLoading(false))
                                }
                                is GoogleTokenResult.NoCredential -> {
                                    viewModel.onEvent(
                                        AuthUiEvent.OnAuthError(
                                            "Aucun compte Google disponible sur cet appareil."
                                        )
                                    )
                                }
                                is GoogleTokenResult.Error -> {
                                    viewModel.onEvent(AuthUiEvent.OnAuthError(res.message))
                                }
                            }
                        }
                    },
                    isLoading = state.isLoading,
                    modifier = Modifier.testTag("register_google_button")
                )

                SecondaryButton(
                    text = "Retour à la connexion",
                    onClick = onNavigateToLogin,
                    enabled = !state.isLoading
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
