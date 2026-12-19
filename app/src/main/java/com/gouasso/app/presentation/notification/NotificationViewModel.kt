package com.gouasso.app.presentation.notification

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gouasso.app.domain.model.ErrorMapper
import com.gouasso.app.domain.model.Notification
import com.gouasso.app.domain.model.TypeNotification
import com.gouasso.app.domain.usecase.notification.DeleteNotificationUseCase
import com.gouasso.app.domain.usecase.notification.GetEncadreurNotificationsUseCase
import com.gouasso.app.domain.usecase.notification.MarkNotificationReadUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NotificationUiState(
    val isLoading: Boolean = false,
    val notifications: List<Notification> = emptyList(),
    val selectedFilter: String = "Toutes",
    val errorMessage: String? = null
) {
    val filteredNotifications: List<Notification>
        get() = when (selectedFilter) {
            "Non lues" -> notifications.filter { !it.estLue }
            "Sessions" -> notifications.filter { it.type == TypeNotification.SESSION }
            "Demandes", "Offres" -> notifications.filter { it.type == TypeNotification.OFFRE }
            "Planning" -> notifications.filter { it.type == TypeNotification.PLANNING }
            else -> notifications
        }
}

sealed interface NotificationUiEvent {
    data object OnRefresh : NotificationUiEvent
    data class OnFilterSelected(val filter: String) : NotificationUiEvent
    data class OnMarkAsRead(val notificationId: String) : NotificationUiEvent
    data class OnDeleteNotification(val notificationId: String) : NotificationUiEvent
}

@HiltViewModel
class NotificationViewModel @Inject constructor(
    private val getEncadreurNotificationsUseCase: GetEncadreurNotificationsUseCase,
    private val markNotificationReadUseCase: MarkNotificationReadUseCase,
    private val deleteNotificationUseCase: DeleteNotificationUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationUiState())
    val uiState: StateFlow<NotificationUiState> = _uiState.asStateFlow()

    init {
        loadNotifications()
    }

    fun onEvent(event: NotificationUiEvent) {
        when (event) {
            NotificationUiEvent.OnRefresh -> loadNotifications()
            is NotificationUiEvent.OnFilterSelected -> onFilterSelected(event.filter)
            is NotificationUiEvent.OnMarkAsRead -> markAsRead(event.notificationId)
            is NotificationUiEvent.OnDeleteNotification -> deleteNotification(event.notificationId)
        }
    }

    fun loadNotifications() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = getEncadreurNotificationsUseCase()
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    notifications = result.getOrNull() ?: emptyList(),
                    errorMessage = result.exceptionOrNull()?.let {
                        ErrorMapper.map(it, "Erreur de chargement des notifications").message
                    }
                )
            }
        }
    }

    fun onFilterSelected(filter: String) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun markAsRead(notificationId: String) {
        viewModelScope.launch {
            markNotificationReadUseCase(notificationId).fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(
                            notifications = state.notifications.map {
                                if (it.id == notificationId) it.copy(estLue = true) else it
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(errorMessage = ErrorMapper.map(err, "Mise à jour impossible").message)
                    }
                }
            )
        }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            deleteNotificationUseCase(notificationId).fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(
                            notifications = state.notifications.filterNot { it.id == notificationId },
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(errorMessage = ErrorMapper.map(err, "Suppression impossible").message)
                    }
                }
            )
        }
    }
}
