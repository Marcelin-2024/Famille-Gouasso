package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.model.StatutEncadreur

interface EncadreurRepository {
    suspend fun getProfile(): Result<Encadreur>
    suspend fun ensureProfileExists(): Result<Encadreur>
    suspend fun updateStatut(nouveauStatut: StatutEncadreur): Result<Encadreur>
    suspend fun updateProfile(
        nom: String,
        prenom: String,
        telephone: String?,
        bio: String?,
        matieres: List<String>? = null,
        niveaux: List<String>? = null,
        photoUrl: String? = null
    ): Result<Encadreur>
}
