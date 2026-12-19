package com.gouasso.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.gouasso.app.data.remote.firebase.FirestoreManager
import com.gouasso.app.data.remote.firebase.OperationType
import com.gouasso.app.data.remote.firebase.asDemandePlanning
import com.gouasso.app.data.remote.firebase.asPlanning
import com.gouasso.app.data.remote.firebase.asSessionModel
import com.gouasso.app.domain.model.DemandePlanning
import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.StatutDemande
import com.gouasso.app.domain.model.TypeDemandePlanning
import com.gouasso.app.domain.repository.FamilyPlanningSessionRepository
import com.gouasso.app.domain.repository.OtpValidationResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseFamilyPlanningSessionRepositoryImpl @Inject constructor(
    private val firestoreManager: FirestoreManager
) : FamilyPlanningSessionRepository {

    private val db: FirebaseFirestore
        get() = firestoreManager.db

    override suspend fun getFamilyPlannings(): Result<List<Planning>> = try {
        val uid = firestoreManager.requireUserId()
        val snap = db.collection(FirestoreManager.COLLECTION_PLANNINGS)
            .whereEqualTo("famille_id", uid)
            .orderBy("jour_semaine", Query.Direction.ASCENDING)
            .orderBy("heure_debut", Query.Direction.ASCENDING)
            .get()
            .await()
        Result.success(snap.documents.map { it.asPlanning() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_PLANNINGS)
        Result.failure(e)
    }

    override suspend fun getFamilyDemandesPlanning(): Result<List<DemandePlanning>> = try {
        val uid = firestoreManager.requireUserId()
        val snap = db.collection(FirestoreManager.COLLECTION_DEMANDES_PLANNING)
            .whereEqualTo("famille_id", uid)
            .orderBy("created_at", Query.Direction.DESCENDING)
            .get()
            .await()
        Result.success(snap.documents.map { it.asDemandePlanning() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_DEMANDES_PLANNING)
        Result.failure(e)
    }

    override suspend fun createDemandePlanning(
        encadreurId: String,
        planningId: String?,
        enfantId: String?,
        nomEnfant: String,
        matiere: String,
        type: TypeDemandePlanning,
        jourSemaine: Int,
        heureDebut: String,
        heureFin: String,
        lieu: String,
        motif: String?
    ): Result<DemandePlanning> = try {
        val uid = firestoreManager.requireUserId()
        val timeRegex = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
        require(encadreurId.isNotBlank()) { "Veuillez sélectionner un encadreur." }
        require(nomEnfant.isNotBlank()) { "Veuillez indiquer l'enfant." }
        require(matiere.isNotBlank()) { "Veuillez indiquer la matière." }
        require(jourSemaine in 1..7) { "Jour de la semaine invalide." }
        require(timeRegex.matches(heureDebut.trim())) { "Heure de début invalide (format HH:mm)." }
        require(timeRegex.matches(heureFin.trim())) { "Heure de fin invalide (format HH:mm)." }
        require(heureFin.trim() > heureDebut.trim()) { "L'heure de fin doit être après l'heure de début." }
        require(lieu.isNotBlank()) { "Veuillez indiquer le lieu." }

        val docRef = db.collection(FirestoreManager.COLLECTION_DEMANDES_PLANNING).document()
        val payload = buildMap<String, Any> {
            put("famille_id", uid)
            put("encadreur_id", encadreurId.trim())
            planningId?.trim()?.takeIf { it.isNotBlank() }?.let { put("planning_id", it) }
            enfantId?.trim()?.takeIf { it.isNotBlank() }?.let { put("enfant_id", it) }
            put("nom_enfant", nomEnfant.trim())
            put("matiere", matiere.trim())
            put("type", type.name)
            put("jour_semaine", jourSemaine)
            put("heure_debut", heureDebut.trim())
            put("heure_fin", heureFin.trim())
            put("lieu", lieu.trim())
            motif?.trim()?.takeIf { it.isNotBlank() }?.let { put("motif", it) }
            put("statut", StatutDemande.EN_ATTENTE.name)
            put("created_at", FieldValue.serverTimestamp())
            put("updated_at", FieldValue.serverTimestamp())
        }
        docRef.set(payload).await()
        Result.success(docRef.get().await().asDemandePlanning())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.CREATE, FirestoreManager.COLLECTION_DEMANDES_PLANNING)
        Result.failure(e)
    }

    override suspend fun cancelDemandePlanning(requestId: String): Result<Unit> = try {
        val uid = firestoreManager.requireUserId()
        val docRef = db.collection(FirestoreManager.COLLECTION_DEMANDES_PLANNING).document(requestId)
        db.runTransaction { tx ->
            val snap = tx.get(docRef)
            if (!snap.exists() || snap.getString("famille_id") != uid) {
                throw IllegalStateException("Proposition introuvable.")
            }
            if (snap.getString("statut") != StatutDemande.EN_ATTENTE.name) {
                throw IllegalStateException("Seule une proposition en attente peut être annulée.")
            }
            tx.update(
                docRef,
                mapOf(
                    "statut" to StatutDemande.ANNULEE.name,
                    "updated_at" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_DEMANDES_PLANNING}/$requestId")
        Result.failure(e)
    }

    override suspend fun getFamilySessions(): Result<List<SessionModel>> = try {
        val uid = firestoreManager.requireUserId()
        val snap = db.collection(FirestoreManager.COLLECTION_SESSIONS)
            .whereEqualTo("famille_id", uid)
            .orderBy("date_session", Query.Direction.DESCENDING)
            .orderBy("heure_debut", Query.Direction.DESCENDING)
            .get()
            .await()
        Result.success(snap.documents.map { it.asSessionModel() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_SESSIONS)
        Result.failure(e)
    }

    override suspend fun getSessionById(sessionId: String): Result<SessionModel> = try {
        firestoreManager.requireUserId()
        val snap = db.collection(FirestoreManager.COLLECTION_SESSIONS)
            .document(sessionId.trim())
            .get()
            .await()
        if (!snap.exists()) {
            throw IllegalStateException("Séance introuvable.")
        }
        Result.success(snap.asSessionModel())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.GET, "${FirestoreManager.COLLECTION_SESSIONS}/$sessionId")
        Result.failure(e)
    }

    override suspend fun sendSessionOtp(sessionId: String): Result<String> = try {
        firestoreManager.requireUserId()
        val result = firestoreManager.functions
            .getHttpsCallable("sendSessionOtp")
            .call(mapOf("session_id" to sessionId.trim()))
            .await()
        @Suppress("UNCHECKED_CAST")
        val map = result.data as? Map<String, Any?>
        val message = (map?.get("message") as? String)?.takeIf { it.isNotBlank() }
        Result.success(message ?: "Un code OTP a été envoyé à votre adresse e-mail.")
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.WRITE, "${FirestoreManager.COLLECTION_SESSION_OTPS}/$sessionId")
        Result.failure(e)
    }

    override suspend fun validateSessionOtp(
        sessionId: String,
        otpCode: String
    ): Result<OtpValidationResponse> = try {
        firestoreManager.requireUserId()
        val cleanCode = otpCode.trim()
        require(cleanCode.length == 6 && cleanCode.all { it.isDigit() }) {
            "Le code OTP doit contenir exactement 6 chiffres."
        }
        val result = firestoreManager.functions
            .getHttpsCallable("validateSessionOtp")
            .call(
                mapOf(
                    "session_id" to sessionId.trim(),
                    "otp_code" to cleanCode
                )
            )
            .await()
        @Suppress("UNCHECKED_CAST")
        val map = result.data as? Map<String, Any?>
            ?: throw IllegalStateException("Réponse serveur invalide lors de la validation OTP.")
        val success = (map["success"] as? Boolean) ?: false
        val message = (map["message"] as? String)?.takeIf { it.isNotBlank() }
            ?: if (success) "Séance validée avec succès !" else "Code OTP incorrect."
        val txCreated = (map["transaction_created"] as? Boolean) ?: false
        Result.success(OtpValidationResponse(success = success, message = message, transactionCreated = txCreated))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_SESSION_OTPS}/$sessionId")
        Result.failure(e)
    }
}
