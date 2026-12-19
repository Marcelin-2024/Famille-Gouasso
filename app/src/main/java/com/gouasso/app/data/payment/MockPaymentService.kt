package com.gouasso.app.data.payment

import com.gouasso.app.domain.model.PaymentConfig
import com.gouasso.app.domain.model.PaymentMode
import com.gouasso.app.domain.model.Retrait
import com.gouasso.app.domain.model.RetraitRequest
import com.gouasso.app.domain.model.StatutRetrait
import com.gouasso.app.domain.payment.PaymentInitiationResult
import com.gouasso.app.domain.payment.PaymentReconciliationResult
import com.gouasso.app.domain.payment.PaymentService
import com.gouasso.app.domain.payment.PaymentStatusCheckResult
import com.gouasso.app.domain.payment.PaymentWebhookPayload
import com.gouasso.app.domain.payment.SimulationPaymentController
import com.gouasso.app.domain.repository.WalletRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implémentation de simulation de paiement Mobile Money.
 * - Aucun appel réseau vers une API Mobile Money externe.
 * - Enregistre et fait évoluer les demandes exclusivement via les Cloud Functions Firebase sécurisées
 *   avec le drapeau `est_simulation = true` et la mention [PaymentConfig.SIMULATION_DISCLAIMER].
 */
@Singleton
class MockPaymentService @Inject constructor(
    private val walletRepository: WalletRepository
) : PaymentService, SimulationPaymentController {

    override val mode: PaymentMode = PaymentMode.SIMULATION

    override suspend fun initiateWithdrawal(request: RetraitRequest): Result<PaymentInitiationResult> {
        return walletRepository.createWithdrawalRequest(request, PaymentMode.SIMULATION).map { retrait ->
            PaymentInitiationResult(
                retrait = retrait,
                providerReference = retrait.providerReference,
                isSimulation = true,
                statusMessage = "${PaymentConfig.SIMULATION_DISCLAIMER} — Demande ${retrait.reference} enregistrée en attente."
            )
        }
    }

    override suspend fun checkWithdrawalStatus(retraitId: String): Result<PaymentStatusCheckResult> {
        return walletRepository.getWithdrawalById(retraitId).map { retrait ->
            PaymentStatusCheckResult(
                retraitId = retrait.id,
                statut = retrait.statut,
                providerReference = retrait.providerReference,
                failureReason = retrait.motifEchec,
                isSimulation = retrait.estSimulation
            )
        }
    }

    override suspend fun cancelWithdrawal(retraitId: String): Result<Retrait> {
        return walletRepository.cancelWithdrawal(retraitId)
    }

    override suspend fun handleWebhookConfirmation(payload: PaymentWebhookPayload): Result<Retrait> {
        val targetStatus = when (payload.externalStatus.uppercase()) {
            "SUCCESS", "REUSSI", "PAID" -> StatutRetrait.REUSSI
            "FAILED", "ECHOUE", "ERROR" -> StatutRetrait.ECHOUE
            "PROCESSING", "EN_COURS_TRAITEMENT" -> StatutRetrait.EN_COURS_TRAITEMENT
            else -> return Result.failure(
                IllegalArgumentException("Statut webhook simulé non reconnu : ${payload.externalStatus}")
            )
        }

        val withdrawalsResult = walletRepository.getWithdrawals()
        if (withdrawalsResult.isFailure) {
            return Result.failure(withdrawalsResult.exceptionOrNull()!!)
        }
        val match = withdrawalsResult.getOrThrow().firstOrNull { it.reference == payload.reference }
            ?: return Result.failure(IllegalStateException("Référence introuvable : ${payload.reference}"))

        return simulateTransition(match.id, targetStatus, payload.failureReason)
    }

    override suspend fun reconcilePendingWithdrawals(): Result<PaymentReconciliationResult> {
        return walletRepository.getWithdrawals().map { list ->
            val pending = list.filter { it.statut.isPendingOrReserved }
            PaymentReconciliationResult(
                reconciledCount = pending.size,
                updatedRetraits = pending,
                message = "Mode simulation : ${pending.size} demande(s) en attente vérifiée(s) dans Firestore."
            )
        }
    }

    override suspend fun simulateTransition(
        retraitId: String,
        targetStatus: StatutRetrait,
        motifEchec: String?
    ): Result<Retrait> {
        return walletRepository.simulateStatusTransition(retraitId, targetStatus, motifEchec)
    }
}
