package com.gouasso.app.presentation.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.gouasso.app.domain.model.TypeNotification
import com.gouasso.app.presentation.MenueNav.GouassoScaffold
import com.gouasso.app.presentation.MenueNav.rememberGouassoAppState
import com.gouasso.app.presentation.accueil.HomeScreen
import com.gouasso.app.presentation.children.ChildrenScreen
import com.gouasso.app.presentation.components.AppCard
import com.gouasso.app.presentation.components.PrimaryButton
import com.gouasso.app.presentation.connexion.AuthViewModel
import com.gouasso.app.presentation.connexion.LoginScreen
import com.gouasso.app.presentation.demandes.CreateDemandeScreen
import com.gouasso.app.presentation.demandes.CreateOffreScreen
import com.gouasso.app.presentation.demandes.DemandesScreen
import com.gouasso.app.presentation.encadreurs.EncadreurDetailScreen
import com.gouasso.app.presentation.encadreurs.EncadreursScreen
import com.gouasso.app.presentation.inscription.RegisterScreen
import com.gouasso.app.presentation.inscription.RegisterScreenSuivante
import com.gouasso.app.presentation.notification.NotificationScreen
import com.gouasso.app.presentation.planning.FamilyAddPlanningScreen
import com.gouasso.app.presentation.planning.FamilyPlanningScreen
import com.gouasso.app.presentation.profile.FamilyProfileScreen
import com.gouasso.app.presentation.session.FamilySessionDetailsScreen
import com.gouasso.app.presentation.session.FamilySessionOtpScreen
import kotlinx.coroutines.launch

