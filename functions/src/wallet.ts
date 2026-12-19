import { randomBytes } from "crypto";
import { FieldValue, Timestamp } from "firebase-admin/firestore";
import { HttpsError, onCall, onRequest } from "firebase-functions/v2/https";
import {
  cleanOptionalString,
  cleanString,
  COLLECTIONS,
  db,
  requireAuthUid,
  serializeDocData,
} from "./config";

const SUPPORTED_METHODS = new Set(["ORANGE_MONEY", "MTN_MONEY", "MOOV_MONEY", "WAVE"]);
const PENDING_STATUSES = new Set(["CREE", "EN_ATTENTE", "EN_COURS_TRAITEMENT"]);
const TERMINAL_STATUSES = new Set(["REUSSI", "ECHOUE", "ANNULE"]);

interface WalletTotals {
  totalGagne: number;
  revenusEnAttente: number;
  montantReserve: number;
  totalRetire: number;
  soldeDisponible: number;
  montantEnAttente: number;
}

async function computeWalletTotals(
  uid: string,
  tx?: FirebaseFirestore.Transaction
): Promise<WalletTotals> {
  const txQuery = db.collection(COLLECTIONS.TRANSACTIONS).where("encadreur_id", "==", uid);
  const retQuery = db.collection(COLLECTIONS.RETRAITS).where("encadreur_id", "==", uid);

  const [txSnap, retSnap] = tx
    ? await Promise.all([tx.get(txQuery), tx.get(retQuery)])
    : await Promise.all([txQuery.get(), retQuery.get()]);

  let totalGagne = 0;
  let revenusEnAttente = 0;
  for (const doc of txSnap.docs) {
    const montant = Number(doc.get("montant") ?? 0);
    const statut = String(doc.get("statut") ?? "");
    if (statut === "PAYE") totalGagne += montant;
    else if (statut === "EN_ATTENTE") revenusEnAttente += montant;
  }

  let montantReserve = 0;
  let totalRetire = 0;
  for (const doc of retSnap.docs) {
    const montantDemande = Number(doc.get("montant_demande") ?? 0);
    const statut = String(doc.get("statut") ?? "");
    if (PENDING_STATUSES.has(statut)) montantReserve += montantDemande;
    else if (statut === "REUSSI") totalRetire += montantDemande;
  }

  const soldeDisponible = Math.max(0, totalGagne - montantReserve - totalRetire);
  const montantEnAttente = revenusEnAttente + montantReserve;

  return {
    totalGagne,
    revenusEnAttente,
    montantReserve,
    totalRetire,
    soldeDisponible,
    montantEnAttente,
  };
}

function buildReference(isSimulation: boolean): string {
  const datePart = new Date().toISOString().slice(0, 10).replace(/-/g, "");
  const suffix = randomBytes(3).toString("hex").toUpperCase();
  return `${isSimulation ? "SIM-WDR" : "WDR"}-${datePart}-${suffix}`;
}

export const getEncadreurWalletSummary = onCall(async (request) => {
  const uid = requireAuthUid(request);
  const totals = await computeWalletTotals(uid);
  return {
    total_gagne: totals.totalGagne,
    solde_disponible: totals.soldeDisponible,
    revenus_en_attente: totals.revenusEnAttente,
    montant_reserve_retraits: totals.montantReserve,
    montant_en_attente: totals.montantEnAttente,
    total_retire: totals.totalRetire,
    devise: "FCFA",
  };
});

