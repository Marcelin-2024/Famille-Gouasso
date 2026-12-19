package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.Candidature
import com.gouasso.app.domain.model.OffreFamille

interface OffreFamilleRepository {
    suspend fun getOffresDisponibles(): Result<List<OffreFamille>>
    suspend fun getMesCandidatures(): Result<List<Candidature>>
    suspend fun postulerOffre(offreId: String, motivation: String?): Result<Boolean>
    suspend fun updateCandidatureMotivation(candidatureId: String, motivation: String?): Result<Boolean>
    suspend fun cancelCandidature(candidatureId: String): Result<Boolean>
}
