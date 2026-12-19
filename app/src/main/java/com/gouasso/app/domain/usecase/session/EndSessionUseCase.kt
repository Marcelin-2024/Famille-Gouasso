package com.gouasso.app.domain.usecase.session

import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.StatutSession
import com.gouasso.app.domain.repository.SessionRepository
import javax.inject.Inject

class EndSessionUseCase @Inject constructor(
    private val repository: SessionRepository
) {
    suspend operator fun invoke(sessionId: String, currentStatus: StatutSession): Result<SessionModel> {
        if (sessionId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiant de séance invalide."))
        }
        if (currentStatus != StatutSession.EN_COURS) {
            return Result.failure(IllegalStateException("Seule une séance en cours peut être terminée."))
        }
        return repository.endSession(sessionId)
    }
}