@Composable
fun GouassoNavGraph(
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val currentUserId by authViewModel.currentUserIdFlow.collectAsStateWithLifecycle()

    val uid = currentUserId
    if (uid == null) {
        UnauthenticatedNavGraph(modifier = modifier)
    } else {
        key(uid) {
            AuthenticatedNavGraph(
                uid = uid,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun UnauthenticatedNavGraph(
    modifier: Modifier = Modifier
) {
    val appState = rememberGouassoAppState()
    val snackbarHostState = remember { SnackbarHostState() }

    GouassoScaffold(
        appState = appState,
        snackbarHostState = snackbarHostState,
        modifier = modifier
    ) { innerPadding ->
        NavHost(
            navController = appState.navController,
            startDestination = Screen.Login.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Login.route) {
                LoginScreen(
                    onNavigateToRegister = { appState.navController.navigate(Screen.Register.route) },
                    onLoginSuccess = {
                        // La bascule vers AuthenticatedNavGraph est déclenchée par currentUserIdFlow
                    }
                )
            }

            composable(Screen.Register.route) { backStackEntry ->
                val parentEntry = remember(backStackEntry) {
                    runCatching {
                        appState.navController.getBackStackEntry(Screen.Register.route)
                    }.getOrNull() ?: backStackEntry
                }
                val sharedAuthViewModel: AuthViewModel = hiltViewModel(parentEntry)

                RegisterScreen(
                    viewModel = sharedAuthViewModel,
                    onNavigateBack = { appState.navigateBack() },
                    onNavigateToNextStep = {
                        appState.navController.navigate(Screen.RegisterSuivante.route)
                    }
                )
            }

            composable(Screen.RegisterSuivante.route) { backStackEntry ->
                val parentEntry = remember(backStackEntry) {
                    runCatching {
                        appState.navController.getBackStackEntry(Screen.Register.route)
                    }.getOrNull() ?: backStackEntry
                }
                val sharedAuthViewModel: AuthViewModel = hiltViewModel(parentEntry)

                RegisterScreenSuivante(
                    viewModel = sharedAuthViewModel,
                    onNavigateBack = { appState.navigateBack() },
                    onNavigateToLogin = {
                        appState.navController.popBackStack(Screen.Login.route, inclusive = false)
                    },
                    onRegisterSuccess = {
                        // La bascule vers AuthenticatedNavGraph est déclenchée par currentUserIdFlow
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedNavGraph(
    uid: String,
    modifier: Modifier = Modifier,
    sessionRestoreViewModel: SessionRestoreViewModel = hiltViewModel()
) {
    val appState = rememberGouassoAppState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var roleState by remember(uid) { mutableStateOf<RoleCheckState>(RoleCheckState.Loading) }

    LaunchedEffect(uid) {
        roleState = sessionRestoreViewModel.verifyFamilyRole()
    }

    when (val current = roleState) {
        RoleCheckState.Loading -> {
            Surface(
                modifier = modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Vérification de votre compte Famille...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return
        }

        is RoleCheckState.Blocked -> {
            Surface(
                modifier = modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.widthIn(max = 420.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = "Accès refusé",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Accès réservé à l'Espace Famille",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = current.message,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            PrimaryButton(
                                text = "Retour à la connexion",
                                onClick = {
                                    scope.launch { sessionRestoreViewModel.logout() }
                                },
                                modifier = Modifier.testTag("blocked_role_logout_button")
                            )
                        }
                    }
                }
            }
            return
        }

        RoleCheckState.Allowed -> Unit

        is RoleCheckState.ProfileIncomplete -> {
            FamilyProfileRecoveryScreen(
                state = current,
                onRetry = { updatedProfile ->
                    scope.launch {
                        roleState = RoleCheckState.Loading
                        roleState = sessionRestoreViewModel.retryProfileCreation(updatedProfile)
                    }
                },
                onLogout = {
                    scope.launch { sessionRestoreViewModel.logout() }
                }
            )
            return
        }
    }

    GouassoScaffold(
        appState = appState,
        snackbarHostState = snackbarHostState,
        modifier = modifier
    ) { innerPadding ->
        NavHost(
            navController = appState.navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            // 5 destinations principales Espace Famille
            composable(Screen.Home.route) {
                HomeScreen(
                    onNavigateToEncadreurs = { appState.navigateTo(Screen.Encadreurs.route) },
                    onNavigateToDemandes = { appState.navigateTo(Screen.Demandes.route) },
                    onNavigateToCreateDemande = {
                        appState.navController.navigate(Screen.CreateDemande.createRoute(null))
                    },
                    onNavigateToPlanning = { appState.navigateTo(Screen.Planning.route) },
                    onNavigateToChildren = { appState.navController.navigate(Screen.Children.route) },
                    onNavigateToNotifications = { appState.navController.navigate(Screen.Notifications.route) },
                    onOpenSessionDetails = { sessionId ->
                        appState.navController.navigate(Screen.SessionDetails.createRoute(sessionId))
                    },
                    onOpenSessionOtp = { sessionId ->
                        appState.navController.navigate(Screen.SessionOtp.createRoute(sessionId))
                    }
                )
            }

            composable(Screen.Encadreurs.route) {
                EncadreursScreen(
                    onOpenEncadreurDetail = { encadreurId ->
                        appState.navController.navigate(Screen.EncadreurDetail.createRoute(encadreurId))
                    },
                    onNavigateToNotifications = {
                        appState.navController.navigate(Screen.Notifications.route)
                    }
                )
            }

            composable(Screen.Demandes.route) {
                DemandesScreen(
                    onNavigateToCreateDemande = {
                        appState.navController.navigate(Screen.CreateDemande.createRoute(null))
                    },
                    onNavigateToCreateOffre = {
                        appState.navController.navigate(Screen.CreateOffre.route)
                    },
                    onNavigateToNotifications = {
                        appState.navController.navigate(Screen.Notifications.route)
                    }
                )
            }

            composable(Screen.Planning.route) {
                FamilyPlanningScreen(
                    onNavigateToAddPlanning = { planningId ->
                        appState.navController.navigate(Screen.FamilyAddPlanning.createRoute(planningId))
                    },
                    onNavigateToSessionDetails = { sessionId ->
                        appState.navController.navigate(Screen.SessionDetails.createRoute(sessionId))
                    },
                    onNavigateToSessionOtp = { sessionId ->
                        appState.navController.navigate(Screen.SessionOtp.createRoute(sessionId))
                    },
                    onNavigateToNotifications = {
                        appState.navController.navigate(Screen.Notifications.route)
                    }
                )
            }

            composable(Screen.Profile.route) {
                FamilyProfileScreen(
                    onNavigateToChildren = {
                        appState.navController.navigate(Screen.Children.route)
                    },
                    onNavigateToNotifications = {
                        appState.navController.navigate(Screen.Notifications.route)
                    },
                    onLogout = {
                        // Déconnexion gérée par currentUserIdFlow -> UnauthenticatedNavGraph
                    }
                )
            }

            // Écrans secondaires Famille
            composable(Screen.Notifications.route) {
                NotificationScreen(
                    onNavigateBack = { appState.navigateBack() },
                    onNavigateToTarget = { type ->
                        when (type) {
                            TypeNotification.OFFRE -> appState.navigateTo(Screen.Demandes.route)
                            TypeNotification.PLANNING -> appState.navigateTo(Screen.Planning.route)
                            TypeNotification.SESSION -> appState.navigateTo(Screen.Planning.route)
                            else -> Unit
                        }
                    }
                )
            }

            composable(
                route = Screen.EncadreurDetail.route,
                arguments = listOf(navArgument("encadreurId") { type = NavType.StringType })
            ) { backStackEntry ->
                val encadreurId = backStackEntry.arguments?.getString("encadreurId").orEmpty()
                EncadreurDetailScreen(
                    encadreurId = encadreurId,
                    onNavigateBack = { appState.navigateBack() },
                    onSendDemande = { id ->
                        appState.navController.navigate(Screen.CreateDemande.createRoute(id))
                    }
                )
            }

            composable(
                route = Screen.CreateDemande.route,
                arguments = listOf(
                    navArgument("encadreurId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { backStackEntry ->
                val encadreurId = backStackEntry.arguments?.getString("encadreurId")
                CreateDemandeScreen(
                    preselectedEncadreurId = encadreurId,
                    onNavigateBack = { appState.navigateBack() },
                    onNavigateToChildren = { appState.navController.navigate(Screen.Children.route) },
                    onCreated = { appState.navigateBack() }
                )
            }

            composable(Screen.CreateOffre.route) {
                CreateOffreScreen(
                    onNavigateBack = { appState.navigateBack() },
                    onCreated = { appState.navigateBack() }
                )
            }

            composable(
                route = Screen.FamilyAddPlanning.route,
                arguments = listOf(
                    navArgument("planningId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { backStackEntry ->
                val planningId = backStackEntry.arguments?.getString("planningId")
                FamilyAddPlanningScreen(
                    planningId = planningId,
                    onNavigateBack = { appState.navigateBack() }
                )
            }

            composable(
                route = Screen.SessionDetails.route,
                arguments = listOf(navArgument("sessionId") { type = NavType.StringType })
            ) {
                FamilySessionDetailsScreen(
                    onNavigateBack = { appState.navigateBack() },
                    onNavigateToOtp = { sessionId ->
                        appState.navController.navigate(Screen.SessionOtp.createRoute(sessionId))
                    }
                )
            }

            composable(
                route = Screen.SessionOtp.route,
                arguments = listOf(navArgument("sessionId") { type = NavType.StringType })
            ) {
                FamilySessionOtpScreen(
                    onNavigateBack = { appState.navigateBack() }
                )
            }

            composable(Screen.Children.route) {
                ChildrenScreen(
                    onNavigateBack = { appState.navigateBack() },
                    onOpenSessionDetails = { sessionId ->
                        appState.navController.navigate(Screen.SessionDetails.createRoute(sessionId))
                    }
                )
            }
        }
    }
}
