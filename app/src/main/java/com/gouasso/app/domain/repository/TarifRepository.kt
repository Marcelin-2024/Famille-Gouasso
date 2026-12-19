package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.Tarif

interface TarifRepository {
    suspend fun getTarifs(): Result<List<Tarif>>
    suspend fun createTarif(
        matiere: String,
        niveauScolaire: String,
        montantHoraire: Double,
        description: String?
    ): Result<Tarif>
    suspend fun updateTarif(
        tarifId: String,
        matiere: String,
        niveauScolaire: String,
        montantHoraire: Double,
        description: String?,
        estActif: Boolean
    ): Result<Tarif>
    suspend fun deleteTarif(tarifId: String): Result<Boolean>
}
