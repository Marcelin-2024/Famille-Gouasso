import { getApp, getApps, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore, Timestamp } from "firebase-admin/firestore";
import { defineSecret } from "firebase-functions/params";
import { CallableRequest, HttpsError } from "firebase-functions/v2/https";

if (getApps().length === 0) {
  initializeApp();
}

export const FIRESTORE_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-gouasso-90fc5c6e-01bc-4388-ac1a-7efef19d1d96";

export const RESEND_API_KEY = defineSecret("RESEND_API_KEY");
export const RESEND_FROM_EMAIL =
  process.env.RESEND_FROM_EMAIL || "Gouasso <onboarding@resend.dev>";

export const db = getFirestore(getApp(), FIRESTORE_DATABASE_ID);
export const adminAuth = getAuth(getApp());

export const COLLECTIONS = {
  ENCADREURS: "encadreurs",
  FAMILLES: "familles",
  OFFRES: "offres_familles",
  CANDIDATURES: "candidatures",
  PLANNINGS: "plannings",
  SESSIONS: "sessions",
  SESSION_OTPS: "session_otps",
  NOTIFICATIONS: "notifications",
  TARIFS: "tarifs",
  TRANSACTIONS: "transactions",
  RETRAITS: "retraits",
  WALLET_LEDGER_EVENTS: "wallet_ledger_events",
} as const;

export function requireAuthUid(request: CallableRequest<unknown>): string {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Utilisateur non authentifié.");
  }
  return uid;
}

export async function isActiveEncadreur(uid: string): Promise<boolean> {
  const snap = await db.collection(COLLECTIONS.ENCADREURS).doc(uid).get();
  return snap.exists && snap.get("statut") === "ACTIF";
}

export async function isActiveFamille(uid: string): Promise<boolean> {
  const [famSnap, encSnap] = await Promise.all([
    db.collection(COLLECTIONS.FAMILLES).doc(uid).get(),
    db.collection(COLLECTIONS.ENCADREURS).doc(uid).get(),
  ]);
  if (famSnap.exists && famSnap.get("statut") === "SUSPENDU") {
    return false;
  }
  if (encSnap.exists && encSnap.get("statut") === "SUSPENDU") {
    return false;
  }
  return true;
}

export function cleanString(value: unknown): string {
  return typeof value === "string" ? value.trim() : "";
}

export function cleanOptionalString(value: unknown): string | null {
  const trimmed = cleanString(value);
  return trimmed.length > 0 ? trimmed : null;
}

export function toIsoOrNull(value: unknown): string | null {
  if (value instanceof Timestamp) {
    return value.toDate().toISOString();
  }
  if (value instanceof Date) {
    return value.toISOString();
  }
  if (typeof value === "string" && value.trim().length > 0) {
    return value;
  }
  return null;
}

export function serializeDocData(
  id: string,
  data: Record<string, unknown> | undefined
): Record<string, unknown> {
  const result: Record<string, unknown> = { id };
  if (!data) return result;
  for (const [key, val] of Object.entries(data)) {
    if (val instanceof Timestamp) {
      result[key] = val.toDate().toISOString();
      if (key === "started_at") {
        result["started_at_epoch_ms"] = val.toMillis();
      }
    } else if (val instanceof Date) {
      result[key] = val.toISOString();
    } else {
      result[key] = val;
    }
  }
  return result;
}
