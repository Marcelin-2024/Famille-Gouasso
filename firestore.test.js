const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ENC1_UID = "enc_1";
const ENC2_UID = "enc_2";
const FAM1_UID = "fam_1";
const FAM2_UID = "fam_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 10000) {
  return new Date(Date.now() - msOffset);
}

function futureDate(msOffset = 60000) {
  return new Date(Date.now() + msOffset);
}

async function seedEncadreur(uid, statut = "ACTIF") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("encadreurs").doc(uid).set({
      nom: "Diallo",
      prenom: "Moussa",
      email: `${uid}@gouasso.app`,
      telephone: "+2250700000000",
      statut,
      matieres: ["Mathématiques"],
      niveaux: ["3ème"],
      bio: "Bio test",
      created_at: pastDate(),
      updated_at: pastDate(),
    });
  });
}

async function seedFamille(uid, statut = "ACTIF") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("familles").doc(uid).set({
      nom: "Kouassi",
      prenom: "Aline",
      email: `${uid}@gouasso.app`,
      telephone: "+2250500000000",
      localisation: "Cocody",
      statut,
      created_at: pastDate(),
      updated_at: pastDate(),
    });
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated: denies reads and writes across all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("offres_familles").get());
  await assertFails(db.collection("encadreurs").doc(ENC1_UID).get());
  await assertFails(db.collection("sessions").get());
  await assertFails(db.collection("session_otps").doc("sess_1").get());
  await assertFails(
    db.collection("encadreurs").doc(ENC1_UID).set({
      nom: "Hack",
      prenom: "User",
      email: "hack@gouasso.app",
      statut: "ACTIF",
      matieres: [],
      niveaux: [],
      created_at: pastDate(),
      updated_at: pastDate(),
    })
  );
});

test("Encadreurs: allows direct ACTIF onboarding, self-CRUD, availability toggles, and strict isolation", async () => {
  const enc1Db = testEnv.authenticatedContext(ENC1_UID, { email: "enc1@gouasso.app", email_verified: true }).firestore();
  const enc2Db = testEnv.authenticatedContext(ENC2_UID, { email: "enc2@gouasso.app", email_verified: true }).firestore();
  const created = pastDate();

  // Reject creating as EN_ATTENTE or SUSPENDU
  await assertFails(
    enc1Db.collection("encadreurs").doc(ENC1_UID).set({
      nom: "Koné",
      prenom: "Awa",
      email: "enc1@gouasso.app",
      statut: "EN_ATTENTE",
      matieres: ["Maths"],
      niveaux: ["3ème"],
      created_at: created,
      updated_at: created,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    enc1Db.collection("encadreurs").doc(ENC1_UID).set({
      nom: "Koné",
      prenom: "Awa",
      email: "enc1@gouasso.app",
      statut: "ACTIF",
      matieres: ["Maths"],
      niveaux: ["3ème"],
      created_at: futureDate(),
      updated_at: created,
    })
  );

  // Reject redundant @DocumentId `id` field
  await assertFails(
    enc1Db.collection("encadreurs").doc(ENC1_UID).set({
      id: ENC1_UID,
      nom: "Koné",
      prenom: "Awa",
      email: "enc1@gouasso.app",
      statut: "ACTIF",
      matieres: ["Maths"],
      niveaux: ["3ème"],
      created_at: created,
      updated_at: created,
    })
  );

  // Valid direct create ACTIF
  await assertSucceeds(
    enc1Db.collection("encadreurs").doc(ENC1_UID).set({
      nom: "Koné",
      prenom: "Awa",
      email: "enc1@gouasso.app",
      statut: "ACTIF",
      matieres: ["Mathématiques"],
      niveaux: ["3ème"],
      created_at: created,
      updated_at: created,
    })
  );

  // Owner can read and update profile fields (nom, matieres, niveaux, photo_url, availability)
  await assertSucceeds(enc1Db.collection("encadreurs").doc(ENC1_UID).get());
  await assertSucceeds(
    enc1Db.collection("encadreurs").doc(ENC1_UID).update({
      photo_url: "https://example.com/avatar.jpg",
      matieres: ["Mathématiques", "Physique-Chimie"],
      statut: "EN_CONGE",
      updated_at: pastDate(300),
    })
  );

  // Cannot self-set SUSPENDU
  await assertFails(
    enc1Db.collection("encadreurs").doc(ENC1_UID).update({
      statut: "SUSPENDU",
      updated_at: pastDate(200),
    })
  );

  // Cross-user get, update, and list must fail
  await assertFails(enc2Db.collection("encadreurs").doc(ENC1_UID).get());
  await assertFails(enc2Db.collection("encadreurs").get());
  await assertFails(
    enc2Db.collection("encadreurs").doc(ENC1_UID).update({
      nom: "Hack",
      updated_at: pastDate(100),
    })
  );
});

test("Admin collection removed & Financial ledgers block client writes completely", async () => {
  await seedEncadreur(ENC1_UID, "ACTIF");
  const enc1Db = testEnv.authenticatedContext(ENC1_UID).firestore();
  const enc2Db = testEnv.authenticatedContext(ENC2_UID).firestore();

  // admin_users locked by default catch-all
  await assertFails(enc1Db.collection("admin_users").doc(ENC1_UID).get());
  await assertFails(
    enc1Db.collection("admin_users").doc(ENC1_UID).set({
      email: "enc1@gouasso.app",
      is_active: true,
      created_at: pastDate(),
    })
  );

  await assertFails(
    enc1Db.collection("transactions").doc("tx_1").set({
      encadreur_id: ENC1_UID,
      libelle: "Fake gain",
      montant: 50000,
      devise: "FCFA",
      statut: "PAYE",
      date_transaction: pastDate(),
      created_at: pastDate(),
    })
  );

  await assertFails(
    enc1Db.collection("retraits").doc("ret_1").set({
      encadreur_id: ENC1_UID,
      idempotency_key: "k1",
      reference: "RET-1",
      montant_demande: 5000,
      frais: 0,
      montant_net: 5000,
      devise: "FCFA",
      moyen_retrait: "ORANGE_MONEY",
      coordonnees_destinataire: "+2250700000000",
      statut: "REUSSI",
      mode_paiement: "SIMULATION",
      est_simulation: true,
      created_at: pastDate(),
      updated_at: pastDate(),
    })
  );

  await assertFails(enc1Db.collection("session_otps").doc("sess_1").get());
  await assertFails(enc1Db.collection("session_otps").doc("sess_1").set({ code_hash: "abc" }));

  // Seed transaction and check filtered query vs cross-user access
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("transactions").doc("tx_valid").set({
      encadreur_id: ENC1_UID,
      libelle: "Séance validée",
      montant: 10000,
      devise: "FCFA",
      statut: "PAYE",
      date_transaction: pastDate(),
      created_at: pastDate(),
    });
  });

  await assertSucceeds(enc1Db.collection("transactions").where("encadreur_id", "==", ENC1_UID).get());
  await assertFails(enc2Db.collection("transactions").doc("tx_valid").get());
  await assertFails(enc2Db.collection("transactions").get());
});

