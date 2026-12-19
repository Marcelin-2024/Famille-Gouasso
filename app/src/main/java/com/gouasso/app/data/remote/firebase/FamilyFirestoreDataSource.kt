package com.gouasso.app.data.remote.firebase

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.gouasso.app.domain.model.Famille
import com.gouasso.app.domain.model.FamilyProfileErrorClassifier
import com.gouasso.app.domain.model.FamilyProfileException
import com.gouasso.app.domain.model.StatutFamille
import com.gouasso.app.domain.repository.OnboardingProfile
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Source de données unique pour la collection Firestore `familles/{uid}`.
 * Garanti :
 * - Document ID == FirebaseAuth UID
 * - `role = "FAMILLE"` immuable
 * - `FieldValue.serverTimestamp()` pour `created_at` et `updated_at`
 * - Aucun mot de passe stocké dans Firestore
 * - Relecture effective après création pour confirmer la persistance serveur
 */
@Singleton
class FamilyFirestoreDataSource @Inject constructor(
    private val firestoreManager: FirestoreManager
) {
    private val db: FirebaseFirestore
        get() = firestoreManager.db

    suspend fun isEncadreurAccount(uid: String): Boolean {
        val snap = try {
            db.collection(FirestoreManager.COLLECTION_ENCADREURS)
                .document(uid)
                .get()
                .await()
        } catch (e: Exception) {
            firestoreManager.logFirestoreError(e, OperationType.GET, "${FirestoreManager.COLLECTION_ENCADREURS}/$uid")
            throw FamilyProfileErrorClassifier.classify(e)
        }
        return snap.exists()
    }

    suspend fun getFamilyDocument(uid: String): Famille? {
        val docRef = db.collection(FirestoreManager.COLLECTION_FAMILLES).document(uid)
        val snap = try {
            docRef.get().await()
        } catch (e: Exception) {
            firestoreManager.logFirestoreError(e, OperationType.GET, docRef.path)
            throw FamilyProfileErrorClassifier.classify(e)
        }
        return if (snap.exists()) snap.asFamille() else null
    }

    suspend fun createOrUpdateOnboardingProfile(
        uid: String,
        email: String,
        defaultDisplayName: String?,
        defaultPhone: String?,
        photoUrl: String?,
        onboarding: OnboardingProfile?
    ): Famille {
        // 1. Vérifier strictement que cet UID n'appartient pas à un Encadreur
        if (isEncadreurAccount(uid)) {
            throw FamilyProfileException.RoleMismatchEncadreur()
        }

        val docRef = db.collection(FirestoreManager.COLLECTION_FAMILLES).document(uid)
        val existing = getFamilyDocument(uid)
        if (existing != null) {
            if (existing.statut == StatutFamille.SUSPENDU) {
                throw FamilyProfileException.AccountSuspended()
            }
            if (onboarding == null) {
                return existing
            }
            val cleanNom = onboarding.nom.trim().ifBlank { existing.nom.ifBlank { "Parent" } }
            val cleanPrenom = onboarding.prenom.trim().ifBlank { existing.prenom.ifBlank { "Gouasso" } }
            val cleanTel = onboarding.telephone?.trim()?.takeIf { it.isNotBlank() }
            val cleanLoc = (onboarding.localisation ?: onboarding.bio)?.trim()?.takeIf { it.isNotBlank() }
            val cleanAdresse = onboarding.adresse?.trim()?.takeIf { it.isNotBlank() }
            val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000)

            val updates = mutableMapOf<String, Any>(
                "nom" to cleanNom,
                "prenom" to cleanPrenom,
                "role" to Famille.ROLE_FAMILLE,
                "updated_at" to FieldValue.serverTimestamp()
            )
            if (cleanTel != null) updates["telephone"] = cleanTel
            if (cleanLoc != null) updates["localisation"] = cleanLoc
            if (cleanAdresse != null) updates["adresse"] = cleanAdresse
            if (cleanPhoto != null) updates["photo_url"] = cleanPhoto

            try {
                docRef.update(updates).await()
            } catch (e: Exception) {
                firestoreManager.logFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw FamilyProfileErrorClassifier.classify(e)
            }
            return verifyPersistedProfile(uid)
        }

        // 2. Construire le document initial famille (sans jamais stocker de mot de passe)
        val nameParts = defaultDisplayName?.trim()?.split(Regex("\\s+")).orEmpty()
        val fallbackPrenom = nameParts.firstOrNull()?.takeIf { it.isNotBlank() } ?: "Parent"
        val fallbackNom = nameParts.drop(1).joinToString(" ").takeIf { it.isNotBlank() } ?: "Gouasso"

        val cleanNom = onboarding?.nom?.trim()?.takeIf { it.isNotBlank() } ?: fallbackNom
        val cleanPrenom = onboarding?.prenom?.trim()?.takeIf { it.isNotBlank() } ?: fallbackPrenom
        val cleanEmail = email.trim()
        val cleanTel = (onboarding?.telephone ?: defaultPhone)?.trim()?.takeIf { it.isNotBlank() }
        val cleanLoc = (onboarding?.localisation ?: onboarding?.bio)?.trim()?.takeIf { it.isNotBlank() }
        val cleanAdresse = onboarding?.adresse?.trim()?.takeIf { it.isNotBlank() }
        val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000)

        val payload = buildMap<String, Any> {
            put("nom", cleanNom)
            put("prenom", cleanPrenom)
            put("email", cleanEmail)
            if (cleanTel != null) put("telephone", cleanTel)
            if (cleanLoc != null) put("localisation", cleanLoc)
            if (cleanAdresse != null) put("adresse", cleanAdresse)
            if (cleanPhoto != null) put("photo_url", cleanPhoto)
            put("notif_enabled", true)
            put("role", Famille.ROLE_FAMILLE)
            put("statut", StatutFamille.ACTIF.name)
            put("created_at", FieldValue.serverTimestamp())
            put("updated_at", FieldValue.serverTimestamp())
        }

        try {
            docRef.set(payload).await()
        } catch (e: Exception) {
            firestoreManager.logFirestoreError(e, OperationType.CREATE, docRef.path)
            throw FamilyProfileErrorClassifier.classify(e)
        }

        // 3. Relecture effective pour confirmer que le document existe bien dans Firestore
        return verifyPersistedProfile(uid)
    }

    suspend fun updateFamilyProfile(
        uid: String,
        nom: String,
        prenom: String,
        telephone: String?,
        localisation: String?,
        adresse: String?,
        infosComplementaires: String?,
        notifEnabled: Boolean
    ): Famille {
        val cleanNom = nom.trim()
        val cleanPrenom = prenom.trim()
        require(cleanNom.isNotBlank()) { "Le nom est obligatoire." }
        require(cleanPrenom.isNotBlank()) { "Le prénom est obligatoire." }

        val updates = mutableMapOf<String, Any>(
            "nom" to cleanNom,
            "prenom" to cleanPrenom,
            "notif_enabled" to notifEnabled,
            "updated_at" to FieldValue.serverTimestamp()
        )
        updates["telephone"] = telephone?.trim()?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
        updates["localisation"] = localisation?.trim()?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
        updates["adresse"] = adresse?.trim()?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
        updates["infos_complementaires"] = infosComplementaires?.trim()?.takeIf { it.isNotBlank() } ?: FieldValue.delete()

        val docRef = db.collection(FirestoreManager.COLLECTION_FAMILLES).document(uid)
        try {
            docRef.update(updates).await()
        } catch (e: Exception) {
            firestoreManager.logFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw FamilyProfileErrorClassifier.classify(e)
        }
        return verifyPersistedProfile(uid)
    }

    private suspend fun verifyPersistedProfile(uid: String): Famille {
        return getFamilyDocument(uid)
            ?: throw FamilyProfileException.MissingProfile(
                "L'écriture Firestore s'est terminée mais le profil famille est introuvable. Réessayez."
            )
    }
}
