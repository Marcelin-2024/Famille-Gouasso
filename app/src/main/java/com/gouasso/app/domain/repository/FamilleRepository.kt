package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.model.Famille
import com.gouasso.app.domain.model.Tarif

interface FamilleRepository {
    suspend fun ensureProfileExists(): Result<Famille>
    suspend fun createOrEnsureFamilyProfile(onboarding: OnboardingProfile? = null): Result<Famille>
    suspend fun getProfile(): Result<Famille>
    suspend fun updateProfile(
        nom: String,
        prenom: String,
        telephone: String?,
        localisation: String?,
        adresse: String?,
        infosComplementaires: String?,
        notifEnabled: Boolean
    ): Result<Famille>

    suspend fun getActiveEncadreurs(): Result<List<Encadreur>>
    suspend fun getEncadreurById(encadreurId: String): Result<Encadreur>
    suspend fun getActiveTarifs(): Result<List<Tarif>>
    suspend fun getTarifsForEncadreur(encadreurId: String): Result<List<Tarif>>
}
