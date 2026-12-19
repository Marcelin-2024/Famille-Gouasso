# Gouasso — Espace Encadreur

Application Android native développée pour les répétiteurs et encadreurs à domicile, connectée à un backend **Supabase** (PostgreSQL, Auth, Postgrest, Fonctions RPC) et architecturée selon les principes de la **Clean Architecture** (Data, Domain, Presentation) avec Jetpack Compose (Material Design 3), Hilt et Kotlin Coroutines/Flow.

---

## 🏗️ Architecture du Projet

Le projet respecte strictement le découpage en 3 couches :

1. **`data/`** :
   - Gestion de la communication avec Supabase (`SupabaseClientManager`).
   - DTOs sérialisables (`kotlinx.serialization`).
   - Mappers entre objets distants et modèles métier.
   - Implémentations des Repositories (`EncadreurRepositoryImpl`, `OffreFamilleRepositoryImpl`, `PlanningRepositoryImpl`, `SessionRepositoryImpl`, `NotificationRepositoryImpl`).

2. **`domain/`** :
   - Modèles métier indépendants du framework Android.
   - Interfaces des Repositories.
   - **Use Cases** contenant les règles métier et la validation des entrées (ex: `CreatePlanningUseCase`, `SubmitSessionSummaryUseCase`, `ValidateSessionOtpUseCase`).

3. **`presentation/`** :
   - Écrans Jetpack Compose Material 3 (`HomeScreen`, `OffresScreen`, `PlanningScreen`, `AddPlanningScreen`, `EncadreurProfileScreen`, `NotificationScreen`, `SessionSummaryScreen`, `SessionOtpScreen`).
   - ViewModels gérant les états d'interface (`StateFlow`).
   - Navigation Compose & état global (`GouassoAppState`, `GouassoNavGraph`).

---

## 🔒 Sécurité et Flux OTP

- **Row Level Security (RLS)** : Activée sur l'ensemble des tables PostgreSQL pour garantir l'isolation stricte des données entre encadreurs (`auth.uid() = encadreur_id`).
- **Validation OTP sécurisée (côté serveur)** :
  - Les codes OTP générés pour les sessions sont stockés sous forme de hachage SHA-256 dans la table `session_otps`.
  - La table `session_otps` est inaccessible directement par les clients (bloquée par RLS).
  - La validation s'effectue de manière atomique et transactionnelle via la fonction RPC PostgreSQL `validate_session_otp` (contrôle d'expiration à 15 minutes, limitation à 5 tentatives, usage unique et mise à jour de la session à `VALIDEE`).

---

## ⚙️ Configuration de Supabase

1. Créez un projet sur [Supabase](https://supabase.com).
2. Exécutez le script de migration SQL fourni dans [20260301000000_gouasso_schema.sql](file:///C:/Users/DIGIFEMMES-22LAB102/AndroidStudioProjects/Gouasso/supabase/migrations/20260301000000_gouasso_schema.sql) dans l'éditeur SQL de votre projet Supabase.
3. Récupérez votre **Supabase URL** et votre **Anon Key** publique depuis les paramètres API de votre tableau de bord Supabase.
4. Mettez à jour les constantes `SUPABASE_URL` et `SUPABASE_ANON_KEY` dans [SupabaseClient.kt](file:///C:/Users/DIGIFEMMES-22LAB102/AndroidStudioProjects/Gouasso/app/src/main/java/com/gouasso/app/data/remote/SupabaseClient.kt).

---

## 🚀 Compilation et Lancement

1. Ouvrez le projet dans **Android Studio** (Koala / Jellyfish ou version récente).
2. Synchronisez le projet avec Gradle (`File > Sync Project with Gradle Files`).
3. Lancez les tests unitaires :
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
4. Compilez et installez l'application sur un émulateur ou un appareil physique (Android 8.0 / API 27 min) :
   ```bash
   ./gradlew :app:assembleDebug
   ```
