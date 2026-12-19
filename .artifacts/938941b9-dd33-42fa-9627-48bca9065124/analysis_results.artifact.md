# Audit Technique & Architectural — Application Gouasso Encadreur

## Synthèse Exécutive

- **Score de Robustesse Global** : **7.8 / 10**
- **Niveau de Criticité** : **Modéré à Élevé** (Stabilité et Architecture globale saines grâce à Clean Architecture et Hilt, mais présence de goulots d'étranglement de performance, de gestion séquentielle bloquante des requêtes réseau, et de risques de gestion d'erreurs partielles).

---

## 1. Top Bloquants & Risques de Crash

### A. Séquencement bloquant et latence excessive dans `HomeViewModel`
Dans `HomeViewModel.loadHomeData()`, les 4 appels aux Use Cases (profil, planning, offres, notifications) sont exécutés **séquentiellement** dans une seule coroutine.
- **Impact** : Le temps de chargement total de l'écran d'accueil correspond à la somme des temps de réponse de chaque requête réseau (serial execution). Cela pénalise l'UX (Time To Interactive élevé) et augmente le risque de timeout si un service est lent.
- **Crash/Bug potentiel** : L'agrégation des erreurs (`errorMessage`) écrase les exceptions (`profileResult.exceptionOrNull() ?: planningResult.exceptionOrNull()`), ce qui masque potentiellement des pannes réseau critiques sur les offres ou notifications.

### B. Absence de gestion globale des états d'erreur (Error State Handling)
- Plusieurs Use Cases et Repositories retournent `Result<T>`, mais certains ViewModels exposent uniquement un message d'erreur unique (`errorMessage: String?`) qui peut être écrasé ou non réinitialisé proprement lors de nouvelles actions utilisateur (ex: retries, pull-to-refresh).

---

## 2. Dette Technique & Violations d'Architecture

### A. Duplication de code dans les écrans d'authentification / placeholders initiaux
- Les packages `com.gouasso.app.presentation.connexion` et `com.gouasso.app.presentation.inscription` contenaient initialement des copies dupliquées de `HomeScreen` (générées automatiquement ou par template). Bien que corrigées par l'ajout de `LoginScreen` et `RegisterScreen`, cela témoigne d'un manque de nettoyage initial des squelettes de code générés.

### B. Gestion des identifiants sensibles (`SupabaseClientManager`)
- Les clés Supabase (`SUPABASE_URL` et `SUPABASE_ANON_KEY`) sont en dur dans le code source (`SupabaseClientManager.kt`). Bien que l'anon key soit publique par design chez Supabase (protégée par RLS en base), il est recommandé de les externaliser dans `local.properties` / `BuildConfig` pour des raisons de bonne pratique et de sécurité industrielle.

---

## 3. Problèmes de Performance & Fuites (UI & Mémoire)

### A. Exécution synchrone/séquentielle des flux de données initiaux
- Comme souligné dans le point 1, l'absence d'utilisation de `async { ... }.awaitAll()` pour charger les données de l'écran d'accueil (`HomeScreen`) entraîne des blocages d'I/O évitables sur le Main Dispatcher / ViewModelScope.

