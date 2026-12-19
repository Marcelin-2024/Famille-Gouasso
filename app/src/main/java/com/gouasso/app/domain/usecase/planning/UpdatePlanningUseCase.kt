package com.gouasso.app.domain.usecase.planning

import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.repository.PlanningRepository
import javax.inject.Inject

class UpdatePlanningUseCase @Inject constructor(
    private val repository: PlanningRepository
) {
    suspend operator fun invoke(
        planningId: String,
        nomEnfant: String,
        matiere: String,
        jourSemaine: Int,
        heureDebut: String,
        heureFin: String,
        lieu: String = "Domicile famille",
        estActif: Boolean = true
    ): Result<Planning> {
        if (planningId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identifiant du créneau invalide."))
        }
        if (nomEnfant.isBlank()) {
            return Result.failure(IllegalArgumentException("Le nom de l'enfant ne peut pas être vide."))
        }
        if (matiere.isBlank()) {
            return Result.failure(IllegalArgumentException("La matière ne peut pas être vide."))
        }
        if (jourSemaine !in 1..7) {
            return Result.failure(IllegalArgumentException("Le jour de la semaine doit être compris entre 1 et 7."))
        }
        if (heureDebut >= heureFin) {
            return Result.failure(IllegalArgumentException("L'heure de début doit être antérieure à l'heure de fin."))
        }
        return repository.updatePlanning(
            planningId = planningId,
            nomEnfant = nomEnfant.trim(),
            matiere = matiere.trim(),
            jourSemaine = jourSemaine,
            heureDebut = heureDebut.trim(),
            heureFin = heureFin.trim(),
            lieu = lieu.trim().ifBlank { "Domicile famille" },
            estActif = estActif
        )
    }
}
