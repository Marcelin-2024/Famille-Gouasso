package com.gouasso.app.presentation.demandes

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.domain.model.CandidatureFamilleItem
import com.gouasso.app.domain.model.DemandeEncadrement
import com.gouasso.app.domain.model.OffreFamille
import com.gouasso.app.domain.model.StatutCandidature
import com.gouasso.app.domain.model.StatutDemande
import com.gouasso.app.domain.model.StatutOffre
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.FamilyTopBar
import com.gouasso.app.presentation.components.SectionHeader
import com.gouasso.app.presentation.components.StatusChip
import com.gouasso.app.presentation.components.StatusType

@Composable
fun DemandesScreen(
    modifier: Modifier = Modifier,
    viewModel: DemandesViewModel = hiltViewModel(),
    onNavigateToCreateDemande: () -> Unit = {},
    onNavigateToCreateOffre: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (state.selectedTab == 0) onNavigateToCreateDemande()
                    else onNavigateToCreateOffre()
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("demandes_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = if (state.selectedTab == 0) "Nouvelle demande" else "Publier une offre"
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            FamilyTopBar(
                title = "Demandes",
                subtitle = "Demandes directes, offres et candidatures",
                hasUnreadNotifications = state.unreadNotificationsCount > 0,
                onNotificationClick = onNavigateToNotifications
            )

            SecondaryTabRow(
                selectedTabIndex = state.selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Tab(
                    selected = state.selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    text = { Text("Mes demandes (${state.demandes.size})") },
                    modifier = Modifier.testTag("tab_mes_demandes")
                )
                Tab(
                    selected = state.selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    text = { Text("Offres (${state.offres.size}) / Candid. (${state.candidatures.size})") },
                    modifier = Modifier.testTag("tab_offres_candidatures")
                )
            }

            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@Column
            }

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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

                    state.errorMessage?.let { err ->
                        item {
                            AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = err,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { viewModel.loadAll() }) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Réessayer",
                                            tint = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.selectedTab == 0) {
                        if (state.demandes.isEmpty()) {
                            item {
                                AppCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                                    Text(
                                        text = "Aucune demande d'encadrement envoyée",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Appuyez sur + ou sélectionnez un encadreur pour envoyer votre première demande.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(state.demandes, key = { it.id }) { demande ->
                                DemandeCard(
                                    demande = demande,
                                    enabled = !state.isSubmitting,
                                    onCancel = { viewModel.cancelDemande(demande.id) }
                                )
                            }
                        }
                    } else {
                        item {
                            SectionHeader(
                                title = "Candidatures reçues (${state.candidatures.size})"
                            )
                        }
                        if (state.candidatures.isEmpty()) {
                            item {
                                AppCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                                    Text(
                                        text = "Aucune candidature reçue pour le moment.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(state.candidatures, key = { it.id }) { cand ->
                                CandidatureCard(
                                    item = cand,
                                    enabled = !state.isSubmitting,
                                    onAccept = { viewModel.respondToCandidature(cand.id, "ACCEPTEE") },
                                    onRefuse = { viewModel.respondToCandidature(cand.id, "REFUSEE") }
                                )
                            }
                        }

                        item {
                            SectionHeader(
                                title = "Mes offres publiées (${state.offres.size})",
                                actionText = "Publier",
                                onActionClick = onNavigateToCreateOffre
                            )
                        }
                        if (state.offres.isEmpty()) {
                            item {
                                AppCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                                    Text(
                                        text = "Publiez une offre pour recevoir des candidatures d'encadreurs disponibles.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(state.offres, key = { it.id }) { offre ->
                                FamilyOffreCard(
                                    offre = offre,
                                    enabled = !state.isSubmitting,
                                    onClose = { viewModel.closeOffre(offre.id) }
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
private fun DemandeCard(
    demande: DemandeEncadrement,
    enabled: Boolean,
    onCancel: () -> Unit
) {
    val chipType = when (demande.statut) {
        StatutDemande.ACCEPTEE -> StatusType.SUCCESS
        StatutDemande.EN_ATTENTE -> StatusType.WARNING
        StatutDemande.REFUSEE, StatutDemande.ANNULEE -> StatusType.ERROR
    }

    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${demande.matiere} • ${demande.nomEnfant}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (demande.encadreurNom.isNotBlank()) {
                    Text(
                        text = "Encadreur : ${demande.encadreurNom}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            StatusChip(status = demande.statut.libelle, statusType = chipType)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${demande.niveauScolaire} • ${demande.frequence}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Créneaux : ${demande.disponibilites}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Lieu : ${demande.localisation}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (demande.besoins.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = demande.besoins,
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (demande.statut == StatutDemande.EN_ATTENTE) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = onCancel,
                    enabled = enabled,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Cancel, contentDescription = null)
                    Text(" Annuler")
                }
            }
        }
    }
}

@Composable
private fun CandidatureCard(
    item: CandidatureFamilleItem,
    enabled: Boolean,
    onAccept: () -> Unit,
    onRefuse: () -> Unit
) {
    val chipType = when (item.statut) {
        StatutCandidature.ACCEPTEE -> StatusType.SUCCESS
        StatutCandidature.EN_ATTENTE -> StatusType.WARNING
        StatutCandidature.REFUSEE -> StatusType.ERROR
    }

    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.encadreurNomComplet,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (item.offreTitre.isNotBlank()) {
                    Text(
                        text = "Pour : ${item.offreTitre}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StatusChip(status = item.statut.libelle, statusType = chipType)
        }
        if (!item.motivation.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.motivation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (!item.encadreurTelephone.isNullOrBlank() && item.statut == StatutCandidature.ACCEPTEE) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Téléphone : ${item.encadreurTelephone}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (item.statut == StatutCandidature.EN_ATTENTE) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAccept,
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Text(" Accepter")
                }
                OutlinedButton(
                    onClick = onRefuse,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null)
                    Text(" Refuser")
                }
            }
        }
    }
}

@Composable
private fun FamilyOffreCard(
    offre: OffreFamille,
    enabled: Boolean,
    onClose: () -> Unit
) {
    val statusType = when (offre.statut) {
        StatutOffre.DISPONIBLE -> StatusType.SUCCESS
        StatutOffre.POURVUE -> StatusType.INFO
        StatutOffre.FERMEE, StatutOffre.ANNULEE -> StatusType.NEUTRAL
    }

    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = offre.titre,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${offre.niveauScolaire} • ${offre.localisation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusChip(status = offre.statut.name, statusType = statusType)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = offre.besoins, style = MaterialTheme.typography.bodySmall)
        if (offre.statut == StatutOffre.DISPONIBLE) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClose, enabled = enabled) {
                    Text("Fermer l'offre")
                }
            }
        }
    }
}
