/**
 * Importation des données exportées depuis Supabase vers Firebase Auth & Cloud Firestore
 * (Base nommée : ai-studio-android-gouasso-90fc5c6e-01bc-4388-ac1a-7efef19d1d96)
 *
 * Prérequis :
 *   - GOOGLE_APPLICATION_CREDENTIALS=/chemin/vers/service-account.json
 *   - FIRESTORE_DATABASE_ID (optionnel, défaut configuré pour Gouasso)
 *   - Export préalable dans ./migration/export/*.json via export-supabase.mjs
 */
import { getApp, getApps, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore, Timestamp } from "firebase-admin/firestore";
import { readFile } from "fs/promises";
import path from "path";
import { fileURLToPath } from "url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const EXPORT_DIR = path.join(__dirname, "export");

const FIRESTORE_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-gouasso-90fc5c6e-01bc-4388-ac1a-7efef19d1d96";

if (getApps().length === 0) {
  initializeApp();
}

const app = getApp();
const auth = getAuth(app);
const db = getFirestore(app, FIRESTORE_DATABASE_ID);

async function readJson(fileName) {
  try {
    const raw = await readFile(path.join(EXPORT_DIR, fileName), "utf8");
    return JSON.parse(raw);
  } catch (err) {
    if (err.code === "ENOENT") return [];
    throw err;
  }
}

function toTimestampOrNull(value) {
  if (!value) return null;
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return null;
  return Timestamp.fromDate(date);
}

function toTimestampOrNow(value) {
  return toTimestampOrNull(value) ?? Timestamp.now();
}

function toNumberOrNull(value) {
  if (value === null || value === undefined || value === "") return null;
  const n = Number(value);
  return Number.isFinite(n) ? n : null;
}

async function importAuthUsers(users) {
  if (users.length === 0) {
    console.log("- auth_users : rien à importer.");
    return;
  }
  const chunkSize = 100;
  let imported = 0;
  for (let i = 0; i < users.length; i += chunkSize) {
    const chunk = users.slice(i, i + chunkSize).map((u) => {
      const meta = u.user_metadata ?? {};
      const fullName = [meta.prenom, meta.nom].filter(Boolean).join(" ").trim();
      return {
        uid: String(u.id),
        email: u.email || undefined,
        emailVerified: Boolean(u.email_confirmed_at),
        displayName: fullName || undefined,
        phoneNumber:
          typeof u.phone === "string" && /^\+[1-9]\d{6,14}$/.test(u.phone)
            ? u.phone
            : undefined,
      };
    });
    const res = await auth.importUsers(chunk);
    imported += chunk.length - res.failureCount;
    for (const err of res.errors) {
      console.warn(`  [AUTH WARN] index ${err.index}: ${err.error.message}`);
    }
  }
  console.log(`- auth_users : ${imported}/${users.length} importé(s)`);
}

async function batchWrite(collectionName, entries) {
  const chunkSize = 400;
  for (let i = 0; i < entries.length; i += chunkSize) {
    const batch = db.batch();
    const slice = entries.slice(i, i + chunkSize);
    for (const { id, data } of slice) {
      const ref = db.collection(collectionName).doc(String(id));
      batch.set(ref, data, { merge: true });
    }
    await batch.commit();
  }
  console.log(`- ${collectionName} : ${entries.length} document(s)`);
}

