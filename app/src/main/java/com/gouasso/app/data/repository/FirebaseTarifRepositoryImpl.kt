package com.gouasso.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.gouasso.app.data.remote.firebase.FirestoreManager
import com.gouasso.app.data.remote.firebase.OperationType
import com.gouasso.app.data.remote.firebase.asTarif
import com.gouasso.app.domain.model.PaymentConfig
import com.gouasso.app.domain.model.Tarif
import com.gouasso.app.domain.repository.TarifRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseTarifRepositoryImpl @Inject constructor(
    private val firestoreManager: FirestoreManager
) : TarifRepository {

    private val db: FirebaseFirestore
        get() = firestoreManager.db

    override suspend fun getTarifs(): Result<List<Tarif>> = try {
        val userId = firestoreManager.requireUserId()
        val snapshot = db.collection(FirestoreManager.COLLECTION_TARIFS)
            .whereEqualTo("encadreur_id", userId)
            .orderBy("created_at", Query.Direction.DESCENDING)
            .get()
            .await()
        Result.success(snapshot.documents.map { it.asTarif() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_TARIFS)
        Result.failure(e)
    }

    override suspend fun createTarif(
        matiere: String,
        niveauScolaire: String,
        montantHoraire: Double,
        description: String?
    ): Result<Tarif> = try {
        val userId = firestoreManager.requireUserId()
        val cleanMatiere = matiere.trim()
        val cleanNiveau = niveauScolaire.trim()
        val cleanDescription = description?.trim()?.takeIf { it.isNotBlank() }

        require(cleanMatiere.isNotBlank()) { "La matière est obligatoire." }
        require(cleanNiveau.isNotBlank()) { "Le niveau scolaire est obligatoire." }
        require(montantHoraire > 0.0) { "Le tarif horaire doit être strictement positif." }

        val docRef = db.collection(FirestoreManager.COLLECTION_TARIFS).document()
        val payload = buildMap<String, Any> {
            put("encadreur_id", userId)
            put("matiere", cleanMatiere)
            put("niveau_scolaire", cleanNiveau)
            put("montant_horaire", montantHoraire)
            put("devise", PaymentConfig.CURRENCY)
            if (cleanDescription != null) put("description", cleanDescription)
            put("est_actif", true)
            put("created_at", FieldValue.serverTimestamp())
            put("updated_at", FieldValue.serverTimestamp())
        }

        docRef.set(payload).await()
        Result.success(docRef.get().await().asTarif())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.CREATE, FirestoreManager.COLLECTION_TARIFS)
        Result.failure(e)
    }

    override suspend fun updateTarif(
        tarifId: String,
        matiere: String,
        niveauScolaire: String,
        montantHoraire: Double,
        description: String?,
        estActif: Boolean
    ): Result<Tarif> = try {
        firestoreManager.requireUserId()
        val cleanMatiere = matiere.trim()
        val cleanNiveau = niveauScolaire.trim()
        val cleanDescription = description?.trim()?.takeIf { it.isNotBlank() }

        require(cleanMatiere.isNotBlank()) { "La matière est obligatoire." }
        require(cleanNiveau.isNotBlank()) { "Le niveau scolaire est obligatoire." }
        require(montantHoraire > 0.0) { "Le tarif horaire doit être strictement positif." }

        val docRef = db.collection(FirestoreManager.COLLECTION_TARIFS).document(tarifId)
        val updates = mutableMapOf<String, Any>(
            "matiere" to cleanMatiere,
            "niveau_scolaire" to cleanNiveau,
            "montant_horaire" to montantHoraire,
            "description" to (cleanDescription ?: FieldValue.delete()),
            "est_actif" to estActif,
            "updated_at" to FieldValue.serverTimestamp()
        )
        docRef.update(updates).await()
        Result.success(docRef.get().await().asTarif())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_TARIFS}/$tarifId")
        Result.failure(e)
    }

    override suspend fun deleteTarif(tarifId: String): Result<Boolean> = try {
        firestoreManager.requireUserId()
        db.collection(FirestoreManager.COLLECTION_TARIFS).document(tarifId).delete().await()
        Result.success(true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.DELETE, "${FirestoreManager.COLLECTION_TARIFS}/$tarifId")
        Result.failure(e)
    }
}
