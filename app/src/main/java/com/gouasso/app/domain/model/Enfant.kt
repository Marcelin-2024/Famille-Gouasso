package com.gouasso.app.domain.model

data class Enfant(
    val id: String,
    val familleId: String,
    val nom: String,
    val prenom: String,
    val classe: String,
    val etablissement: String? = null,
    val matieres: List<String> = emptyList(),
    val besoins: String? = null,
    val photoUrl: String? = null,
    val estActif: Boolean = true,
    val createdAt: String = ""
) {
    val nomComplet: String
        get() = "$prenom $nom".trim()

    val initiales: String
        get() {
            val p = prenom.trim().firstOrNull()?.uppercaseChar()
            val n = nom.trim().firstOrNull()?.uppercaseChar()
            return buildString {
                if (p != null) append(p)
                if (n != null) append(n)
            }.ifBlank { "E" }
        }
}
