package com.gouasso.app.presentation.family

import androidx.lifecycle.SavedStateHandle
import com.gouasso.app.domain.model.AuthResult
import com.gouasso.app.domain.model.DemandePlanning
import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.model.Famille
import com.gouasso.app.domain.model.FamilyProfileException
import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.StatutFamille
import com.gouasso.app.domain.model.StatutSession
import com.gouasso.app.domain.model.Tarif
import com.gouasso.app.domain.model.TypeDemandePlanning
import com.gouasso.app.domain.repository.AuthRepository
import com.gouasso.app.domain.repository.FamilleRepository
import com.gouasso.app.domain.repository.FamilyPlanningSessionRepository
import com.gouasso.app.domain.repository.OnboardingProfile
import com.gouasso.app.domain.repository.OtpValidationResponse
import com.gouasso.app.domain.usecase.famille.CreateFamilyProfileUseCase
import com.gouasso.app.presentation.navigation.RoleCheckState
import com.gouasso.app.presentation.navigation.SessionRestoreViewModel
import com.gouasso.app.presentation.session.FamilySessionOtpViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FamilyRoleAndPlanningTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeAuthRepo(
        private val uid: String = "uid-1",
        initialPending: OnboardingProfile? = null
    ) : AuthRepository {
        var logoutCalled = false
        override val currentUserId: String? = uid
        override val isAuthenticatedFlow: Flow<Boolean> = MutableStateFlow(true)
        override val isOnboardingWriteInProgress = MutableStateFlow(false)
        override val pendingOnboardingProfile = MutableStateFlow(initialPending)

        override suspend fun signInWithGoogleIdToken(idToken: String, onboarding: OnboardingProfile?): AuthResult<String> =
            AuthResult.Success(uid)

        override fun clearPendingOnboarding() {
            pendingOnboardingProfile.value = null
        }

        override suspend fun logout() {
            logoutCalled = true
        }
    }

    private class FakeFamilleRepo(
        private var ensureHandler: (OnboardingProfile?) -> Result<Famille>
    ) : FamilleRepository {
        var lastOnboarding: OnboardingProfile? = null
        var callCount = 0

        override suspend fun ensureProfileExists(): Result<Famille> = createOrEnsureFamilyProfile(null)

        override suspend fun createOrEnsureFamilyProfile(onboarding: OnboardingProfile?): Result<Famille> {
            callCount++
            lastOnboarding = onboarding
            return ensureHandler(onboarding)
        }

        override suspend fun getProfile(): Result<Famille> = createOrEnsureFamilyProfile(null)

        override suspend fun updateProfile(
            nom: String,
            prenom: String,
            telephone: String?,
            localisation: String?,
            adresse: String?,
            infosComplementaires: String?,
            notifEnabled: Boolean
        ): Result<Famille> = createOrEnsureFamilyProfile(
            OnboardingProfile(nom = nom, prenom = prenom, telephone = telephone, localisation = localisation, adresse = adresse)
        )

        override suspend fun getActiveEncadreurs(): Result<List<Encadreur>> = Result.success(emptyList())
        override suspend fun getEncadreurById(encadreurId: String): Result<Encadreur> =
            Result.failure(NoSuchElementException())
        override suspend fun getActiveTarifs(): Result<List<Tarif>> = Result.success(emptyList())
        override suspend fun getTarifsForEncadreur(encadreurId: String): Result<List<Tarif>> =
            Result.success(emptyList())
    }

    private class FakePlanningSessionRepo(
        private val session: SessionModel,
        private val otpResult: Result<OtpValidationResponse> = Result.success(
            OtpValidationResponse(success = true, message = "Séance validée.")
        )
    ) : FamilyPlanningSessionRepository {
        var lastValidatedCode: String? = null
        override suspend fun getFamilyPlannings(): Result<List<Planning>> = Result.success(emptyList())
        override suspend fun getFamilyDemandesPlanning(): Result<List<DemandePlanning>> = Result.success(emptyList())
        override suspend fun createDemandePlanning(
            encadreurId: String,
            planningId: String?,
            enfantId: String?,
            nomEnfant: String,
            matiere: String,
            type: TypeDemandePlanning,
            jourSemaine: Int,
            heureDebut: String,
            heureFin: String,
            lieu: String,
            motif: String?
        ): Result<DemandePlanning> = Result.failure(UnsupportedOperationException())
        override suspend fun cancelDemandePlanning(requestId: String): Result<Unit> = Result.success(Unit)
        override suspend fun getFamilySessions(): Result<List<SessionModel>> = Result.success(listOf(session))
        override suspend fun getSessionById(sessionId: String): Result<SessionModel> = Result.success(session)
        override suspend fun sendSessionOtp(sessionId: String): Result<String> = Result.success("Code envoyé.")
        override suspend fun validateSessionOtp(sessionId: String, otpCode: String): Result<OtpValidationResponse> {
            lastValidatedCode = otpCode
            return otpResult
        }
    }

    @Test
    fun `TEST 1 - creates family profile with auth UID, FAMILLE role, and all onboarding fields`() = runTest {
        val pending = OnboardingProfile(
            nom = "Diallo",
            prenom = "Fatou",
            telephone = "+2250700000001",
            localisation = "Cocody",
            adresse = "Riviera Palmeraie"
        )
        val authRepo = FakeAuthRepo(uid = "fam-uid-1", initialPending = pending)
        val familleRepo = FakeFamilleRepo { onboarding ->
            Result.success(
                Famille(
                    id = "fam-uid-1",
                    nom = onboarding?.nom.orEmpty(),
                    prenom = onboarding?.prenom.orEmpty(),
                    email = "fatou@example.com",
                    telephone = onboarding?.telephone,
                    localisation = onboarding?.localisation,
                    adresse = onboarding?.adresse,
                    role = Famille.ROLE_FAMILLE,
                    statut = StatutFamille.ACTIF
                )
            )
        }
        val vm = SessionRestoreViewModel(CreateFamilyProfileUseCase(familleRepo), authRepo)

        val state = vm.verifyFamilyRole()
        assertEquals(RoleCheckState.Allowed, state)
        assertFalse(authRepo.logoutCalled)
        assertEquals(pending, familleRepo.lastOnboarding)
        assertEquals(null, authRepo.pendingOnboardingProfile.value)
    }

    @Test
    fun `TEST 2 - firestore permission denied after auth keeps session alive and supports retry`() = runTest {
        val pending = OnboardingProfile(
            nom = "Kouassi",
            prenom = "Aline",
            telephone = "+2250500000002",
            localisation = "Marcory",
            adresse = "Zone 4"
        )
        val authRepo = FakeAuthRepo(uid = "fam-uid-2", initialPending = pending)
        var shouldFail = true
        val familleRepo = FakeFamilleRepo { onboarding ->
            if (shouldFail) {
                Result.failure(FamilyProfileException.PermissionDenied())
            } else {
                Result.success(
                    Famille(
                        id = "fam-uid-2",
                        nom = onboarding?.nom.orEmpty(),
                        prenom = onboarding?.prenom.orEmpty(),
                        email = "aline@example.com",
                        telephone = onboarding?.telephone,
                        localisation = onboarding?.localisation,
                        adresse = onboarding?.adresse,
                        role = Famille.ROLE_FAMILLE,
                        statut = StatutFamille.ACTIF
                    )
                )
            }
        }
        val vm = SessionRestoreViewModel(CreateFamilyProfileUseCase(familleRepo), authRepo)

        val initialState = vm.verifyFamilyRole()
        assertTrue(initialState is RoleCheckState.ProfileIncomplete)
        assertFalse(authRepo.logoutCalled)
        assertEquals(pending, (initialState as RoleCheckState.ProfileIncomplete).pendingProfile)

        // Retry uniquement Firestore sans recréer le compte Auth
        shouldFail = false
        val retriedState = vm.retryProfileCreation(initialState.pendingProfile)
        assertEquals(RoleCheckState.Allowed, retriedState)
        assertEquals(2, familleRepo.callCount)
        assertFalse(authRepo.logoutCalled)
    }

    @Test
    fun `TEST 3 - network failure keeps session alive and preserves form data`() = runTest {
        val pending = OnboardingProfile(nom = "Koné", prenom = "Paul", localisation = "Yopougon")
        val authRepo = FakeAuthRepo(uid = "fam-uid-3", initialPending = pending)
        val familleRepo = FakeFamilleRepo { Result.failure(FamilyProfileException.NetworkUnavailable()) }
        val vm = SessionRestoreViewModel(CreateFamilyProfileUseCase(familleRepo), authRepo)

        val state = vm.verifyFamilyRole()
        assertTrue(state is RoleCheckState.ProfileIncomplete)
        assertFalse(authRepo.logoutCalled)
        assertEquals("Connexion Internet requise", (state as RoleCheckState.ProfileIncomplete).title)
        assertEquals(pending, state.pendingProfile)
    }

    @Test
    fun `TEST 4 - encadreur account is strictly blocked and signed out`() = runTest {
        val authRepo = FakeAuthRepo(uid = "enc-uid-1")
        val familleRepo = FakeFamilleRepo { Result.failure(FamilyProfileException.RoleMismatchEncadreur()) }
        val vm = SessionRestoreViewModel(CreateFamilyProfileUseCase(familleRepo), authRepo)

        val state = vm.verifyFamilyRole()
        assertTrue(state is RoleCheckState.Blocked)
        assertTrue(authRepo.logoutCalled)
    }

    @Test
    fun `TEST 5 - suspended family account is blocked and signed out`() = runTest {
        val authRepo = FakeAuthRepo(uid = "fam-suspended")
        val familleRepo = FakeFamilleRepo {
            Result.success(
                Famille(
                    id = "fam-suspended",
                    nom = "Traoré",
                    prenom = "Amina",
                    email = "amina@example.com",
                    statut = StatutFamille.SUSPENDU
                )
            )
        }
        val vm = SessionRestoreViewModel(CreateFamilyProfileUseCase(familleRepo), authRepo)

        val state = vm.verifyFamilyRole()
        assertTrue(state is RoleCheckState.Blocked)
        assertTrue(authRepo.logoutCalled)
    }

    @Test
    fun `FamilySessionOtpViewModel rejects short OTP and validates 6-digit code via repository`() = runTest {
        val session = SessionModel(
            id = "sess-1",
            encadreurId = "enc-1",
            planningId = "plan-1",
            familleId = "fam-1",
            nomEnfant = "Lucas",
            matiere = "Mathématiques",
            dateSession = "2026-12-20",
            heureDebut = "16:00",
            heureFin = "18:00",
            statut = StatutSession.RESUME_SOUMIS
        )
        val repo = FakePlanningSessionRepo(session)
        val vm = FamilySessionOtpViewModel(
            savedStateHandle = SavedStateHandle(mapOf("sessionId" to "sess-1")),
            planningSessionRepository = repo
        )
        advanceUntilIdle()

        vm.onOtpChanged("12a34")
        vm.validateOtp()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isValidated)

        vm.onOtpChanged("654321")
        vm.validateOtp()
        advanceUntilIdle()
        assertEquals("654321", repo.lastValidatedCode)
        assertTrue(vm.uiState.value.isValidated)
    }
}
