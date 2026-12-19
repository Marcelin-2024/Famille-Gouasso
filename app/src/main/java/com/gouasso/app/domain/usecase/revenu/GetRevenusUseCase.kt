package com.gouasso.app.domain.usecase.revenu

import com.gouasso.app.domain.model.TransactionRevenu
import com.gouasso.app.domain.repository.RevenuRepository
import javax.inject.Inject

class GetRevenusUseCase @Inject constructor(
    private val repository: RevenuRepository
) {
    suspend operator fun invoke(): Result<List<TransactionRevenu>> = repository.getTransactions()
}
