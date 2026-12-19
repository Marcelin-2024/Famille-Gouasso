package com.gouasso.app.domain.usecase.notification

import com.gouasso.app.domain.repository.NotificationRepository
import javax.inject.Inject

class DeleteNotificationUseCase @Inject constructor(
    private val repository: NotificationRepository
) {
    suspend operator fun invoke(notificationId: String): Result<Boolean> {
        if (notificationId.isBlank()) {
            return Result.failure(IllegalArgumentException("Notification invalide."))
        }
        return repository.deleteNotification(notificationId)
    }
}
