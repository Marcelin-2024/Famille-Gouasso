package com.gouasso.app.domain.wallet

import com.gouasso.app.data.payment.MockPaymentService
import com.gouasso.app.data.payment.RealPaymentService
import com.gouasso.app.domain.model.MoyenRetrait
import com.gouasso.app.domain.model.PaymentConfig
import com.gouasso.app.domain.model.PaymentMode
import com.gouasso.app.domain.model.PaymentRuntimeConfig
import com.gouasso.app.domain.model.Retrait
import com.gouasso.app.domain.model.RetraitRequest
import com.gouasso.app.domain.model.StatutRetrait
import com.gouasso.app.domain.model.StatutTransaction
import com.gouasso.app.domain.model.TransactionRevenu
import com.gouasso.app.domain.model.WalletCalculator
import com.gouasso.app.domain.model.WalletSummary
import com.gouasso.app.domain.repository.WalletRepository
import com.gouasso.app.domain.usecase.wallet.CancelWithdrawalUseCase
import com.gouasso.app.domain.usecase.wallet.PreviewWithdrawalUseCase
import com.gouasso.app.domain.usecase.wallet.RequestWithdrawalUseCase
import com.gouasso.app.domain.usecase.wallet.SimulateWithdrawalOutcomeUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/**
 * Simule fidèlement les invariants serveur PostgreSQL / RLS / RPC
 * (calcul de solde, verrouillage concurrent, idempotence, isolation utilisateur, transitions finales).
 */
class InMemoryServerWalletStore {
    private val mutex = Mutex()
    val transactionsByUser = mutableMapOf<String, MutableList<TransactionRevenu>>()
    val retraits = mutableListOf<Retrait>()
    var activeUserId: String = "enc-1"
    private var seq = 1

    fun seedPaidEarning(userId: String, amount: Double, id: String = UUID.randomUUID().toString()) {
        val list = transactionsByUser.getOrPut(userId) { mutableListOf() }
        list += TransactionRevenu(
            id = id,
            encadreurId = userId,
            libelle = "Séance validée",
            montant = amount,
            statut = StatutTransaction.PAYE,
            dateTransaction = "2026-12-15T10:00:00Z"
        )
    }

    fun seedPendingEarning(userId: String, amount: Double, id: String = UUID.randomUUID().toString()) {
        val list = transactionsByUser.getOrPut(userId) { mutableListOf() }
        list += TransactionRevenu(
            id = id,
            encadreurId = userId,
            libelle = "Séance en attente OTP",
            montant = amount,
            statut = StatutTransaction.EN_ATTENTE,
            dateTransaction = "2026-12-15T11:00:00Z"
        )
    }

    suspend fun getSummaryForActiveUser(): WalletSummary = mutex.withLock {
        WalletCalculator.computeSummary(
            transactions = transactionsByUser[activeUserId].orEmpty(),
            retraits = retraits.filter { it.encadreurId == activeUserId }
        )
    }

    suspend fun getWithdrawalsForActiveUser(): List<Retrait> = mutex.withLock {
        retraits.filter { it.encadreurId == activeUserId }.reversed()
    }

    suspend fun getWithdrawalByIdForActiveUser(id: String): Result<Retrait> = mutex.withLock {
        val found = retraits.firstOrNull { it.id == id && it.encadreurId == activeUserId }
            ?: return@withLock Result.failure(IllegalStateException("Retrait introuvable ou accès refusé."))
        Result.success(found)
    }

