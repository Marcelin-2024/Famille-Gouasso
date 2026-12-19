package com.gouasso.app.domain.usecase.wallet

import com.gouasso.app.domain.model.MoyenRetrait
import com.gouasso.app.domain.model.PaymentConfig
import com.gouasso.app.domain.model.PaymentRuntimeConfig
import com.gouasso.app.domain.model.Retrait
import com.gouasso.app.domain.model.RetraitRequest
import com.gouasso.app.domain.model.StatutRetrait
import com.gouasso.app.domain.model.TransactionRevenu
import com.gouasso.app.domain.model.WalletSummary
import com.gouasso.app.domain.model.WithdrawalPreview
import com.gouasso.app.domain.payment.PaymentInitiationResult
import com.gouasso.app.domain.payment.PaymentService
import com.gouasso.app.domain.payment.SimulationPaymentController
import com.gouasso.app.domain.repository.RevenuRepository
import com.gouasso.app.domain.repository.WalletRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject

data class WalletOverview(
    val summary: WalletSummary,
    val transactions: List<TransactionRevenu>,
    val retraits: List<Retrait>
)

class GetWalletOverviewUseCase @Inject constructor(
    private val walletRepository: WalletRepository,
    private val revenuRepository: RevenuRepository
) {
    suspend operator fun invoke(): Result<WalletOverview> = coroutineScope {
        val summaryDeferred = async { walletRepository.getWalletSummary() }
        val transactionsDeferred = async { revenuRepository.getTransactions() }
        val retraitsDeferred = async { walletRepository.getWithdrawals() }

        val summaryResult = summaryDeferred.await()
        val transactionsResult = transactionsDeferred.await()
        val retraitsResult = retraitsDeferred.await()

        val firstFailure = summaryResult.exceptionOrNull()
            ?: transactionsResult.exceptionOrNull()
            ?: retraitsResult.exceptionOrNull()

        if (firstFailure != null) {
            Result.failure(firstFailure)
        } else {
            Result.success(
                WalletOverview(
                    summary = summaryResult.getOrThrow(),
                    transactions = transactionsResult.getOrThrow(),
                    retraits = retraitsResult.getOrThrow()
                )
            )
        }
    }
}

class PreviewWithdrawalUseCase @Inject constructor(
    private val runtimeConfig: PaymentRuntimeConfig
) {
    operator fun invoke(
        amount: Double?,
        availableBalance: Double,
        moyenRetrait: MoyenRetrait,
        coordonnees: String
    ): Result<WithdrawalPreview> {
        if (amount == null || amount.isNaN() || amount <= 0.0) {
            return Result.failure(IllegalArgumentException("Veuillez saisir un montant valide supérieur à 0 FCFA."))
        }
        if (amount < PaymentConfig.MIN_WITHDRAWAL_AMOUNT) {
            return Result.failure(
                IllegalArgumentException(
                    "Le montant minimum de retrait est de ${PaymentConfig.MIN_WITHDRAWAL_AMOUNT.toInt()} ${PaymentConfig.CURRENCY}."
                )
            )
        }
        if (amount > availableBalance) {
            return Result.failure(
                IllegalArgumentException(
                    "Le montant demandé (${amount.toInt()} ${PaymentConfig.CURRENCY}) dépasse votre solde disponible (${availableBalance.toInt()} ${PaymentConfig.CURRENCY})."
                )
            )
        }

        val cleanCoords = coordonnees.trim()
        val digitsOnly = cleanCoords.filter { it.isDigit() }
        if (digitsOnly.length < 8) {
            return Result.failure(
                IllegalArgumentException("Veuillez saisir un numéro Mobile Money valide (au moins 8 chiffres).")
            )
        }

        val fees = PaymentConfig.computeFee(amount)
        val netAmount = amount - fees
        if (netAmount <= 0.0) {
            return Result.failure(IllegalArgumentException("Le montant net à recevoir doit être positif."))
        }

        return Result.success(
            WithdrawalPreview(
                montantDemande = amount,
                frais = fees,
                fraisConfigures = PaymentConfig.hasConfiguredFees,
                montantNet = netAmount,
                devise = PaymentConfig.CURRENCY,
                moyenRetrait = moyenRetrait,
                coordonneesDestinataire = cleanCoords,
                isSimulation = runtimeConfig.isSimulationMode
            )
        )
    }
}

class RequestWithdrawalUseCase @Inject constructor(
    private val paymentService: PaymentService,
    private val previewWithdrawalUseCase: PreviewWithdrawalUseCase
) {
    suspend operator fun invoke(
        amount: Double?,
        availableBalance: Double,
        moyenRetrait: MoyenRetrait,
        coordonnees: String,
        idempotencyKey: String
    ): Result<PaymentInitiationResult> {
        val previewResult = previewWithdrawalUseCase(amount, availableBalance, moyenRetrait, coordonnees)
        if (previewResult.isFailure) {
            return Result.failure(previewResult.exceptionOrNull()!!)
        }
        if (idempotencyKey.isBlank()) {
            return Result.failure(IllegalArgumentException("Clé d'idempotence invalide."))
        }
        val preview = previewResult.getOrThrow()
        return paymentService.initiateWithdrawal(
            RetraitRequest(
                montant = preview.montantDemande,
                moyenRetrait = preview.moyenRetrait,
                coordonneesDestinataire = preview.coordonneesDestinataire,
                idempotencyKey = idempotencyKey
            )
        )
    }
}

class CancelWithdrawalUseCase @Inject constructor(
    private val paymentService: PaymentService
) {
    suspend operator fun invoke(retraitId: String): Result<Retrait> {
        if (retraitId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiant de retrait invalide."))
        }
        return paymentService.cancelWithdrawal(retraitId)
    }
}

class GetWithdrawalByIdUseCase @Inject constructor(
    private val walletRepository: WalletRepository
) {
    suspend operator fun invoke(retraitId: String): Result<Retrait> {
        if (retraitId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiant de retrait invalide."))
        }
        return walletRepository.getWithdrawalById(retraitId)
    }
}

class SimulateWithdrawalOutcomeUseCase @Inject constructor(
    private val simulationController: SimulationPaymentController,
    private val runtimeConfig: PaymentRuntimeConfig
) {
    suspend operator fun invoke(
        retraitId: String,
        targetStatus: StatutRetrait,
        motifEchec: String? = null
    ): Result<Retrait> {
        if (!runtimeConfig.canUseSimulationControls) {
            return Result.failure(
                IllegalStateException("Les outils de simulation sont désactivés en environnement de production.")
            )
        }
        if (retraitId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiant de retrait invalide."))
        }
        return simulationController.simulateTransition(retraitId, targetStatus, motifEchec)
    }
}
