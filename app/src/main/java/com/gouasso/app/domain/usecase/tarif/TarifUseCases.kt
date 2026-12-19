package com.gouasso.app.domain.usecase.tarif

import com.gouasso.app.domain.model.Tarif
import com.gouasso.app.domain.repository.TarifRepository
import javax.inject.Inject

class GetTarifsUseCase @Inject constructor(
    private val repository: TarifRepository
) {
    suspend operator fun invoke(): Result<List<Tarif>> = repository.getTarifs()
}

class SaveTarifUseCase @Inject constructor(
    private val repository: TarifRepository
) {
    suspend operator fun invoke(
        tarifId: String?,
        matiere: String,
        niveauScolaire: String,
        montantHoraire: Double,
        description: String?,
        estActif: Boolean = true
    ): Result<Tarif> {
        if (matiere.isBlank()) {
            return Result.failure(IllegalArgumentException("La matière est obligatoire."))
        }
        if (niveauScolaire.isBlank()) {
            return Result.failure(IllegalArgumentException("Le niveau scolaire est obligatoire."))
        }
        if (montantHoraire <= 0.0) {
            return Result.failure(IllegalArgumentException("Le tarif horaire doit être supérieur à 0."))
        }
        return if (tarifId.isNullOrBlank()) {
            repository.createTarif(matiere.trim(), niveauScolaire.trim(), montantHoraire, description?.trim())
        } else {
            repository.updateTarif(tarifId, matiere.trim(), niveauScolaire.trim(), montantHoraire, description?.trim(), estActif)
        }
    }
}

class DeleteTarifUseCase @Inject constructor(
    private val repository: TarifRepository
) {
    suspend operator fun invoke(tarifId: String): Result<Boolean> {
        if (tarifId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiant de tarif invalide."))
        }
        return repository.deleteTarif(tarifId)
    }
}
