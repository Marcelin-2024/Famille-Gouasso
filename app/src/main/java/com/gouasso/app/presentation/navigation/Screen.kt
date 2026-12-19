package com.gouasso.app.presentation.navigation

sealed class Screen(val route: String) {
    data object Login : Screen("login")
    data object Register : Screen("register")
    data object RegisterSuivante : Screen("register_suivante")

    // 5 destinations principales (Navigation inférieure Famille)
    data object Home : Screen("home")
    data object Encadreurs : Screen("encadreurs")
    data object Demandes : Screen("demandes")
    data object Planning : Screen("planning")
    data object Profile : Screen("profile")

    // Notifications (icône barre supérieure)
    data object Notifications : Screen("notifications")

    // Écrans secondaires Famille
    data object EncadreurDetail : Screen("encadreur_detail/{encadreurId}") {
        fun createRoute(encadreurId: String) = "encadreur_detail/$encadreurId"
    }

    data object CreateDemande : Screen("create_demande?encadreurId={encadreurId}") {
        fun createRoute(encadreurId: String? = null): String =
            if (!encadreurId.isNullOrBlank()) "create_demande?encadreurId=$encadreurId" else "create_demande"
    }

    data object CreateOffre : Screen("create_offre")

    data object FamilyAddPlanning : Screen("family_add_planning?planningId={planningId}") {
        fun createRoute(planningId: String? = null): String =
            if (!planningId.isNullOrBlank()) "family_add_planning?planningId=$planningId" else "family_add_planning"
    }

    data object SessionDetails : Screen("session_details/{sessionId}") {
        fun createRoute(sessionId: String) = "session_details/$sessionId"
    }

    data object SessionOtp : Screen("session_otp/{sessionId}") {
        fun createRoute(sessionId: String) = "session_otp/$sessionId"
    }

    data object Children : Screen("children")
}
