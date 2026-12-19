package com.gouasso.app.domain.usecase.offre

import com.gouasso.app.domain.model.Candidature
import com.gouasso.app.domain.repository.OffreFamilleRepository
import javax.inject.Inject

class GetMesCandidaturesUseCase @Inject constructor(
    private val repository: OffreFamilleRepository
) {
    suspend operator fun invoke(): Result<List<Candidature>> = repository.getMesCandidatures()
}
