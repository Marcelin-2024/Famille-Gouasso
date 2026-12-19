import { FieldValue, Timestamp } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import {
  cleanOptionalString,
  cleanString,
  COLLECTIONS,
  db,
  isActiveEncadreur,
  requireAuthUid,
  serializeDocData,
} from "./config";

function haversineDistanceMeters(
  lat1: number,
  lon1: number,
  lat2: number,
  lon2: number
): number {
  const r = 6371000.0;
  const toRad = (deg: number) => (deg * Math.PI) / 180.0;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2.0) * Math.sin(dLat / 2.0) +
    Math.cos(toRad(lat1)) *
      Math.cos(toRad(lat2)) *
      Math.sin(dLon / 2.0) *
      Math.sin(dLon / 2.0);
  const c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
  return r * c;
}

function todayIsoDate(): string {
  return new Date().toISOString().slice(0, 10);
}

export const createSessionFromPlanning = onCall(async (request) => {
  const uid = requireAuthUid(request);
  if (!(await isActiveEncadreur(uid))) {
    throw new HttpsError(
      "permission-denied",
      "Votre compte encadreur doit être actif pour préparer une séance."
    );
  }

  const data = (request.data as Record<string, unknown> | undefined) ?? {};
  const planningId = cleanString(data.planning_id);
  const targetDate = cleanOptionalString(data.date_session) ?? todayIsoDate();

  if (!planningId) {
    throw new HttpsError("invalid-argument", "Identifiant de planning requis.");
  }

  const planningSnap = await db.collection(COLLECTIONS.PLANNINGS).doc(planningId).get();
  if (!planningSnap.exists || planningSnap.get("encadreur_id") !== uid) {
    throw new HttpsError("not-found", "Créneau de planning introuvable ou non autorisé.");
  }

  const planning = planningSnap.data()!;
  if (planning.est_actif === false) {
    throw new HttpsError("failed-precondition", "Ce créneau de planning est actuellement en pause.");
  }

  const candidatureId = cleanOptionalString(planning.candidature_id);
  let familleId: string | null = cleanOptionalString(planning.famille_id);

  if (candidatureId) {
    const candSnap = await db.collection(COLLECTIONS.CANDIDATURES).doc(candidatureId).get();
    if (!candSnap.exists || candSnap.get("statut") !== "ACCEPTEE") {
      throw new HttpsError(
        "failed-precondition",
        "La candidature liée à ce planning n'est pas acceptée."
      );
    }
    if (!familleId) {
      familleId = cleanOptionalString(candSnap.get("famille_id"));
      if (!familleId && candSnap.get("offre_id")) {
        const offreSnap = await db
          .collection(COLLECTIONS.OFFRES)
          .doc(cleanString(candSnap.get("offre_id")))
          .get();
        familleId = cleanOptionalString(offreSnap.get("famille_id"));
      }
    }
  }

  if (!familleId) {
    throw new HttpsError(
      "failed-precondition",
      "Impossible d'associer la famille propriétaire à cette séance."
    );
  }

  const existingSnap = await db
    .collection(COLLECTIONS.SESSIONS)
    .where("encadreur_id", "==", uid)
    .where("planning_id", "==", planningId)
    .where("date_session", "==", targetDate)
    .get();

  const reusable = existingSnap.docs
    .filter((d) => ["A_VENIR", "EN_COURS", "RESUME_SOUMIS"].includes(String(d.get("statut"))))
    .sort((a, b) => {
      const tA = (a.get("created_at") as Timestamp | undefined)?.toMillis() ?? 0;
      const tB = (b.get("created_at") as Timestamp | undefined)?.toMillis() ?? 0;
      return tB - tA;
    })[0];

  if (reusable) {
    return serializeDocData(reusable.id, reusable.data());
  }

  const sessionRef = db.collection(COLLECTIONS.SESSIONS).doc();
  const now = FieldValue.serverTimestamp();
  const payload = {
    encadreur_id: uid,
    planning_id: planningId,
    candidature_id: candidatureId,
    famille_id: familleId,
    nom_enfant: cleanString(planning.nom_enfant),
    matiere: cleanString(planning.matiere),
    date_session: targetDate,
    heure_debut: cleanString(planning.heure_debut),
    heure_fin: cleanString(planning.heure_fin),
    statut: "A_VENIR",
    lieu: cleanOptionalString(planning.lieu) ?? "Domicile famille",
    latitude_prevue: typeof planning.latitude === "number" ? planning.latitude : null,
    longitude_prevue: typeof planning.longitude === "number" ? planning.longitude : null,
    rayon_metres: 200,
    created_at: now,
    updated_at: now,
  };

  await sessionRef.set(payload);
  const created = await sessionRef.get();
  return serializeDocData(sessionRef.id, created.data());
});

