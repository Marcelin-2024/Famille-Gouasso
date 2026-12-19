import { createHash, randomInt } from "crypto";
import { FieldValue, Timestamp } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import {
  adminAuth,
  cleanString,
  COLLECTIONS,
  db,
  isActiveEncadreur,
  isActiveFamille,
  requireAuthUid,
  RESEND_API_KEY,
  RESEND_FROM_EMAIL,
} from "./config";

const RESEND_COOLDOWN_SECONDS = 60;
const OTP_EXPIRY_MS = 15 * 60 * 1000;
const MAX_OTP_ATTEMPTS = 5;

function sha256Hex(value: string): string {
  return createHash("sha256").update(value.trim(), "utf8").digest("hex");
}

function generateSecureSixDigitOtp(): string {
  return String(randomInt(100000, 1000000));
}

function maskEmail(email: string): string {
  const parts = email.split("@");
  if (parts.length !== 2) return "***";
  const [local, domain] = parts;
  const visible = local.length <= 2 ? local.slice(0, 1) : local.slice(0, 2);
  return `${visible}***@${domain}`;
}

function escapeHtml(value: string): string {
  return value
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

async function resolveFamilyIdForSession(
  sessionData: FirebaseFirestore.DocumentData
): Promise<string | null> {
  if (typeof sessionData.famille_id === "string" && sessionData.famille_id.trim()) {
    return sessionData.famille_id.trim();
  }
  const planningId = cleanString(sessionData.planning_id);
  if (!planningId) return null;

  const planningSnap = await db.collection(COLLECTIONS.PLANNINGS).doc(planningId).get();
  const candidatureId = cleanString(planningSnap.get("candidature_id"));
  if (!candidatureId) return null;

  const candSnap = await db.collection(COLLECTIONS.CANDIDATURES).doc(candidatureId).get();
  const offreId = cleanString(candSnap.get("offre_id"));
  if (!offreId || candSnap.get("statut") !== "ACCEPTEE") return null;

  const offreSnap = await db.collection(COLLECTIONS.OFFRES).doc(offreId).get();
  const famId = cleanString(offreSnap.get("famille_id"));
  return famId || null;
}

export const sendSessionOtp = onCall(
  { secrets: [RESEND_API_KEY] },
  async (request) => {
    const callerId = requireAuthUid(request);
    const sessionId = cleanString(
      (request.data as Record<string, unknown> | undefined)?.session_id
    );
    if (!sessionId) {
      throw new HttpsError("invalid-argument", "Identifiant de séance invalide.");
    }

    const resendApiKey = RESEND_API_KEY.value();
    if (!resendApiKey) {
      throw new HttpsError(
        "failed-precondition",
        "Le service d'envoi d'e-mail (RESEND_API_KEY) n'est pas configuré dans Firebase Secrets."
      );
    }

    const sessionSnap = await db.collection(COLLECTIONS.SESSIONS).doc(sessionId).get();
    if (!sessionSnap.exists || !sessionSnap.data()) {
      throw new HttpsError("not-found", "Séance introuvable.");
    }

    const session = sessionSnap.data()!;
    if (session.statut !== "RESUME_SOUMIS") {
      throw new HttpsError(
        "failed-precondition",
        `Le bilan doit être soumis avant l'envoi de l'OTP (statut actuel : ${session.statut}).`
      );
    }

    const familleId = await resolveFamilyIdForSession(session);
    if (!familleId || familleId === session.encadreur_id) {
      throw new HttpsError(
        "failed-precondition",
        "Aucune famille propriétaire distincte n'est associée à cette séance."
      );
    }

    const isEncadreurCaller = callerId === session.encadreur_id;
    const isFamilleCaller = callerId === familleId;

    if (!isEncadreurCaller && !isFamilleCaller) {
      throw new HttpsError(
        "permission-denied",
        "Accès refusé : vous n'êtes ni l'encadreur ni la famille de cette séance."
      );
    }

    if (isEncadreurCaller && !(await isActiveEncadreur(callerId))) {
      throw new HttpsError(
        "permission-denied",
        "Action refusée : votre compte encadreur n'est pas actif."
      );
    }

    if (isFamilleCaller && !(await isActiveFamille(callerId))) {
      throw new HttpsError(
        "permission-denied",
        "Action refusée : votre compte famille est suspendu."
      );
    }

    const otpRef = db.collection(COLLECTIONS.SESSION_OTPS).doc(sessionId);
    const existingOtpSnap = await otpRef.get();
    const existingOtp = existingOtpSnap.data();

    if (existingOtp && !existingOtp.est_utilise && existingOtp.last_sent_at instanceof Timestamp) {
      const elapsedSec = (Date.now() - existingOtp.last_sent_at.toMillis()) / 1000;
      const isExpired =
        existingOtp.expires_at instanceof Timestamp &&
        existingOtp.expires_at.toMillis() < Date.now();
      if (!isExpired && elapsedSec < RESEND_COOLDOWN_SECONDS) {
        const waitSec = Math.ceil(RESEND_COOLDOWN_SECONDS - elapsedSec);
        throw new HttpsError(
          "resource-exhausted",
          `Un code vient déjà d'être envoyé. Patientez ${waitSec} s avant de le renvoyer.`
        );
      }
    }

    let familyEmail = "";
    const famSnap = await db.collection(COLLECTIONS.FAMILLES).doc(familleId).get();
    if (famSnap.exists) {
      familyEmail = cleanString(famSnap.get("email"));
    }
    if (!familyEmail) {
      const userRecord = await adminAuth.getUser(familleId).catch(() => null);
      familyEmail = cleanString(userRecord?.email);
    }
    if (!familyEmail) {
      throw new HttpsError(
        "not-found",
        "Adresse e-mail de la famille introuvable pour l'envoi de l'OTP."
      );
    }

    const otpCode = generateSecureSixDigitOtp();
    const otpHash = sha256Hex(otpCode);
    const nowMs = Date.now();
    const previousLastSent = existingOtp?.last_sent_at ?? null;
    const previousResendCount =
      typeof existingOtp?.resend_count === "number" ? existingOtp.resend_count : 0;

    await otpRef.set({
      session_id: sessionId,
      otp_code_hash: otpHash,
      expires_at: Timestamp.fromMillis(nowMs + OTP_EXPIRY_MS),
      tentatives: 0,
      est_utilise: false,
      sent_to_email: familyEmail,
      last_sent_at: Timestamp.fromMillis(nowMs),
      resend_count: previousResendCount + 1,
    });

    const subject = `Gouasso — Code de validation de séance (${session.matiere ?? ""})`;
    const safeMatiere = escapeHtml(String(session.matiere ?? ""));
    const safeEnfant = escapeHtml(String(session.nom_enfant ?? ""));
    const safeDate = escapeHtml(String(session.date_session ?? ""));
    const safeHoraires = escapeHtml(`${session.heure_debut ?? ""} - ${session.heure_fin ?? ""}`);

    const htmlBody = `
      <div style="font-family: Arial, sans-serif; color: #1E293B; max-width: 520px; margin: 0 auto; padding: 24px; border: 1px solid #E2E8F0; border-radius: 12px;">
        <h2 style="color: #0F766E; margin-top: 0;">Validation de séance Gouasso</h2>
        <p>Bonjour,</p>
        <p>L'encadreur a soumis le bilan de la séance de <strong>${safeMatiere}</strong> pour <strong>${safeEnfant}</strong> (${safeDate}, ${safeHoraires}).</p>
        <p>Veuillez saisir le code OTP ci-dessous depuis votre <strong>Espace Famille Gouasso</strong> pour valider définitivement la séance :</p>
        <div style="background: #F0FDFA; border: 1px solid #99F6E4; border-radius: 8px; padding: 16px; text-align: center; margin: 20px 0;">
          <span style="font-size: 32px; font-weight: bold; letter-spacing: 6px; color: #0F766E;">${otpCode}</span>
        </div>
        <p style="font-size: 13px; color: #475569;">Ce code est strictement personnel, valable <strong>15 minutes</strong> et utilisable une seule fois (5 tentatives maximum). Ne le communiquez pas à l'encadreur.</p>
      </div>
    `;

    const textBody =
      `Gouasso — Validation de séance\n\n` +
      `Séance : ${session.matiere} avec ${session.nom_enfant} (${session.date_session}, ${session.heure_debut} - ${session.heure_fin}).\n` +
      `Votre code OTP : ${otpCode}\n\n` +
      `Saisissez ce code depuis votre Espace Famille Gouasso dans les 15 minutes (usage unique, 5 tentatives max).`;

    const resendResponse = await fetch("https://api.resend.com/emails", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${resendApiKey}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        from: RESEND_FROM_EMAIL,
        to: [familyEmail],
        subject,
        html: htmlBody,
        text: textBody,
      }),
    });

    if (!resendResponse.ok) {
      const errText = await resendResponse.text().catch(() => "");
      console.error(`Resend API error (${resendResponse.status}):`, errText);
      await otpRef.update({ last_sent_at: previousLastSent });
      throw new HttpsError(
        "unavailable",
        "Échec temporaire de l'envoi de l'e-mail OTP. Veuillez réessayer."
      );
    }

    return {
      success: true,
      message: `Code OTP envoyé par e-mail à ${maskEmail(familyEmail)}.`,
      maskedEmail: maskEmail(familyEmail),
      expiresInMinutes: 15,
    };
  }
);

