package com.gouasso.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.gouasso.app.data.remote.firebase.FirestoreManager
import com.gouasso.app.data.remote.firebase.OperationType
import com.gouasso.app.data.remote.firebase.asNotification
import com.gouasso.app.domain.model.Notification
import com.gouasso.app.domain.repository.NotificationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseNotificationRepositoryImpl @Inject constructor(
    private val firestoreManager: FirestoreManager
) : NotificationRepository {

    private val db: FirebaseFirestore
        get() = firestoreManager.db

    override suspend fun getNotifications(): Result<List<Notification>> = try {
        val userId = firestoreManager.requireUserId()
        val snapshot = db.collection(FirestoreManager.COLLECTION_NOTIFICATIONS)
            .whereEqualTo("famille_id", userId)
            .orderBy("created_at", Query.Direction.DESCENDING)
            .get()
            .await()
        Result.success(snapshot.documents.map { it.asNotification() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_NOTIFICATIONS)
        Result.failure(e)
    }

    override suspend fun markAsRead(notificationId: String): Result<Boolean> = try {
        firestoreManager.requireUserId()
        val path = "${FirestoreManager.COLLECTION_NOTIFICATIONS}/$notificationId"
        db.document(path)
            .update(
                mapOf(
                    "est_lue" to true,
                    "updated_at" to FieldValue.serverTimestamp()
                )
            )
            .await()
        Result.success(true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_NOTIFICATIONS}/$notificationId")
        Result.failure(e)
    }

    override suspend fun deleteNotification(notificationId: String): Result<Boolean> = try {
        firestoreManager.requireUserId()
        val cleanId = notificationId.trim()
        require(cleanId.isNotBlank()) { "Notification invalide." }
        db.collection(FirestoreManager.COLLECTION_NOTIFICATIONS)
            .document(cleanId)
            .delete()
            .await()
        Result.success(true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.DELETE, "${FirestoreManager.COLLECTION_NOTIFICATIONS}/$notificationId")
        Result.failure(e)
    }
}