export const startSessionWithGps = onCall(async (request) => {
  const uid = requireAuthUid(request);
  if (!(await isActiveEncadreur(uid))) {
    throw new HttpsError(
      "permission-denied",
      "Votre compte encadreur doit être actif pour démarrer une séance."
    );
  }

  const data = (request.data as Record<string, unknown> | undefined) ?? {};
  const sessionId = cleanString(data.session_id);
  const latitude = typeof data.latitude === "number" ? data.latitude : NaN;
  const longitude = typeof data.longitude === "number" ? data.longitude : NaN;
  const accuracy = typeof data.accuracy === "number" ? data.accuracy : NaN;

  if (!sessionId) {
    throw new HttpsError("invalid-argument", "Identifiant de séance requis.");
  }
  if (
    Number.isNaN(latitude) ||
    Number.isNaN(longitude) ||
    latitude < -90 ||
    latitude > 90 ||
    longitude < -180 ||
    longitude > 180
  ) {
    throw new HttpsError("invalid-argument", "Coordonnées GPS invalides ou indisponibles.");
  }
  if (Number.isNaN(accuracy) || accuracy <= 0 || accuracy > 150) {
    throw new HttpsError(
      "failed-precondition",
      `Précision GPS insuffisante (${Number.isNaN(accuracy) ? 0 : Math.round(accuracy)} m). Rapprochez-vous d'une fenêtre et réessayez.`
    );
  }

  const sessionRef = db.collection(COLLECTIONS.SESSIONS).doc(sessionId);

  await db.runTransaction(async (tx) => {
    const activeQuery = db
      .collection(COLLECTIONS.SESSIONS)
      .where("encadreur_id", "==", uid)
      .where("statut", "==", "EN_COURS");
    const [sessionSnap, activeSnap] = await Promise.all([
      tx.get(sessionRef),
      tx.get(activeQuery),
    ]);

    if (!sessionSnap.exists || sessionSnap.get("encadreur_id") !== uid) {
      throw new HttpsError("not-found", "Séance introuvable ou accès non autorisé.");
    }

    const session = sessionSnap.data()!;
    if (session.statut === "EN_COURS") {
      throw new HttpsError("failed-precondition", "Cette séance est déjà démarrée.");
    }
    if (session.statut !== "A_VENIR") {
      throw new HttpsError(
        "failed-precondition",
        `Cette séance ne peut pas être démarrée (statut actuel : ${session.statut}).`
      );
    }

    const otherActive = activeSnap.docs.some((d) => d.id !== sessionId);
    if (otherActive) {
      throw new HttpsError(
        "failed-precondition",
        "Une autre séance est déjà en cours. Veuillez la clôturer avant d'en démarrer une nouvelle."
      );
    }

    const latPrevue = typeof session.latitude_prevue === "number" ? session.latitude_prevue : null;
    const lonPrevue = typeof session.longitude_prevue === "number" ? session.longitude_prevue : null;
    const rayonMetres = typeof session.rayon_metres === "number" ? session.rayon_metres : 200;

    if (latPrevue !== null && lonPrevue !== null) {
      const distance = haversineDistanceMeters(latitude, longitude, latPrevue, lonPrevue);
      if (distance > rayonMetres) {
        throw new HttpsError(
          "failed-precondition",
          `Vous êtes trop éloigné du lieu du cours (${Math.round(distance)} m > ${rayonMetres} m autorisés).`
        );
      }
    }

    const now = FieldValue.serverTimestamp();
    tx.update(sessionRef, {
      statut: "EN_COURS",
      started_at: now,
      start_latitude: latitude,
      start_longitude: longitude,
      start_accuracy_metres: accuracy,
      updated_at: now,
    });
  });

  const refreshed = await sessionRef.get();
  return serializeDocData(sessionId, refreshed.data());
});

