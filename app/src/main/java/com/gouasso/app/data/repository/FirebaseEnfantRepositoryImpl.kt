package com.gouasso.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.gouasso.app.data.remote.firebase.FirestoreManager
import com.gouasso.app.data.remote.firebase.OperationType
import com.gouasso.app.data.remote.firebase.asEnfant
import com.gouasso.app.domain.model.Enfant
import com.gouasso.app.domain.repository.EnfantRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseEnfantRepositoryImpl @Inject constructor(
    private val firestoreManager: FirestoreManager
) : EnfantRepository {

    private val db: FirebaseFirestore
        get() = firestoreManager.db

    override suspend fun getEnfants(): Result<List<Enfant>> = try {
        val uid = firestoreManager.requireUserId()
        val snap = db.collection(FirestoreManager.COLLECTION_ENFANTS)
            .whereEqualTo("famille_id", uid)
            .orderBy("created_at", Query.Direction.DESCENDING)
            .get()
            .await()
        Result.success(snap.documents.map { it.asEnfant() }.filter { it.estActif })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_ENFANTS)
        Result.failure(e)
    }

    override suspend fun getEnfantById(enfantId: String): Result<Enfant> = try {
        val uid = firestoreManager.requireUserId()
        val snap = db.collection(FirestoreManager.COLLECTION_ENFANTS).document(enfantId).get().await()
        if (!snap.exists() || snap.getString("famille_id") != uid) {
            throw IllegalStateException("Fiche enfant introuvable.")
        }
        Result.success(snap.asEnfant())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.GET, "${FirestoreManager.COLLECTION_ENFANTS}/$enfantId")
        Result.failure(e)
    }

    override suspend fun createEnfant(
        nom: String,
        prenom: String,
        classe: String,
        etablissement: String?,
        matieres: List<String>,
        besoins: String?
    ): Result<Enfant> = try {
        val uid = firestoreManager.requireUserId()
        require(nom.isNotBlank()) { "Le nom de l'enfant est obligatoire." }
        require(prenom.isNotBlank()) { "Le prénom de l'enfant est obligatoire." }
        require(classe.isNotBlank()) { "La classe / niveau scolaire est obligatoire." }

        val cleanMatieres = matieres.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val docRef = db.collection(FirestoreManager.COLLECTION_ENFANTS).document()
        val payload = buildMap<String, Any> {
            put("famille_id", uid)
            put("nom", nom.trim())
            put("prenom", prenom.trim())
            put("classe", classe.trim())
            etablissement?.trim()?.takeIf { it.isNotBlank() }?.let { put("etablissement", it) }
            put("matieres", cleanMatieres)
            besoins?.trim()?.takeIf { it.isNotBlank() }?.let { put("besoins", it) }
            put("est_actif", true)
            put("created_at", FieldValue.serverTimestamp())
            put("updated_at", FieldValue.serverTimestamp())
        }
        docRef.set(payload).await()
        Result.success(docRef.get().await().asEnfant())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.CREATE, FirestoreManager.COLLECTION_ENFANTS)
        Result.failure(e)
    }

    override suspend fun updateEnfant(
        enfantId: String,
        nom: String,
        prenom: String,
        classe: String,
        etablissement: String?,
        matieres: List<String>,
        besoins: String?
    ): Result<Enfant> = try {
        firestoreManager.requireUserId()
        require(nom.isNotBlank()) { "Le nom de l'enfant est obligatoire." }
        require(prenom.isNotBlank()) { "Le prénom de l'enfant est obligatoire." }
        require(classe.isNotBlank()) { "La classe / niveau scolaire est obligatoire." }

        val cleanMatieres = matieres.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val updates = mutableMapOf<String, Any>(
            "nom" to nom.trim(),
            "prenom" to prenom.trim(),
            "classe" to classe.trim(),
            "matieres" to cleanMatieres,
            "updated_at" to FieldValue.serverTimestamp()
        )
        updates["etablissement"] = etablissement?.trim()?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
        updates["besoins"] = besoins?.trim()?.takeIf { it.isNotBlank() } ?: FieldValue.delete()

        val docRef = db.collection(FirestoreManager.COLLECTION_ENFANTS).document(enfantId)
        docRef.update(updates).await()
        Result.success(docRef.get().await().asEnfant())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_ENFANTS}/$enfantId")
        Result.failure(e)
    }

    override suspend fun archiveEnfant(enfantId: String): Result<Unit> = try {
        firestoreManager.requireUserId()
        val docRef = db.collection(FirestoreManager.COLLECTION_ENFANTS).document(enfantId)
        docRef.update(
            mapOf(
                "est_actif" to false,
                "updated_at" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_ENFANTS}/$enfantId")
        Result.failure(e)
    }
}
