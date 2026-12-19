package com.gouasso.app.domain.usecase.famille

import com.gouasso.app.domain.model.Famille
import com.gouasso.app.domain.repository.FamilleRepository
import com.gouasso.app.domain.repository.OnboardingProfile
import javax.inject.Inject

class CreateFamilyProfileUseCase @Inject constructor(
    private val familleRepository: FamilleRepository
) {
    suspend operator fun invoke(onboarding: OnboardingProfile? = null): Result<Famille> {
        return familleRepository.createOrEnsureFamilyProfile(onboarding)
    }
}
