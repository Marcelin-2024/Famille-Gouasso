package com.gouasso.app.domain.usecase.session

import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.repository.SessionRepository
import java.time.LocalDate
import javax.inject.Inject

class CreateSessionFromPlanningUseCase @Inject constructor(
    private val repository: SessionRepository
) {
    suspend operator fun invoke(
        planning: Planning,
        dateSession: String = LocalDate.now().toString()
    ): Result<SessionModel> {
        return repository.createSessionFromPlanning(planning, dateSession)
    }
}
