package com.gouasso.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.gouasso.app.data.remote.firebase.FirestoreManager
import com.gouasso.app.data.remote.firebase.OperationType
import com.gouasso.app.data.remote.firebase.asDemandeEncadrement
import com.gouasso.app.data.remote.firebase.asOffreFamille
import com.gouasso.app.data.remote.firebase.toCandidatureFamilleItem
import com.gouasso.app.domain.model.CandidatureFamilleItem
import com.gouasso.app.domain.model.DemandeEncadrement
import com.gouasso.app.domain.model.OffreFamille
import com.gouasso.app.domain.model.StatutDemande
import com.gouasso.app.domain.model.StatutOffre
import com.gouasso.app.domain.repository.FamilyDemandeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseFamilyDemandeRepositoryImpl @Inject constructor(
    private val firestoreManager: FirestoreManager
) : FamilyDemandeRepository {

    private val db: FirebaseFirestore
        get() = firestoreManager.db

    override suspend fun getMesDemandes(): Result<List<DemandeEncadrement>> = try {
        val uid = firestoreManager.requireUserId()
        val snap = db.collection(FirestoreManager.COLLECTION_DEMANDES_ENCADREMENT)
            .whereEqualTo("famille_id", uid)
            .orderBy("created_at", Query.Direction.DESCENDING)
            .get()
            .await()
        Result.success(snap.documents.map { it.asDemandeEncadrement() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_DEMANDES_ENCADREMENT)
        Result.failure(e)
    }

    override suspend fun createDemande(
        encadreurId: String,
        encadreurNom: String,
        enfantId: String,
        nomEnfant: String,
        matiere: String,
        niveauScolaire: String,
        besoins: String,
        frequence: String,
        disponibilites: String,
        localisation: String,
        infosComplementaires: String?
    ): Result<DemandeEncadrement> = try {
        val uid = firestoreManager.requireUserId()
        require(encadreurId.isNotBlank()) { "Encadreur invalide." }
        require(enfantId.isNotBlank()) { "Veuillez sélectionner un enfant." }
        require(matiere.isNotBlank()) { "La matière est obligatoire." }
        require(niveauScolaire.isNotBlank()) { "Le niveau scolaire est obligatoire." }
        require(besoins.isNotBlank()) { "Précisez les besoins pédagogiques." }
        require(frequence.isNotBlank()) { "Précisez la fréquence souhaitée." }
        require(disponibilites.isNotBlank()) { "Indiquez vos jours et horaires préférés." }
        require(localisation.isNotBlank()) { "Précisez la localisation du domicile." }

        val docRef = db.collection(FirestoreManager.COLLECTION_DEMANDES_ENCADREMENT).document()
        val payload = buildMap<String, Any> {
            put("famille_id", uid)
            put("encadreur_id", encadreurId.trim())
            put("enfant_id", enfantId.trim())
            put("nom_enfant", nomEnfant.trim())
            if (encadreurNom.isNotBlank()) put("encadreur_nom", encadreurNom.trim())
            put("matiere", matiere.trim())
            put("niveau_scolaire", niveauScolaire.trim())
            put("besoins", besoins.trim())
            put("frequence", frequence.trim())
            put("disponibilites", disponibilites.trim())
            put("localisation", localisation.trim())
            infosComplementaires?.trim()?.takeIf { it.isNotBlank() }?.let {
                put("infos_complementaires", it)
            }
            put("statut", StatutDemande.EN_ATTENTE.name)
            put("created_at", FieldValue.serverTimestamp())
            put("updated_at", FieldValue.serverTimestamp())
        }
        docRef.set(payload).await()
        Result.success(docRef.get().await().asDemandeEncadrement())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.CREATE, FirestoreManager.COLLECTION_DEMANDES_ENCADREMENT)
        Result.failure(e)
    }

    override suspend fun cancelDemande(demandeId: String): Result<Unit> = try {
        val uid = firestoreManager.requireUserId()
        val docRef = db.collection(FirestoreManager.COLLECTION_DEMANDES_ENCADREMENT).document(demandeId)
        db.runTransaction { tx ->
            val snap = tx.get(docRef)
            if (!snap.exists() || snap.getString("famille_id") != uid) {
                throw IllegalStateException("Demande introuvable.")
            }
            if (snap.getString("statut") != StatutDemande.EN_ATTENTE.name) {
                throw IllegalStateException("Seule une demande en attente peut être annulée.")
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
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_DEMANDES_ENCADREMENT}/$demandeId")
        Result.failure(e)
    }

    override suspend fun getMesOffres(): Result<List<OffreFamille>> = try {
        val uid = firestoreManager.requireUserId()
        val snap = db.collection(FirestoreManager.COLLECTION_OFFRES)
            .whereEqualTo("famille_id", uid)
            .orderBy("created_at", Query.Direction.DESCENDING)
            .get()
            .await()
        Result.success(snap.documents.map { it.asOffreFamille() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_OFFRES)
        Result.failure(e)
    }

    override suspend fun createOffre(
        titre: String,
        description: String,
        besoins: String,
        niveauScolaire: String,
        matieres: List<String>,
        localisation: String,
        disponibilitesSouhaitees: String,
        remunerationProposee: Double?
    ): Result<OffreFamille> = try {
        val uid = firestoreManager.requireUserId()
        require(titre.isNotBlank()) { "Le titre est obligatoire." }
        require(description.isNotBlank()) { "La description est obligatoire." }
        require(besoins.isNotBlank()) { "Les besoins sont obligatoires." }
        require(niveauScolaire.isNotBlank()) { "Le niveau scolaire est obligatoire." }
        val cleanMatieres = matieres.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        require(cleanMatieres.isNotEmpty()) { "Sélectionnez au moins une matière." }
        require(localisation.isNotBlank()) { "La localisation est obligatoire." }
        require(disponibilitesSouhaitees.isNotBlank()) { "Les disponibilités sont obligatoires." }

        val docRef = db.collection(FirestoreManager.COLLECTION_OFFRES).document()
        val payload = buildMap<String, Any> {
            put("famille_id", uid)
            put("titre", titre.trim())
            put("description", description.trim())
            put("besoins", besoins.trim())
            put("niveau_scolaire", niveauScolaire.trim())
            put("matieres", cleanMatieres)
            put("localisation", localisation.trim())
            put("disponibles_souhaitees", disponibilitesSouhaitees.trim())
            if (remunerationProposee != null && remunerationProposee >= 0.0) {
                put("remuneration_proposee", remunerationProposee)
            }
            put("statut", StatutOffre.DISPONIBLE.name)
            put("created_at", FieldValue.serverTimestamp())
            put("updated_at", FieldValue.serverTimestamp())
        }
        docRef.set(payload).await()
        Result.success(docRef.get().await().asOffreFamille())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.CREATE, FirestoreManager.COLLECTION_OFFRES)
        Result.failure(e)
    }

    override suspend fun closeOffre(offreId: String): Result<Unit> = try {
        val uid = firestoreManager.requireUserId()
        val docRef = db.collection(FirestoreManager.COLLECTION_OFFRES).document(offreId)
        db.runTransaction { tx ->
            val snap = tx.get(docRef)
            if (!snap.exists() || snap.getString("famille_id") != uid) {
                throw IllegalStateException("Offre introuvable.")
            }
            tx.update(
                docRef,
                mapOf(
                    "statut" to StatutOffre.FERMEE.name,
                    "updated_at" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_OFFRES}/$offreId")
        Result.failure(e)
    }

    override suspend fun getCandidaturesRecues(offreId: String?): Result<List<CandidatureFamilleItem>> = try {
        val uid = firestoreManager.requireUserId()
        val payload = buildMap<String, Any> {
            if (!offreId.isNullOrBlank()) put("offre_id", offreId.trim())
        }
        val result = runCatching {
            firestoreManager.functions
                .getHttpsCallable("getFamilyOfferCandidatures")
                .call(payload)
                .await()
        }
        if (result.isSuccess) {
            @Suppress("UNCHECKED_CAST")
            val list = (result.getOrNull()?.data as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                ?.map { it.toCandidatureFamilleItem() }
                .orEmpty()
            Result.success(list)
        } else {
            // Repli lecture directe sécurisée (filtrée strictement sur famille_id == uid)
            val snap = db.collection(FirestoreManager.COLLECTION_CANDIDATURES)
                .whereEqualTo("famille_id", uid)
                .orderBy("created_at", Query.Direction.DESCENDING)
                .get()
                .await()
            val mapped = snap.documents.map { doc ->
                val rawStatut = doc.getString("statut") ?: "EN_ATTENTE"
                val statut = com.gouasso.app.domain.model.StatutCandidature.entries
                    .firstOrNull { it.name.equals(rawStatut, ignoreCase = true) }
                    ?: com.gouasso.app.domain.model.StatutCandidature.EN_ATTENTE
                CandidatureFamilleItem(
                    id = doc.id,
                    offreId = doc.getString("offre_id").orEmpty(),
                    offreTitre = "",
                    encadreurId = doc.getString("encadreur_id").orEmpty(),
                    statut = statut,
                    motivation = doc.getString("motivation")?.takeIf { it.isNotBlank() },
                    dateCreation = FirestoreManager.formatTimestampOrEmpty(doc.get("created_at"))
                )
            }
            Result.success(if (!offreId.isNullOrBlank()) mapped.filter { it.offreId == offreId } else mapped)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_CANDIDATURES)
        Result.failure(e)
    }

    override suspend fun respondToCandidature(candidatureId: String, decision: String): Result<Unit> = try {
        firestoreManager.requireUserId()
        val normalized = decision.trim().uppercase()
        require(normalized == "ACCEPTEE" || normalized == "REFUSEE") { "Décision invalide." }
        firestoreManager.functions
            .getHttpsCallable("respondToCandidature")
            .call(
                mapOf(
                    "candidature_id" to candidatureId.trim(),
                    "decision" to normalized
                )
            )
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_CANDIDATURES}/$candidatureId")
        Result.failure(e)
    }
}