    suspend fun requestWithdrawal(request: RetraitRequest, mode: PaymentMode): Result<Retrait> = mutex.withLock {
        val userId = activeUserId
        val existing = retraits.firstOrNull {
            it.encadreurId == userId && it.idempotencyKey == request.idempotencyKey
        }
        if (existing != null) {
            return@withLock Result.success(existing)
        }

        val summary = WalletCalculator.computeSummary(
            transactions = transactionsByUser[userId].orEmpty(),
            retraits = retraits.filter { it.encadreurId == userId }
        )
        if (request.montant < PaymentConfig.MIN_WITHDRAWAL_AMOUNT) {
            return@withLock Result.failure(IllegalArgumentException("Montant inférieur au minimum autorisé."))
        }
        if (request.montant > summary.soldeDisponible) {
            return@withLock Result.failure(
                IllegalStateException("Solde disponible insuffisant (${summary.soldeDisponible} FCFA).")
            )
        }

        val index = seq++
        val fees = PaymentConfig.computeFee(request.montant)
        val created = Retrait(
            id = "wdr-$index",
            encadreurId = userId,
            idempotencyKey = request.idempotencyKey,
            reference = "SIM-WDR-20261215-%04d".format(index),
            providerReference = "SIM-PROV-wdr-$index",
            montantDemande = request.montant,
            frais = fees,
            montantNet = request.montant - fees,
            devise = PaymentConfig.CURRENCY,
            moyenRetrait = request.moyenRetrait,
            coordonneesDestinataire = request.coordonneesDestinataire,
            statut = StatutRetrait.EN_ATTENTE,
            modePaiement = mode,
            estSimulation = mode == PaymentMode.SIMULATION,
            motifEchec = null,
            createdAt = "2026-12-15T12:00:00Z",
            updatedAt = "2026-12-15T12:00:00Z",
            processedAt = null
        )
        retraits += created
        Result.success(created)
    }

    suspend fun cancelWithdrawal(retraitId: String): Result<Retrait> = mutex.withLock {
        val idx = retraits.indexOfFirst { it.id == retraitId && it.encadreurId == activeUserId }
        if (idx == -1) {
            return@withLock Result.failure(IllegalStateException("Retrait introuvable ou accès refusé."))
        }
        val current = retraits[idx]
        if (!current.statut.canCancel) {
            return@withLock Result.failure(
                IllegalStateException("Ce retrait (${current.statut.libelle}) ne peut plus être annulé.")
            )
        }
        val updated = current.copy(
            statut = StatutRetrait.ANNULE,
            updatedAt = "2026-12-15T12:05:00Z",
            processedAt = "2026-12-15T12:05:00Z"
        )
        retraits[idx] = updated
        Result.success(updated)
    }

    suspend fun simulateTransition(
        retraitId: String,
        targetStatus: StatutRetrait,
        motifEchec: String?
    ): Result<Retrait> = mutex.withLock {
        val idx = retraits.indexOfFirst { it.id == retraitId && it.encadreurId == activeUserId }
        if (idx == -1) {
            return@withLock Result.failure(IllegalStateException("Retrait introuvable ou accès refusé."))
        }
        val current = retraits[idx]
        if (!current.estSimulation) {
            return@withLock Result.failure(IllegalStateException("Simulation interdite sur une transaction réelle."))
        }
        if (current.statut.isFinal) {
            return@withLock Result.failure(
                IllegalStateException("Ce retrait est déjà finalisé (${current.statut.libelle}).")
            )
        }
        val updated = current.copy(
            statut = targetStatus,
            motifEchec = if (targetStatus == StatutRetrait.ECHOUE) (motifEchec ?: "Échec simulé") else null,
            updatedAt = "2026-12-15T12:10:00Z",
            processedAt = if (targetStatus.isFinal) "2026-12-15T12:10:00Z" else null
        )
        retraits[idx] = updated
        Result.success(updated)
    }
}

class FakeServerWalletRepository(
    private val store: InMemoryServerWalletStore
) : WalletRepository {
    override suspend fun getWalletSummary(): Result<WalletSummary> =
        Result.success(store.getSummaryForActiveUser())

    override suspend fun getWithdrawals(): Result<List<Retrait>> =
        Result.success(store.getWithdrawalsForActiveUser())

    override suspend fun getWithdrawalById(retraitId: String): Result<Retrait> =
        store.getWithdrawalByIdForActiveUser(retraitId)

    override suspend fun createWithdrawalRequest(request: RetraitRequest, mode: PaymentMode): Result<Retrait> =
        store.requestWithdrawal(request, mode)

    override suspend fun cancelWithdrawal(retraitId: String): Result<Retrait> =
        store.cancelWithdrawal(retraitId)

    override suspend fun simulateStatusTransition(
        retraitId: String,
        targetStatus: StatutRetrait,
        motifEchec: String?
    ): Result<Retrait> = store.simulateTransition(retraitId, targetStatus, motifEchec)
}

