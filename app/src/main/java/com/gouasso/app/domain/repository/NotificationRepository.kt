package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.Notification

interface NotificationRepository {
    suspend fun getNotifications(): Result<List<Notification>>
    suspend fun markAsRead(notificationId: String): Result<Boolean>
    suspend fun deleteNotification(notificationId: String): Result<Boolean>
}
