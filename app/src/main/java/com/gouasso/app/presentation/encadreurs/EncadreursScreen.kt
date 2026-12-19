package com.gouasso.app.presentation.encadreurs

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.model.EncadreurAssocie
import com.gouasso.app.domain.model.Tarif
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.FamilyTopBar
import com.gouasso.app.presentation.components.FilterChipGroup
import com.gouasso.app.presentation.components.StatusChip
import com.gouasso.app.presentation.components.StatusType

@Composable
fun EncadreursScreen(
    modifier: Modifier = Modifier,
    viewModel: EncadreursViewModel = hiltViewModel(),
    onOpenEncadreurDetail: (String) -> Unit = {},
    onNavigateToNotifications: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val niveaux = remember {
        listOf("Tous", "Primaire", "6ème / 5ème", "4ème / 3ème", "Seconde", "Première", "Terminale", "Supérieur")
    }

    val filteredEncadreurs = remember(state.encadreurs, state.searchQuery, state.selectedNiveau) {
        val q = state.searchQuery.trim().lowercase()
        state.encadreurs.filter { enc ->
            val matchesQuery = q.isBlank() ||
                enc.nomComplet.lowercase().contains(q) ||
                enc.matieres.any { it.lowercase().contains(q) } ||
                (enc.bio?.lowercase()?.contains(q) == true)
            val matchesNiveau = state.selectedNiveau == "Tous" ||
                enc.niveaux.any { it.equals(state.selectedNiveau, ignoreCase = true) }
            matchesQuery && matchesNiveau
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        FamilyTopBar(
            title = "Encadreurs",
            subtitle = "Trouvez ou suivez vos répétiteurs",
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
                text = { Text("Découvrir (${state.encadreurs.size})") },
                modifier = Modifier.testTag("tab_discover_encadreurs")
            )
            Tab(
                selected = state.selectedTab == 1,
                onClick = { viewModel.selectTab(1) },
                text = { Text("Mes encadreurs (${state.mesEncadreurs.size})") },
                modifier = Modifier.testTag("tab_mes_encadreurs")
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                state.errorMessage?.let { err ->
                    item {
                        AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = err,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.loadData() }) {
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
                    item {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = { viewModel.onSearchQueryChanged(it) },
                            placeholder = { Text("Rechercher par matière ou nom...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (state.searchQuery.isNotBlank()) {
                                    IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Effacer")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_encadreur_input")
                        )
                    }

                    item {
                        FilterChipGroup(
                            options = niveaux,
                            selectedOption = state.selectedNiveau,
                            onOptionSelected = { viewModel.onNiveauSelected(it) }
                        )
                    }

                    if (filteredEncadreurs.isEmpty()) {
                        item {
                            AppCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.School,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Aucun encadreur trouvé",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Essayez un autre filtre ou une autre matière.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredEncadreurs, key = { it.id }) { enc ->
                            EncadreurDiscoveryCard(
                                encadreur = enc,
                                tarifs = state.tarifsByEncadreur[enc.id].orEmpty(),
                                onClick = { onOpenEncadreurDetail(enc.id) }
                            )
                        }
                    }
                } else {
                    if (state.mesEncadreurs.isEmpty()) {
                        item {
                            AppCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Text(
                                    text = "Aucun encadreur associé",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Envoyez une demande d'encadrement ou acceptez une candidature pour voir apparaître vos encadreurs actifs ici.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(state.mesEncadreurs, key = { it.encadreur.id }) { item ->
                            EncadreurAssocieCard(
                                item = item,
                                onClick = { onOpenEncadreurDetail(item.encadreur.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EncadreurDiscoveryCard(
    encadreur: Encadreur,
    tarifs: List<Tarif>,
    onClick: () -> Unit
) {
    val minTarif = tarifs.minByOrNull { it.montantHoraire }
    val initiales = "${encadreur.prenom.firstOrNull()?.uppercaseChar() ?: ""}${encadreur.nom.firstOrNull()?.uppercaseChar() ?: ""}".ifBlank { "E" }

    AppCard(
        onClick = onClick,
        modifier = Modifier.testTag("encadreur_card_${encadreur.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initiales,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = encadreur.nomComplet,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (minTarif != null) {
                        "À partir de ${minTarif.montantHoraire.toLong()} ${minTarif.devise}/h"
                    } else {
                        "Tarif sur demande"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            StatusChip(status = "Disponible", statusType = StatusType.SUCCESS)
        }

        if (!encadreur.bio.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = encadreur.bio,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (encadreur.matieres.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                encadreur.matieres.take(4).forEach { matiere ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = matiere,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EncadreurAssocieCard(
    item: EncadreurAssocie,
    onClick: () -> Unit
) {
    val enc = item.encadreur
    val initiales = "${enc.prenom.firstOrNull()?.uppercaseChar() ?: ""}${enc.nom.firstOrNull()?.uppercaseChar() ?: ""}".ifBlank { "E" }

    AppCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initiales,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = enc.nomComplet,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = item.source,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusChip(status = item.statutRelation, statusType = StatusType.SUCCESS)
        }

        if (enc.matieres.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                enc.matieres.forEach { matiere ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = matiere,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        if (!enc.telephone.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                Text(text = enc.telephone, style = MaterialTheme.typography.bodySmall)
            }
        }

        item.prochaineSeance?.let { next ->
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Prochaine séance : ${next.dateSession} à ${next.heureDebut} (${next.matiere})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
