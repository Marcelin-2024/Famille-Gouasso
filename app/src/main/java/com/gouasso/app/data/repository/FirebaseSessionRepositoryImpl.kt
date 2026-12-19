package com.gouasso.app.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.gouasso.app.data.remote.firebase.FirestoreManager
import com.gouasso.app.data.remote.firebase.OperationType
import com.gouasso.app.data.remote.firebase.asSessionModel
import com.gouasso.app.data.remote.firebase.toSessionModel
import com.gouasso.app.domain.model.GeoCoordinates
import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.SessionReport
import com.gouasso.app.domain.repository.SessionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseSessionRepositoryImpl @Inject constructor(
    private val firestoreManager: FirestoreManager
) : SessionRepository {

    private val db: FirebaseFirestore
        get() = firestoreManager.db

    override suspend fun getSessions(): Result<List<SessionModel>> = try {
        val userId = firestoreManager.requireUserId()
        val snapshot = db.collection(FirestoreManager.COLLECTION_SESSIONS)
            .whereEqualTo("encadreur_id", userId)
            .orderBy("date_session", Query.Direction.DESCENDING)
            .orderBy("heure_debut", Query.Direction.DESCENDING)
            .get()
            .await()
        Result.success(snapshot.documents.map { it.asSessionModel() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_SESSIONS)
        Result.failure(e)
    }

    override suspend fun getSessionById(sessionId: String): Result<SessionModel> = try {
        firestoreManager.requireUserId()
        val snapshot = db.collection(FirestoreManager.COLLECTION_SESSIONS)
            .document(sessionId)
            .get()
            .await()
        if (!snapshot.exists()) {
            throw IllegalStateException("Séance introuvable.")
        }
        Result.success(snapshot.asSessionModel())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.GET, "${FirestoreManager.COLLECTION_SESSIONS}/$sessionId")
        Result.failure(e)
    }

    override suspend fun createSessionFromPlanning(
        planning: Planning,
        dateSession: String
    ): Result<SessionModel> = try {
        firestoreManager.requireUserId()
        val result = firestoreManager.functions
            .getHttpsCallable("createSessionFromPlanning")
            .call(
                mapOf(
                    "planning_id" to planning.id,
                    "date_session" to dateSession.trim()
                )
            )
            .await()
        @Suppress("UNCHECKED_CAST")
        val map = result.data as? Map<String, Any?>
            ?: throw IllegalStateException("Réponse serveur invalide lors de la création de séance.")
        Result.success(map.toSessionModel())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.CREATE, FirestoreManager.COLLECTION_SESSIONS)
        Result.failure(e)
    }

    override suspend fun startSessionWithGps(
        sessionId: String,
        coordinates: GeoCoordinates
    ): Result<SessionModel> = try {
        firestoreManager.requireUserId()
        val result = firestoreManager.functions
            .getHttpsCallable("startSessionWithGps")
            .call(
                mapOf(
                    "session_id" to sessionId,
                    "latitude" to coordinates.latitude,
                    "longitude" to coordinates.longitude,
                    "accuracy" to coordinates.accuracyMeters.toDouble()
                )
            )
            .await()
        @Suppress("UNCHECKED_CAST")
        val map = result.data as? Map<String, Any?>
            ?: throw IllegalStateException("Réponse serveur invalide au démarrage GPS de la séance.")
        Result.success(map.toSessionModel())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_SESSIONS}/$sessionId")
        Result.failure(e)
    }

    override suspend fun endSession(sessionId: String): Result<SessionModel> = try {
        firestoreManager.requireUserId()
        val result = firestoreManager.functions
            .getHttpsCallable("endSession")
            .call(mapOf("session_id" to sessionId))
            .await()
        @Suppress("UNCHECKED_CAST")
        val map = result.data as? Map<String, Any?>
            ?: throw IllegalStateException("Réponse serveur invalide à la clôture de la séance.")
        Result.success(map.toSessionModel())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_SESSIONS}/$sessionId")
        Result.failure(e)
    }

    override suspend fun submitBilan(report: SessionReport): Result<SessionModel> = try {
        firestoreManager.requireUserId()
        val payload = buildMap<String, Any> {
            put("session_id", report.sessionId)
            put("deroulement", report.deroulement.label)
            put("contenu_aborde", report.contenuAborde.trim())
            put("niveau_comprehension", report.niveauComprehension.label)
            if (!report.observations.isNullOrBlank()) {
                put("observations", report.observations.trim())
            }
        }
        val result = firestoreManager.functions
            .getHttpsCallable("submitSessionBilan")
            .call(payload)
            .await()
        @Suppress("UNCHECKED_CAST")
        val map = result.data as? Map<String, Any?>
            ?: throw IllegalStateException("Réponse serveur invalide lors de l'envoi du bilan.")
        Result.success(map.toSessionModel())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_SESSIONS}/${report.sessionId}")
        Result.failure(e)
    }

    override suspend fun submitSummary(
        sessionId: String,
        resume: String,
        notionsTravaillees: String?,
        observationsPedagogiques: String?
    ): Result<SessionModel> = try {
        firestoreManager.requireUserId()
        val contenu = notionsTravaillees?.trim()?.takeIf { it.isNotBlank() } ?: resume.trim()
        val observations = observationsPedagogiques?.trim()?.takeIf { it.isNotBlank() } ?: resume.trim()

        val result = firestoreManager.functions
            .getHttpsCallable("submitSessionBilan")
            .call(
                mapOf(
                    "session_id" to sessionId,
                    "deroulement" to "Oui, normalement",
                    "contenu_aborde" to contenu,
                    "niveau_comprehension" to "Bon",
                    "observations" to observations
                )
            )
            .await()
        @Suppress("UNCHECKED_CAST")
        val map = result.data as? Map<String, Any?>
            ?: throw IllegalStateException("Réponse serveur invalide lors de la soumission du résumé.")
        Result.success(map.toSessionModel())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_SESSIONS}/$sessionId")
        Result.failure(e)
    }

    override suspend fun sendSessionOtp(sessionId: String): Result<String> = try {
        firestoreManager.requireUserId()
        val result = firestoreManager.functions
            .getHttpsCallable("sendSessionOtp")
            .call(mapOf("session_id" to sessionId))
            .await()
        @Suppress("UNCHECKED_CAST")
        val map = result.data as? Map<String, Any?>
        val success = (map?.get("success") as? Boolean) ?: true
        val message = (map?.get("message") as? String)?.takeIf { it.isNotBlank() }
        if (!success) {
            throw IllegalStateException(message ?: "Échec de l'envoi du code OTP.")
        }
        Result.success(message ?: "Un code OTP vient d'être envoyé par e-mail au parent.")
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.WRITE, "${FirestoreManager.COLLECTION_SESSION_OTPS}/$sessionId")
        Result.failure(e)
    }
}
