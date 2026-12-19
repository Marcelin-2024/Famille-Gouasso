package com.gouasso.app.di

import com.gouasso.app.data.repository.FirebaseEnfantRepositoryImpl
import com.gouasso.app.data.repository.FirebaseFamilleRepositoryImpl
import com.gouasso.app.data.repository.FirebaseFamilyDemandeRepositoryImpl
import com.gouasso.app.data.repository.FirebaseFamilyPlanningSessionRepositoryImpl
import com.gouasso.app.data.repository.FirebaseNotificationRepositoryImpl
import com.gouasso.app.data.repository.FirebaseOffreFamilleRepositoryImpl
import com.gouasso.app.data.repository.FirebasePlanningRepositoryImpl
import com.gouasso.app.data.repository.FirebaseRevenuRepositoryImpl
import com.gouasso.app.data.repository.FirebaseSessionRepositoryImpl
import com.gouasso.app.data.repository.FirebaseTarifRepositoryImpl
import com.gouasso.app.data.repository.FirebaseEncadreurRepositoryImpl
import com.gouasso.app.domain.repository.ActiveSessionTracker
import com.gouasso.app.domain.repository.EncadreurRepository
import com.gouasso.app.domain.repository.EnfantRepository
import com.gouasso.app.domain.repository.FamilleRepository
import com.gouasso.app.domain.repository.FamilyDemandeRepository
import com.gouasso.app.domain.repository.FamilyPlanningSessionRepository
import com.gouasso.app.domain.repository.NotificationRepository
import com.gouasso.app.domain.repository.OffreFamilleRepository
import com.gouasso.app.domain.repository.PlanningRepository
import com.gouasso.app.domain.repository.RevenuRepository
import com.gouasso.app.domain.repository.SessionRepository
import com.gouasso.app.domain.repository.TarifRepository
import com.gouasso.app.infrastructure.session.SessionTimerManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindFamilleRepository(
        impl: FirebaseFamilleRepositoryImpl
    ): FamilleRepository

    @Binds
    @Singleton
    abstract fun bindEnfantRepository(
        impl: FirebaseEnfantRepositoryImpl
    ): EnfantRepository

    @Binds
    @Singleton
    abstract fun bindFamilyDemandeRepository(
        impl: FirebaseFamilyDemandeRepositoryImpl
    ): FamilyDemandeRepository

    @Binds
    @Singleton
    abstract fun bindFamilyPlanningSessionRepository(
        impl: FirebaseFamilyPlanningSessionRepositoryImpl
    ): FamilyPlanningSessionRepository

    @Binds
    @Singleton
    abstract fun bindEncadreurRepository(
        impl: FirebaseEncadreurRepositoryImpl
    ): EncadreurRepository

    @Binds
    @Singleton
    abstract fun bindOffreFamilleRepository(
        impl: FirebaseOffreFamilleRepositoryImpl
    ): OffreFamilleRepository

    @Binds
    @Singleton
    abstract fun bindPlanningRepository(
        impl: FirebasePlanningRepositoryImpl
    ): PlanningRepository

    @Binds
    @Singleton
    abstract fun bindSessionRepository(
        impl: FirebaseSessionRepositoryImpl
    ): SessionRepository

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(
        impl: FirebaseNotificationRepositoryImpl
    ): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindTarifRepository(
        impl: FirebaseTarifRepositoryImpl
    ): TarifRepository

    @Binds
    @Singleton
    abstract fun bindRevenuRepository(
        impl: FirebaseRevenuRepositoryImpl
    ): RevenuRepository

    @Binds
    @Singleton
    abstract fun bindActiveSessionTracker(
        impl: SessionTimerManager
    ): ActiveSessionTracker
}
