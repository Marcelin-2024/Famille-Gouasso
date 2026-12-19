package com.gouasso.app.domain.usecase.session

import com.gouasso.app.domain.repository.SessionRepository
import javax.inject.Inject

class SendSessionOtpUseCase @Inject constructor(
    private val repository: SessionRepository
) {
    suspend operator fun invoke(sessionId: String): Result<String> {
        if (sessionId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiant de séance invalide."))
        }
        return repository.sendSessionOtp(sessionId.trim())
    }
}