class WalletAndPaymentTest {

    private fun createSut(
        runtimeConfig: PaymentRuntimeConfig = PaymentRuntimeConfig(PaymentMode.SIMULATION, isDebugBuild = true)
    ): Triple<InMemoryServerWalletStore, MockPaymentService, RequestWithdrawalUseCase> {
        val store = InMemoryServerWalletStore()
        val repo = FakeServerWalletRepository(store)
        val paymentService = MockPaymentService(repo)
        val preview = PreviewWithdrawalUseCase(runtimeConfig)
        val requestUseCase = RequestWithdrawalUseCase(paymentService, preview)
        return Triple(store, paymentService, requestUseCase)
    }

    @Test
    fun `scenario 1 - balance 25000 withdraw 10000 reserves 10000 and leaves 15000 available`() = runTest {
        val (store, _, requestUseCase) = createSut()
        store.seedPaidEarning("enc-1", 25_000.0)

        val result = requestUseCase(
            amount = 10_000.0,
            availableBalance = 25_000.0,
            moyenRetrait = MoyenRetrait.ORANGE_MONEY,
            coordonnees = "0700000001",
            idempotencyKey = "idem-1"
        )

        assertTrue(result.isSuccess)
        val retrait = result.getOrThrow().retrait
        assertEquals(StatutRetrait.EN_ATTENTE, retrait.statut)
        assertTrue(retrait.estSimulation)

        val summary = store.getSummaryForActiveUser()
        assertEquals(25_000.0, summary.totalGagne, 0.01)
        assertEquals(15_000.0, summary.soldeDisponible, 0.01)
        assertEquals(10_000.0, summary.montantReserveRetraits, 0.01)
        assertEquals(10_000.0, summary.montantEnAttente, 0.01)
        assertEquals(0.0, summary.totalRetire, 0.01)
    }

    @Test
    fun `scenario 2 - withdrawal exceeding available balance is rejected`() = runTest {
        val (store, _, requestUseCase) = createSut()
        store.seedPaidEarning("enc-1", 25_000.0)

        val result = requestUseCase(
            amount = 30_000.0,
            availableBalance = 25_000.0,
            moyenRetrait = MoyenRetrait.WAVE,
            coordonnees = "0700000001",
            idempotencyKey = "idem-over"
        )

        assertTrue(result.isFailure)
        assertEquals(0, store.getWithdrawalsForActiveUser().size)
        assertEquals(25_000.0, store.getSummaryForActiveUser().soldeDisponible, 0.01)
    }

    @Test
    fun `scenario 3 - concurrent duplicate requests with same idempotencyKey never double withdraw`() = runTest {
        val (store, _, requestUseCase) = createSut()
        store.seedPaidEarning("enc-1", 25_000.0)

        val responses = listOf(
            async {
                requestUseCase(10_000.0, 25_000.0, MoyenRetrait.MTN_MONEY, "0500000001", "idem-dup")
            },
            async {
                requestUseCase(10_000.0, 25_000.0, MoyenRetrait.MTN_MONEY, "0500000001", "idem-dup")
            }
        ).awaitAll()

        assertTrue(responses.all { it.isSuccess })
        assertEquals(responses[0].getOrThrow().retrait.id, responses[1].getOrThrow().retrait.id)
        assertEquals(1, store.getWithdrawalsForActiveUser().size)
        assertEquals(15_000.0, store.getSummaryForActiveUser().soldeDisponible, 0.01)
    }

