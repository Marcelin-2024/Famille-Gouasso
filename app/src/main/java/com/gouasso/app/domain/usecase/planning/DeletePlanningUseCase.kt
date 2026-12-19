package com.gouasso.app.domain.usecase.planning

import com.gouasso.app.domain.repository.PlanningRepository
import javax.inject.Inject

class DeletePlanningUseCase @Inject constructor(
    private val repository: PlanningRepository
) {
    suspend operator fun invoke(planningId: String): Result<Boolean> {
        if (planningId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiant du créneau invalide."))
        }
        return repository.deletePlanning(planningId)
    }
}
