package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.TransactionRevenu

interface RevenuRepository {
    suspend fun getTransactions(): Result<List<TransactionRevenu>>
}