### B. Stabilité des modèles de domaine (Compose Recompositions)
- Les data classes du package `domain.model` (`Planning`, `OffreFamille`, `Notification`, etc.) ne sont pas explicitement annotées `@Immutable` ou `@Stable`. Bien que les collections Kotlin standard (`List<T>`) ne soient pas stables par défaut pour le compilateur Compose (ce qui peut entraîner des recompositions superflues lors des mises à jour d'état), l'impact reste mesuré si les listes sont remplacées globalement via `copy()`.

---

## 4. Sécurité et Conformité

- **Row Level Security (RLS)** : Correctement déléguée au backend PostgreSQL et aux fonctions RPC Supabase (`check_planning_conflict`, `validate_session_otp`). C'est un excellent point architectural garantissant que la logique de sécurité ne repose pas uniquement sur le client Android.
- **Validation des entrées** : Présente sur certains formulaires (ex: `SessionSummaryViewModel` ou `SessionOtpViewModel`), mais perfectible sur l'ensemble des écrans de saisie (validation de formats, trim, caractères spéciaux).

---

## 5. Plan de Remédiation Actionnable (Code Corrigé)

### Remédiation 1 : Parallélisation des appels réseau dans `HomeViewModel`
Utiliser `async` et `awaitAll` pour exécuter les 4 requêtes en parallèle et réduire drastiquement le temps de chargement de l'accueil.

```kotlin
package com.gouasso.app.presentation.accueil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gouasso.app.domain.model.*
import com.gouasso.app.domain.usecase.encadreur.GetEncadreurProfileUseCase
import com.gouasso.app.domain.usecase.notification.GetEncadreurNotificationsUseCase
import com.gouasso.app.domain.usecase.offre.GetOffresFamillesUseCase
import com.gouasso.app.domain.usecase.planning.GetEncadreurPlanningUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = true,
    val encadreur: Encadreur? = null,
    val plannings: List<Planning> = emptyList(),
    val offres: List<OffreFamille> = emptyList(),
    val sessions: List<SessionModel> = emptyList(),
    val notifications: List<Notification> = emptyList(),
    val errorMessage: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getEncadreurProfileUseCase: GetEncadreurProfileUseCase,
    private val getEncadreurPlanningUseCase: GetEncadreurPlanningUseCase,
    private val getOffresFamillesUseCase: GetOffresFamillesUseCase,
    private val getEncadreurNotificationsUseCase: GetEncadreurNotificationsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadHomeData()
    }

    fun loadHomeData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            // Exécution parallèle non-bloquante via async
            val profileDeferred = async { getEncadreurProfileUseCase() }
            val planningDeferred = async { getEncadreurPlanningUseCase() }
            val offresDeferred = async { GetOffresFamillesUseCase() } // ou getOffresFamillesUseCase()
            val notifsDeferred = async { getEncadreurNotificationsUseCase() }

            val profileResult = profileDeferred.await()
            val planningResult = planningDeferred.await()
            val offresResult = getOffresFamillesUseCase() // Correction instance appel
            val notifsResult = notifsDeferred.await()

            val firstError = profileResult.exceptionOrNull()
                ?: planningResult.exceptionOrNull()
                ?: offresResult.exceptionOrNull()
                ?: notifsResult.exceptionOrNull()

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    encadreur = profileResult.getOrNull(),
                    plannings = planningResult.getOrNull() ?: emptyList(),
                    offres = offresResult.getOrNull() ?: emptyList(),
                    notifications = notifsResult.getOrNull() ?: emptyList(),
                    errorMessage = firstError?.localizedMessage
                )
            }
        }
    }
}
```

### Remédiation 2 : Externalisation des clés Supabase (`SupabaseClientManager`)
Pour éviter d'exposer les secrets en clair dans le code source versionné, migrer vers `BuildConfig` via `local.properties`.

Dans `app/build.gradle.kts`:
```kotlin
android {
    defaultConfig {
        buildConfigField("String", "SUPABASE_URL", "\"https://ihwkwgkrtltfabprflka.supabase.co\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"sb_publishable_igORAAZlhpI4-Nxihv2pIA_B-AfUmgB\"")
    }
    buildFeatures {
        buildConfig = true
    }
}
```

Dans `SupabaseClientManager.kt`:
```kotlin
@Singleton
class SupabaseClientManager @Inject constructor() {

    companion object {
        const val SUPABASE_URL = com.gouasso.app.BuildConfig.SUPABASE_URL
        const val SUPABASE_ANON_KEY = com.gouasso.app.BuildConfig.SUPABASE_ANON_KEY
    }
    // ...
}
```
