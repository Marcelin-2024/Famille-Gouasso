package com.gouasso.app.presentation.notification

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gouasso.app.domain.model.Notification
import com.gouasso.app.domain.model.TypeNotification
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.FilterChipGroup
import com.gouasso.app.presentation.components.NotificationCard
import com.gouasso.app.presentation.components.PrimaryButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationScreen(
    modifier: Modifier = Modifier,
    viewModel: NotificationViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {},
    onNavigateToTarget: (TypeNotification) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filters = listOf("Toutes", "Non lues", "Sessions", "Demandes", "Planning")
    var deleteTarget by remember { mutableStateOf<Notification?>(null) }

    BackHandler(onBack = onNavigateBack)

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Supprimer la notification") },
            text = { Text("Voulez-vous supprimer « ${target.titre} » ?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onEvent(NotificationUiEvent.OnDeleteNotification(target.id))
                        deleteTarget = null
                    },
                    modifier = Modifier.testTag("confirm_delete_notification_button")
                ) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Notifications") },
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            FilterChipGroup(
                options = filters,
                selectedOption = state.selectedFilter,
                onOptionSelected = { viewModel.onEvent(NotificationUiEvent.OnFilterSelected(it)) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    state.isLoading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    state.errorMessage != null && state.notifications.isEmpty() -> {
                        AppCard(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .padding(16.dp)
                                .align(Alignment.Center)
                        ) {
                            Text(
                                text = state.errorMessage!!,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            PrimaryButton(
                                text = "Réessayer",
                                onClick = { viewModel.onEvent(NotificationUiEvent.OnRefresh) }
                            )
                        }
                    }
                    state.filteredNotifications.isEmpty() -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsNone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Aucune notification",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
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
                                    }
                                }
                            }
                            items(state.filteredNotifications, key = { it.id }) { notif ->
                                val icon = when (notif.type) {
                                    TypeNotification.SESSION -> Icons.Default.School
                                    TypeNotification.OFFRE -> Icons.Default.Work
                                    TypeNotification.PLANNING -> Icons.Default.CalendarMonth
                                    else -> Icons.Default.Info
                                }
                                NotificationCard(
                                    title = notif.titre,
                                    message = notif.message,
                                    timestamp = notif.dateCreation.take(10),
                                    isRead = notif.estLue,
                                    icon = icon,
                                    onClick = {
                                        viewModel.onEvent(NotificationUiEvent.OnMarkAsRead(notif.id))
                                        onNavigateToTarget(notif.type)
                                    },
                                    onDeleteClick = { deleteTarget = notif }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