export const endSession = onCall(async (request) => {
  const uid = requireAuthUid(request);
  if (!(await isActiveEncadreur(uid))) {
    throw new HttpsError(
      "permission-denied",
      "Action non autorisée : votre compte encadreur n'est pas actif."
    );
  }

  const sessionId = cleanString((request.data as Record<string, unknown> | undefined)?.session_id);
  if (!sessionId) {
    throw new HttpsError("invalid-argument", "Identifiant de séance requis.");
  }

  const sessionRef = db.collection(COLLECTIONS.SESSIONS).doc(sessionId);

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(sessionRef);
    if (!snap.exists || snap.get("encadreur_id") !== uid) {
      throw new HttpsError("not-found", "Séance introuvable ou accès non autorisé.");
    }
    if (snap.get("statut") !== "EN_COURS") {
      throw new HttpsError("failed-precondition", "Seule une séance en cours peut être clôturée.");
    }

    const nowMs = Date.now();
    const startedTs = snap.get("started_at") as Timestamp | undefined;
    const startedMs = startedTs ? startedTs.toMillis() : nowMs;
    const durationSec = Math.max(0, Math.floor((nowMs - startedMs) / 1000));

    tx.update(sessionRef, {
      ended_at: Timestamp.fromMillis(nowMs),
      duree_effective_secondes: durationSec,
      updated_at: FieldValue.serverTimestamp(),
    });
  });

  const refreshed = await sessionRef.get();
  return serializeDocData(sessionId, refreshed.data());
});

export const submitSessionBilan = onCall(async (request) => {
  const uid = requireAuthUid(request);
  if (!(await isActiveEncadreur(uid))) {
    throw new HttpsError(
      "permission-denied",
      "Action non autorisée : votre compte encadreur n'est pas actif."
    );
  }

  const data = (request.data as Record<string, unknown> | undefined) ?? {};
  const sessionId = cleanString(data.session_id);
  const deroulement = cleanString(data.deroulement);
  const contenuAborde = cleanString(data.contenu_aborde);
  const niveauComprehension = cleanString(data.niveau_comprehension);
  const observations = cleanOptionalString(data.observations);

  if (!sessionId) {
    throw new HttpsError("invalid-argument", "Identifiant de séance requis.");
  }
  if (!contenuAborde) {
    throw new HttpsError(
      "invalid-argument",
      "Le contenu abordé pendant la séance est obligatoire."
    );
  }

  const sessionRef = db.collection(COLLECTIONS.SESSIONS).doc(sessionId);

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(sessionRef);
    if (!snap.exists || snap.get("encadreur_id") !== uid) {
      throw new HttpsError("not-found", "Séance introuvable ou accès non autorisé.");
    }

    const currentStatut = snap.get("statut");
    if (currentStatut === "VALIDEE") {
      throw new HttpsError("failed-precondition", "Cette séance a déjà été validée par la famille.");
    }
    if (currentStatut !== "EN_COURS" && currentStatut !== "RESUME_SOUMIS") {
      throw new HttpsError(
        "failed-precondition",
        `Transition invalide pour le bilan (statut actuel : ${currentStatut}).`
      );
    }

    const nowMs = Date.now();
    const existingEnded = snap.get("ended_at") as Timestamp | undefined;
    const existingDuration = snap.get("duree_effective_secondes");
    const startedTs = snap.get("started_at") as Timestamp | undefined;
    const startedMs = startedTs ? startedTs.toMillis() : nowMs;
    const computedDuration = Math.max(0, Math.floor((nowMs - startedMs) / 1000));

    const finalDeroulement = deroulement || "Oui, normalement";
    const finalNiveau = niveauComprehension || "Bon";
    const resume = `Déroulement : ${finalDeroulement} | Contenu : ${contenuAborde} | Compréhension : ${finalNiveau}`;

    tx.update(sessionRef, {
      statut: "RESUME_SOUMIS",
      ended_at: existingEnded ?? Timestamp.fromMillis(nowMs),
      duree_effective_secondes:
        typeof existingDuration === "number" ? existingDuration : computedDuration,
      deroulement_cours: finalDeroulement,
      notions_travaillees: contenuAborde,
      niveau_comprehension: finalNiveau,
      observations_pedagogiques: observations,
      resume,
      updated_at: FieldValue.serverTimestamp(),
    });

    const famId = cleanOptionalString(snap.get("famille_id"));
    if (famId) {
      const notifRef = db.collection(COLLECTIONS.NOTIFICATIONS).doc();
      tx.set(notifRef, {
        famille_id: famId,
        encadreur_id: uid,
        titre: "Nouveau compte rendu à valider",
        message: `Le bilan de la séance de ${cleanString(snap.get("matiere"))} pour ${cleanString(snap.get("nom_enfant"))} est prêt. Validez la séance avec votre code OTP.`,
        type: "SESSION",
        est_lue: false,
        created_at: FieldValue.serverTimestamp(),
      });
    }
  });

  const refreshed = await sessionRef.get();
  return serializeDocData(sessionId, refreshed.data());
});
