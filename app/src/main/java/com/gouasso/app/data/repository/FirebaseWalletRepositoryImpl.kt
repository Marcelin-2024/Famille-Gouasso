package com.gouasso.app.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.gouasso.app.data.remote.firebase.FirestoreManager
import com.gouasso.app.data.remote.firebase.OperationType
import com.gouasso.app.data.remote.firebase.asRetrait
import com.gouasso.app.data.remote.firebase.toRetrait
import com.gouasso.app.data.remote.firebase.toWalletSummary
import com.gouasso.app.domain.model.PaymentMode
import com.gouasso.app.domain.model.Retrait
import com.gouasso.app.domain.model.RetraitRequest
import com.gouasso.app.domain.model.StatutRetrait
import com.gouasso.app.domain.model.WalletSummary
import com.gouasso.app.domain.repository.WalletRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseWalletRepositoryImpl @Inject constructor(
    private val firestoreManager: FirestoreManager
) : WalletRepository {

    private val db: FirebaseFirestore
        get() = firestoreManager.db

    override suspend fun getWalletSummary(): Result<WalletSummary> = try {
        firestoreManager.requireUserId()
        val result = firestoreManager.functions
            .getHttpsCallable("getEncadreurWalletSummary")
            .call()
            .await()
        @Suppress("UNCHECKED_CAST")
        val map = result.data as? Map<String, Any?>
            ?: throw IllegalStateException("Réponse serveur invalide pour le résumé du portefeuille.")
        Result.success(map.toWalletSummary())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.GET, FirestoreManager.COLLECTION_RETRAITS)
        Result.failure(e)
    }

    override suspend fun getWithdrawals(): Result<List<Retrait>> = try {
        val userId = firestoreManager.requireUserId()
        val snapshot = db.collection(FirestoreManager.COLLECTION_RETRAITS)
            .whereEqualTo("encadreur_id", userId)
            .orderBy("created_at", Query.Direction.DESCENDING)
            .get()
            .await()
        Result.success(snapshot.documents.map { it.asRetrait() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_RETRAITS)
        Result.failure(e)
    }

    override suspend fun getWithdrawalById(retraitId: String): Result<Retrait> = try {
        val userId = firestoreManager.requireUserId()
        val snapshot = db.collection(FirestoreManager.COLLECTION_RETRAITS)
            .document(retraitId)
            .get()
            .await()
        if (!snapshot.exists() || snapshot.getString("encadreur_id") != userId) {
            throw IllegalStateException("Demande de retrait introuvable.")
        }
        Result.success(snapshot.asRetrait())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.GET, "${FirestoreManager.COLLECTION_RETRAITS}/$retraitId")
        Result.failure(e)
    }

    override suspend fun createWithdrawalRequest(
        request: RetraitRequest,
        mode: PaymentMode
    ): Result<Retrait> = try {
        firestoreManager.requireUserId()
        val result = firestoreManager.functions
            .getHttpsCallable("requestWithdrawal")
            .call(
                mapOf(
                    "montant" to request.montant,
                    "moyen_retrait" to request.moyenRetrait.code,
                    "coordonnees" to request.coordonneesDestinataire.trim(),
                    "idempotency_key" to request.idempotencyKey.trim(),
                    "mode_paiement" to mode.name
                )
            )
            .await()
        @Suppress("UNCHECKED_CAST")
        val map = result.data as? Map<String, Any?>
            ?: throw IllegalStateException("Réponse serveur invalide lors de la création du retrait.")
        Result.success(map.toRetrait())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.CREATE, FirestoreManager.COLLECTION_RETRAITS)
        Result.failure(e)
    }

    override suspend fun cancelWithdrawal(retraitId: String): Result<Retrait> = try {
        firestoreManager.requireUserId()
        val result = firestoreManager.functions
            .getHttpsCallable("cancelWithdrawal")
            .call(mapOf("retrait_id" to retraitId))
            .await()
        @Suppress("UNCHECKED_CAST")
        val map = result.data as? Map<String, Any?>
            ?: throw IllegalStateException("Réponse serveur invalide lors de l'annulation du retrait.")
        Result.success(map.toRetrait())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_RETRAITS}/$retraitId")
        Result.failure(e)
    }

    override suspend fun simulateStatusTransition(
        retraitId: String,
        targetStatus: StatutRetrait,
        motifEchec: String?
    ): Result<Retrait> = try {
        firestoreManager.requireUserId()
        val payload = buildMap<String, Any> {
            put("retrait_id", retraitId)
            put("target_status", targetStatus.name)
            if (!motifEchec.isNullOrBlank()) put("motif_echec", motifEchec.trim())
        }
        val result = firestoreManager.functions
            .getHttpsCallable("simulateWithdrawalTransition")
            .call(payload)
            .await()
        @Suppress("UNCHECKED_CAST")
        val map = result.data as? Map<String, Any?>
            ?: throw IllegalStateException("Réponse serveur invalide lors de la simulation du retrait.")
        Result.success(map.toRetrait())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.UPDATE, "${FirestoreManager.COLLECTION_RETRAITS}/$retraitId")
        Result.failure(e)
    }
}
