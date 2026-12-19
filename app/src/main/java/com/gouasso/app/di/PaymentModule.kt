package com.gouasso.app.di

import android.content.Context
import android.content.pm.ApplicationInfo
import com.gouasso.app.data.payment.MockPaymentService
import com.gouasso.app.data.payment.RealPaymentService
import com.gouasso.app.data.repository.FirebaseWalletRepositoryImpl
import com.gouasso.app.domain.model.PaymentConfig
import com.gouasso.app.domain.model.PaymentMode
import com.gouasso.app.domain.model.PaymentRuntimeConfig
import com.gouasso.app.domain.payment.PaymentService
import com.gouasso.app.domain.payment.SimulationPaymentController
import com.gouasso.app.domain.repository.WalletRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class WalletBindingsModule {

    @Binds
    @Singleton
    abstract fun bindWalletRepository(
        impl: FirebaseWalletRepositoryImpl
    ): WalletRepository

    @Binds
    @Singleton
    abstract fun bindSimulationPaymentController(
        impl: MockPaymentService
    ): SimulationPaymentController
}

@Module
@InstallIn(SingletonComponent::class)
object PaymentModule {

    @Provides
    @Singleton
    fun providePaymentRuntimeConfig(
        @ApplicationContext context: Context
    ): PaymentRuntimeConfig {
        val isDebugBuild = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        return PaymentRuntimeConfig(
            paymentMode = PaymentConfig.PAYMENT_MODE,
            isDebugBuild = isDebugBuild
        )
    }

    @Provides
    @Singleton
    fun providePaymentService(
        runtimeConfig: PaymentRuntimeConfig,
        mockPaymentService: MockPaymentService,
        realPaymentService: RealPaymentService
    ): PaymentService {
        return when (runtimeConfig.paymentMode) {
            PaymentMode.SIMULATION -> mockPaymentService
            PaymentMode.PRODUCTION -> realPaymentService
        }
    }
}
