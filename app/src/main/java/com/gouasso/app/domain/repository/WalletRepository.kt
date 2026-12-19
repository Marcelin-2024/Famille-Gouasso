package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.PaymentMode
import com.gouasso.app.domain.model.Retrait
import com.gouasso.app.domain.model.RetraitRequest
import com.gouasso.app.domain.model.StatutRetrait
import com.gouasso.app.domain.model.WalletSummary

interface WalletRepository {
    suspend fun getWalletSummary(): Result<WalletSummary>

    suspend fun getWithdrawals(): Result<List<Retrait>>

    suspend fun getWithdrawalById(retraitId: String): Result<Retrait>

    suspend fun createWithdrawalRequest(
        request: RetraitRequest,
        mode: PaymentMode
    ): Result<Retrait>

    suspend fun cancelWithdrawal(retraitId: String): Result<Retrait>

    suspend fun simulateStatusTransition(
        retraitId: String,
        targetStatus: StatutRetrait,
        motifEchec: String? = null
    ): Result<Retrait>
}
