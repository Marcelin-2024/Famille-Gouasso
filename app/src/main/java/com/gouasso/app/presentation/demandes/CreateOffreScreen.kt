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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.FamilyTopBar
import com.gouasso.app.presentation.components.PrimaryButton

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateOffreScreen(
    modifier: Modifier = Modifier,
    viewModel: DemandesViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    onCreated: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var titre by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var besoins by remember { mutableStateOf("") }
    var niveau by remember { mutableStateOf("") }
    var selectedMatieres by remember { mutableStateOf(setOf<String>()) }
    var localisation by remember { mutableStateOf("") }
    var disponibilites by remember { mutableStateOf("") }
    var remunerationText by remember { mutableStateOf("") }

    val availableMatieres = remember {
        listOf(
            "Mathématiques", "Physique-Chimie", "SVT",
            "Français", "Anglais", "Histoire-Géo",
            "Philosophie", "Informatique", "Économie"
        )
    }

    LaunchedEffect(state.defaultLocalisation) {
        if (localisation.isBlank() && state.defaultLocalisation.isNotBlank()) {
            localisation = state.defaultLocalisation
        }
    }

    BackHandler(onBack = onNavigateBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        FamilyTopBar(
            title = "Publier une offre",
            subtitle = "Visible par les encadreurs disponibles",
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
                OutlinedTextField(
                    value = titre,
                    onValueChange = { titre = it },
                    label = { Text("Titre de l'offre *") },
                    placeholder = { Text("Ex: Répétiteur Maths & Physique – 3ème") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("offre_titre_input")
                )

                OutlinedTextField(
                    value = niveau,
                    onValueChange = { niveau = it },
                    label = { Text("Niveau scolaire *") },
                    placeholder = { Text("Ex: 3ème") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Matières concernées *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availableMatieres.forEach { mat ->
                        val isSelected = selectedMatieres.contains(mat)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedMatieres = if (isSelected) selectedMatieres - mat else selectedMatieres + mat
                            },
                            label = { Text(mat) }
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description *") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = besoins,
                    onValueChange = { besoins = it },
                    label = { Text("Besoins pédagogiques *") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = disponibilites,
                    onValueChange = { disponibilites = it },
                    label = { Text("Disponibilités souhaitées *") },
                    placeholder = { Text("Ex: Mardi & Jeudi 17h-19h") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = localisation,
                    onValueChange = { localisation = it },
                    label = { Text("Localisation *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = remunerationText,
                    onValueChange = { remunerationText = it },
                    label = { Text("Rémunération proposée (FCFA/h, optionnel)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                state.errorMessage?.let { err ->
                    AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text(text = err, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                PrimaryButton(
                    text = "Publier l'offre",
                    isLoading = state.isSubmitting,
                    onClick = {
                        viewModel.createOffre(
                            titre = titre,
                            description = description,
                            besoins = besoins,
                            niveauScolaire = niveau,
                            matieres = selectedMatieres.toList(),
                            localisation = localisation,
                            disponibilites = disponibilites,
                            remuneration = remunerationText.toDoubleOrNull(),
                            onSuccess = onCreated
                        )
                    },
                    modifier = Modifier.testTag("submit_offre_button")
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