export const requestWithdrawal = onCall(async (request) => {
  const uid = requireAuthUid(request);
  const data = (request.data as Record<string, unknown> | undefined) ?? {};

  const rawMontant = typeof data.montant === "number" ? data.montant : Number(data.montant);
  const moyenRetrait = cleanString(data.moyen_retrait).toUpperCase();
  const coordonnees = cleanString(data.coordonnees);
  const idempotencyKey = cleanString(data.idempotency_key);
  const modePaiement = (cleanOptionalString(data.mode_paiement) ?? "SIMULATION").toUpperCase();

  if (!idempotencyKey) {
    throw new HttpsError("invalid-argument", "Clé d'idempotence manquante pour cette opération.");
  }
  if (!Number.isFinite(rawMontant) || rawMontant <= 0) {
    throw new HttpsError(
      "invalid-argument",
      "Le montant du retrait doit être strictement supérieur à 0 FCFA."
    );
  }
  if (!SUPPORTED_METHODS.has(moyenRetrait)) {
    throw new HttpsError("invalid-argument", `Moyen de retrait non supporté : ${moyenRetrait}.`);
  }
  const digits = coordonnees.replace(/[^0-9]/g, "");
  if (!coordonnees || digits.length < 8) {
    throw new HttpsError("invalid-argument", "Numéro de téléphone Mobile Money invalide.");
  }
  if (modePaiement !== "SIMULATION" && modePaiement !== "PRODUCTION") {
    throw new HttpsError("invalid-argument", `Mode de paiement invalide : ${modePaiement}.`);
  }

  const estSimulation = modePaiement === "SIMULATION";
  const roundedMontant = Math.round(rawMontant * 100) / 100;
  const frais = 0;
  const montantNet = roundedMontant - frais;
  if (montantNet <= 0) {
    throw new HttpsError("invalid-argument", "Le montant net à recevoir doit être positif.");
  }

  // Clé d'idempotence déterministe pour garantir l'unicité (encadreur_id, idempotency_key)
  const safeIdemKey = idempotencyKey.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 80);
  const deterministicRetraitId = `${uid}_${safeIdemKey}`;
  const retraitRef = db.collection(COLLECTIONS.RETRAITS).doc(deterministicRetraitId);

  const createdId = await db.runTransaction(async (tx) => {
    const existingSnap = await tx.get(retraitRef);
    if (existingSnap.exists) {
      return existingSnap.id;
    }

    // Double vérification sur requête au cas où un document importé aurait un autre docId
    const dupQuerySnap = await tx.get(
      db
        .collection(COLLECTIONS.RETRAITS)
        .where("encadreur_id", "==", uid)
        .where("idempotency_key", "==", idempotencyKey)
        .limit(1)
    );
    if (!dupQuerySnap.empty) {
      return dupQuerySnap.docs[0].id;
    }

    const totals = await computeWalletTotals(uid, tx);
    if (roundedMontant > totals.soldeDisponible) {
      throw new HttpsError(
        "failed-precondition",
        `Solde disponible insuffisant (${Math.round(totals.soldeDisponible)} FCFA disponibles).`
      );
    }

    const reference = buildReference(estSimulation);
    const now = FieldValue.serverTimestamp();
    const metadata = estSimulation
      ? { simulation_disclaimer: "MODE SIMULATION — Aucun transfert réel effectué" }
      : {};

    tx.set(retraitRef, {
      encadreur_id: uid,
      idempotency_key: idempotencyKey,
      reference,
      provider_reference: null,
      montant_demande: roundedMontant,
      frais,
      montant_net: montantNet,
      devise: "FCFA",
      moyen_retrait: moyenRetrait,
      coordonnees_destinataire: coordonnees,
      statut: "EN_ATTENTE",
      mode_paiement: modePaiement,
      est_simulation: estSimulation,
      motif_echec: null,
      metadata,
      created_at: now,
      updated_at: now,
      processed_at: null,
    });

    const ledgerRef = db.collection(COLLECTIONS.WALLET_LEDGER_EVENTS).doc();
    tx.set(ledgerRef, {
      encadreur_id: uid,
      retrait_id: retraitRef.id,
      event_type: "RESERVATION",
      montant: roundedMontant,
      statut_avant: "CREE",
      statut_apres: "EN_ATTENTE",
      est_simulation: estSimulation,
      note: "Réservation du montant demandé lors de la création du retrait.",
      created_at: now,
    });

    return retraitRef.id;
  });

  const savedSnap = await db.collection(COLLECTIONS.RETRAITS).doc(createdId).get();
  return serializeDocData(createdId, savedSnap.data());
});

