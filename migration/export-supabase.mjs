/**
 * Export non destructif (lecture seule) des utilisateurs Auth et de toutes les tables Supabase Gouasso
 * vers ./migration/export/*.json
 *
 * Variables d'environnement requises :
 *   - SUPABASE_URL
 *   - SUPABASE_SERVICE_ROLE_KEY
 */
import { createClient } from "@supabase/supabase-js";
import { mkdir, writeFile } from "fs/promises";
import path from "path";
import { fileURLToPath } from "url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const EXPORT_DIR = path.join(__dirname, "export");

const SUPABASE_URL = process.env.SUPABASE_URL;
const SUPABASE_SERVICE_ROLE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY;

if (!SUPABASE_URL || !SUPABASE_SERVICE_ROLE_KEY) {
  console.error("Erreur : définissez SUPABASE_URL et SUPABASE_SERVICE_ROLE_KEY.");
  process.exit(1);
}

const supabase = createClient(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, {
  auth: { persistSession: false, autoRefreshToken: false },
});

const TABLES = [
  "admin_users",
  "familles",
  "encadreurs",
  "offres_familles",
  "candidatures",
  "plannings",
  "sessions",
  "notifications",
  "tarifs",
  "transactions",
  "retraits",
  "wallet_ledger_events",
];

async function exportAllAuthUsers() {
  const users = [];
  let page = 1;
  const perPage = 1000;
  while (true) {
    const { data, error } = await supabase.auth.admin.listUsers({ page, perPage });
    if (error) throw new Error(`auth.admin.listUsers page ${page}: ${error.message}`);
    const batch = data?.users ?? [];
    users.push(...batch);
    if (batch.length < perPage) break;
    page += 1;
  }
  return users;
}

async function exportTable(tableName) {
  const rows = [];
  const pageSize = 1000;
  let from = 0;
  while (true) {
    const { data, error } = await supabase
      .from(tableName)
      .select("*")
      .range(from, from + pageSize - 1);
    if (error) {
      if (error.message?.includes("does not exist")) {
        console.warn(`[WARN] Table absente ignorée : ${tableName}`);
        return [];
      }
      throw new Error(`Erreur export ${tableName}: ${error.message}`);
    }
    const batch = data ?? [];
    rows.push(...batch);
    if (batch.length < pageSize) break;
    from += pageSize;
  }
  return rows;
}

async function main() {
  await mkdir(EXPORT_DIR, { recursive: true });
  console.log("Export Supabase (lecture seule) démarré...");

  const authUsers = await exportAllAuthUsers();
  await writeFile(
    path.join(EXPORT_DIR, "auth_users.json"),
    JSON.stringify(authUsers, null, 2),
    "utf8"
  );
  console.log(`- auth_users : ${authUsers.length} utilisateur(s)`);

  for (const table of TABLES) {
    const rows = await exportTable(table);
    await writeFile(
      path.join(EXPORT_DIR, `${table}.json`),
      JSON.stringify(rows, null, 2),
      "utf8"
    );
    console.log(`- ${table} : ${rows.length} ligne(s)`);
  }

  console.log(`Export terminé dans ${EXPORT_DIR}`);
}

main().catch((err) => {
  console.error("Échec export Supabase :", err);
  process.exit(1);
});
