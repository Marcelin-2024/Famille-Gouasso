package com.gouasso.app.domain.usecase.encadreur

import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.model.StatutEncadreur
import com.gouasso.app.domain.repository.EncadreurRepository
import javax.inject.Inject

class UpdateEncadreurStatusUseCase @Inject constructor(
    private val repository: EncadreurRepository
) {
    suspend operator fun invoke(nouveauStatut: StatutEncadreur): Result<Encadreur> {
        if (nouveauStatut == StatutEncadreur.SUSPENDU) {
            return Result.failure(
                IllegalArgumentException("Ce statut ne peut pas être défini depuis l'application.")
            )
        }
        return repository.updateStatut(nouveauStatut)
    }
}