export const validateSessionOtp = onCall(async (request) => {
  const uid = requireAuthUid(request);
  const data = (request.data as Record<string, unknown> | undefined) ?? {};
  const sessionId = cleanString(data.session_id);
  const otpCode = cleanString(data.otp_code);

  if (!sessionId) {
    throw new HttpsError("invalid-argument", "Identifiant de séance requis.");
  }

  const sessionRef = db.collection(COLLECTIONS.SESSIONS).doc(sessionId);
  const otpRef = db.collection(COLLECTIONS.SESSION_OTPS).doc(sessionId);

  const preSessionSnap = await sessionRef.get();
  if (!preSessionSnap.exists || !preSessionSnap.data()) {
    throw new HttpsError("not-found", "Séance introuvable.");
  }
  const resolvedFamilleId = await resolveFamilyIdForSession(preSessionSnap.data()!);

  const result = await db.runTransaction(async (tx) => {
    const [sessionSnap, otpSnap] = await Promise.all([
      tx.get(sessionRef),
      tx.get(otpRef),
    ]);

    if (!sessionSnap.exists || !sessionSnap.data()) {
      throw new HttpsError("not-found", "Séance introuvable.");
    }
    const session = sessionSnap.data()!;

    if (uid === session.encadreur_id) {
      throw new HttpsError(
        "permission-denied",
        "Un encadreur ne peut pas valider lui-même sa séance. La validation OTP est réservée au parent."
      );
    }

    const familleId = cleanString(session.famille_id) || resolvedFamilleId || "";
    if (!familleId || familleId !== uid) {
      throw new HttpsError(
        "permission-denied",
        "Accès non autorisé : seule la famille propriétaire de l'offre liée peut valider cette séance."
      );
    }

    if (!(await isActiveFamille(uid))) {
      throw new HttpsError(
        "permission-denied",
        "Votre compte famille est suspendu. Validation impossible."
      );
    }

    if (session.statut === "VALIDEE") {
      throw new HttpsError("failed-precondition", "Cette séance a déjà été validée.");
    }
    if (session.statut !== "RESUME_SOUMIS") {
      throw new HttpsError(
        "failed-precondition",
        `Le bilan de la séance doit être soumis avant la validation OTP (statut actuel : ${session.statut}).`
      );
    }

    if (!otpSnap.exists || !otpSnap.data()) {
      throw new HttpsError("not-found", "Aucun code OTP généré pour cette session.");
    }
    const otpDoc = otpSnap.data()!;

    if (otpDoc.est_utilise === true) {
      throw new HttpsError("failed-precondition", "Ce code OTP a déjà été utilisé.");
    }
    if (
      otpDoc.expires_at instanceof Timestamp &&
      otpDoc.expires_at.toMillis() < Date.now()
    ) {
      throw new HttpsError(
        "deadline-exceeded",
        "Le code OTP a expiré. Demandez un nouvel envoi par e-mail."
      );
    }

    const currentTentatives = typeof otpDoc.tentatives === "number" ? otpDoc.tentatives : 0;
    if (currentTentatives >= MAX_OTP_ATTEMPTS) {
      throw new HttpsError(
        "resource-exhausted",
        "Nombre maximal de tentatives dépassé pour cet OTP. Demandez un nouvel envoi."
      );
    }

    const nextTentatives = currentTentatives + 1;
    const inputHash = sha256Hex(otpCode);

    if (inputHash !== otpDoc.otp_code_hash) {
      tx.update(otpRef, { tentatives: nextTentatives });
      return {
        success: false,
        message: `Code OTP incorrect. Il reste ${Math.max(0, MAX_OTP_ATTEMPTS - nextTentatives)} tentative(s).`,
        transaction_created: false,
      };
    }

    const now = FieldValue.serverTimestamp();
    tx.update(otpRef, {
      tentatives: nextTentatives,
      est_utilise: true,
    });
    tx.update(sessionRef, {
      statut: "VALIDEE",
      date_validation: now,
      famille_id: session.famille_id ?? familleId,
      updated_at: now,
    });

    const notifRef = db.collection(COLLECTIONS.NOTIFICATIONS).doc();
    tx.set(notifRef, {
      encadreur_id: session.encadreur_id,
      titre: "Séance validée par la famille",
      message: `La séance de ${session.matiere} avec ${session.nom_enfant} (${session.date_session}) a été validée par le parent.`,
      type: "SESSION",
      est_lue: false,
      created_at: now,
    });

    // Compatibilité financière : créer une transaction EN_ATTENTE si un tarif actif correspond
    const encId = cleanString(session.encadreur_id);
    const matiereNorm = cleanString(session.matiere).toLowerCase();
    const tarifsSnap = await db
      .collection(COLLECTIONS.TARIFS)
      .where("encadreur_id", "==", encId)
      .where("est_actif", "==", true)
      .get();

    const matchingTarif = tarifsSnap.docs.find(
      (t) => cleanString(t.get("matiere")).toLowerCase() === matiereNorm
    );

    let txCreated = false;
    if (matchingTarif) {
      const tarifHoraire = Number(matchingTarif.get("montant_horaire") ?? 0);
      if (tarifHoraire > 0) {
        const existingTxSnap = await tx.get(
          db.collection(COLLECTIONS.TRANSACTIONS).where("session_id", "==", sessionId).limit(1)
        );
        if (existingTxSnap.empty) {
          const durationSec =
            typeof session.duree_effective_secondes === "number"
              ? session.duree_effective_secondes
              : 3600;
          const heures = Math.max(0.5, durationSec / 3600.0);
          const montant = Math.round(tarifHoraire * heures);
          const devise = cleanString(matchingTarif.get("devise")) || "FCFA";

          const txRef = db.collection(COLLECTIONS.TRANSACTIONS).doc(`session_${sessionId}`);
          tx.set(txRef, {
            encadreur_id: encId,
            session_id: sessionId,
            libelle: `Séance ${session.matiere} • ${session.nom_enfant}`,
            montant,
            devise,
            statut: "EN_ATTENTE",
            methode_paiement: "Mobile Money",
            reference: `SES-${sessionId.slice(0, 8).toUpperCase()}`,
            date_transaction: now,
          });
          txCreated = true;
        }
      }
    }

    return {
      success: true,
      message: "Séance validée avec succès par la famille.",
      transaction_created: txCreated,
    };
  });

  return result;
});
