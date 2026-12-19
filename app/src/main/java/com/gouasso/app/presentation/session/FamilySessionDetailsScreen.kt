package com.gouasso.app.presentation.session

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.domain.model.StatutSession
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.FamilyTopBar
import com.gouasso.app.presentation.components.PrimaryButton
import com.gouasso.app.presentation.components.SecondaryButton
import com.gouasso.app.presentation.components.StatusChip

@Composable
fun FamilySessionDetailsScreen(
    viewModel: FamilySessionDetailsViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    onNavigateToOtp: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BackHandler(onBack = onNavigateBack)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FamilyTopBar(
                title = "Détail de la séance",
                subtitle = "Compte rendu pédagogique (lecture seule)",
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
            when {
                state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                state.session == null -> {
                    AppCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .padding(16.dp)
                            .align(Alignment.Center)
                    ) {
                        Text(
                            text = state.errorMessage ?: "Séance introuvable.",
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SecondaryButton(text = "Réessayer", onClick = viewModel::loadSession)
                    }
                }
                else -> {
                    val session = state.session!!
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.matiere,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Élève : ${session.nomEnfant}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusChip(status = session.statut.libelle)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            DetailRow("Encadreur", state.encadreurName)
                            DetailRow("Date", session.dateSession.take(10))
                            DetailRow("Horaire", "${session.heureDebut} - ${session.heureFin}")
                            DetailRow("Lieu", session.lieu)
                            session.dureeEffectiveSecondes?.let { secs ->
                                val mins = secs / 60
                                DetailRow("Durée effective", "${mins} min")
                            }
                            session.dateValidation?.let { date ->
                                DetailRow("Validée le", date.take(10))
                            }
                        }

                        AppCard {
                            Text(
                                text = "Compte rendu pédagogique",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (
                                session.deroulementCours.isNullOrBlank() &&
                                session.notionsTravaillees.isNullOrBlank() &&
                                session.observationsPedagogiques.isNullOrBlank() &&
                                session.resume.isNullOrBlank()
                            ) {
                                Text(
                                    text = "L'encadreur n'a pas encore soumis de compte rendu pour cette séance.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                session.resume?.takeIf { it.isNotBlank() }?.let {
                                    SectionBlock("Résumé", it)
                                }
                                session.deroulementCours?.takeIf { it.isNotBlank() }?.let {
                                    SectionBlock("Déroulement du cours", it)
                                }
                                session.notionsTravaillees?.takeIf { it.isNotBlank() }?.let {
                                    SectionBlock("Notions travaillées", it)
                                }
                                session.niveauComprehension?.takeIf { it.isNotBlank() }?.let {
                                    SectionBlock("Niveau de compréhension", it)
                                }
                                session.observationsPedagogiques?.takeIf { it.isNotBlank() }?.let {
                                    SectionBlock("Observations pédagogiques", it)
                                }
                            }
                        }

                        if (session.statut == StatutSession.RESUME_SOUMIS) {
                            AppCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                                Text(
                                    text = "Validation parentale requise",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Après avoir lu le compte rendu, confirmez la réalisation de la séance grâce au code OTP sécurisé.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                PrimaryButton(
                                    text = "Valider par code OTP",
                                    icon = Icons.Default.VerifiedUser,
                                    onClick = { onNavigateToOtp(session.id) },
                                    modifier = Modifier.testTag("details_validate_otp_button")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SectionBlock(title: String, content: String) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = content,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
