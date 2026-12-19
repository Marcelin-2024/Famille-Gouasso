package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.Enfant

interface EnfantRepository {
    suspend fun getEnfants(): Result<List<Enfant>>
    suspend fun getEnfantById(enfantId: String): Result<Enfant>
    suspend fun createEnfant(
        nom: String,
        prenom: String,
        classe: String,
        etablissement: String?,
        matieres: List<String>,
        besoins: String?
    ): Result<Enfant>
    suspend fun updateEnfant(
        enfantId: String,
        nom: String,
        prenom: String,
        classe: String,
        etablissement: String?,
        matieres: List<String>,
        besoins: String?
    ): Result<Enfant>
    suspend fun archiveEnfant(enfantId: String): Result<Unit>
}
