package com.gouasso.app.domain.usecase.session

import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.repository.SessionRepository
import javax.inject.Inject

class GetSessionsUseCase @Inject constructor(
    private val repository: SessionRepository
) {
    suspend operator fun invoke(): Result<List<SessionModel>> {
        return repository.getSessions()
    }
}