export const cancelWithdrawal = onCall(async (request) => {
  const uid = requireAuthUid(request);
  const retraitId = cleanString(
    (request.data as Record<string, unknown> | undefined)?.retrait_id
  );
  if (!retraitId) {
    throw new HttpsError("invalid-argument", "Identifiant du retrait requis.");
  }

  const retraitRef = db.collection(COLLECTIONS.RETRAITS).doc(retraitId);

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(retraitRef);
    if (!snap.exists || snap.get("encadreur_id") !== uid) {
      throw new HttpsError("not-found", "Demande de retrait introuvable ou accès non autorisé.");
    }

    const currentStatut = String(snap.get("statut") ?? "");
    if (currentStatut === "ANNULE") {
      throw new HttpsError("failed-precondition", "Cette demande de retrait a déjà été annulée.");
    }
    if (currentStatut !== "CREE" && currentStatut !== "EN_ATTENTE") {
      throw new HttpsError(
        "failed-precondition",
        `Impossible d'annuler un retrait au statut ${currentStatut}.`
      );
    }

    const now = FieldValue.serverTimestamp();
    tx.update(retraitRef, {
      statut: "ANNULE",
      processed_at: now,
      updated_at: now,
    });

    const ledgerRef = db.collection(COLLECTIONS.WALLET_LEDGER_EVENTS).doc();
    tx.set(ledgerRef, {
      encadreur_id: uid,
      retrait_id: retraitId,
      event_type: "LIBERATION_ANNULATION",
      montant: Number(snap.get("montant_demande") ?? 0),
      statut_avant: currentStatut,
      statut_apres: "ANNULE",
      est_simulation: snap.get("est_simulation") === true,
      note: "Libération du montant réservé suite à annulation par l'encadreur.",
      created_at: now,
    });
  });

  const refreshed = await retraitRef.get();
  return serializeDocData(retraitId, refreshed.data());
});

export const simulateWithdrawalTransition = onCall(async (request) => {
  const uid = requireAuthUid(request);
  const data = (request.data as Record<string, unknown> | undefined) ?? {};
  const retraitId = cleanString(data.retrait_id);
  const targetStatus = cleanString(data.target_status).toUpperCase();
  const motifEchec = cleanOptionalString(data.motif_echec);

  if (!retraitId) {
    throw new HttpsError("invalid-argument", "Identifiant du retrait requis.");
  }

  const allowedTargets = new Set(["EN_ATTENTE", "EN_COURS_TRAITEMENT", "REUSSI", "ECHOUE", "ANNULE"]);
  if (!allowedTargets.has(targetStatus)) {
    throw new HttpsError("invalid-argument", `Statut cible non valide : ${targetStatus || "NULL"}.`);
  }

  const retraitRef = db.collection(COLLECTIONS.RETRAITS).doc(retraitId);

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(retraitRef);
    if (!snap.exists || snap.get("encadreur_id") !== uid) {
      throw new HttpsError("not-found", "Demande de retrait introuvable ou accès non autorisé.");
    }

    const retrait = snap.data()!;
    if (retrait.est_simulation !== true || retrait.mode_paiement !== "SIMULATION") {
      throw new HttpsError(
        "permission-denied",
        "Action refusée : la simulation est interdite sur un retrait de production."
      );
    }

    const currentStatut = String(retrait.statut ?? "");
    if (TERMINAL_STATUSES.has(currentStatut)) {
      throw new HttpsError(
        "failed-precondition",
        `Cette demande de retrait a déjà été finalisée (${currentStatut}). Un même retrait ne peut pas être traité deux fois.`
      );
    }
    if (targetStatus === "ANNULE" && currentStatut === "EN_COURS_TRAITEMENT") {
      throw new HttpsError(
        "failed-precondition",
        "Annulation impossible : le retrait simulé est déjà en cours de traitement."
      );
    }

    const cleanReason =
      targetStatus === "ECHOUE"
        ? motifEchec ?? "Échec simulé par le laboratoire de test"
        : null;
    const providerRef =
      cleanOptionalString(retrait.provider_reference) ??
      (["EN_COURS_TRAITEMENT", "REUSSI", "ECHOUE"].includes(targetStatus)
        ? `SIM-PROV-${randomBytes(4).toString("hex").toUpperCase()}`
        : null);

    const now = FieldValue.serverTimestamp();
    const processedAt = TERMINAL_STATUSES.has(targetStatus)
      ? now
      : (retrait.processed_at as Timestamp | null) ?? null;

    tx.update(retraitRef, {
      statut: targetStatus,
      motif_echec: cleanReason,
      provider_reference: providerRef,
      processed_at: processedAt,
      updated_at: now,
    });

    const eventType =
      targetStatus === "REUSSI"
        ? "DEBIT_CONFIRME"
        : targetStatus === "ECHOUE"
        ? "LIBERATION_ECHEC"
        : targetStatus === "ANNULE"
        ? "LIBERATION_ANNULATION"
        : "CHANGEMENT_STATUT";

    const ledgerRef = db.collection(COLLECTIONS.WALLET_LEDGER_EVENTS).doc();
    tx.set(ledgerRef, {
      encadreur_id: uid,
      retrait_id: retraitId,
      event_type: eventType,
      montant: Number(retrait.montant_demande ?? 0),
      statut_avant: currentStatut,
      statut_apres: targetStatus,
      est_simulation: true,
      note: cleanReason ?? `Transition simulée vers ${targetStatus}`,
      created_at: now,
    });
  });

  const refreshed = await retraitRef.get();
  return serializeDocData(retraitId, refreshed.data());
});

