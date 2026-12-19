package com.gouasso.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.gouasso.app.data.remote.firebase.FirestoreManager
import com.gouasso.app.data.remote.firebase.OperationType
import com.gouasso.app.data.remote.firebase.asCandidature
import com.gouasso.app.data.remote.firebase.asOffreFamille
import com.gouasso.app.domain.model.Candidature
import com.gouasso.app.domain.model.OffreFamille
import com.gouasso.app.domain.model.StatutCandidature
import com.gouasso.app.domain.model.StatutOffre
import com.gouasso.app.domain.repository.OffreFamilleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseOffreFamilleRepositoryImpl @Inject constructor(
    private val firestoreManager: FirestoreManager
) : OffreFamilleRepository {

    private val db: FirebaseFirestore
        get() = firestoreManager.db

    override suspend fun getOffresDisponibles(): Result<List<OffreFamille>> = try {
        firestoreManager.requireUserId()
        val snapshot = db.collection(FirestoreManager.COLLECTION_OFFRES)
            .whereEqualTo("statut", StatutOffre.DISPONIBLE.name)
            .orderBy("created_at", Query.Direction.DESCENDING)
            .get()
            .await()
        Result.success(snapshot.documents.map { it.asOffreFamille() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_OFFRES)
        Result.failure(e)
    }

    override suspend fun getMesCandidatures(): Result<List<Candidature>> = try {
        val userId = firestoreManager.requireUserId()
        val snapshot = db.collection(FirestoreManager.COLLECTION_CANDIDATURES)
            .whereEqualTo("encadreur_id", userId)
            .orderBy("created_at", Query.Direction.DESCENDING)
            .get()
            .await()
        Result.success(snapshot.documents.map { it.asCandidature() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_CANDIDATURES)
        Result.failure(e)
    }

    override suspend fun postulerOffre(offreId: String, motivation: String?): Result<Boolean> = try {
        val userId = firestoreManager.requireUserId()
        val cleanOffreId = offreId.trim()
        require(cleanOffreId.isNotBlank()) { "Offre invalide." }
        val cleanMotivation = motivation?.trim()?.takeIf { it.isNotBlank() }

        val offreRef = db.collection(FirestoreManager.COLLECTION_OFFRES).document(cleanOffreId)
        val candDocId = "${cleanOffreId}_$userId"
        val candRef = db.collection(FirestoreManager.COLLECTION_CANDIDATURES).document(candDocId)

        db.runTransaction { transaction ->
            val offreSnap = transaction.get(offreRef)
            if (!offreSnap.exists()) {
                throw IllegalStateException("Cette offre n'existe plus.")
            }
            if (offreSnap.getString("statut") != StatutOffre.DISPONIBLE.name) {
                throw IllegalStateException("Cette offre n'est plus disponible.")
            }
            val familleId = offreSnap.getString("famille_id").orEmpty()
            if (familleId.isBlank()) {
                throw IllegalStateException("Famille propriétaire introuvable pour cette offre.")
            }
            if (familleId == userId) {
                throw IllegalStateException("Vous ne pouvez pas postuler à votre propre offre.")
            }
            val existingCand = transaction.get(candRef)
            if (existingCand.exists()) {
                throw IllegalStateException("Vous avez déjà postulé à cette offre.")
            }

            val payload = buildMap<String, Any> {
                put("offre_id", cleanOffreId)
                put("encadreur_id", userId)
                put("famille_id", familleId)
                put("statut", StatutCandidature.EN_ATTENTE.name)
                if (cleanMotivation != null) put("motivation", cleanMotivation)
                put("created_at", FieldValue.serverTimestamp())
                put("updated_at", FieldValue.serverTimestamp())
            }
            transaction.set(candRef, payload)
        }.await()

        Result.success(true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.CREATE, FirestoreManager.COLLECTION_CANDIDATURES)
        Result.failure(e)
    }

    override suspend fun updateCandidatureMotivation(
        candidatureId: String,
        motivation: String?
    ): Result<Boolean> = try {
        val userId = firestoreManager.requireUserId()
        val cleanId = candidatureId.trim()
        require(cleanId.isNotBlank()) { "Candidature invalide." }
        val cleanMotivation = motivation?.trim()?.takeIf { it.isNotBlank() }

        val candRef = db.collection(FirestoreManager.COLLECTION_CANDIDATURES).document(cleanId)
        db.runTransaction { transaction ->
            val snap = transaction.get(candRef)
            if (!snap.exists() || snap.getString("encadreur_id") != userId) {
                throw IllegalStateException("Candidature introuvable.")
            }
            if (snap.getString("statut") != StatutCandidature.EN_ATTENTE.name) {
                throw IllegalStateException("Impossible de modifier une candidature déjà traitée.")
            }
            transaction.update(
                candRef,
                mapOf(
                    "motivation" to (cleanMotivation ?: FieldValue.delete()),
                    "updated_at" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        Result.success(true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_CANDIDATURES}/$candidatureId")
        Result.failure(e)
    }

    override suspend fun cancelCandidature(candidatureId: String): Result<Boolean> = try {
        val userId = firestoreManager.requireUserId()
        val cleanId = candidatureId.trim()
        require(cleanId.isNotBlank()) { "Candidature invalide." }

        val candRef = db.collection(FirestoreManager.COLLECTION_CANDIDATURES).document(cleanId)
        db.runTransaction { transaction ->
            val snap = transaction.get(candRef)
            if (!snap.exists() || snap.getString("encadreur_id") != userId) {
                throw IllegalStateException("Candidature introuvable.")
            }
            if (snap.getString("statut") != StatutCandidature.EN_ATTENTE.name) {
                throw IllegalStateException("Impossible d'annuler une candidature déjà traitée.")
            }
            transaction.delete(candRef)
        }.await()
        Result.success(true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.DELETE, "${FirestoreManager.COLLECTION_CANDIDATURES}/$candidatureId")
        Result.failure(e)
    }
}
