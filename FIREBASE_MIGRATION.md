# Migration Définitive de Gouasso : Supabase → Firebase

Ce document décrit l'architecture Firebase complète de **Gouasso** (`com.gouasso.app`) après suppression définitive de Supabase, ainsi que les étapes de déploiement et de migration des données.

---

## 1. Ressources Firebase Provisionnées

- **Projet Firebase** : `gen-lang-client-0738724026`
- **Base Cloud Firestore (nommée)** : `ai-studio-android-gouasso-90fc5c6e-01bc-4388-ac1a-7efef19d1d96`
- **Configuration Android** : `app/google-services.json` et `app/src/main/res/values/firebase_applet_config.xml`

---

## 2. Authentification

- L'application Android utilise **Firebase Authentication** avec **Google Sign-In via Jetpack Credential Manager** (`FirebaseAuthManager`, `GoogleSignInHelper`, `FirebaseAuthRepositoryImpl`).
- `R.string.default_web_client_id` est injecté automatiquement depuis `app/google-services.json`.
- **Aucune authentification anonyme (`signInAnonymously`)** ni de clé API en dur n'est présente dans l'application.
- Si vous souhaitez activer ultérieurement Email/Mot de passe côté console Firebase (*Authentication → Sign-in method*), vous pouvez l'activer manuellement sans modifier les règles de sécurité Firestore.

---

## 3. Structure Cloud Firestore (13 Collections)

| Collection | Clé primaire | Accès client | Opérations sensibles (Cloud Functions) |
|---|---|---|---|
| `encadreurs` | `uid` | Lecture propre / Admin ; création initiale `EN_ATTENTE` ; auto-transitions limitées (`ACTIF`/`INACTIF`/`EN_CONGE`) | Validation, suspension et réactivation admin |
| `familles` | `uid` | Lecture propre / Admin ; création/mise à jour propre (`ACTIF`) | Lookup e-mail OTP |
| `admin_users` | `uid` | Lecture propre uniquement | Attribution/révocation rôle admin |
| `offres_familles` | auto ID | Lecture authentifiée (hors suspendus) ; CRUD par `famille_id` actif | — |
| `candidatures` | `{offreId}_{encadreurId}` | Création par encadreur `ACTIF` ; lecture encadreur / `famille_id` | Décision `ACCEPTEE`/`REFUSEE` + notification |
| `plannings` | auto ID | CRUD par encadreur `ACTIF` lié à candidature `ACCEPTEE` ; lecture `famille_id` | — |
| `sessions` | auto ID | Lecture encadreur / `famille_id` / Admin ; écriture bloquée côté client | `createSessionFromPlanning`, `startSessionWithGps`, `endSession`, `submitSessionBilan` |
| `session_otps` | `{sessionId}` | Totalement inaccessible côté client (`allow read, write: if false`) | `sendSessionOtp` (Resend), `validateSessionOtp` |
| `notifications` | auto ID | Lecture par `encadreur_id` ; mise à jour limitée à `est_lue` | Création système côté serveur |
| `tarifs` | auto ID | CRUD par `encadreur_id` propriétaire | Lecture lors de la validation OTP |
| `transactions` | auto / `session_{id}` | Lecture seule par `encadreur_id` | Création atomique à la validation OTP |
| `retraits` | `{uid}_{idempotencyKey}` | Lecture seule par `encadreur_id` | `getEncadreurWalletSummary`, `requestWithdrawal`, `cancelWithdrawal`, `simulateWithdrawalTransition` |
| `wallet_ledger_events` | auto ID | Lecture seule par `encadreur_id` | Journal immuable créé dans les transactions retrait |

---

## 4. Déploiement Cloud Functions v2, Règles & Index

### Prérequis
1. Passer le projet Firebase en plan **Blaze** (requis pour Cloud Functions v2 et appels sortants vers Resend).
2. Installer la Firebase CLI (`npm install -g firebase-tools`) et vous connecter (`firebase login`).

### Déploiement pas à pas
```bash
# 1. Installer les dépendances des Cloud Functions
cd functions
npm install
npm run build
cd ..

# 2. Configurer le secret RESEND_API_KEY dans Firebase Secret Manager
firebase functions:secrets:set RESEND_API_KEY --project gen-lang-client-0738724026

# 3. Déployer les règles, les index composites et toutes les Cloud Functions
firebase deploy --only firestore:rules,firestore:indexes,functions --project gen-lang-client-0738724026
```

*(Optionnel)* Si vous avez un domaine vérifié chez Resend, définissez `RESEND_FROM_EMAIL` dans `functions/.env`.

---

## 5. Migration Non Destructive des Données Existantes Supabase → Firebase

Si vous devez transférer des utilisateurs ou données historiques depuis votre ancien projet Supabase :

```bash
cd migration
npm install

# Étape A : Export en lecture seule depuis Supabase (sans rien modifier ni supprimer sur Supabase)
export SUPABASE_URL="https://votre-projet.supabase.co"
export SUPABASE_SERVICE_ROLE_KEY="votre-service-role-key"
npm run export

# Étape B : Import dans Firebase Auth + Cloud Firestore (base nommée)
export GOOGLE_APPLICATION_CREDENTIALS="/chemin/vers/firebase-service-account.json"
npm run import

# Étape C : Contrôle d'intégrité (comptages + parité des soldes)
npm run verify
```

---

## 6. Vérification Locale (Règles & Android)

- **Tests des règles Firestore** (émulateur port `8085`) :
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
- **Compilation & Tests Android** :
  ```bash
  ./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
  ```
