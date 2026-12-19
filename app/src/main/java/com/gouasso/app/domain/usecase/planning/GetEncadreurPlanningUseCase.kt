package com.gouasso.app.domain.usecase.planning

import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.repository.PlanningRepository
import javax.inject.Inject

class GetEncadreurPlanningUseCase @Inject constructor(
    private val repository: PlanningRepository
) {
    suspend operator fun invoke(): Result<List<Planning>> {
        return repository.getPlannings()
    }
}
