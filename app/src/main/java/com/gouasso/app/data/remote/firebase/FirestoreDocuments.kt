package com.gouasso.app.data.remote.firebase

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.gouasso.app.domain.model.Candidature
import com.gouasso.app.domain.model.CandidatureFamilleItem
import com.gouasso.app.domain.model.DemandeEncadrement
import com.gouasso.app.domain.model.DemandePlanning
import com.gouasso.app.domain.model.Encadreur
import com.gouasso.app.domain.model.Enfant
import com.gouasso.app.domain.model.Famille
import com.gouasso.app.domain.model.MoyenRetrait
import com.gouasso.app.domain.model.Notification
import com.gouasso.app.domain.model.OffreFamille
import com.gouasso.app.domain.model.PaymentConfig
import com.gouasso.app.domain.model.PaymentMode
import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.model.Retrait
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.StatutCandidature
import com.gouasso.app.domain.model.StatutDemande
import com.gouasso.app.domain.model.StatutEncadreur
import com.gouasso.app.domain.model.StatutFamille
import com.gouasso.app.domain.model.StatutOffre
import com.gouasso.app.domain.model.StatutRetrait
import com.gouasso.app.domain.model.StatutSession
import com.gouasso.app.domain.model.StatutTransaction
import com.gouasso.app.domain.model.Tarif
import com.gouasso.app.domain.model.TransactionRevenu
import com.gouasso.app.domain.model.TypeDemandePlanning
import com.gouasso.app.domain.model.TypeNotification
import com.gouasso.app.domain.model.WalletSummary
import java.time.Instant

private val TS_ESTIMATE = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