export const reconcileWithdrawalWebhook = onRequest(async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ success: false, message: "Méthode non autorisée." });
    return;
  }

  const expectedSecret = process.env.WEBHOOK_SECRET;
  const providedSecret = req.header("x-gouasso-webhook-secret");
  if (!expectedSecret || providedSecret !== expectedSecret) {
    res.status(401).json({ success: false, message: "Signature webhook invalide." });
    return;
  }

  const body = (req.body as Record<string, unknown> | undefined) ?? {};
  const reference = cleanString(body.reference);
  const providerReference = cleanOptionalString(body.provider_reference);
  const targetStatus = cleanString(body.target_status).toUpperCase();
  const motifEchec = cleanOptionalString(body.motif_echec);

  if (!reference || !["EN_COURS_TRAITEMENT", "REUSSI", "ECHOUE"].includes(targetStatus)) {
    res.status(400).json({ success: false, message: "Paramètres webhook invalides." });
    return;
  }

  const snap = await db
    .collection(COLLECTIONS.RETRAITS)
    .where("reference", "==", reference)
    .limit(1)
    .get();

  if (snap.empty) {
    res.status(404).json({ success: false, message: `Référence introuvable : ${reference}` });
    return;
  }

  const retraitDoc = snap.docs[0];
  await db.runTransaction(async (tx) => {
    const fresh = await tx.get(retraitDoc.ref);
    const data = fresh.data()!;
    const currentStatut = String(data.statut ?? "");
    if (TERMINAL_STATUSES.has(currentStatut)) {
      return;
    }

    const now = FieldValue.serverTimestamp();
    tx.update(retraitDoc.ref, {
      statut: targetStatus,
      provider_reference: providerReference ?? data.provider_reference ?? null,
      motif_echec: targetStatus === "ECHOUE" ? motifEchec ?? "Échec fournisseur" : null,
      processed_at: ["REUSSI", "ECHOUE"].includes(targetStatus) ? now : data.processed_at ?? null,
      updated_at: now,
    });

    const eventType =
      targetStatus === "REUSSI"
        ? "DEBIT_CONFIRME"
        : targetStatus === "ECHOUE"
        ? "LIBERATION_ECHEC"
        : "CHANGEMENT_STATUT";

    tx.set(db.collection(COLLECTIONS.WALLET_LEDGER_EVENTS).doc(), {
      encadreur_id: data.encadreur_id,
      retrait_id: retraitDoc.id,
      event_type: eventType,
      montant: Number(data.montant_demande ?? 0),
      statut_avant: currentStatut,
      statut_apres: targetStatus,
      est_simulation: data.est_simulation === true,
      note: "Réconciliation webhook fournisseur",
      created_at: now,
    });
  });

  const finalSnap = await retraitDoc.ref.get();
  res.status(200).json({ success: true, retrait: serializeDocData(retraitDoc.id, finalSnap.data()) });
});
