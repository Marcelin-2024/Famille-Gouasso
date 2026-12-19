package com.gouasso.app.domain.model

enum class MoyenRetrait(
    val code: String,
    val libelle: String,
    val hint: String
) {
    ORANGE_MONEY("ORANGE_MONEY", "Orange Money", "Ex: 07 00 00 00 00"),
    MTN_MONEY("MTN_MONEY", "MTN Mobile Money", "Ex: 05 00 00 00 00"),
    MOOV_MONEY("MOOV_MONEY", "Moov Money", "Ex: 01 00 00 00 00"),
    WAVE("WAVE", "Wave", "Ex: 07 / 05 / 01 00 00 00 00");

    companion object {
        fun fromCode(code: String?): MoyenRetrait =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ORANGE_MONEY
    }
}

enum class StatutRetrait(
    val libelle: String,
    val stepOrder: Int
) {
    CREE("Demande créée", 1),
    EN_ATTENTE("En attente", 2),
    EN_COURS_TRAITEMENT("En cours de traitement", 3),
    REUSSI("Réussi", 4),
    ECHOUE("Échoué", 4),
    ANNULE("Annulé", 4);

    val isPendingOrReserved: Boolean
        get() = this == CREE || this == EN_ATTENTE || this == EN_COURS_TRAITEMENT

    val isFinal: Boolean
        get() = this == REUSSI || this == ECHOUE || this == ANNULE

    val canCancel: Boolean
        get() = this == CREE || this == EN_ATTENTE

    companion object {
        fun fromName(raw: String?): StatutRetrait =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EN_ATTENTE
    }
}

data class RetraitRequest(
    val montant: Double,
    val moyenRetrait: MoyenRetrait,
    val coordonneesDestinataire: String,
    val idempotencyKey: String
)

data class Retrait(
    val id: String,
    val encadreurId: String,
    val idempotencyKey: String,
    val reference: String,
    val providerReference: String? = null,
    val montantDemande: Double,
    val frais: Double = 0.0,
    val montantNet: Double,
    val devise: String = PaymentConfig.CURRENCY,
    val moyenRetrait: MoyenRetrait,
    val coordonneesDestinataire: String,
    val statut: StatutRetrait,
    val modePaiement: PaymentMode = PaymentMode.SIMULATION,
    val estSimulation: Boolean = true,
    val motifEchec: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val processedAt: String? = null
)

data class WalletSummary(
    val totalGagne: Double = 0.0,
    val soldeDisponible: Double = 0.0,
    val revenusEnAttente: Double = 0.0,
    val montantReserveRetraits: Double = 0.0,
    val montantEnAttente: Double = 0.0,
    val totalRetire: Double = 0.0,
    val devise: String = PaymentConfig.CURRENCY
)

data class WithdrawalPreview(
    val montantDemande: Double,
    val frais: Double,
    val fraisConfigures: Boolean,
    val montantNet: Double,
    val devise: String,
    val moyenRetrait: MoyenRetrait,
    val coordonneesDestinataire: String,
    val isSimulation: Boolean
)

object WalletCalculator {
    /**
     * Calcul déterministe du portefeuille à partir des transactions de gains validées
     * et des demandes de retrait (réservées, réussies, échouées ou annulées).
     * Reflète exactement la formule appliquée côté serveur dans les RPC PostgreSQL.
     */
    fun computeSummary(
        transactions: List<TransactionRevenu>,
        retraits: List<Retrait>,
        devise: String = PaymentConfig.CURRENCY
    ): WalletSummary {
        val totalGagne = transactions
            .filter { it.statut == StatutTransaction.PAYE }
            .sumOf { it.montant }

        val revenusEnAttente = transactions
            .filter { it.statut == StatutTransaction.EN_ATTENTE }
            .sumOf { it.montant }

        val montantReserveRetraits = retraits
            .filter { it.statut.isPendingOrReserved }
            .sumOf { it.montantDemande }

        val totalRetire = retraits
            .filter { it.statut == StatutRetrait.REUSSI }
            .sumOf { it.montantDemande }

        val soldeDisponible = maxOf(0.0, totalGagne - montantReserveRetraits - totalRetire)
        val montantEnAttente = revenusEnAttente + montantReserveRetraits

        return WalletSummary(
            totalGagne = totalGagne,
            soldeDisponible = soldeDisponible,
            revenusEnAttente = revenusEnAttente,
            montantReserveRetraits = montantReserveRetraits,
            montantEnAttente = montantEnAttente,
            totalRetire = totalRetire,
            devise = devise
        )
    }
}
