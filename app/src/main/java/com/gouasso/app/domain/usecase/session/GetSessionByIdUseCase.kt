package com.gouasso.app.domain.usecase.session

import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.repository.SessionRepository
import javax.inject.Inject

class GetSessionByIdUseCase @Inject constructor(
    private val repository: SessionRepository
) {
    suspend operator fun invoke(sessionId: String): Result<SessionModel> {
        if (sessionId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiant de séance invalide."))
        }
        return repository.getSessionById(sessionId)
    }
}
