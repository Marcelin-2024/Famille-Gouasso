package com.gouasso.app.presentation.planning

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.domain.model.TypeDemandePlanning
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.FamilyTopBar
import com.gouasso.app.presentation.components.FilterChipGroup
import com.gouasso.app.presentation.components.PrimaryButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyAddPlanningScreen(
    planningId: String? = null,
    viewModel: FamilyPlanningViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sourcePlanning = remember(planningId, state.plannings) {
        planningId?.let { id -> state.plannings.firstOrNull { it.id == id } }
    }

    val jours = listOf("Lundi" to 1, "Mardi" to 2, "Mercredi" to 3, "Jeudi" to 4, "Vendredi" to 5, "Samedi" to 6, "Dimanche" to 7)

    var selectedEncadreurId by remember { mutableStateOf("") }
    var selectedEnfantId by remember { mutableStateOf<String?>(null) }
    var nomEnfant by remember { mutableStateOf("") }
    var matiere by remember { mutableStateOf("") }
    var selectedJour by remember { mutableIntStateOf(1) }
    var heureDebut by remember { mutableStateOf("16:00") }
    var heureFin by remember { mutableStateOf("18:00") }
    var lieu by remember { mutableStateOf("Domicile famille") }
    var motif by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    var encadreurMenuExpanded by remember { mutableStateOf(false) }
    var enfantMenuExpanded by remember { mutableStateOf(false) }
    var jourMenuExpanded by remember { mutableStateOf(false) }

    val proposalType = if (sourcePlanning != null) TypeDemandePlanning.MODIFICATION else TypeDemandePlanning.NOUVELLE_SEANCE

    LaunchedEffect(sourcePlanning, state.associatedEncadreurs, state.enfants) {
        if (sourcePlanning != null) {
            selectedEncadreurId = sourcePlanning.encadreurId
            nomEnfant = sourcePlanning.nomEnfant
            matiere = sourcePlanning.matiere
            selectedJour = sourcePlanning.jourSemaine
            heureDebut = sourcePlanning.heureDebut
            heureFin = sourcePlanning.heureFin
            lieu = sourcePlanning.lieu
        } else {
            if (selectedEncadreurId.isBlank() && state.associatedEncadreurs.isNotEmpty()) {
                selectedEncadreurId = state.associatedEncadreurs.first().id
            }
            if (selectedEnfantId == null && state.enfants.isNotEmpty()) {
                selectedEnfantId = state.enfants.first().id
                nomEnfant = state.enfants.first().nomComplet
            }
        }
    }

    BackHandler(onBack = onNavigateBack)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FamilyTopBar(
                title = if (sourcePlanning != null) "Modifier un créneau" else "Proposer une séance",
                subtitle = "Soumis à validation de l'encadreur",
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    text = if (sourcePlanning != null) {
                        "Le créneau confirmé ne sera pas modifié directement. L'encadreur recevra votre demande de modification."
                    } else {
                        "Proposez un créneau horaire à l'un de vos encadreurs associés."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            (localError ?: state.errorMessage)?.let { err ->
                AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // Type de demande en affichage clair
            Text(
                text = "Type : ${proposalType.libelle}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            // Encadreur
            val selectedEncName = state.associatedEncadreurs.firstOrNull { it.id == selectedEncadreurId }?.nomComplet
                ?: state.encadreurNamesById[selectedEncadreurId]
                ?: "Choisir un encadreur"
            ExposedDropdownMenuBox(
                expanded = encadreurMenuExpanded,
                onExpandedChange = { if (sourcePlanning == null) encadreurMenuExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedEncName,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Encadreur associé") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = encadreurMenuExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("proposal_encadreur_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = encadreurMenuExpanded,
                    onDismissRequest = { encadreurMenuExpanded = false }
                ) {
                    state.associatedEncadreurs.forEach { enc ->
                        DropdownMenuItem(
                            text = { Text(enc.nomComplet) },
                            onClick = {
                                selectedEncadreurId = enc.id
                                encadreurMenuExpanded = false
                            }
                        )
                    }
                }
            }

            // Enfant
            if (state.enfants.isNotEmpty() && sourcePlanning == null) {
                val selectedEnfantLabel = state.enfants.firstOrNull { it.id == selectedEnfantId }?.nomComplet
                    ?: nomEnfant.ifBlank { "Choisir un enfant" }
                ExposedDropdownMenuBox(
                    expanded = enfantMenuExpanded,
                    onExpandedChange = { enfantMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedEnfantLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Enfant concerné") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = enfantMenuExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = enfantMenuExpanded,
                        onDismissRequest = { enfantMenuExpanded = false }
                    ) {
                        state.enfants.forEach { enfant ->
                            DropdownMenuItem(
                                text = { Text("${enfant.nomComplet} (${enfant.classe})") },
                                onClick = {
                                    selectedEnfantId = enfant.id
                                    nomEnfant = enfant.nomComplet
                                    enfantMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = nomEnfant,
                    onValueChange = { nomEnfant = it },
                    label = { Text("Nom de l'enfant") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = matiere,
                onValueChange = { matiere = it },
                label = { Text("Matière") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("proposal_matiere_input")
            )

            // Jour
            val selectedJourLabel = jours.firstOrNull { it.second == selectedJour }?.first ?: "Lundi"
            ExposedDropdownMenuBox(
                expanded = jourMenuExpanded,
                onExpandedChange = { jourMenuExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedJourLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Jour de la semaine") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = jourMenuExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = jourMenuExpanded,
                    onDismissRequest = { jourMenuExpanded = false }
                ) {
                    jours.forEach { (label, num) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                selectedJour = num
                                jourMenuExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = heureDebut,
                onValueChange = { heureDebut = it },
                label = { Text("Heure de début (ex: 16:00)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = heureFin,
                onValueChange = { heureFin = it },
                label = { Text("Heure de fin (ex: 18:00)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(text = "Lieu habituel", style = MaterialTheme.typography.labelLarge)
            FilterChipGroup(
                options = listOf("Domicile famille", "Bibliothèque", "En ligne"),
                selectedOption = lieu,
                onOptionSelected = { lieu = it }
            )

            OutlinedTextField(
                value = motif,
                onValueChange = { motif = it },
                label = { Text("Motif / précision (optionnel)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))
            PrimaryButton(
                text = "Envoyer la proposition",
                isLoading = state.isSubmitting,
                onClick = {
                    val timeRegex = Regex("^\\d{2}:\\d{2}$")
                    when {
                        selectedEncadreurId.isBlank() -> localError = "Veuillez sélectionner un encadreur associé."
                        nomEnfant.isBlank() -> localError = "Veuillez indiquer le nom de l'enfant."
                        matiere.isBlank() -> localError = "Veuillez renseigner la matière."
                        !timeRegex.matches(heureDebut.trim()) || !timeRegex.matches(heureFin.trim()) ->
                            localError = "Format d'heure attendu : HH:MM (ex: 16:00)."
                        heureDebut.trim() >= heureFin.trim() ->
                            localError = "L'heure de fin doit être postérieure à l'heure de début."
                        else -> {
                            localError = null
                            viewModel.submitPlanningProposal(
                                encadreurId = selectedEncadreurId,
                                planningId = sourcePlanning?.id,
                                enfantId = selectedEnfantId,
                                nomEnfant = nomEnfant.trim(),
                                matiere = matiere.trim(),
                                type = proposalType,
                                jourSemaine = selectedJour,
                                heureDebut = heureDebut.trim(),
                                heureFin = heureFin.trim(),
                                lieu = lieu.trim().ifBlank { "Domicile famille" },
                                motif = motif.trim().ifBlank { null },
                                onSuccess = onNavigateBack
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("submit_planning_proposal_button")
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
