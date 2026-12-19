package com.gouasso.app.domain.model

enum class TypeNotification {
    INFO, OFFRE, SESSION, PLANNING, SYSTEME
}

data class Notification(
    val id: String,
    val encadreurId: String = "",
    val titre: String,
    val message: String,
    val type: TypeNotification,
    val estLue: Boolean,
    val dateCreation: String,
    val familleId: String = ""
)
