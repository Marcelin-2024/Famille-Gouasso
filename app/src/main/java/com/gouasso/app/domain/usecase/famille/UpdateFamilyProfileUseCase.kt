package com.gouasso.app.domain.usecase.famille

import com.gouasso.app.domain.model.Famille
import com.gouasso.app.domain.repository.FamilleRepository
import javax.inject.Inject

class UpdateFamilyProfileUseCase @Inject constructor(
    private val familleRepository: FamilleRepository
) {
    suspend operator fun invoke(
        nom: String,
        prenom: String,
        telephone: String?,
        localisation: String?,
        adresse: String?,
        infosComplementaires: String?,
        notifEnabled: Boolean
    ): Result<Famille> = familleRepository.updateProfile(
        nom = nom,
        prenom = prenom,
        telephone = telephone,
        localisation = localisation,
        adresse = adresse,
        infosComplementaires = infosComplementaires,
        notifEnabled = notifEnabled
    )
}