test("Offres & Candidatures: encadreur apply, edit motivation, cancel EN_ATTENTE, and strict status isolation", async () => {
  await seedFamille(FAM1_UID, "ACTIF");
  await seedFamille(FAM2_UID, "ACTIF");
  await seedEncadreur(ENC1_UID, "INACTIF");
  await seedEncadreur(ENC2_UID, "ACTIF");

  const fam1Db = testEnv.authenticatedContext(FAM1_UID).firestore();
  const fam2Db = testEnv.authenticatedContext(FAM2_UID).firestore();
  const enc1Db = testEnv.authenticatedContext(ENC1_UID).firestore();
  const enc2Db = testEnv.authenticatedContext(ENC2_UID).firestore();

  // Encadreur cannot create an offer
  await assertFails(
    enc2Db.collection("offres_familles").doc("off_hack").set({
      famille_id: ENC2_UID,
      titre: "Offre pirate",
      description: "Desc",
      besoins: "Besoins",
      niveau_scolaire: "3ème",
      matieres: ["Maths"],
      localisation: "Abidjan",
      disponibles_souhaitees: "Soir",
      statut: "DISPONIBLE",
      created_at: pastDate(),
      updated_at: pastDate(),
    })
  );

  // Active family creates two offers
  await assertSucceeds(
    fam1Db.collection("offres_familles").doc("off_1").set({
      famille_id: FAM1_UID,
      titre: "Soutien Maths 3ème",
      description: "Préparation BEPC",
      besoins: "Algèbre et géométrie",
      niveau_scolaire: "3ème",
      matieres: ["Mathématiques"],
      localisation: "Cocody",
      disponibles_souhaitees: "Mercredi et samedi",
      remuneration_proposee: 15000,
      statut: "DISPONIBLE",
      created_at: pastDate(),
      updated_at: pastDate(),
    })
  );
  await assertSucceeds(
    fam1Db.collection("offres_familles").doc("off_2").set({
      famille_id: FAM1_UID,
      titre: "Soutien Physique",
      description: "Révisions",
      besoins: "Mécanique",
      niveau_scolaire: "2nde",
      matieres: ["Physique-Chimie"],
      localisation: "Plateau",
      disponibles_souhaitees: "Samedi",
      statut: "DISPONIBLE",
      created_at: pastDate(),
      updated_at: pastDate(),
    })
  );

  // Authenticated users can list available offers
  await assertSucceeds(enc1Db.collection("offres_familles").where("statut", "==", "DISPONIBLE").get());

  // Non-ACTIF encadreur cannot apply
  await assertFails(
    enc1Db.collection("candidatures").doc(`off_1_${ENC1_UID}`).set({
      offre_id: "off_1",
      encadreur_id: ENC1_UID,
      famille_id: FAM1_UID,
      statut: "EN_ATTENTE",
      motivation: "Motivé",
      created_at: pastDate(),
      updated_at: pastDate(),
    })
  );

  // ACTIF encadreur applies with deterministic ID
  await assertSucceeds(
    enc2Db.collection("candidatures").doc(`off_1_${ENC2_UID}`).set({
      offre_id: "off_1",
      encadreur_id: ENC2_UID,
      famille_id: FAM1_UID,
      statut: "EN_ATTENTE",
      motivation: "5 ans d'expérience",
      created_at: pastDate(),
      updated_at: pastDate(),
    })
  );
  await assertSucceeds(
    enc2Db.collection("candidatures").doc(`off_2_${ENC2_UID}`).set({
      offre_id: "off_2",
      encadreur_id: ENC2_UID,
      famille_id: FAM1_UID,
      statut: "EN_ATTENTE",
      motivation: "Initial",
      created_at: pastDate(),
      updated_at: pastDate(),
    })
  );

  // Encadreur CAN update motivation while EN_ATTENTE
  await assertSucceeds(
    enc2Db.collection("candidatures").doc(`off_1_${ENC2_UID}`).update({
      motivation: "7 ans d'expérience avec suivi BEPC",
      updated_at: pastDate(500),
    })
  );

  // Encadreur CAN cancel/delete pending candidature
  await assertSucceeds(
    enc2Db.collection("candidatures").doc(`off_2_${ENC2_UID}`).delete()
  );

  // Encadreur cannot self-accept; other family cannot accept; owner family CAN accept
  await assertFails(
    enc2Db.collection("candidatures").doc(`off_1_${ENC2_UID}`).update({
      statut: "ACCEPTEE",
      updated_at: pastDate(400),
    })
  );
  await assertFails(
    fam2Db.collection("candidatures").doc(`off_1_${ENC2_UID}`).update({
      statut: "ACCEPTEE",
      updated_at: pastDate(400),
    })
  );
  await assertSucceeds(
    fam1Db.collection("candidatures").doc(`off_1_${ENC2_UID}`).update({
      statut: "ACCEPTEE",
      updated_at: pastDate(400),
    })
  );

  // Once ACCEPTEE, encadreur can no longer edit motivation or delete
  await assertFails(
    enc2Db.collection("candidatures").doc(`off_1_${ENC2_UID}`).update({
      motivation: "Modif tardive",
      updated_at: pastDate(300),
    })
  );
  await assertFails(
    enc2Db.collection("candidatures").doc(`off_1_${ENC2_UID}`).delete()
  );

  // Filtered candidature queries succeed; unfiltered fail
  await assertSucceeds(enc2Db.collection("candidatures").where("encadreur_id", "==", ENC2_UID).get());
  await assertSucceeds(fam1Db.collection("candidatures").where("famille_id", "==", FAM1_UID).get());
  await assertFails(enc2Db.collection("candidatures").get());
});

