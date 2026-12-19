import { FieldValue } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import {
  cleanOptionalString,
  cleanString,
  COLLECTIONS,
  db,
  isActiveFamille,
  requireAuthUid,
  serializeDocData,
  toIsoOrNull,
} from "./config";

export const getFamilyOfferCandidatures = onCall(async (request) => {
  const uid = requireAuthUid(request);
  const rawOffreId = cleanOptionalString((request.data as Record<string, unknown> | undefined)?.offre_id);

  let offersQuery = db
    .collection(COLLECTIONS.OFFRES)
    .where("famille_id", "==", uid) as FirebaseFirestore.Query;
  const offersSnap = await offersQuery.get();
  if (offersSnap.empty) {
    return [];
  }

  const offersById = new Map<string, FirebaseFirestore.DocumentData>();
  for (const doc of offersSnap.docs) {
    if (!rawOffreId || doc.id === rawOffreId) {
      offersById.set(doc.id, doc.data());
    }
  }
  if (offersById.size === 0) {
    return [];
  }

  let candQuery = db
    .collection(COLLECTIONS.CANDIDATURES)
    .where("famille_id", "==", uid) as FirebaseFirestore.Query;
  if (rawOffreId) {
    candQuery = candQuery.where("offre_id", "==", rawOffreId);
  }
  const candSnap = await candQuery.get();
  if (candSnap.empty) {
    return [];
  }

  const encIds = Array.from(
    new Set(candSnap.docs.map((d) => String(d.get("encadreur_id") ?? "")).filter(Boolean))
  );
  const encMap = new Map<string, FirebaseFirestore.DocumentData>();
  for (let i = 0; i < encIds.length; i += 30) {
    const chunk = encIds.slice(i, i + 30);
    const encDocs = await Promise.all(
      chunk.map((id) => db.collection(COLLECTIONS.ENCADREURS).doc(id).get())
    );
    for (const encDoc of encDocs) {
      if (encDoc.exists && encDoc.data()) {
        encMap.set(encDoc.id, encDoc.data()!);
      }
    }
  }

  const items = candSnap.docs
    .filter((doc) => offersById.has(String(doc.get("offre_id") ?? "")))
    .map((doc) => {
      const c = doc.data();
      const offre = offersById.get(String(c.offre_id ?? ""));
      const enc = encMap.get(String(c.encadreur_id ?? ""));
      const statut = String(c.statut ?? "EN_ATTENTE");
      return {
        id: doc.id,
        offre_id: c.offre_id ?? "",
        offre_titre: offre?.titre ?? "",
        encadreur_id: c.encadreur_id ?? "",
        statut,
        motivation: c.motivation ?? null,
        created_at: toIsoOrNull(c.created_at) ?? "",
        encadreur_nom: enc?.nom ?? "",
        encadreur_prenom: enc?.prenom ?? "",
        encadreur_matieres: Array.isArray(enc?.matieres) ? enc.matieres : [],
        encadreur_niveaux: Array.isArray(enc?.niveaux) ? enc.niveaux : [],
        encadreur_bio: enc?.bio ?? null,
        encadreur_statut: enc?.statut ?? null,
        encadreur_telephone: statut === "ACCEPTEE" ? (enc?.telephone ?? null) : null,
      };
    })
    .sort((a, b) => String(b.created_at).localeCompare(String(a.created_at)));

  return items;
});

export const respondToCandidature = onCall(async (request) => {
  const uid = requireAuthUid(request);
  const data = (request.data as Record<string, unknown> | undefined) ?? {};
  const candidatureId = cleanString(data.candidature_id);
  const decision = cleanString(data.decision).toUpperCase();

  if (!candidatureId) {
    throw new HttpsError("invalid-argument", "Identifiant de candidature requis.");
  }
  if (decision !== "ACCEPTEE" && decision !== "REFUSEE") {
    throw new HttpsError(
      "invalid-argument",
      `Décision invalide : ${decision || "NULL"} (attendu ACCEPTEE ou REFUSEE).`
    );
  }
  if (!(await isActiveFamille(uid))) {
    throw new HttpsError(
      "permission-denied",
      "Votre compte famille est suspendu. Action non autorisée."
    );
  }

  const candRef = db.collection(COLLECTIONS.CANDIDATURES).doc(candidatureId);

  await db.runTransaction(async (tx) => {
    const candSnap = await tx.get(candRef);
    if (!candSnap.exists) {
      throw new HttpsError("not-found", "Candidature introuvable.");
    }

    const cand = candSnap.data()!;
    const offreId = cleanString(cand.offre_id);
    const encadreurId = cleanString(cand.encadreur_id);
    const offreSnap = await tx.get(db.collection(COLLECTIONS.OFFRES).doc(offreId));

    if (!offreSnap.exists || offreSnap.get("famille_id") !== uid) {
      throw new HttpsError(
        "permission-denied",
        "Accès non autorisé : seule la famille propriétaire de l'offre peut traiter cette candidature."
      );
    }

    if (cand.statut !== "EN_ATTENTE") {
      throw new HttpsError(
        "failed-precondition",
        `Cette candidature a déjà été traitée (statut : ${cand.statut}).`
      );
    }

    if (decision === "ACCEPTEE") {
      const encSnap = await tx.get(db.collection(COLLECTIONS.ENCADREURS).doc(encadreurId));
      if (!encSnap.exists || encSnap.get("statut") !== "ACTIF") {
        throw new HttpsError(
          "failed-precondition",
          "Impossible d'accepter : cet encadreur n'est pas actif actuellement."
        );
      }
    }

    const now = FieldValue.serverTimestamp();
    tx.update(candRef, {
      statut: decision,
      updated_at: now,
    });

    const offreTitre = cleanString(offreSnap.get("titre"));
    const notifRef = db.collection(COLLECTIONS.NOTIFICATIONS).doc();
    tx.set(notifRef, {
      encadreur_id: encadreurId,
      titre: decision === "ACCEPTEE" ? "Candidature acceptée" : "Candidature refusée",
      message:
        decision === "ACCEPTEE"
          ? `Votre candidature pour "${offreTitre}" a été acceptée par la famille. Vous pouvez désormais créer un planning.`
          : `Votre candidature pour "${offreTitre}" n'a pas été retenue.`,
      type: "OFFRE",
      est_lue: false,
      created_at: now,
    });
  });

  const refreshed = await candRef.get();
  return serializeDocData(candidatureId, refreshed.data());
});
