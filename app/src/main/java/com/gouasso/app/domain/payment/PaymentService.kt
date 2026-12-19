package com.gouasso.app.domain.payment

import com.gouasso.app.domain.model.PaymentMode
import com.gouasso.app.domain.model.Retrait
import com.gouasso.app.domain.model.RetraitRequest
import com.gouasso.app.domain.model.StatutRetrait

data class PaymentInitiationResult(
    val retrait: Retrait,
    val providerReference: String? = null,
    val isSimulation: Boolean,
    val statusMessage: String
)

data class PaymentStatusCheckResult(
    val retraitId: String,
    val statut: StatutRetrait,
    val providerReference: String? = null,
    val failureReason: String? = null,
    val isSimulation: Boolean
)

data class PaymentWebhookPayload(
    val eventId: String,
    val reference: String,
    val providerReference: String? = null,
    val externalStatus: String,
    val failureReason: String? = null,
    val signature: String? = null
)

data class PaymentReconciliationResult(
    val reconciledCount: Int,
    val updatedRetraits: List<Retrait>,
    val message: String
)

/**
 * Contrat interchangeable pour l'exécution des retraits et le suivi fournisseur.
 * Permet de remplacer [MockPaymentService] par [RealPaymentService] via [PaymentConfig.PAYMENT_MODE]
 * sans modifier le portefeuille ni les écrans.
 */
interface PaymentService {
    val mode: PaymentMode

    suspend fun initiateWithdrawal(request: RetraitRequest): Result<PaymentInitiationResult>

    suspend fun checkWithdrawalStatus(retraitId: String): Result<PaymentStatusCheckResult>

    suspend fun cancelWithdrawal(retraitId: String): Result<Retrait>

    suspend fun handleWebhookConfirmation(payload: PaymentWebhookPayload): Result<Retrait>

    suspend fun reconcilePendingWithdrawals(): Result<PaymentReconciliationResult>
}

/**
 * Contrôleur dédié aux tests de transition de statut en mode simulation uniquement.
 */
interface SimulationPaymentController {
    suspend fun simulateTransition(
        retraitId: String,
        targetStatus: StatutRetrait,
        motifEchec: String? = null
    ): Result<Retrait>
}