internal fun DocumentSnapshot.asEncadreur(): Encadreur {
    val rawStatut = getString("statut") ?: StatutEncadreur.ACTIF.name
    val statut = runCatching { StatutEncadreur.fromRemote(rawStatut) }
        .getOrDefault(StatutEncadreur.ACTIF)
    return Encadreur(
        id = id,
        nom = getString("nom").orEmpty(),
        prenom = getString("prenom").orEmpty(),
        email = getString("email").orEmpty(),
        telephone = getString("telephone")?.takeIf { it.isNotBlank() },
        photoUrl = getString("photo_url")?.takeIf { it.isNotBlank() },
        statut = statut,
        matieres = (get("matieres") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
        niveaux = (get("niveaux") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
        bio = getString("bio")?.takeIf { it.isNotBlank() }
    )
}

internal fun DocumentSnapshot.asOffreFamille(): OffreFamille {
    val rawStatut = getString("statut") ?: StatutOffre.DISPONIBLE.name
    val statut = StatutOffre.entries.firstOrNull { it.name.equals(rawStatut, ignoreCase = true) }
        ?: StatutOffre.DISPONIBLE
    val createdTs = get("created_at", TS_ESTIMATE)
    return OffreFamille(
        id = id,
        familleId = getString("famille_id").orEmpty(),
        titre = getString("titre").orEmpty(),
        description = getString("description").orEmpty(),
        besoins = getString("besoins").orEmpty(),
        niveauScolaire = getString("niveau_scolaire").orEmpty(),
        matieres = (get("matieres") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
        localisation = getString("localisation").orEmpty(),
        disponibilitesSouhaitees = getString("disponibles_souhaitees").orEmpty(),
        remunerationProposee = (get("remuneration_proposee") as? Number)?.toDouble(),
        statut = statut,
        dateCreation = FirestoreManager.formatTimestampOrEmpty(createdTs)
    )
}

internal fun DocumentSnapshot.asCandidature(): Candidature {
    val rawStatut = getString("statut") ?: StatutCandidature.EN_ATTENTE.name
    val statut = StatutCandidature.entries.firstOrNull { it.name.equals(rawStatut, ignoreCase = true) }
        ?: StatutCandidature.EN_ATTENTE
    val createdTs = get("created_at", TS_ESTIMATE)
    return Candidature(
        id = id,
        offreId = getString("offre_id").orEmpty(),
        encadreurId = getString("encadreur_id").orEmpty(),
        statut = statut,
        motivation = getString("motivation")?.takeIf { it.isNotBlank() },
        dateCreation = FirestoreManager.formatTimestampOrEmpty(createdTs)
    )
}

internal fun Map<String, Any?>.toCandidature(): Candidature {
    val rawStatut = (this["statut"] as? String) ?: StatutCandidature.EN_ATTENTE.name
    val statut = StatutCandidature.entries.firstOrNull { it.name.equals(rawStatut, ignoreCase = true) }
        ?: StatutCandidature.EN_ATTENTE
    return Candidature(
        id = (this["id"] as? String).orEmpty(),
        offreId = (this["offre_id"] as? String).orEmpty(),
        encadreurId = (this["encadreur_id"] as? String).orEmpty(),
        statut = statut,
        motivation = (this["motivation"] as? String)?.takeIf { it.isNotBlank() },
        dateCreation = FirestoreManager.formatTimestampOrEmpty(this["created_at"])
    )
}

internal fun DocumentSnapshot.asPlanning(): Planning = Planning(
    id = id,
    encadreurId = getString("encadreur_id").orEmpty(),
    candidatureId = getString("candidature_id")?.takeIf { it.isNotBlank() },
    nomEnfant = getString("nom_enfant").orEmpty(),
    matiere = getString("matiere").orEmpty(),
    jourSemaine = (get("jour_semaine") as? Number)?.toInt() ?: 1,
    heureDebut = getString("heure_debut").orEmpty(),
    heureFin = getString("heure_fin").orEmpty(),
    lieu = getString("lieu")?.takeIf { it.isNotBlank() } ?: "Domicile famille",
    estActif = getBoolean("est_actif") ?: true
)

internal fun DocumentSnapshot.asSessionModel(): SessionModel {
    val rawStatut = getString("statut") ?: StatutSession.A_VENIR.name
    val statut = StatutSession.entries.firstOrNull { it.name.equals(rawStatut, ignoreCase = true) }
        ?: StatutSession.A_VENIR
    val startedRaw = get("started_at", TS_ESTIMATE)
    val startedStr = FirestoreManager.formatTimestampOrEmpty(startedRaw).takeIf { it.isNotBlank() }
    val startedEpochMs = when (startedRaw) {
        is Timestamp -> startedRaw.seconds * 1000L + (startedRaw.nanoseconds / 1_000_000L)
        is String -> runCatching { Instant.parse(startedRaw).toEpochMilli() }.getOrNull()
        else -> null
    }
    return SessionModel(
        id = id,
        encadreurId = getString("encadreur_id").orEmpty(),
        planningId = getString("planning_id")?.takeIf { it.isNotBlank() },
        candidatureId = getString("candidature_id")?.takeIf { it.isNotBlank() },
        familleId = getString("famille_id")?.takeIf { it.isNotBlank() },
        nomEnfant = getString("nom_enfant").orEmpty(),
        matiere = getString("matiere").orEmpty(),
        dateSession = getString("date_session").orEmpty(),
        heureDebut = getString("heure_debut").orEmpty(),
        heureFin = getString("heure_fin").orEmpty(),
        statut = statut,
        resume = getString("resume")?.takeIf { it.isNotBlank() },
        notionsTravaillees = getString("notions_travaillees")?.takeIf { it.isNotBlank() },
        observationsPedagogiques = getString("observations_pedagogiques")?.takeIf { it.isNotBlank() },
        dateValidation = FirestoreManager.formatTimestampOrEmpty(get("date_validation", TS_ESTIMATE)).takeIf { it.isNotBlank() },
        lieu = getString("lieu")?.takeIf { it.isNotBlank() } ?: "Domicile famille",
        latitudePrevue = (get("latitude_prevue") as? Number)?.toDouble(),
        longitudePrevue = (get("longitude_prevue") as? Number)?.toDouble(),
        rayonMetres = (get("rayon_metres") as? Number)?.toInt() ?: 200,
        startedAt = startedStr,
        startedAtEpochMs = startedEpochMs,
        endedAt = FirestoreManager.formatTimestampOrEmpty(get("ended_at", TS_ESTIMATE)).takeIf { it.isNotBlank() },
        dureeEffectiveSecondes = (get("duree_effective_secondes") as? Number)?.toInt(),
        deroulementCours = getString("deroulement_cours")?.takeIf { it.isNotBlank() },
        niveauComprehension = getString("niveau_comprehension")?.takeIf { it.isNotBlank() }
    )
}

internal fun Map<String, Any?>.toSessionModel(): SessionModel {
    val rawStatut = (this["statut"] as? String) ?: StatutSession.A_VENIR.name
    val statut = StatutSession.entries.firstOrNull { it.name.equals(rawStatut, ignoreCase = true) }
        ?: StatutSession.A_VENIR
    val startedRaw = this["started_at"]
    val startedStr = FirestoreManager.formatTimestampOrEmpty(startedRaw).takeIf { it.isNotBlank() }
    val startedEpochMs = when (startedRaw) {
        is Timestamp -> startedRaw.seconds * 1000L + (startedRaw.nanoseconds / 1_000_000L)
        is String -> runCatching { Instant.parse(startedRaw).toEpochMilli() }.getOrNull()
        else -> (this["started_at_epoch_ms"] as? Number)?.toLong()
    }
    return SessionModel(
        id = (this["id"] as? String).orEmpty(),
        encadreurId = (this["encadreur_id"] as? String).orEmpty(),
        planningId = (this["planning_id"] as? String)?.takeIf { it.isNotBlank() },
        candidatureId = (this["candidature_id"] as? String)?.takeIf { it.isNotBlank() },
        familleId = (this["famille_id"] as? String)?.takeIf { it.isNotBlank() },
        nomEnfant = (this["nom_enfant"] as? String).orEmpty(),
        matiere = (this["matiere"] as? String).orEmpty(),
        dateSession = (this["date_session"] as? String).orEmpty(),
        heureDebut = (this["heure_debut"] as? String).orEmpty(),
        heureFin = (this["heure_fin"] as? String).orEmpty(),
        statut = statut,
        resume = (this["resume"] as? String)?.takeIf { it.isNotBlank() },
        notionsTravaillees = (this["notions_travaillees"] as? String)?.takeIf { it.isNotBlank() },
        observationsPedagogiques = (this["observations_pedagogiques"] as? String)?.takeIf { it.isNotBlank() },
        dateValidation = FirestoreManager.formatTimestampOrEmpty(this["date_validation"]).takeIf { it.isNotBlank() },
        lieu = (this["lieu"] as? String)?.takeIf { it.isNotBlank() } ?: "Domicile famille",
        latitudePrevue = (this["latitude_prevue"] as? Number)?.toDouble(),
        longitudePrevue = (this["longitude_prevue"] as? Number)?.toDouble(),
        rayonMetres = (this["rayon_metres"] as? Number)?.toInt() ?: 200,
        startedAt = startedStr,
        startedAtEpochMs = startedEpochMs,
        endedAt = FirestoreManager.formatTimestampOrEmpty(this["ended_at"]).takeIf { it.isNotBlank() },
        dureeEffectiveSecondes = (this["duree_effective_secondes"] as? Number)?.toInt(),
        deroulementCours = (this["deroulement_cours"] as? String)?.takeIf { it.isNotBlank() },
        niveauComprehension = (this["niveau_comprehension"] as? String)?.takeIf { it.isNotBlank() }
    )
}

internal fun DocumentSnapshot.asNotification(): Notification {
    val rawType = getString("type") ?: TypeNotification.INFO.name
    val type = TypeNotification.entries.firstOrNull { it.name.equals(rawType, ignoreCase = true) }
        ?: TypeNotification.INFO
    return Notification(
        id = id,
        encadreurId = getString("encadreur_id").orEmpty(),
        titre = getString("titre").orEmpty(),
        message = getString("message").orEmpty(),
        type = type,
        estLue = getBoolean("est_lue") ?: false,
        dateCreation = FirestoreManager.formatTimestampOrEmpty(get("created_at", TS_ESTIMATE)),
        familleId = getString("famille_id").orEmpty()
    )
}

internal fun DocumentSnapshot.asFamille(): Famille = Famille(
    id = id,
    nom = getString("nom").orEmpty(),
    prenom = getString("prenom").orEmpty(),
    email = getString("email").orEmpty(),
    telephone = getString("telephone")?.takeIf { it.isNotBlank() },
    localisation = getString("localisation")?.takeIf { it.isNotBlank() },
    adresse = getString("adresse")?.takeIf { it.isNotBlank() },
    photoUrl = getString("photo_url")?.takeIf { it.isNotBlank() },
    infosComplementaires = getString("infos_complementaires")?.takeIf { it.isNotBlank() },
    notifEnabled = getBoolean("notif_enabled") ?: true,
    role = getString("role")?.takeIf { it.isNotBlank() } ?: Famille.ROLE_FAMILLE,
    statut = StatutFamille.fromRemote(getString("statut"))
)

internal fun DocumentSnapshot.asEnfant(): Enfant = Enfant(
    id = id,
    familleId = getString("famille_id").orEmpty(),
    nom = getString("nom").orEmpty(),
    prenom = getString("prenom").orEmpty(),
    classe = getString("classe").orEmpty(),
    etablissement = getString("etablissement")?.takeIf { it.isNotBlank() },
    matieres = (get("matieres") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
    besoins = getString("besoins")?.takeIf { it.isNotBlank() },
    photoUrl = getString("photo_url")?.takeIf { it.isNotBlank() },
    estActif = getBoolean("est_actif") ?: true,
    createdAt = FirestoreManager.formatTimestampOrEmpty(get("created_at", TS_ESTIMATE))
)

internal fun DocumentSnapshot.asDemandeEncadrement(): DemandeEncadrement = DemandeEncadrement(
    id = id,
    familleId = getString("famille_id").orEmpty(),
    encadreurId = getString("encadreur_id").orEmpty(),
    enfantId = getString("enfant_id").orEmpty(),
    nomEnfant = getString("nom_enfant").orEmpty(),
    encadreurNom = getString("encadreur_nom").orEmpty(),
    matiere = getString("matiere").orEmpty(),
    niveauScolaire = getString("niveau_scolaire").orEmpty(),
    besoins = getString("besoins").orEmpty(),
    frequence = getString("frequence").orEmpty(),
    disponibilites = getString("disponibilites").orEmpty(),
    localisation = getString("localisation").orEmpty(),
    infosComplementaires = getString("infos_complementaires")?.takeIf { it.isNotBlank() },
    statut = StatutDemande.fromRemote(getString("statut")),
    dateCreation = FirestoreManager.formatTimestampOrEmpty(get("created_at", TS_ESTIMATE))
)

internal fun DocumentSnapshot.asDemandePlanning(): DemandePlanning = DemandePlanning(
    id = id,
    familleId = getString("famille_id").orEmpty(),
    encadreurId = getString("encadreur_id").orEmpty(),
    planningId = getString("planning_id")?.takeIf { it.isNotBlank() },
    enfantId = getString("enfant_id")?.takeIf { it.isNotBlank() },
    nomEnfant = getString("nom_enfant").orEmpty(),
    matiere = getString("matiere").orEmpty(),
    type = TypeDemandePlanning.fromRemote(getString("type")),
    jourSemaine = (get("jour_semaine") as? Number)?.toInt() ?: 1,
    heureDebut = getString("heure_debut").orEmpty(),
    heureFin = getString("heure_fin").orEmpty(),
    lieu = getString("lieu").orEmpty(),
    motif = getString("motif")?.takeIf { it.isNotBlank() },
    statut = StatutDemande.fromRemote(getString("statut")),
    dateCreation = FirestoreManager.formatTimestampOrEmpty(get("created_at", TS_ESTIMATE))
)

internal fun Map<String, Any?>.toCandidatureFamilleItem(): CandidatureFamilleItem {
    val rawStatut = (this["statut"] as? String) ?: StatutCandidature.EN_ATTENTE.name
    val statut = StatutCandidature.entries.firstOrNull { it.name.equals(rawStatut, ignoreCase = true) }
        ?: StatutCandidature.EN_ATTENTE
    return CandidatureFamilleItem(
        id = (this["id"] as? String).orEmpty(),
        offreId = (this["offre_id"] as? String).orEmpty(),
        offreTitre = (this["offre_titre"] as? String).orEmpty(),
        encadreurId = (this["encadreur_id"] as? String).orEmpty(),
        statut = statut,
        motivation = (this["motivation"] as? String)?.takeIf { it.isNotBlank() },
        dateCreation = FirestoreManager.formatTimestampOrEmpty(this["created_at"]),
        encadreurNom = (this["encadreur_nom"] as? String).orEmpty(),
        encadreurPrenom = (this["encadreur_prenom"] as? String).orEmpty(),
        encadreurMatieres = (this["encadreur_matieres"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
        encadreurNiveaux = (this["encadreur_niveaux"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
        encadreurBio = (this["encadreur_bio"] as? String)?.takeIf { it.isNotBlank() },
        encadreurStatut = (this["encadreur_statut"] as? String)?.takeIf { it.isNotBlank() },
        encadreurTelephone = (this["encadreur_telephone"] as? String)?.takeIf { it.isNotBlank() }
    )
}

internal fun DocumentSnapshot.asTarif(): Tarif = Tarif(
    id = id,
    encadreurId = getString("encadreur_id").orEmpty(),
    matiere = getString("matiere").orEmpty(),
    niveauScolaire = getString("niveau_scolaire").orEmpty(),
    montantHoraire = (get("montant_horaire") as? Number)?.toDouble() ?: 0.0,
    devise = getString("devise") ?: PaymentConfig.CURRENCY,
    description = getString("description")?.takeIf { it.isNotBlank() },
    estActif = getBoolean("est_actif") ?: true
)

internal fun DocumentSnapshot.asTransactionRevenu(): TransactionRevenu {
    val rawStatut = getString("statut") ?: StatutTransaction.EN_ATTENTE.name
    val statut = StatutTransaction.entries.firstOrNull { it.name.equals(rawStatut, ignoreCase = true) }
        ?: StatutTransaction.EN_ATTENTE
    return TransactionRevenu(
        id = id,
        encadreurId = getString("encadreur_id").orEmpty(),
        sessionId = getString("session_id")?.takeIf { it.isNotBlank() },
        libelle = getString("libelle").orEmpty(),
        montant = (get("montant") as? Number)?.toDouble() ?: 0.0,
        devise = getString("devise") ?: PaymentConfig.CURRENCY,
        statut = statut,
        methodePaiement = getString("methode_paiement") ?: "Mobile Money",
        reference = getString("reference")?.takeIf { it.isNotBlank() },
        dateTransaction = FirestoreManager.formatTimestampOrEmpty(get("date_transaction", TS_ESTIMATE))
    )
}

internal fun DocumentSnapshot.asRetrait(): Retrait {
    val rawMode = getString("mode_paiement") ?: PaymentMode.SIMULATION.name
    val estSim = getBoolean("est_simulation") ?: true
    val mode = if (rawMode.equals("PRODUCTION", ignoreCase = true) && !estSim) {
        PaymentMode.PRODUCTION
    } else {
        PaymentMode.SIMULATION
    }
    return Retrait(
        id = id,
        encadreurId = getString("encadreur_id").orEmpty(),
        idempotencyKey = getString("idempotency_key").orEmpty(),
        reference = getString("reference").orEmpty(),
        providerReference = getString("provider_reference")?.takeIf { it.isNotBlank() },
        montantDemande = (get("montant_demande") as? Number)?.toDouble() ?: 0.0,
        frais = (get("frais") as? Number)?.toDouble() ?: 0.0,
        montantNet = (get("montant_net") as? Number)?.toDouble() ?: 0.0,
        devise = getString("devise") ?: PaymentConfig.CURRENCY,
        moyenRetrait = MoyenRetrait.fromCode(getString("moyen_retrait")),
        coordonneesDestinataire = getString("coordonnees_destinataire").orEmpty(),
        statut = StatutRetrait.fromName(getString("statut")),
        modePaiement = mode,
        estSimulation = estSim,
        motifEchec = getString("motif_echec")?.takeIf { it.isNotBlank() },
        createdAt = FirestoreManager.formatTimestampOrEmpty(get("created_at", TS_ESTIMATE)),
        updatedAt = FirestoreManager.formatTimestampOrEmpty(get("updated_at", TS_ESTIMATE)),
        processedAt = FirestoreManager.formatTimestampOrEmpty(get("processed_at", TS_ESTIMATE)).takeIf { it.isNotBlank() }
    )
}

internal fun Map<String, Any?>.toRetrait(): Retrait {
    val rawMode = (this["mode_paiement"] as? String) ?: PaymentMode.SIMULATION.name
    val estSim = (this["est_simulation"] as? Boolean) ?: true
    val mode = if (rawMode.equals("PRODUCTION", ignoreCase = true) && !estSim) {
        PaymentMode.PRODUCTION
    } else {
        PaymentMode.SIMULATION
    }
    return Retrait(
        id = (this["id"] as? String).orEmpty(),
        encadreurId = (this["encadreur_id"] as? String).orEmpty(),
        idempotencyKey = (this["idempotency_key"] as? String).orEmpty(),
        reference = (this["reference"] as? String).orEmpty(),
        providerReference = (this["provider_reference"] as? String)?.takeIf { it.isNotBlank() },
        montantDemande = (this["montant_demande"] as? Number)?.toDouble() ?: 0.0,
        frais = (this["frais"] as? Number)?.toDouble() ?: 0.0,
        montantNet = (this["montant_net"] as? Number)?.toDouble() ?: 0.0,
        devise = (this["devise"] as? String) ?: PaymentConfig.CURRENCY,
        moyenRetrait = MoyenRetrait.fromCode(this["moyen_retrait"] as? String),
        coordonneesDestinataire = (this["coordonnees_destinataire"] as? String).orEmpty(),
        statut = StatutRetrait.fromName(this["statut"] as? String),
        modePaiement = mode,
        estSimulation = estSim,
        motifEchec = (this["motif_echec"] as? String)?.takeIf { it.isNotBlank() },
        createdAt = FirestoreManager.formatTimestampOrEmpty(this["created_at"]),
        updatedAt = FirestoreManager.formatTimestampOrEmpty(this["updated_at"]),
        processedAt = FirestoreManager.formatTimestampOrEmpty(this["processed_at"]).takeIf { it.isNotBlank() }
    )
}

internal fun Map<String, Any?>.toWalletSummary(): WalletSummary = WalletSummary(
    totalGagne = (this["total_gagne"] as? Number)?.toDouble() ?: 0.0,
    soldeDisponible = (this["solde_disponible"] as? Number)?.toDouble() ?: 0.0,
    revenusEnAttente = (this["revenus_en_attente"] as? Number)?.toDouble() ?: 0.0,
    montantReserveRetraits = (this["montant_reserve_retraits"] as? Number)?.toDouble() ?: 0.0,
    montantEnAttente = (this["montant_en_attente"] as? Number)?.toDouble() ?: 0.0,
    totalRetire = (this["total_retire"] as? Number)?.toDouble() ?: 0.0,
    devise = (this["devise"] as? String) ?: PaymentConfig.CURRENCY
)
