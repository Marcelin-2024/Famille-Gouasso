package com.gouasso.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.gouasso.app.data.remote.firebase.FirestoreManager
import com.gouasso.app.data.remote.firebase.OperationType
import com.gouasso.app.data.remote.firebase.asPlanning
import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.model.StatutCandidature
import com.gouasso.app.domain.repository.PlanningRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebasePlanningRepositoryImpl @Inject constructor(
    private val firestoreManager: FirestoreManager
) : PlanningRepository {

    private val db: FirebaseFirestore
        get() = firestoreManager.db

    override suspend fun getPlannings(): Result<List<Planning>> = try {
        val userId = firestoreManager.requireUserId()
        val snapshot = db.collection(FirestoreManager.COLLECTION_PLANNINGS)
            .whereEqualTo("encadreur_id", userId)
            .orderBy("jour_semaine", Query.Direction.ASCENDING)
            .orderBy("heure_debut", Query.Direction.ASCENDING)
            .get()
            .await()
        Result.success(snapshot.documents.map { it.asPlanning() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_PLANNINGS)
        Result.failure(e)
    }

    override suspend fun createPlanning(
        candidatureId: String,
        nomEnfant: String,
        matiere: String,
        jourSemaine: Int,
        heureDebut: String,
        heureFin: String,
        lieu: String
    ): Result<Planning> = try {
        val userId = firestoreManager.requireUserId()
        val cleanCandidatureId = candidatureId.trim()
        val cleanNomEnfant = nomEnfant.trim()
        val cleanMatiere = matiere.trim()
        val cleanHeureDebut = heureDebut.trim()
        val cleanHeureFin = heureFin.trim()
        val cleanLieu = lieu.trim().ifBlank { "Domicile famille" }

        require(cleanCandidatureId.isNotBlank()) { "Une candidature acceptée est obligatoire pour créer un planning." }
        require(cleanNomEnfant.isNotBlank()) { "Le nom de l'élève est obligatoire." }
        require(cleanMatiere.isNotBlank()) { "La matière est obligatoire." }
        require(jourSemaine in 1..7) { "Le jour de la semaine doit être compris entre 1 et 7." }
        require(cleanHeureFin > cleanHeureDebut) { "L'heure de fin doit être postérieure à l'heure de début." }

        val candSnap = db.collection(FirestoreManager.COLLECTION_CANDIDATURES)
            .document(cleanCandidatureId)
            .get()
            .await()

        if (!candSnap.exists() || candSnap.getString("encadreur_id") != userId) {
            throw IllegalStateException("Candidature introuvable pour cet encadreur.")
        }
        if (candSnap.getString("statut") != StatutCandidature.ACCEPTEE.name) {
            throw IllegalStateException("La candidature doit être acceptée par la famille avant de créer un planning.")
        }
        val familleId = candSnap.getString("famille_id").orEmpty()
        if (familleId.isBlank()) {
            throw IllegalStateException("Famille associée à la candidature introuvable.")
        }

        if (hasPlanningConflict(userId, jourSemaine, cleanHeureDebut, cleanHeureFin, excludeId = null)) {
            throw IllegalStateException("Un conflit de planning existe déjà sur ce créneau horaire.")
        }

        val docRef = db.collection(FirestoreManager.COLLECTION_PLANNINGS).document()
        val payload = mapOf(
            "encadreur_id" to userId,
            "candidature_id" to cleanCandidatureId,
            "famille_id" to familleId,
            "nom_enfant" to cleanNomEnfant,
            "matiere" to cleanMatiere,
            "jour_semaine" to jourSemaine,
            "heure_debut" to cleanHeureDebut,
            "heure_fin" to cleanHeureFin,
            "lieu" to cleanLieu,
            "est_actif" to true,
            "created_at" to FieldValue.serverTimestamp(),
            "updated_at" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        Result.success(docRef.get().await().asPlanning())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.CREATE, FirestoreManager.COLLECTION_PLANNINGS)
        Result.failure(e)
    }

    override suspend fun updatePlanning(
        planningId: String,
        nomEnfant: String,
        matiere: String,
        jourSemaine: Int,
        heureDebut: String,
        heureFin: String,
        lieu: String,
        estActif: Boolean
    ): Result<Planning> = try {
        val userId = firestoreManager.requireUserId()
        val cleanNomEnfant = nomEnfant.trim()
        val cleanMatiere = matiere.trim()
        val cleanHeureDebut = heureDebut.trim()
        val cleanHeureFin = heureFin.trim()
        val cleanLieu = lieu.trim().ifBlank { "Domicile famille" }

        require(cleanNomEnfant.isNotBlank()) { "Le nom de l'élève est obligatoire." }
        require(cleanMatiere.isNotBlank()) { "La matière est obligatoire." }
        require(jourSemaine in 1..7) { "Le jour de la semaine doit être compris entre 1 et 7." }
        require(cleanHeureFin > cleanHeureDebut) { "L'heure de fin doit être postérieure à l'heure de début." }

        if (estActif && hasPlanningConflict(userId, jourSemaine, cleanHeureDebut, cleanHeureFin, excludeId = planningId)) {
            throw IllegalStateException("Un conflit de planning existe déjà sur ce créneau horaire.")
        }

        val docRef = db.collection(FirestoreManager.COLLECTION_PLANNINGS).document(planningId)
        val updates = mapOf(
            "nom_enfant" to cleanNomEnfant,
            "matiere" to cleanMatiere,
            "jour_semaine" to jourSemaine,
            "heure_debut" to cleanHeureDebut,
            "heure_fin" to cleanHeureFin,
            "lieu" to cleanLieu,
            "est_actif" to estActif,
            "updated_at" to FieldValue.serverTimestamp()
        )
        docRef.update(updates).await()
        Result.success(docRef.get().await().asPlanning())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_PLANNINGS}/$planningId")
        Result.failure(e)
    }

    override suspend fun deletePlanning(planningId: String): Result<Boolean> = try {
        val userId = firestoreManager.requireUserId()
        val linkedSessions = db.collection(FirestoreManager.COLLECTION_SESSIONS)
            .whereEqualTo("encadreur_id", userId)
            .whereEqualTo("planning_id", planningId)
            .limit(1)
            .get()
            .await()

        if (!linkedSessions.isEmpty) {
            throw IllegalStateException(
                "Impossible de supprimer ce planning car des séances y sont déjà rattachées. Désactivez-le plutôt."
            )
        }

        db.collection(FirestoreManager.COLLECTION_PLANNINGS).document(planningId).delete().await()
        Result.success(true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.DELETE, "${FirestoreManager.COLLECTION_PLANNINGS}/$planningId")
        Result.failure(e)
    }

    private suspend fun hasPlanningConflict(
        userId: String,
        jourSemaine: Int,
        heureDebut: String,
        heureFin: String,
        excludeId: String?
    ): Boolean {
        val existing = db.collection(FirestoreManager.COLLECTION_PLANNINGS)
            .whereEqualTo("encadreur_id", userId)
            .get()
            .await()
            .documents
            .map { it.asPlanning() }

        return existing.any { item ->
            item.estActif &&
                item.id != excludeId &&
                item.jourSemaine == jourSemaine &&
                !(heureFin <= item.heureDebut || heureDebut >= item.heureFin)
        }
    }
}
