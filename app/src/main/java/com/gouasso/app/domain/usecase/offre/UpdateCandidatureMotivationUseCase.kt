package com.gouasso.app.domain.usecase.offre

import com.gouasso.app.domain.repository.OffreFamilleRepository
import javax.inject.Inject

class UpdateCandidatureMotivationUseCase @Inject constructor(
    private val repository: OffreFamilleRepository
) {
    suspend operator fun invoke(candidatureId: String, motivation: String?): Result<Boolean> {
        if (candidatureId.isBlank()) {
            return Result.failure(IllegalArgumentException("Candidature invalide."))
        }
        return repository.updateCandidatureMotivation(candidatureId, motivation)
    }
}
