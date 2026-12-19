package com.gouasso.app.domain.usecase.offre

import com.gouasso.app.domain.repository.OffreFamilleRepository
import javax.inject.Inject

class PostulerOffreUseCase @Inject constructor(
    private val repository: OffreFamilleRepository
) {
    suspend operator fun invoke(offreId: String, motivation: String?): Result<Boolean> {
        if (offreId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiant de l'offre invalide."))
        }
        return repository.postulerOffre(offreId, motivation)
    }
}
