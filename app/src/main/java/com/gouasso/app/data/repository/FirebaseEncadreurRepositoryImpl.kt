package com.gouasso.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.gouasso.app.data.remote.firebase.FirestoreManager
import com.gouasso.app.data.remote.firebase.OperationType
import com.gouasso.app.data.remote.firebase.asEncadreur
import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.model.StatutEncadreur
import com.gouasso.app.domain.repository.EncadreurRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseEncadreurRepositoryImpl @Inject constructor(
    private val firestoreManager: FirestoreManager
) : EncadreurRepository {

    private val db: FirebaseFirestore
        get() = firestoreManager.db

    override suspend fun getProfile(): Result<Encadreur> = try {
        val userId = firestoreManager.requireUserId()
        val path = "${FirestoreManager.COLLECTION_ENCADREURS}/$userId"
        val snapshot = db.document(path).get().await()
        if (snapshot.exists()) {
            Result.success(snapshot.asEncadreur())
        } else {
            ensureProfileExists()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.GET, FirestoreManager.COLLECTION_ENCADREURS)
        Result.failure(e)
    }

    override suspend fun ensureProfileExists(): Result<Encadreur> = try {
        val userId = firestoreManager.requireUserId()
        val encadreurRef = db.collection(FirestoreManager.COLLECTION_ENCADREURS).document(userId)
        val existingSnap = encadreurRef.get().await()
        if (existingSnap.exists()) {
            Result.success(existingSnap.asEncadreur())
        } else {
            val familleSnap = db.collection(FirestoreManager.COLLECTION_FAMILLES).document(userId).get().await()
            if (familleSnap.exists()) {
                throw IllegalStateException("Ce compte est enregistré comme compte famille et ne possède pas de profil encadreur.")
            }

            val firebaseUser = firestoreManager.auth.currentUser
                ?: throw IllegalStateException("Utilisateur non authentifié.")
            val email = firebaseUser.email?.trim().orEmpty()
            if (email.isBlank()) {
                throw IllegalStateException("Adresse e-mail utilisateur manquante.")
            }

            val displayParts = firebaseUser.displayName?.trim()
                ?.split(Regex("\\s+"), limit = 2)
                .orEmpty()
            val prenom = displayParts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: "Nouveau"
            val nom = displayParts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "Encadreur"
            val phone = firebaseUser.phoneNumber?.trim()?.takeIf { it.isNotBlank() }
            val photoUrl = firebaseUser.photoUrl?.toString()?.takeIf { it.isNotBlank() }

            // Activation directe : un profil encadreur démarre immédiatement ACTIF
            val payload = buildMap<String, Any> {
                put("nom", nom)
                put("prenom", prenom)
                put("email", email)
                if (phone != null) put("telephone", phone)
                if (photoUrl != null) put("photo_url", photoUrl)
                put("statut", StatutEncadreur.ACTIF.name)
                put("matieres", emptyList<String>())
                put("niveaux", emptyList<String>())
                put("created_at", FieldValue.serverTimestamp())
                put("updated_at", FieldValue.serverTimestamp())
            }

            db.runTransaction { transaction ->
                val current = transaction.get(encadreurRef)
                if (!current.exists()) {
                    transaction.set(encadreurRef, payload)
                }
            }.await()

            val createdSnap = encadreurRef.get().await()
            Result.success(createdSnap.asEncadreur())
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.WRITE, FirestoreManager.COLLECTION_ENCADREURS)
        Result.failure(e)
    }

    override suspend fun updateStatut(nouveauStatut: StatutEncadreur): Result<Encadreur> = try {
        val userId = firestoreManager.requireUserId()
        if (nouveauStatut == StatutEncadreur.SUSPENDU) {
            throw IllegalArgumentException("Ce statut ne peut pas être défini depuis l'application encadreur.")
        }

        val encRef = db.collection(FirestoreManager.COLLECTION_ENCADREURS).document(userId)
        val snapshot = encRef.get().await()
        val current = if (snapshot.exists()) snapshot.asEncadreur() else ensureProfileExists().getOrThrow()

        if (current.statut == StatutEncadreur.SUSPENDU) {
            throw IllegalStateException("Votre compte est actuellement suspendu.")
        }

        encRef.update(
            mapOf(
                "statut" to nouveauStatut.name,
                "updated_at" to FieldValue.serverTimestamp()
            )
        ).await()

        Result.success(encRef.get().await().asEncadreur())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, FirestoreManager.COLLECTION_ENCADREURS)
        Result.failure(e)
    }

    override suspend fun updateProfile(
        nom: String,
        prenom: String,
        telephone: String?,
        bio: String?,
        matieres: List<String>?,
        niveaux: List<String>?,
        photoUrl: String?
    ): Result<Encadreur> = try {
        val userId = firestoreManager.requireUserId()
        val cleanNom = nom.trim()
        val cleanPrenom = prenom.trim()
        require(cleanNom.isNotBlank() && cleanPrenom.isNotBlank()) {
            "Le nom et le prénom sont obligatoires."
        }

        val encRef = db.collection(FirestoreManager.COLLECTION_ENCADREURS).document(userId)
        if (!encRef.get().await().exists()) {
            ensureProfileExists().getOrThrow()
        }

        val cleanTel = telephone?.trim()?.takeIf { it.isNotBlank() }
        val cleanBio = bio?.trim()?.takeIf { it.isNotBlank() }

        val updates = mutableMapOf<String, Any>(
            "nom" to cleanNom,
            "prenom" to cleanPrenom,
            "telephone" to (cleanTel ?: FieldValue.delete()),
            "bio" to (cleanBio ?: FieldValue.delete()),
            "updated_at" to FieldValue.serverTimestamp()
        )
        if (matieres != null) {
            updates["matieres"] = matieres.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
        }
        if (niveaux != null) {
            updates["niveaux"] = niveaux.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
        }
        if (photoUrl != null) {
            val cleanPhoto = photoUrl.trim().takeIf { it.isNotBlank() }
            updates["photo_url"] = cleanPhoto ?: FieldValue.delete()
        }

        encRef.update(updates).await()
        Result.success(encRef.get().await().asEncadreur())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, FirestoreManager.COLLECTION_ENCADREURS)
        Result.failure(e)
    }
}
