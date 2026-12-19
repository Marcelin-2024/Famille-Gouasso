package com.gouasso.app.domain.usecase.encadreur

import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.repository.EncadreurRepository
import javax.inject.Inject

class UpdateEncadreurProfileUseCase @Inject constructor(
    private val repository: EncadreurRepository
) {
    suspend operator fun invoke(
        nom: String,
        prenom: String,
        telephone: String?,
        bio: String?,
        matieres: List<String>? = null,
        niveaux: List<String>? = null,
        photoUrl: String? = null
    ): Result<Encadreur> {
        if (nom.isBlank() || prenom.isBlank()) {
            return Result.failure(IllegalArgumentException("Le nom et le prénom sont obligatoires."))
        }
        return repository.updateProfile(
            nom = nom.trim(),
            prenom = prenom.trim(),
            telephone = telephone?.trim()?.ifBlank { null },
            bio = bio?.trim()?.ifBlank { null },
            matieres = matieres?.map { it.trim() }?.filter { it.isNotBlank() },
            niveaux = niveaux?.map { it.trim() }?.filter { it.isNotBlank() },
            photoUrl = photoUrl?.trim()
        )
    }
}