    @Test
    fun `scenario 3b - concurrent distinct requests cannot overdraw balance`() = runTest {
        val (store, _, requestUseCase) = createSut()
        store.seedPaidEarning("enc-1", 25_000.0)

        val responses = listOf(
            async {
                requestUseCase(15_000.0, 25_000.0, MoyenRetrait.ORANGE_MONEY, "0700000001", "idem-a")
            },
            async {
                requestUseCase(15_000.0, 25_000.0, MoyenRetrait.ORANGE_MONEY, "0700000001", "idem-b")
            }
        ).awaitAll()

        val successCount = responses.count { it.isSuccess }
        val failureCount = responses.count { it.isFailure }
        assertEquals(1, successCount)
        assertEquals(1, failureCount)
        assertEquals(10_000.0, store.getSummaryForActiveUser().soldeDisponible, 0.01)
    }

    @Test
    fun `scenario 4 - pending withdrawal excludes reserved amount from available balance`() = runTest {
        val (store, _, requestUseCase) = createSut()
        store.seedPaidEarning("enc-1", 25_000.0)
        store.seedPendingEarning("enc-1", 5_000.0)

        requestUseCase(10_000.0, 25_000.0, MoyenRetrait.MOOV_MONEY, "0100000001", "idem-pending")

        val summary = store.getSummaryForActiveUser()
        assertEquals(15_000.0, summary.soldeDisponible, 0.01)
        assertEquals(5_000.0, summary.revenusEnAttente, 0.01)
        assertEquals(10_000.0, summary.montantReserveRetraits, 0.01)
        assertEquals(15_000.0, summary.montantEnAttente, 0.01)
    }

    @Test
    fun `scenario 5 - simulated withdrawal success permanently deducts and records history with reference`() = runTest {
        val (store, paymentService, requestUseCase) = createSut()
        store.seedPaidEarning("enc-1", 25_000.0)

        val created = requestUseCase(10_000.0, 25_000.0, MoyenRetrait.ORANGE_MONEY, "0700000001", "idem-win")
            .getOrThrow().retrait

        val succeeded = paymentService.simulateTransition(created.id, StatutRetrait.REUSSI, null).getOrThrow()
        assertEquals(StatutRetrait.REUSSI, succeeded.statut)
        assertTrue(succeeded.estSimulation)
        assertTrue(succeeded.reference.startsWith("SIM-WDR-"))
        assertNotNull(succeeded.processedAt)

        val summary = store.getSummaryForActiveUser()
        assertEquals(25_000.0, summary.totalGagne, 0.01)
        assertEquals(15_000.0, summary.soldeDisponible, 0.01)
        assertEquals(0.0, summary.montantReserveRetraits, 0.01)
        assertEquals(10_000.0, summary.totalRetire, 0.01)
    }

    @Test
    fun `scenario 6 - simulated withdrawal failure releases reserved balance and stores reason`() = runTest {
        val (store, paymentService, requestUseCase) = createSut()
        store.seedPaidEarning("enc-1", 25_000.0)

        val created = requestUseCase(10_000.0, 25_000.0, MoyenRetrait.WAVE, "0700000001", "idem-fail")
            .getOrThrow().retrait

        val failed = paymentService.simulateTransition(
            created.id,
            StatutRetrait.ECHOUE,
            "Plafond Mobile Money atteint"
        ).getOrThrow()

        assertEquals(StatutRetrait.ECHOUE, failed.statut)
        assertEquals("Plafond Mobile Money atteint", failed.motifEchec)

        val summary = store.getSummaryForActiveUser()
        assertEquals(25_000.0, summary.soldeDisponible, 0.01)
        assertEquals(0.0, summary.montantReserveRetraits, 0.01)
        assertEquals(0.0, summary.totalRetire, 0.01)
    }

