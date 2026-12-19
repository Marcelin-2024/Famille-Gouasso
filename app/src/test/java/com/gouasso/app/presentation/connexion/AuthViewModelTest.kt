package com.gouasso.app.presentation.connexion

import com.gouasso.app.domain.model.AuthResult
import com.gouasso.app.domain.model.ErrorMapper
import com.gouasso.app.domain.repository.AuthRepository
import com.gouasso.app.domain.repository.OnboardingProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val fakeAuthRepository = object : AuthRepository {
        var shouldSucceed = true
        var errorMessage = "Erreur d'authentification Google."
        var lastOnboarding: OnboardingProfile? = null
        val authFlow = MutableStateFlow(false)

        override val currentUserId: String?
            get() = if (authFlow.value) "user-id-123" else null

        override val isAuthenticatedFlow: Flow<Boolean> = authFlow
        override val isOnboardingWriteInProgress = MutableStateFlow(false)
        override val pendingOnboardingProfile = MutableStateFlow<OnboardingProfile?>(null)

        override suspend fun signInWithGoogleIdToken(
            idToken: String,
            onboarding: OnboardingProfile?
        ): AuthResult<String> {
            lastOnboarding = onboarding
            return if (shouldSucceed) {
                authFlow.value = true
                AuthResult.Success("user-id-123")
            } else {
                AuthResult.Error(errorMessage)
            }
        }

        override fun clearPendingOnboarding() {
            pendingOnboardingProfile.value = null
        }

        override suspend fun logout() {
            authFlow.value = false
        }
    }

    private lateinit var viewModel: AuthViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = AuthViewModel(fakeAuthRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `google sign-in success updates state and triggers callback`() = runTest {
        fakeAuthRepository.shouldSucceed = true

        var successCalled = false
        viewModel.signInWithGoogleToken("fake-google-id-token") { successCalled = true }
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(successCalled)
        assertTrue(viewModel.uiState.value.isSuccess)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(fakeAuthRepository.lastOnboarding)
    }

    @Test
    fun `google sign-in failure sets error message`() = runTest {
        fakeAuthRepository.shouldSucceed = false
        fakeAuthRepository.errorMessage = "Impossible de finaliser la connexion Google."

        var successCalled = false
        viewModel.signInWithGoogleToken("fake-google-id-token") { successCalled = true }
        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(successCalled)
        assertFalse(viewModel.uiState.value.isSuccess)
        assertEquals("Impossible de finaliser la connexion Google.", viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `validateStep1 requires nom and prenom`() {
        var validCalled = false
        viewModel.validateStep1 { validCalled = true }
        assertFalse(validCalled)
        assertNotNull(viewModel.uiState.value.errorMessage)

        viewModel.onNomChanged("Kouassi")
        viewModel.onPrenomChanged("Jean")
        viewModel.validateStep1 { validCalled = true }
        assertTrue(validCalled)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `completeRegistrationWithGoogleToken sends onboarding profile`() = runTest {
        fakeAuthRepository.shouldSucceed = true
        viewModel.onNomChanged("Kouassi")
        viewModel.onPrenomChanged("Jean")
        viewModel.onTelephoneChanged("+2250701020304")
        viewModel.toggleMatiere("Mathématiques")
        viewModel.toggleNiveau("3ème")
        viewModel.onBioChanged("Enseignant certifié")

        var successCalled = false
        viewModel.completeRegistrationWithGoogleToken("google-id-token") { successCalled = true }
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(successCalled)
        assertEquals("Kouassi", fakeAuthRepository.lastOnboarding?.nom)
        assertEquals("Jean", fakeAuthRepository.lastOnboarding?.prenom)
        assertEquals(listOf("Mathématiques"), fakeAuthRepository.lastOnboarding?.matieres)
        assertEquals(listOf("3ème"), fakeAuthRepository.lastOnboarding?.niveaux)
    }

    @Test
    fun `logout resets state`() = runTest {
        fakeAuthRepository.authFlow.value = true
        viewModel.onNomChanged("Test")
        var completed = false

        viewModel.logout { completed = true }
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(completed)
        assertFalse(fakeAuthRepository.authFlow.value)
        assertEquals("", viewModel.uiState.value.nom)
    }

    @Test
    fun `ErrorMapper preserves Firebase business errors and maps duplicates`() {
        val otpErr = ErrorMapper.map(IllegalStateException("Aucun code OTP généré pour cette session."))
        assertEquals("Aucun code OTP généré pour cette session.", otpErr.message)

        val dupOffer = IllegalStateException("ALREADY_EXISTS: Vous avez déjà postulé à cette offre.")
        assertTrue(ErrorMapper.isDuplicateKeyError(dupOffer))
        assertEquals("Vous avez déjà postulé à cette offre.", ErrorMapper.map(dupOffer).message)

        val dupGeneric = IllegalStateException("Document already exists")
        assertTrue(ErrorMapper.isDuplicateKeyError(dupGeneric))
        assertEquals("Cet enregistrement existe déjà.", ErrorMapper.map(dupGeneric).message)

        val netErr = ErrorMapper.map(java.net.UnknownHostException("Unable to resolve host"))
        assertEquals("Connexion réseau impossible", netErr.title)
    }
}
