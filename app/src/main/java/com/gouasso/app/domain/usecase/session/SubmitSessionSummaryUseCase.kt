package com.gouasso.app.domain.usecase.session

import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.SessionReport
import com.gouasso.app.domain.repository.SessionRepository
import javax.inject.Inject

class SubmitSessionSummaryUseCase @Inject constructor(
    private val repository: SessionRepository
) {
    suspend operator fun invoke(
        sessionId: String,
        resume: String,
        notionsTravaillees: String?,
        observationsPedagogiques: String?
    ): Result<SessionModel> {
        if (sessionId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiant de la session invalide."))
        }
        if (resume.isBlank()) {
            return Result.failure(IllegalArgumentException("Le résumé de la séance ne peut pas être vide."))
        }
        if (resume.trim().length < 10) {
            return Result.failure(IllegalArgumentException("Le résumé doit contenir au moins 10 caractères."))
        }
        return repository.submitSummary(
            sessionId = sessionId,
            resume = resume.trim(),
            notionsTravaillees = notionsTravaillees?.trim(),
            observationsPedagogiques = observationsPedagogiques?.trim()
        )
    }

    suspend fun submitBilan(report: SessionReport): Result<SessionModel> {
        if (report.sessionId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiant de la séance invalide."))
        }
        val contenu = report.contenuAborde.trim()
        if (contenu.length < 3) {
            return Result.failure(IllegalArgumentException("Veuillez indiquer le contenu abordé pendant la séance."))
        }
        return repository.submitBilan(
            report.copy(
                contenuAborde = contenu,
                observations = report.observations?.trim()?.ifBlank { null }
            )
        )
    }
}
