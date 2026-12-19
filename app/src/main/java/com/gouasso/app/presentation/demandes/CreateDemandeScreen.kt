package com.gouasso.app.presentation.demandes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.FamilyTopBar
import com.gouasso.app.presentation.components.PrimaryButton
import com.gouasso.app.presentation.components.SecondaryButton

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateDemandeScreen(
    preselectedEncadreurId: String? = null,
    modifier: Modifier = Modifier,
    viewModel: DemandesViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    onNavigateToChildren: () -> Unit = {},
    onCreated: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var selectedEncadreurId by remember(preselectedEncadreurId) {
        mutableStateOf(preselectedEncadreurId.orEmpty())
    }
    var selectedEnfantId by remember { mutableStateOf("") }
    var matiere by remember { mutableStateOf("") }
    var niveau by remember { mutableStateOf("") }
    var besoins by remember { mutableStateOf("") }
    var frequence by remember { mutableStateOf("2 séances / semaine") }
    var disponibilites by remember { mutableStateOf("") }
    var localisation by remember { mutableStateOf("") }
    var infos by remember { mutableStateOf("") }

    LaunchedEffect(state.defaultLocalisation) {
        if (localisation.isBlank() && state.defaultLocalisation.isNotBlank()) {
            localisation = state.defaultLocalisation
        }
    }
    LaunchedEffect(state.enfants) {
        if (selectedEnfantId.isBlank() && state.enfants.isNotEmpty()) {
            val first = state.enfants.first()
            selectedEnfantId = first.id
            if (niveau.isBlank()) niveau = first.classe
            if (matiere.isBlank()) matiere = first.matieres.firstOrNull().orEmpty()
        }
    }
    LaunchedEffect(state.encadreurs, preselectedEncadreurId) {
        if (selectedEncadreurId.isBlank() && state.encadreurs.isNotEmpty()) {
            selectedEncadreurId = state.encadreurs.first().id
        }
    }

    BackHandler(onBack = onNavigateBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        FamilyTopBar(
            title = "Nouvelle demande",
            subtitle = "Envoyer une demande à un encadreur",
            showBackButton = true,
            onBackClick = onNavigateBack
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.enfants.isEmpty()) {
                    AppCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            text = "Ajoutez d'abord un enfant",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Vous devez enregistrer au moins un enfant pour envoyer une demande d'encadrement.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SecondaryButton(
                            text = "Gérer mes enfants",
                            onClick = onNavigateToChildren
                        )
                    }
                } else {
                    Text("Enfant concerné *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.enfants.forEach { enfant ->
                            FilterChip(
                                selected = selectedEnfantId == enfant.id,
                                onClick = {
                                    selectedEnfantId = enfant.id
                                    niveau = enfant.classe
                                },
                                label = { Text("${enfant.prenom} (${enfant.classe})") }
                            )
                        }
                    }
                }

                if (state.encadreurs.isNotEmpty()) {
                    Text("Encadreur choisi *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.encadreurs.take(12).forEach { enc ->
                            FilterChip(
                                selected = selectedEncadreurId == enc.id,
                                onClick = { selectedEncadreurId = enc.id },
                                label = { Text(enc.nomComplet) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = matiere,
                    onValueChange = { matiere = it },
                    label = { Text("Matière *") },
                    placeholder = { Text("Ex: Mathématiques") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("demande_matiere_input")
                )

                OutlinedTextField(
                    value = niveau,
                    onValueChange = { niveau = it },
                    label = { Text("Niveau scolaire *") },
                    placeholder = { Text("Ex: 3ème, Terminale") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("demande_niveau_input")
                )

                OutlinedTextField(
                    value = besoins,
                    onValueChange = { besoins = it },
                    label = { Text("Besoins pédagogiques *") },
                    placeholder = { Text("Ex: Remise à niveau, préparation BEPC/BAC...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("demande_besoins_input")
                )

                OutlinedTextField(
                    value = frequence,
                    onValueChange = { frequence = it },
                    label = { Text("Fréquence souhaitée *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = disponibilites,
                    onValueChange = { disponibilites = it },
                    label = { Text("Jours et horaires préférés *") },
                    placeholder = { Text("Ex: Mercredi 15h-17h, Samedi 9h-11h") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("demande_dispo_input")
                )

                OutlinedTextField(
                    value = localisation,
                    onValueChange = { localisation = it },
                    label = { Text("Localisation du domicile *") },
                    placeholder = { Text("Ex: Cocody Angré 7e tranche") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("demande_lieu_input")
                )

                OutlinedTextField(
                    value = infos,
                    onValueChange = { infos = it },
                    label = { Text("Informations complémentaires (optionnel)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                state.errorMessage?.let { err ->
                    AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text(text = err, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                PrimaryButton(
                    text = "Envoyer la demande",
                    isLoading = state.isSubmitting,
                    enabled = state.enfants.isNotEmpty() && selectedEncadreurId.isNotBlank(),
                    onClick = {
                        viewModel.createDemande(
                            encadreurId = selectedEncadreurId,
                            enfantId = selectedEnfantId,
                            matiere = matiere,
                            niveauScolaire = niveau,
                            besoins = besoins,
                            frequence = frequence,
                            disponibilites = disponibilites,
                            localisation = localisation,
                            infosComplementaires = infos.ifBlank { null },
                            onSuccess = onCreated
                        )
                    },
                    modifier = Modifier.testTag("submit_demande_button")
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
