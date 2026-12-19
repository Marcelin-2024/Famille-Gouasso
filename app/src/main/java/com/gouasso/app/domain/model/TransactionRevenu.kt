package com.gouasso.app.domain.model

enum class StatutTransaction(val libelle: String) {
    PAYE("Payé"),
    EN_ATTENTE("En attente"),
    ANNULE("Annulé")
}

data class TransactionRevenu(
    val id: String,
    val encadreurId: String,
    val sessionId: String? = null,
    val libelle: String,
    val montant: Double,
    val devise: String = "FCFA",
    val statut: StatutTransaction,
    val methodePaiement: String = "Mobile Money",
    val reference: String? = null,
    val dateTransaction: String = ""
)