    @Test
    fun `scenario 7 - cancelling pending withdrawal releases balance and processing blocks cancel`() = runTest {
        val (store, paymentService, requestUseCase) = createSut()
        store.seedPaidEarning("enc-1", 25_000.0)

        val created = requestUseCase(10_000.0, 25_000.0, MoyenRetrait.ORANGE_MONEY, "0700000001", "idem-c1")
            .getOrThrow().retrait

        val cancelled = CancelWithdrawalUseCase(paymentService)(created.id).getOrThrow()
        assertEquals(StatutRetrait.ANNULE, cancelled.statut)
        assertEquals(25_000.0, store.getSummaryForActiveUser().soldeDisponible, 0.01)

        val processingItem = requestUseCase(8_000.0, 25_000.0, MoyenRetrait.ORANGE_MONEY, "0700000001", "idem-c2")
            .getOrThrow().retrait
        paymentService.simulateTransition(processingItem.id, StatutRetrait.EN_COURS_TRAITEMENT, null)

        val cancelWhileProcessing = CancelWithdrawalUseCase(paymentService)(processingItem.id)
        assertTrue(cancelWhileProcessing.isFailure)
    }

    @Test
    fun `scenario 8 - cross-user access to wallet or withdrawal is strictly isolated`() = runTest {
        val (store, paymentService, requestUseCase) = createSut()
        store.activeUserId = "enc-1"
        store.seedPaidEarning("enc-1", 25_000.0)
        val created = requestUseCase(10_000.0, 25_000.0, MoyenRetrait.ORANGE_MONEY, "0700000001", "idem-owner")
            .getOrThrow().retrait

        store.activeUserId = "enc-2"
        store.seedPaidEarning("enc-2", 5_000.0)

        assertEquals(5_000.0, store.getSummaryForActiveUser().soldeDisponible, 0.01)
        assertTrue(store.getWithdrawalsForActiveUser().isEmpty())
        assertTrue(store.getWithdrawalByIdForActiveUser(created.id).isFailure)
        assertTrue(paymentService.cancelWithdrawal(created.id).isFailure)
        assertTrue(paymentService.simulateTransition(created.id, StatutRetrait.REUSSI, null).isFailure)
    }

    @Test
    fun `scenario 9 - already finalized withdrawal cannot be re-processed`() = runTest {
        val (store, paymentService, requestUseCase) = createSut()
        store.seedPaidEarning("enc-1", 25_000.0)
        val created = requestUseCase(10_000.0, 25_000.0, MoyenRetrait.WAVE, "0700000001", "idem-final")
            .getOrThrow().retrait

        assertTrue(paymentService.simulateTransition(created.id, StatutRetrait.REUSSI, null).isSuccess)
        val secondAttempt = paymentService.simulateTransition(created.id, StatutRetrait.ECHOUE, "Double traitement")
        assertTrue(secondAttempt.isFailure)
        assertEquals(10_000.0, store.getSummaryForActiveUser().totalRetire, 0.01)
        assertEquals(15_000.0, store.getSummaryForActiveUser().soldeDisponible, 0.01)
    }

    @Test
    fun `simulation controls are disabled in release or production mode and RealPaymentService never fakes success`() = runTest {
        val (store, paymentService, _) = createSut()
        val prodConfig = PaymentRuntimeConfig(PaymentMode.PRODUCTION, isDebugBuild = true)
        val releaseConfig = PaymentRuntimeConfig(PaymentMode.SIMULATION, isDebugBuild = false)

        assertFalse(prodConfig.canUseSimulationControls)
        assertFalse(releaseConfig.canUseSimulationControls)

        val simUseCaseRelease = SimulateWithdrawalOutcomeUseCase(paymentService, releaseConfig)
        assertTrue(simUseCaseRelease("wdr-1", StatutRetrait.REUSSI).isFailure)

        val realService = RealPaymentService()
        val realAttempt = realService.initiateWithdrawal(
            RetraitRequest(10_000.0, MoyenRetrait.ORANGE_MONEY, "0700000001", "idem-real")
        )
        assertTrue(realAttempt.isFailure)
        assertEquals(0, store.retraits.size)
    }
}
