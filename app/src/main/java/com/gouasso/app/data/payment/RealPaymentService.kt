package com.gouasso.app.data.payment

import com.gouasso.app.domain.model.PaymentMode
import com.gouasso.app.domain.model.Retrait
import com.gouasso.app.domain.model.RetraitRequest
import com.gouasso.app.domain.payment.PaymentInitiationResult
import com.gouasso.app.domain.payment.PaymentReconciliationResult
import com.gouasso.app.domain.payment.PaymentService
import com.gouasso.app.domain.payment.PaymentStatusCheckResult
import com.gouasso.app.domain.payment.PaymentWebhookPayload
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Point d'extension pour la future intégration d'une API Mobile Money réelle
 * (Orange Money, MTN MoMo, Moov Money, Wave via Firebase Cloud Functions).
 *
 * Aucun appel réseau factice ni faux succès n'est implémenté : tant que les Cloud Functions
 * de paiement ne sont pas connectées, chaque opération signale explicitement que le fournisseur réel
 * n'est pas encore configuré.
 */
@Singleton
class RealPaymentService @Inject constructor() : PaymentService {

    override val mode: PaymentMode = PaymentMode.PRODUCTION

    override suspend fun initiateWithdrawal(request: RetraitRequest): Result<PaymentInitiationResult> {
        return Result.failure(
            UnsupportedOperationException(
                "API de paiement Mobile Money réelle non encore intégrée. Configurez la Cloud Function de décaissement ou utilisez PAYMENT_MODE = SIMULATION."
            )
        )
    }

    override suspend fun checkWithdrawalStatus(retraitId: String): Result<PaymentStatusCheckResult> {
        return Result.failure(
            UnsupportedOperationException(
                "Vérification de statut fournisseur réel non encore configurée."
            )
        )
    }

    override suspend fun cancelWithdrawal(retraitId: String): Result<Retrait> {
        return Result.failure(
            UnsupportedOperationException(
                "Annulation auprès du fournisseur réel non encore configurée."
            )
        )
    }

    override suspend fun handleWebhookConfirmation(payload: PaymentWebhookPayload): Result<Retrait> {
        return Result.failure(
            UnsupportedOperationException(
                "Les webhooks de confirmation doivent être traités côté serveur (Cloud Function + reconcileWithdrawalWebhook)."
            )
        )
    }

    override suspend fun reconcilePendingWithdrawals(): Result<PaymentReconciliationResult> {
        return Result.failure(
            UnsupportedOperationException(
                "Réconciliation fournisseur réel non encore configurée."
            )
        )
    }
}