test("Plannings, Notifications, Tarifs & Sessions enforce strict ownership and bounds", async () => {
  await seedFamille(FAM1_UID, "ACTIF");
  await seedEncadreur(ENC1_UID, "ACTIF");

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("candidatures").doc(`off_1_${ENC1_UID}`).set({
      offre_id: "off_1",
      encadreur_id: ENC1_UID,
      famille_id: FAM1_UID,
      statut: "ACCEPTEE",
      created_at: pastDate(),
      updated_at: pastDate(),
    });
    await ctx.firestore().collection("notifications").doc("notif_1").set({
      encadreur_id: ENC1_UID,
      titre: "Candidature acceptée",
      message: "Félicitations",
      type: "OFFRE",
      est_lue: false,
      created_at: pastDate(),
      updated_at: pastDate(),
    });
    await ctx.firestore().collection("sessions").doc("sess_1").set({
      encadreur_id: ENC1_UID,
      famille_id: FAM1_UID,
      nom_enfant: "Paul",
      matiere: "Mathématiques",
      date_session: "2026-12-18",
      heure_debut: "15:00",
      heure_fin: "17:00",
      statut: "RESUME_SOUMIS",
      created_at: pastDate(),
      updated_at: pastDate(),
    });
  });

  const enc1Db = testEnv.authenticatedContext(ENC1_UID).firestore();
  const fam1Db = testEnv.authenticatedContext(FAM1_UID).firestore();
  const enc2Db = testEnv.authenticatedContext(ENC2_UID).firestore();

  // Valid planning creation, update, and delete
  const plCreated = pastDate();
  await assertSucceeds(
    enc1Db.collection("plannings").doc("pl_1").set({
      encadreur_id: ENC1_UID,
      candidature_id: `off_1_${ENC1_UID}`,
      famille_id: FAM1_UID,
      nom_enfant: "Paul",
      matiere: "Mathématiques",
      jour_semaine: 3,
      heure_debut: "15:00",
      heure_fin: "17:00",
      lieu: "Domicile famille",
      est_actif: true,
      created_at: plCreated,
      updated_at: plCreated,
    })
  );
  await assertSucceeds(
    enc1Db.collection("plannings").doc("pl_1").update({
      jour_semaine: 4,
      est_actif: false,
      updated_at: pastDate(200),
    })
  );
  await assertSucceeds(enc1Db.collection("plannings").doc("pl_1").delete());

  // Reject planning with invalid time range
  await assertFails(
    enc1Db.collection("plannings").doc("pl_bad_time").set({
      encadreur_id: ENC1_UID,
      candidature_id: `off_1_${ENC1_UID}`,
      famille_id: FAM1_UID,
      nom_enfant: "Paul",
      matiere: "Mathématiques",
      jour_semaine: 3,
      heure_debut: "17:00",
      heure_fin: "15:00",
      lieu: "Domicile famille",
      est_actif: true,
      created_at: pastDate(),
      updated_at: pastDate(),
    })
  );

  // Notification: mark est_lue & delete by owner allowed; cross-user delete & title edit denied
  await assertSucceeds(
    enc1Db.collection("notifications").doc("notif_1").update({
      est_lue: true,
      updated_at: pastDate(200),
    })
  );
  await assertFails(
    enc1Db.collection("notifications").doc("notif_1").update({
      titre: "Piraté",
      updated_at: pastDate(200),
    })
  );
  await assertFails(enc2Db.collection("notifications").doc("notif_1").delete());
  await assertSucceeds(enc1Db.collection("notifications").doc("notif_1").delete());

  // Tarif: encadreur CRUD with positive rate succeeds; <= 0 fails
  await assertSucceeds(
    enc1Db.collection("tarifs").doc("tarif_1").set({
      encadreur_id: ENC1_UID,
      matiere: "Mathématiques",
      niveau_scolaire: "3ème",
      montant_horaire: 5000,
      devise: "FCFA",
      est_actif: true,
      created_at: pastDate(),
      updated_at: pastDate(),
    })
  );
  await assertSucceeds(enc1Db.collection("tarifs").doc("tarif_1").delete());
  await assertFails(
    enc1Db.collection("tarifs").doc("tarif_zero").set({
      encadreur_id: ENC1_UID,
      matiere: "Maths",
      niveau_scolaire: "3ème",
      montant_horaire: 0,
      devise: "FCFA",
      est_actif: true,
      created_at: pastDate(),
      updated_at: pastDate(),
    })
  );

  // Sessions: participant reads succeed; non-participant fails; client writes fail
  await assertSucceeds(enc1Db.collection("sessions").where("encadreur_id", "==", ENC1_UID).get());
  await assertSucceeds(fam1Db.collection("sessions").where("famille_id", "==", FAM1_UID).get());
  await assertFails(enc2Db.collection("sessions").doc("sess_1").get());
  await assertFails(
    enc1Db.collection("sessions").doc("sess_1").update({
      statut: "VALIDEE",
      updated_at: pastDate(100),
    })
  );
});
