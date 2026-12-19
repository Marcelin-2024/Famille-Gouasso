package com.gouasso.app.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.gouasso.app.data.remote.firebase.FamilyFirestoreDataSource
import com.gouasso.app.data.remote.firebase.FirestoreManager
import com.gouasso.app.data.remote.firebase.OperationType
import com.gouasso.app.data.remote.firebase.asEncadreur
import com.gouasso.app.data.remote.firebase.asTarif
import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.model.Famille
import com.gouasso.app.domain.model.FamilyProfileErrorClassifier
import com.gouasso.app.domain.model.StatutEncadreur
import com.gouasso.app.domain.model.Tarif
import com.gouasso.app.domain.repository.FamilleRepository
import com.gouasso.app.domain.repository.OnboardingProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseFamilleRepositoryImpl @Inject constructor(
    private val firestoreManager: FirestoreManager,
    private val familyFirestoreDataSource: FamilyFirestoreDataSource
) : FamilleRepository {

    private val db: FirebaseFirestore
        get() = firestoreManager.db

    override suspend fun ensureProfileExists(): Result<Famille> =
        createOrEnsureFamilyProfile(onboarding = null)

    override suspend fun createOrEnsureFamilyProfile(onboarding: OnboardingProfile?): Result<Famille> = try {
        val uid = firestoreManager.requireUserId()
        val user = firestoreManager.auth.currentUser
            ?: throw IllegalStateException("Session Firebase introuvable.")
        val email = user.email?.trim().orEmpty()
        if (email.isBlank()) {
            throw IllegalStateException("Adresse e-mail introuvable pour ce compte authentifié.")
        }

        val famille = familyFirestoreDataSource.createOrUpdateOnboardingProfile(
            uid = uid,
            email = email,
            defaultDisplayName = user.displayName,
            defaultPhone = user.phoneNumber,
            photoUrl = user.photoUrl?.toString(),
            onboarding = onboarding
        )
        Result.success(famille)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(FamilyProfileErrorClassifier.classify(e))
    }

    override suspend fun getProfile(): Result<Famille> = try {
        val uid = firestoreManager.requireUserId()
        val existing = familyFirestoreDataSource.getFamilyDocument(uid)
        if (existing != null) {
            Result.success(existing)
        } else {
            ensureProfileExists()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(FamilyProfileErrorClassifier.classify(e))
    }

    override suspend fun updateProfile(
        nom: String,
        prenom: String,
        telephone: String?,
        localisation: String?,
        adresse: String?,
        infosComplementaires: String?,
        notifEnabled: Boolean
    ): Result<Famille> = try {
        val uid = firestoreManager.requireUserId()
        val updated = familyFirestoreDataSource.updateFamilyProfile(
            uid = uid,
            nom = nom,
            prenom = prenom,
            telephone = telephone,
            localisation = localisation,
            adresse = adresse,
            infosComplementaires = infosComplementaires,
            notifEnabled = notifEnabled
        )
        Result.success(updated)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(FamilyProfileErrorClassifier.classify(e))
    }

    override suspend fun getActiveEncadreurs(): Result<List<Encadreur>> = try {
        firestoreManager.requireUserId()
        val snap = db.collection(FirestoreManager.COLLECTION_ENCADREURS)
            .whereEqualTo("statut", StatutEncadreur.ACTIF.name)
            .get()
            .await()
        Result.success(
            snap.documents
                .map { it.asEncadreur() }
                .sortedBy { it.nomComplet.lowercase() }
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_ENCADREURS)
        Result.failure(e)
    }

    override suspend fun getEncadreurById(encadreurId: String): Result<Encadreur> = try {
        firestoreManager.requireUserId()
        val snap = db.collection(FirestoreManager.COLLECTION_ENCADREURS)
            .document(encadreurId.trim())
            .get()
            .await()
        if (!snap.exists()) {
            throw IllegalStateException("Encadreur introuvable.")
        }
        Result.success(snap.asEncadreur())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.GET, "${FirestoreManager.COLLECTION_ENCADREURS}/$encadreurId")
        Result.failure(e)
    }

    override suspend fun getActiveTarifs(): Result<List<Tarif>> = try {
        firestoreManager.requireUserId()
        val snap = db.collection(FirestoreManager.COLLECTION_TARIFS)
            .whereEqualTo("est_actif", true)
            .get()
            .await()
        Result.success(snap.documents.map { it.asTarif() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_TARIFS)
        Result.failure(e)
    }

    override suspend fun getTarifsForEncadreur(encadreurId: String): Result<List<Tarif>> = try {
        firestoreManager.requireUserId()
        val snap = db.collection(FirestoreManager.COLLECTION_TARIFS)
            .whereEqualTo("encadreur_id", encadreurId.trim())
            .whereEqualTo("est_actif", true)
            .get()
            .await()
        Result.success(snap.documents.map { it.asTarif() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_TARIFS)
        Result.failure(e)
    }
}
