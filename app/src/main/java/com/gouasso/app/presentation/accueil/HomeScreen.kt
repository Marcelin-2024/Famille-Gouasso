package com.gouasso.app.presentation.accueil

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.domain.model.Enfant
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.FamilyTopBar
import com.gouasso.app.presentation.components.MetricCard
import com.gouasso.app.presentation.components.PrimaryButton
import com.gouasso.app.presentation.components.SecondaryButton
import com.gouasso.app.presentation.components.SectionHeader
import com.gouasso.app.presentation.components.StatusChip
import com.gouasso.app.presentation.components.StatusType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
    onNavigateToEncadreurs: () -> Unit = {},
    onNavigateToDemandes: () -> Unit = {},
    onNavigateToCreateDemande: () -> Unit = {},
    onNavigateToPlanning: () -> Unit = {},
    onNavigateToChildren: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onOpenSessionDetails: (String) -> Unit = {},
    onOpenSessionOtp: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prenomParent = state.famille?.prenom?.takeIf { it.isNotBlank() } ?: "Parent"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        FamilyTopBar(
            title = "Bonjour, $prenomParent",
            subtitle = "Gouasso — Espace Famille",
            hasUnreadNotifications = state.unreadNotificationsCount > 0,
            onNotificationClick = onNavigateToNotifications
        )

        if (state.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Column
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                state.errorMessage?.let { err ->
                    item {
                        AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = err,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.loadDashboard() }) {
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

                // Alerte validation OTP en attente
                if (state.pendingOtpSessions.isNotEmpty()) {
                    item {
                        val firstSession = state.pendingOtpSessions.first()
                        AppCard(
                            onClick = { onOpenSessionOtp(firstSession.id) },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.testTag("home_pending_otp_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${state.pendingOtpSessions.size} séance(s) à valider par OTP",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "${firstSession.matiere} • ${firstSession.nomEnfant} (${firstSession.dateSession})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                StatusChip(status = "Valider", statusType = StatusType.WARNING)
                            }
                        }
                    }
                }

                // Indicateurs clés (2x2)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MetricCard(
                                value = state.enfants.size.toString(),
                                label = "Enfants inscrits",
                                icon = Icons.Default.ChildCare,
                                iconBackgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = onNavigateToChildren,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metric_enfants")
                            )
                            MetricCard(
                                value = state.encadreursAssociesCount.toString(),
                                label = "Encadreurs associés",
                                icon = Icons.Default.School,
                                iconBackgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                iconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                onClick = onNavigateToEncadreurs,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metric_encadreurs")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MetricCard(
                                value = state.upcomingSessions.size.toString(),
                                label = "Prochaines séances",
                                icon = Icons.Default.CalendarMonth,
                                iconBackgroundColor = MaterialTheme.colorScheme.tertiaryContainer,
                                iconColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                onClick = onNavigateToPlanning,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metric_sessions")
                            )
                            MetricCard(
                                value = state.pendingOtpSessions.size.toString(),
                                label = "À confirmer (OTP)",
                                icon = Icons.Default.VerifiedUser,
                                iconBackgroundColor = MaterialTheme.colorScheme.errorContainer,
                                iconColor = MaterialTheme.colorScheme.onErrorContainer,
                                onClick = {
                                    state.pendingOtpSessions.firstOrNull()?.let { onOpenSessionOtp(it.id) }
                                        ?: onNavigateToPlanning()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metric_otp")
                            )
                        }
                    }
                }

                // Accès rapides
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrimaryButton(
                            text = "Trouver un encadreur",
                            icon = Icons.Default.School,
                            onClick = onNavigateToEncadreurs,
                            height = 48.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_find_tutor_button")
                        )
                        SecondaryButton(
                            text = "Mes demandes",
                            icon = Icons.Default.MailOutline,
                            onClick = onNavigateToDemandes,
                            height = 48.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_demandes_button")
                        )
                    }
                }

                // Section Mes enfants
                item {
                    SectionHeader(
                        title = "Mes enfants",
                        actionText = "Gérer",
                        onActionClick = onNavigateToChildren
                    )
                }

                if (state.enfants.isEmpty()) {
                    item {
                        AppCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Text(
                                text = "Aucun enfant enregistré pour le moment.",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Ajoutez le profil de votre enfant pour faciliter vos demandes d'encadrement et le suivi des cours.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            SecondaryButton(
                                text = "Ajouter un enfant",
                                icon = Icons.Default.Add,
                                onClick = onNavigateToChildren,
                                modifier = Modifier.testTag("home_add_child_button")
                            )
                        }
                    }
                } else {
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.enfants, key = { it.id }) { enfant ->
                                ChildHomeCard(
                                    enfant = enfant,
                                    onClick = onNavigateToChildren
                                )
                            }
                        }
                    }
                }

                // Section Prochaines séances
                item {
                    SectionHeader(
                        title = "Prochaines séances",
                        actionText = "Planning",
                        onActionClick = onNavigateToPlanning
                    )
                }

                if (state.upcomingSessions.isEmpty()) {
                    item {
                        AppCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Text(
                                text = "Aucune séance programmée prochainement.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(state.upcomingSessions, key = { it.id }) { session ->
                        UpcomingSessionCard(
                            session = session,
                            encadreurName = state.encadreurNamesById[session.encadreurId].orEmpty().ifBlank { "Encadreur assigné" },
                            onClick = { onOpenSessionDetails(session.id) }
                        )
                    }
                }

                // Dernières notifications
                if (state.latestNotifications.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Dernières notifications",
                            actionText = "Tout voir",
                            onActionClick = onNavigateToNotifications
                        )
                    }
                    items(state.latestNotifications, key = { it.id }) { notif ->
                        AppCard(
                            onClick = onNavigateToNotifications,
                            containerColor = if (notif.estLue) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = notif.titre,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (notif.estLue) FontWeight.Medium else FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = notif.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChildHomeCard(
    enfant: Enfant,
    onClick: () -> Unit
) {
    AppCard(
        onClick = onClick,
        modifier = Modifier.width(230.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = enfant.initiales,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = enfant.nomComplet,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = enfant.classe,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!enfant.etablissement.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = enfant.etablissement,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (enfant.matieres.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                enfant.matieres.take(3).forEach { matiere ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = matiere,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpcomingSessionCard(
    session: SessionModel,
    encadreurName: String,
    onClick: () -> Unit
) {
    AppCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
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
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "${session.dateSession} • ${session.heureDebut} - ${session.heureFin}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
