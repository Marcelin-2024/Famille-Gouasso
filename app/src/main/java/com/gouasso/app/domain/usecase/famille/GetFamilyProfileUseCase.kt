package com.gouasso.app.domain.usecase.famille

import com.gouasso.app.domain.model.Famille
import com.gouasso.app.domain.repository.FamilleRepository
import javax.inject.Inject

class GetFamilyProfileUseCase @Inject constructor(
    private val familleRepository: FamilleRepository
) {
    suspend operator fun invoke(): Result<Famille> = familleRepository.getProfile()
}
