package com.gouasso.app.presentation.children

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.domain.model.Enfant
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.FamilyTopBar
import com.gouasso.app.presentation.components.SecondaryButton
import com.gouasso.app.presentation.components.StatusChip

@Composable
fun ChildrenScreen(
    viewModel: ChildrenViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    onOpenSessionDetails: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showFormDialog by remember { mutableStateOf(false) }
    var editingChild by remember { mutableStateOf<Enfant?>(null) }
    var detailChild by remember { mutableStateOf<Enfant?>(null) }
    var archiveTarget by remember { mutableStateOf<Enfant?>(null) }

    BackHandler(onBack = onNavigateBack)

    archiveTarget?.let { child ->
        AlertDialog(
            onDismissRequest = { archiveTarget = null },
            title = { Text("Archiver ${child.prenom} ?") },
            text = {
                Text("Ce profil ne sera plus proposé pour de nouvelles demandes, mais tout son historique de séances sera conservé.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.archiveEnfant(child.id)
                        archiveTarget = null
                    },
                    modifier = Modifier.testTag("confirm_archive_child_button")
                ) {
                    Text("Archiver", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { archiveTarget = null }) { Text("Annuler") }
            }
        )
    }

    if (showFormDialog) {
        ChildFormDialog(
            editingChild = editingChild,
            isSubmitting = state.isSubmitting,
            onDismiss = {
                showFormDialog = false
                editingChild = null
            },
            onSave = { nom, prenom, classe, etab, matieres, besoins ->
                viewModel.saveEnfant(
                    editingId = editingChild?.id,
                    nom = nom,
                    prenom = prenom,
                    classe = classe,
                    etablissement = etab,
                    matieres = matieres,
                    besoins = besoins,
                    onSuccess = {
                        showFormDialog = false
                        editingChild = null
                    }
                )
            }
        )
    }

    detailChild?.let { child ->
        ChildDetailsDialog(
            child = child,
            sessions = viewModel.sessionsForChild(child),
            onDismiss = { detailChild = null },
            onOpenSession = { sessionId ->
                detailChild = null
                onOpenSessionDetails(sessionId)
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FamilyTopBar(
                title = "Mes enfants",
                subtitle = "Profils scolaires et historique des séances",
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingChild = null
                    showFormDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_child_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Ajouter un enfant")
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                else -> {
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
                                    SecondaryButton(text = "Réessayer", onClick = viewModel::loadData)
                                }
                            }
                        }
                        state.successMessage?.let { msg ->
                            item {
                                AppCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                                    Text(text = msg, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            }
                        }

                        if (state.enfants.isEmpty()) {
                            item {
                                AppCard {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ChildCare,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Aucun enfant enregistré",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Ajoutez vos enfants pour faciliter vos demandes d'encadrement.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(state.enfants, key = { it.id }) { child ->
                                val sessionsCount = viewModel.sessionsForChild(child).size
                                AppCard(
                                    onClick = { detailChild = child },
                                    modifier = Modifier.testTag("child_card_${child.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.secondaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = child.initiales,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = child.nomComplet,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = listOfNotNull(child.classe, child.etablissement).joinToString(" • "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "$sessionsCount séance(s) enregistrée(s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingChild = child
                                                showFormDialog = true
                                            },
                                            modifier = Modifier.testTag("edit_child_${child.id}")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Modifier")
                                        }
                                        IconButton(
                                            onClick = { archiveTarget = child },
                                            modifier = Modifier.testTag("archive_child_${child.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Archive,
                                                contentDescription = "Archiver",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    if (child.matieres.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Matières : ${child.matieres.joinToString(", ")}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }

                        item { Spacer(modifier = Modifier.height(72.dp)) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChildFormDialog(
    editingChild: Enfant?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, List<String>, String) -> Unit
) {
    val allMatieres = listOf("Mathématiques", "Français", "Physique-Chimie", "Anglais", "SVT", "Histoire-Géo", "Philosophie", "Informatique")
    var nom by remember(editingChild) { mutableStateOf(editingChild?.nom.orEmpty()) }
    var prenom by remember(editingChild) { mutableStateOf(editingChild?.prenom.orEmpty()) }
    var classe by remember(editingChild) { mutableStateOf(editingChild?.classe.orEmpty()) }
    var etablissement by remember(editingChild) { mutableStateOf(editingChild?.etablissement.orEmpty()) }
    var selectedMatieres by remember(editingChild) { mutableStateOf(editingChild?.matieres?.toSet() ?: emptySet()) }
    var besoins by remember(editingChild) { mutableStateOf(editingChild?.besoins.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingChild == null) "Ajouter un enfant" else "Modifier le profil") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                OutlinedTextField(value = prenom, onValueChange = { prenom = it }, label = { Text("Prénom *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nom, onValueChange = { nom = it }, label = { Text("Nom *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = classe, onValueChange = { classe = it }, label = { Text("Classe * (ex: 3e, Terminale)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = etablissement, onValueChange = { etablissement = it }, label = { Text("Établissement") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Matières prioritaires", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    allMatieres.forEach { matiere ->
                        val selected = selectedMatieres.contains(matiere)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedMatieres = if (selected) selectedMatieres - matiere else selectedMatieres + matiere
                            },
                            label = { Text(matiere) }
                        )
                    }
                }
                OutlinedTextField(value = besoins, onValueChange = { besoins = it }, label = { Text("Besoins particuliers") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = {
                    if (prenom.isBlank() || nom.isBlank() || classe.isBlank()) {
                        error = "Prénom, nom et classe sont obligatoires."
                    } else {
                        error = null
                        onSave(nom, prenom, classe, etablissement, selectedMatieres.toList(), besoins)
                    }
                },
                modifier = Modifier.testTag("save_child_button")
            ) {
                Text(if (isSubmitting) "Enregistrement..." else "Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
private fun ChildDetailsDialog(
    child: Enfant,
    sessions: List<SessionModel>,
    onDismiss: () -> Unit,
    onOpenSession: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(child.nomComplet) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Classe : ${child.classe}", style = MaterialTheme.typography.bodyMedium)
                child.etablissement?.takeIf { it.isNotBlank() }?.let {
                    Text("Établissement : $it", style = MaterialTheme.typography.bodyMedium)
                }
                if (child.matieres.isNotEmpty()) {
                    Text("Matières : ${child.matieres.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
                }
                child.besoins?.takeIf { it.isNotBlank() }?.let {
                    Text("Besoins : $it", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("Historique des séances (${sessions.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (sessions.isEmpty()) {
                    Text("Aucune séance enregistrée pour cet enfant.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    sessions.take(5).forEach { s ->
                        AppCard(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentPadding = 10.dp,
                            onClick = { onOpenSession(s.id) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.matiere, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text("${s.dateSession.take(10)} • ${s.heureDebut}", style = MaterialTheme.typography.bodySmall)
                                }
                                StatusChip(status = s.statut.libelle)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        }
    )
}
