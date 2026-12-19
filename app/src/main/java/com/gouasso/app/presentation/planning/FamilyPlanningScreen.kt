package com.gouasso.app.presentation.planning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.domain.model.DemandePlanning
import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.StatutDemande
import com.gouasso.app.domain.model.StatutSession
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.FamilyTopBar
import com.gouasso.app.presentation.components.FilterChipGroup
import com.gouasso.app.presentation.components.PrimaryButton
import com.gouasso.app.presentation.components.SecondaryButton
import com.gouasso.app.presentation.components.StatusChip

@Composable
fun FamilyPlanningScreen(
    modifier: Modifier = Modifier,
    viewModel: FamilyPlanningViewModel = hiltViewModel(),
    onNavigateToAddPlanning: (String?) -> Unit = {},
    onNavigateToSessionDetails: (String) -> Unit = {},
    onNavigateToSessionOtp: (String) -> Unit = {},
    onNavigateToNotifications: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var cancelTarget by remember { mutableStateOf<DemandePlanning?>(null) }

    cancelTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("Annuler la proposition") },
            text = {
                Text("Souhaitez-vous annuler la demande pour ${target.matiere} (${target.libelleJour} ${target.heureDebut}) ?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.cancelPlanningProposal(target.id)
                        cancelTarget = null
                    },
                    modifier = Modifier.testTag("confirm_cancel_planning_proposal_button")
                ) {
                    Text("Annuler la demande", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) {
                    Text("Fermer")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FamilyTopBar(
                title = "Planning & suivi",
                subtitle = "Séances confirmées et comptes rendus",
                hasUnreadNotifications = state.unreadNotificationsCount > 0,
                onNotificationClick = onNavigateToNotifications
            )
        },
        floatingActionButton = {
            if (state.selectedTab == 0 && state.associatedEncadreurs.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { onNavigateToAddPlanning(null) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("family_add_planning_fab")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Proposer une séance"
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PrimaryTabRow(selectedTabIndex = state.selectedTab) {
                Tab(
                    selected = state.selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    text = { Text("Planning") },
                    modifier = Modifier.testTag("tab_planning")
                )
                Tab(
                    selected = state.selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    text = { Text("Suivi séances") },
                    modifier = Modifier.testTag("tab_suivi_seances")
                )
            }

            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                when (state.selectedTab) {
                    0 -> PlanningTabContent(
                        state = state,
                        onProposeModification = { planningId -> onNavigateToAddPlanning(planningId) },
                        onCancelProposal = { cancelTarget = it },
                        onRetry = viewModel::loadAll
                    )
                    1 -> SuiviSessionsTabContent(
                        state = state,
                        onFilterSelected = viewModel::selectSessionFilter,
                        onOpenSessionDetails = onNavigateToSessionDetails,
                        onOpenSessionOtp = onNavigateToSessionOtp,
                        onRetry = viewModel::loadAll
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanningTabContent(
    state: FamilyPlanningUiState,
    onProposeModification: (String) -> Unit,
    onCancelProposal: (DemandePlanning) -> Unit,
    onRetry: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        state.errorMessage?.let { err ->
            item {
                AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SecondaryButton(text = "Réessayer", onClick = onRetry)
                }
            }
        }

        state.successMessage?.let { msg ->
            item {
                AppCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        item {
            Text(
                text = "Créneaux confirmés (lecture seule)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (state.plannings.isEmpty()) {
            item {
                AppCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Aucun créneau confirmé pour le moment",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.plannings, key = { it.id }) { planning ->
                ConfirmedPlanningCard(
                    planning = planning,
                    encadreurName = state.encadreurNamesById[planning.encadreurId] ?: "Encadreur",
                    onRequestChange = { onProposeModification(planning.id) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Vos propositions en attente",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (state.demandesPlanning.isEmpty()) {
            item {
                AppCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Text(
                        text = "Aucune proposition d'horaire envoyée.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(state.demandesPlanning, key = { it.id }) { demande ->
                PlanningProposalCard(
                    demande = demande,
                    encadreurName = state.encadreurNamesById[demande.encadreurId] ?: "Encadreur",
                    onCancelClick = { onCancelProposal(demande) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun ConfirmedPlanningCard(
    planning: Planning,
    encadreurName: String,
    onRequestChange: () -> Unit
) {
    AppCard(modifier = Modifier.testTag("confirmed_planning_card_${planning.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = planning.matiere,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Élève : ${planning.nomEnfant}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusChip(status = if (planning.estActif) "Actif" else "Inactif")
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${planning.libelleJour} • ${planning.heureDebut} - ${planning.heureFin}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = encadreurName, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = planning.lieu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.height(10.dp))
        SecondaryButton(
            text = "Demander une modification",
            onClick = onRequestChange,
            height = 48.dp,
            modifier = Modifier.testTag("request_planning_change_${planning.id}")
        )
    }
}

@Composable
private fun PlanningProposalCard(
    demande: DemandePlanning,
    encadreurName: String,
    onCancelClick: () -> Unit
) {
    AppCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${demande.type.libelle} • ${demande.matiere}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${demande.nomEnfant} • $encadreurName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusChip(status = demande.statut.libelle)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${demande.libelleJour} • ${demande.heureDebut} - ${demande.heureFin} • ${demande.lieu}",
            style = MaterialTheme.typography.bodySmall
        )
        if (!demande.motif.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Motif : ${demande.motif}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (demande.statut == StatutDemande.EN_ATTENTE) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onCancelClick,
                modifier = Modifier.testTag("cancel_planning_proposal_${demande.id}")
            ) {
                Text("Annuler ma proposition", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SuiviSessionsTabContent(
    state: FamilyPlanningUiState,
    onFilterSelected: (String) -> Unit,
    onOpenSessionDetails: (String) -> Unit,
    onOpenSessionOtp: (String) -> Unit,
    onRetry: () -> Unit
) {
    val filters = listOf("Toutes", "Planifiées", "À valider OTP", "Validées")
    val filteredSessions = remember(state.sessions, state.selectedSessionFilter) {
        when (state.selectedSessionFilter) {
            "Planifiées" -> state.sessions.filter { it.statut == StatutSession.A_VENIR || it.statut == StatutSession.EN_COURS }
            "À valider OTP" -> state.sessions.filter { it.statut == StatutSession.RESUME_SOUMIS }
            "Validées" -> state.sessions.filter { it.statut == StatutSession.VALIDEE }
            else -> state.sessions
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FilterChipGroup(
            options = filters,
            selectedOption = state.selectedSessionFilter,
            onOptionSelected = onFilterSelected,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.errorMessage?.let { err ->
                item {
                    AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text(text = err, color = MaterialTheme.colorScheme.onErrorContainer)
                        Spacer(modifier = Modifier.height(8.dp))
                        SecondaryButton(text = "Réessayer", onClick = onRetry)
                    }
                }
            }

            if (filteredSessions.isEmpty()) {
                item {
                    AppCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Aucune séance dans cette catégorie",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredSessions, key = { it.id }) { session ->
                    FamilySessionCard(
                        session = session,
                        encadreurName = state.encadreurNamesById[session.encadreurId] ?: "Encadreur",
                        onOpenDetails = { onOpenSessionDetails(session.id) },
                        onOpenOtp = { onOpenSessionOtp(session.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FamilySessionCard(
    session: SessionModel,
    encadreurName: String,
    onOpenDetails: () -> Unit,
    onOpenOtp: () -> Unit
) {
    AppCard(
        onClick = onOpenDetails,
        modifier = Modifier.testTag("family_session_card_${session.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.matiere,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${session.nomEnfant} • $encadreurName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusChip(status = session.statut.libelle)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${session.dateSession.take(10)} • ${session.heureDebut} - ${session.heureFin} • ${session.lieu}",
            style = MaterialTheme.typography.bodySmall
        )
        if (session.statut == StatutSession.RESUME_SOUMIS) {
            Spacer(modifier = Modifier.height(10.dp))
            PrimaryButton(
                text = "Valider par code OTP",
                icon = Icons.Default.VerifiedUser,
                onClick = onOpenOtp,
                height = 48.dp,
                modifier = Modifier.testTag("session_validate_otp_${session.id}")
            )
        }
    }
}