async function main() {
  console.log(`Importation vers Firestore (${FIRESTORE_DATABASE_ID})...`);

  const authUsers = await readJson("auth_users.json");
  await importAuthUsers(authUsers);

  const [
    adminUsers,
    familles,
    encadreurs,
    offres,
    candidatures,
    plannings,
    sessions,
    notifications,
    tarifs,
    transactions,
    retraits,
    ledgerEvents,
  ] = await Promise.all([
    readJson("admin_users.json"),
    readJson("familles.json"),
    readJson("encadreurs.json"),
    readJson("offres_familles.json"),
    readJson("candidatures.json"),
    readJson("plannings.json"),
    readJson("sessions.json"),
    readJson("notifications.json"),
    readJson("tarifs.json"),
    readJson("transactions.json"),
    readJson("retraits.json"),
    readJson("wallet_ledger_events.json"),
  ]);

  const offerFamilleMap = new Map(offres.map((o) => [String(o.id), String(o.famille_id)]));
  const candFamilleMap = new Map();
  for (const c of candidatures) {
    const famId = offerFamilleMap.get(String(c.offre_id)) ?? null;
    if (famId) candFamilleMap.set(String(c.id), famId);
  }

  await batchWrite(
    "admin_users",
    adminUsers.map((a) => ({
      id: a.user_id,
      data: {
        granted_by: a.granted_by ?? null,
        note: a.note ?? null,
        is_active: a.is_active !== false,
        created_at: toTimestampOrNow(a.created_at),
        updated_at: toTimestampOrNow(a.updated_at),
      },
    }))
  );

  await batchWrite(
    "familles",
    familles.map((f) => ({
      id: f.id,
      data: {
        nom: f.nom ?? "Famille",
        prenom: f.prenom ?? "Parent",
        email: f.email ?? "",
        telephone: f.telephone ?? null,
        statut: f.statut ?? "ACTIF",
        created_at: toTimestampOrNow(f.created_at),
        updated_at: toTimestampOrNow(f.updated_at),
      },
    }))
  );

  await batchWrite(
    "encadreurs",
    encadreurs.map((e) => ({
      id: e.id,
      data: {
        nom: e.nom ?? "Encadreur",
        prenom: e.prenom ?? "Nouveau",
        email: e.email ?? "",
        telephone: e.telephone ?? null,
        photo_url: e.photo_url ?? null,
        statut: e.statut ?? "EN_ATTENTE",
        matieres: Array.isArray(e.matieres) ? e.matieres : [],
        niveaux: Array.isArray(e.niveaux) ? e.niveaux : [],
        bio: e.bio ?? null,
        created_at: toTimestampOrNow(e.created_at),
        updated_at: toTimestampOrNow(e.updated_at),
      },
    }))
  );

  await batchWrite(
    "offres_familles",
    offres.map((o) => ({
      id: o.id,
      data: {
        famille_id: o.famille_id,
        titre: o.titre ?? "",
        description: o.description ?? "",
        besoins: o.besoins ?? "",
        niveau_scolaire: o.niveau_scolaire ?? "",
        matieres: Array.isArray(o.matieres) ? o.matieres : [],
        localisation: o.localisation ?? "",
        disponibles_souhaitees: o.disponibles_souhaitees ?? o.disponibilites_souhaitees ?? "",
        remuneration_proposee: toNumberOrNull(o.remuneration_proposee),
        statut: o.statut ?? "DISPONIBLE",
        created_at: toTimestampOrNow(o.created_at),
        updated_at: toTimestampOrNow(o.updated_at ?? o.created_at),
      },
    }))
  );

  await batchWrite(
    "candidatures",
    candidatures.map((c) => ({
      id: c.id,
      data: {
        offre_id: c.offre_id,
        encadreur_id: c.encadreur_id,
        famille_id: offerFamilleMap.get(String(c.offre_id)) ?? null,
        statut: c.statut ?? "EN_ATTENTE",
        motivation: c.motivation ?? null,
        created_at: toTimestampOrNow(c.created_at),
        updated_at: toTimestampOrNow(c.updated_at ?? c.created_at),
      },
    }))
  );

  await batchWrite(
    "plannings",
    plannings.map((p) => ({
      id: p.id,
      data: {
        encadreur_id: p.encadreur_id,
        candidature_id: p.candidature_id ?? null,
        famille_id: p.candidature_id ? candFamilleMap.get(String(p.candidature_id)) ?? null : null,
        nom_enfant: p.nom_enfant ?? "",
        matiere: p.matiere ?? "",
        jour_semaine: Number(p.jour_semaine ?? 1),
        heure_debut: String(p.heure_debut ?? "08:00").slice(0, 5),
        heure_fin: String(p.heure_fin ?? "10:00").slice(0, 5),
        lieu: p.lieu ?? "Domicile famille",
        latitude: toNumberOrNull(p.latitude),
        longitude: toNumberOrNull(p.longitude),
        est_actif: p.est_actif !== false,
        created_at: toTimestampOrNow(p.created_at),
        updated_at: toTimestampOrNow(p.updated_at ?? p.created_at),
      },
    }))
  );

  await batchWrite(
    "sessions",
    sessions.map((s) => ({
      id: s.id,
      data: {
        encadreur_id: s.encadreur_id,
        planning_id: s.planning_id ?? null,
        candidature_id: s.candidature_id ?? null,
        famille_id:
          s.famille_id ?? (s.candidature_id ? candFamilleMap.get(String(s.candidature_id)) ?? null : null),
        nom_enfant: s.nom_enfant ?? "",
        matiere: s.matiere ?? "",
        date_session: String(s.date_session ?? "").slice(0, 10),
        heure_debut: String(s.heure_debut ?? "08:00").slice(0, 5),
        heure_fin: String(s.heure_fin ?? "10:00").slice(0, 5),
        statut: s.statut ?? "A_VENIR",
        resume: s.resume ?? null,
        notions_travaillees: s.notions_travaillees ?? null,
        observations_pedagogiques: s.observations_pedagogiques ?? null,
        date_validation: toTimestampOrNull(s.date_validation),
        lieu: s.lieu ?? "Domicile famille",
        latitude_prevue: toNumberOrNull(s.latitude_prevue),
        longitude_prevue: toNumberOrNull(s.longitude_prevue),
        rayon_metres: Number(s.rayon_metres ?? 200),
        started_at: toTimestampOrNull(s.started_at),
        ended_at: toTimestampOrNull(s.ended_at),
        duree_effective_secondes: toNumberOrNull(s.duree_effective_secondes),
        start_latitude: toNumberOrNull(s.start_latitude),
        start_longitude: toNumberOrNull(s.start_longitude),
        start_accuracy_metres: toNumberOrNull(s.start_accuracy_metres),
        deroulement_cours: s.deroulement_cours ?? null,
        niveau_comprehension: s.niveau_comprehension ?? null,
        created_at: toTimestampOrNow(s.created_at),
        updated_at: toTimestampOrNow(s.updated_at ?? s.created_at),
      },
    }))
  );

  await batchWrite(
    "notifications",
    notifications.map((n) => ({
      id: n.id,
      data: {
        encadreur_id: n.encadreur_id,
        titre: n.titre ?? "",
        message: n.message ?? "",
        type: n.type ?? "INFO",
        est_lue: Boolean(n.est_lue),
        created_at: toTimestampOrNow(n.created_at),
      },
    }))
  );

  await batchWrite(
    "tarifs",
    tarifs.map((t) => ({
      id: t.id,
      data: {
        encadreur_id: t.encadreur_id,
        matiere: t.matiere ?? "",
        niveau_scolaire: t.niveau_scolaire ?? "",
        montant_horaire: Number(t.montant_horaire ?? 0),
        devise: t.devise ?? "FCFA",
        description: t.description ?? null,
        est_actif: t.est_actif !== false,
        created_at: toTimestampOrNow(t.created_at),
        updated_at: toTimestampOrNow(t.updated_at ?? t.created_at),
      },
    }))
  );

  await batchWrite(
    "transactions",
    transactions.map((tx) => ({
      id: tx.id,
      data: {
        encadreur_id: tx.encadreur_id,
        session_id: tx.session_id ?? null,
        libelle: tx.libelle ?? "",
        montant: Number(tx.montant ?? 0),
        devise: tx.devise ?? "FCFA",
        statut: tx.statut ?? "EN_ATTENTE",
        methode_paiement: tx.methode_paiement ?? "Mobile Money",
        reference: tx.reference ?? null,
        date_transaction: toTimestampOrNow(tx.date_transaction ?? tx.created_at),
      },
    }))
  );

  await batchWrite(
    "retraits",
    retraits.map((r) => ({
      id: r.id,
      data: {
        encadreur_id: r.encadreur_id,
        idempotency_key: r.idempotency_key,
        reference: r.reference,
        provider_reference: r.provider_reference ?? null,
        montant_demande: Number(r.montant_demande ?? 0),
        frais: Number(r.frais ?? 0),
        montant_net: Number(r.montant_net ?? 0),
        devise: r.devise ?? "FCFA",
        moyen_retrait: r.moyen_retrait,
        coordonnees_destinataire: r.coordonnees_destinataire,
        statut: r.statut ?? "EN_ATTENTE",
        mode_paiement: r.mode_paiement ?? "SIMULATION",
        est_simulation: r.est_simulation !== false,
        motif_echec: r.motif_echec ?? null,
        metadata: r.metadata ?? {},
        created_at: toTimestampOrNow(r.created_at),
        updated_at: toTimestampOrNow(r.updated_at ?? r.created_at),
        processed_at: toTimestampOrNull(r.processed_at),
      },
    }))
  );

  await batchWrite(
    "wallet_ledger_events",
    ledgerEvents.map((ev) => ({
      id: ev.id,
      data: {
        encadreur_id: ev.encadreur_id,
        retrait_id: ev.retrait_id ?? null,
        event_type: ev.event_type,
        montant: Number(ev.montant ?? 0),
        statut_avant: ev.statut_avant ?? null,
        statut_apres: ev.statut_apres,
        est_simulation: ev.est_simulation !== false,
        note: ev.note ?? null,
        created_at: toTimestampOrNow(ev.created_at),
      },
    }))
  );

  console.log("Importation terminée avec succès.");
}

main().catch((err) => {
  console.error("Échec de l'importation Firebase :", err);
  process.exit(1);
});
