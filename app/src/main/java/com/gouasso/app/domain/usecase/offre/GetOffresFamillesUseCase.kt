package com.gouasso.app.domain.usecase.offre

import com.gouasso.app.domain.model.OffreFamille
import com.gouasso.app.domain.repository.OffreFamilleRepository
import javax.inject.Inject

class GetOffresFamillesUseCase @Inject constructor(
    private val repository: OffreFamilleRepository
) {
    suspend operator fun invoke(): Result<List<OffreFamille>> {
        return repository.getOffresDisponibles()
    }
}
