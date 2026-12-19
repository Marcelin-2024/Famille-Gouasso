package com.gouasso.app.domain.usecase.encadreur

import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.repository.EncadreurRepository
import javax.inject.Inject

class GetEncadreurProfileUseCase @Inject constructor(
    private val repository: EncadreurRepository
) {
    suspend operator fun invoke(): Result<Encadreur> {
        return repository.getProfile()
    }
}
