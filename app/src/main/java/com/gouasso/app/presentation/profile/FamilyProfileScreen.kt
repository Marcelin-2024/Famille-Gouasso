package com.gouasso.app.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import com.gouasso.app.domain.model.Famille
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.FamilyTopBar
import com.gouasso.app.presentation.components.PrimaryButton
import com.gouasso.app.presentation.components.SecondaryButton
import com.gouasso.app.presentation.components.StatusChip

@Composable
fun FamilyProfileScreen(
    modifier: Modifier = Modifier,
    viewModel: FamilyProfileViewModel = hiltViewModel(),
    onNavigateToChildren: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showEditDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Se déconnecter") },
            text = { Text("Voulez-vous vous déconnecter de votre compte Famille ?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout(onLogout)
                    },
                    modifier = Modifier.testTag("confirm_family_logout_button")
                ) {
                    Text("Déconnecter", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("Annuler") }
            }
        )
    }

    if (showEditDialog && state.famille != null) {
        EditFamilyProfileDialog(
            famille = state.famille!!,
            isSaving = state.isSaving,
            onDismiss = { showEditDialog = false },
            onSave = { nom, prenom, tel, loc, adresse, infos ->
                viewModel.updateProfile(
                    nom = nom,
                    prenom = prenom,
                    telephone = tel,
                    localisation = loc,
                    adresse = adresse,
                    infosComplementaires = infos,
                    notifEnabled = state.famille!!.notifEnabled,
                    onSuccess = { showEditDialog = false }
                )
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FamilyTopBar(
                title = "Profil famille",
                subtitle = "Compte parent & préférences",
                hasUnreadNotifications = state.unreadNotificationsCount > 0,
                onNotificationClick = onNavigateToNotifications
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
                state.famille == null -> {
                    AppCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .padding(16.dp)
                            .align(Alignment.Center)
                    ) {
                        Text(
                            text = state.errorMessage ?: "Profil introuvable.",
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SecondaryButton(text = "Réessayer", onClick = viewModel::loadProfile)
                    }
                }
                else -> {
                    val famille = state.famille!!
                    val initials = buildString {
                        famille.prenom.firstOrNull()?.uppercaseChar()?.let { append(it) }
                        famille.nom.firstOrNull()?.uppercaseChar()?.let { append(it) }
                    }.ifBlank { "F" }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        state.errorMessage?.let { err ->
                            AppCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                                Text(text = err, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                        state.successMessage?.let { msg ->
                            AppCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(text = msg, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }

                        AppCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = famille.nomComplet.ifBlank { "Parent Gouasso" },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Espace Famille",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    StatusChip(status = famille.statut.libelle)
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            SecondaryButton(
                                text = "Modifier mes informations",
                                icon = Icons.Default.Edit,
                                onClick = { showEditDialog = true },
                                height = 48.dp,
                                modifier = Modifier.testTag("edit_family_profile_button")
                            )
                        }

                        AppCard {
                            Text(
                                text = "Coordonnées",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            ProfileInfoRow(Icons.Default.Email, "E-mail", famille.email.ifBlank { "Non renseigné" })
                            ProfileInfoRow(Icons.Default.Phone, "Téléphone", famille.telephone ?: "Non renseigné")
                            ProfileInfoRow(Icons.Default.LocationOn, "Ville / Quartier", famille.localisation ?: "Non renseigné")
                            ProfileInfoRow(Icons.Default.Home, "Adresse du domicile", famille.adresse ?: "Non renseignée")
                            if (!famille.infosComplementaires.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Informations complémentaires",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = famille.infosComplementaires,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        AppCard(
                            onClick = onNavigateToChildren,
                            modifier = Modifier.testTag("profile_children_card")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.ChildCare,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Mes enfants",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${state.enfantsCount} profil(s) actif(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Ouvrir"
                                )
                            }
                        }

                        AppCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Notifications,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Notifications",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Alertes de séances, bilans et réponses",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = famille.notifEnabled,
                                    onCheckedChange = viewModel::toggleNotifications,
                                    modifier = Modifier.testTag("family_notifications_switch")
                                )
                            }
                        }

                        PrimaryButton(
                            text = "Se déconnecter",
                            icon = Icons.AutoMirrored.Filled.Logout,
                            onClick = { showLogoutDialog = true },
                            modifier = Modifier.testTag("family_logout_button")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun EditFamilyProfileDialog(
    famille: Famille,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit
) {
    var nom by remember(famille) { mutableStateOf(famille.nom) }
    var prenom by remember(famille) { mutableStateOf(famille.prenom) }
    var telephone by remember(famille) { mutableStateOf(famille.telephone.orEmpty()) }
    var localisation by remember(famille) { mutableStateOf(famille.localisation.orEmpty()) }
    var adresse by remember(famille) { mutableStateOf(famille.adresse.orEmpty()) }
    var infos by remember(famille) { mutableStateOf(famille.infosComplementaires.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier le profil") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(value = prenom, onValueChange = { prenom = it }, label = { Text("Prénom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nom, onValueChange = { nom = it }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = telephone, onValueChange = { telephone = it }, label = { Text("Téléphone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = localisation, onValueChange = { localisation = it }, label = { Text("Ville / Quartier") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = adresse, onValueChange = { adresse = it }, label = { Text("Adresse du domicile") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = infos, onValueChange = { infos = it }, label = { Text("Infos complémentaires") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    if (nom.isBlank() || prenom.isBlank()) {
                        error = "Le nom et le prénom sont obligatoires."
                    } else {
                        error = null
                        onSave(nom, prenom, telephone, localisation, adresse, infos)
                    }
                },
                modifier = Modifier.testTag("save_family_profile_button")
            ) {
                Text(if (isSaving) "Enregistrement..." else "Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
