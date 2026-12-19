package com.gouasso.app.domain.usecase.notification

import com.gouasso.app.domain.model.Notification
import com.gouasso.app.domain.repository.NotificationRepository
import javax.inject.Inject

class GetEncadreurNotificationsUseCase @Inject constructor(
    private val repository: NotificationRepository
) {
    suspend operator fun invoke(): Result<List<Notification>> {
        return repository.getNotifications()
    }
}
