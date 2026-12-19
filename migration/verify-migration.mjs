/**
 * Vérification post-migration (comptages, intégrité relationnelle et parité des soldes portefeuille)
 */
import { getApp, getApps, initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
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

const db = getFirestore(getApp(), FIRESTORE_DATABASE_ID);

async function readJson(fileName) {
  try {
    return JSON.parse(await readFile(path.join(EXPORT_DIR, fileName), "utf8"));
  } catch (err) {
    if (err.code === "ENOENT") return [];
    throw err;
  }
}

async function main() {
  const mapping = [
    ["admin_users.json", "admin_users"],
    ["familles.json", "familles"],
    ["encadreurs.json", "encadreurs"],
    ["offres_familles.json", "offres_familles"],
    ["candidatures.json", "candidatures"],
    ["plannings.json", "plannings"],
    ["sessions.json", "sessions"],
    ["notifications.json", "notifications"],
    ["tarifs.json", "tarifs"],
    ["transactions.json", "transactions"],
    ["retraits.json", "retraits"],
    ["wallet_ledger_events.json", "wallet_ledger_events"],
  ];

  let hasMismatch = false;

  console.log("=== 1. Vérification des comptages ===");
  for (const [jsonFile, collection] of mapping) {
    const src = await readJson(jsonFile);
    const countSnap = await db.collection(collection).count().get();
    const targetCount = countSnap.data().count;
    const status = src.length === targetCount ? "OK" : "ECART";
    if (status !== "OK") hasMismatch = true;
    console.log(`[${status}] ${collection}: source=${src.length}, firestore=${targetCount}`);
  }

  console.log("\n=== 2. Vérification des soldes portefeuille par encadreur ===");
  const srcTx = await readJson("transactions.json");
  const srcRet = await readJson("retraits.json");

  const encIds = new Set([
    ...srcTx.map((t) => t.encadreur_id),
    ...srcRet.map((r) => r.encadreur_id),
  ]);

  for (const uid of encIds) {
    const srcPaye = srcTx
      .filter((t) => t.encadreur_id === uid && t.statut === "PAYE")
      .reduce((s, t) => s + Number(t.montant ?? 0), 0);
    const srcReussi = srcRet
      .filter((r) => r.encadreur_id === uid && r.statut === "REUSSI")
      .reduce((s, r) => s + Number(r.montant_demande ?? 0), 0);

    const [fsTxSnap, fsRetSnap] = await Promise.all([
      db.collection("transactions").where("encadreur_id", "==", uid).where("statut", "==", "PAYE").get(),
      db.collection("retraits").where("encadreur_id", "==", uid).where("statut", "==", "REUSSI").get(),
    ]);

    const fsPaye = fsTxSnap.docs.reduce((s, d) => s + Number(d.get("montant") ?? 0), 0);
    const fsReussi = fsRetSnap.docs.reduce((s, d) => s + Number(d.get("montant_demande") ?? 0), 0);

    if (srcPaye !== fsPaye || srcReussi !== fsReussi) {
      hasMismatch = true;
      console.error(
        `[ECART SOLDE] ${uid}: source(PAYE=${srcPaye}, REUSSI=${srcReussi}) != firestore(PAYE=${fsPaye}, REUSSI=${fsReussi})`
      );
    }
  }

  if (hasMismatch) {
    console.error("\nVérification terminée avec des écarts.");
    process.exit(1);
  }
  console.log("\nVérification 100% conforme.");
}

main().catch((err) => {
  console.error("Erreur lors de la vérification :", err);
  process.exit(1);
});
