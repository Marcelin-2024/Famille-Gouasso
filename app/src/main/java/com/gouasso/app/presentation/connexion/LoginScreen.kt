package com.gouasso.app.presentation.connexion

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.R
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.PrimaryButton
import com.gouasso.app.presentation.components.SecondaryButton
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
    onNavigateToRegister: () -> Unit = {},
    onLoginSuccess: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (!viewModel.isLoggedIn) {
            when (val silent = requestSilentGoogleIdToken(context)) {
                is GoogleTokenResult.Success -> {
                    viewModel.onEvent(
                        AuthUiEvent.OnGoogleSignInToken(
                            idToken = silent.idToken,
                            onSuccess = onLoginSuccess
                        )
                    )
                }
                else -> Unit
            }
        }
    }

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
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Image(
                    painter = painterResource(id = R.drawable.gouasso_parents_logo),
                    contentDescription = "Logo Gouasso Famille",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(112.dp)
                        .clip(RoundedCornerShape(24.dp))
                )

                Text(
                    text = "Gouasso Famille",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Trouvez des encadreurs de confiance, organisez les séances et suivez les progrès de vos enfants.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                AppCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Text(
                        text = "Espace réservé aux parents et familles",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Nouveau sur Gouasso ? Créez votre profil Famille en quelques instants, puis liez votre compte Google. Les comptes Encadreur ne peuvent pas accéder à cet espace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                state.infoMessage?.let { info ->
                    AppCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            text = info,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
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

                Spacer(modifier = Modifier.height(4.dp))

                PrimaryButton(
                    text = "Continuer avec Google",
                    onClick = {
                        viewModel.onEvent(AuthUiEvent.OnClearMessages)
                        viewModel.onEvent(AuthUiEvent.OnAuthLoading(true))
                        scope.launch {
                            when (val res = requestInteractiveGoogleIdToken(context)) {
                                is GoogleTokenResult.Success -> {
                                    viewModel.onEvent(
                                        AuthUiEvent.OnGoogleSignInToken(
                                            idToken = res.idToken,
                                            onSuccess = onLoginSuccess
                                        )
                                    )
                                }
                                is GoogleTokenResult.Cancelled -> {
                                    viewModel.onEvent(AuthUiEvent.OnAuthLoading(false))
                                }
                                is GoogleTokenResult.NoCredential -> {
                                    viewModel.onEvent(
                                        AuthUiEvent.OnAuthError(
                                            "Aucun compte Google disponible sur cet appareil. Ajoutez un compte Google dans les paramètres Android."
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
                    modifier = Modifier.testTag("login_google_button")
                )

                SecondaryButton(
                    text = "Créer un compte Famille",
                    onClick = {
                        viewModel.onEvent(AuthUiEvent.OnClearMessages)
                        onNavigateToRegister()
                    },
                    enabled = !state.isLoading,
                    modifier = Modifier.testTag("login_register_button")
                )
            }
        }
    }
}
