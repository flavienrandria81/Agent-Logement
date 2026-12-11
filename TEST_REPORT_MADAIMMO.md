# MadaImmo — Rapport d'Exécution des Tests et Compilations

Date d'exécution : 2026-12-11  
Environnement d'exécution : Conteneur Linux CI (sans démon Docker ni appareil Android/émulateur attaché ; aucun envoi réseau réel vers SMTP, Mapi SMS ou FCM).

---

## 1. Résumé global vérifié (JUnit XML & Gradle)

| Module / Commande | Total XML | Passés | Ignorés (`skipped`) | Échecs | Erreurs | Statut |
|---|---:|---:|---:|---:|---:|---|
| `./gradlew :backend:test --rerun-tasks --no-daemon --max-workers=2 --console=plain` | **35** | **30** | **5** | **0** | **0** | **BUILD SUCCESSFUL** |
| `./gradlew :app:testDebugUnitTest --rerun-tasks --no-daemon --max-workers=2 --console=plain` | **158** | **158** | **0** | **0** | **0** | **BUILD SUCCESSFUL** |
| **Total combiné** | **193** | **188** | **5** | **0** | **0** | **188/188 exécutés passés** |

> **Transparence stricte** : les **5 tests Testcontainers PostgreSQL** sont explicitement marqués **`skipped`** faute de démon Docker dans l'environnement d'exécution courant. Ils doivent être exécutés sous Windows/Linux avec Docker actif.

---

## 2. Détail des suites Backend (`backend/build/test-results/test/*.xml`)

| Suite de tests | Total | Passés | Ignorés | Échecs | Erreurs | Motif si ignoré |
|---|---:|---:|---:|---:|---:|---|
| `com.madaimmo.backend.BackendApiContractTest` | 6 | 6 | 0 | 0 | 0 | — |
| `com.madaimmo.backend.ProductionReadinessSecurityTest` | 4 | 4 | 0 | 0 | 0 | — |
| `com.madaimmo.backend.SchemaParityAndMigrationStructureTest` | 5 | 5 | 0 | 0 | 0 | — |
| `com.madaimmo.backend.SecurityAndWorkflowRegressionTest` | 4 | 4 | 0 | 0 | 0 | — |
| `com.madaimmo.backend.ServerBootstrapTest` | 4 | 4 | 0 | 0 | 0 | — |
| `com.madaimmo.backend.messaging.MessagingServicesAndRoutesTest` | 7 | 7 | 0 | 0 | 0 | — |
| `com.madaimmo.backend.PostgresApiEndToEndTest` | 1 | 0 | **1** | 0 | 0 | Docker requis (`disabledWithoutDocker = true`) |
| `com.madaimmo.backend.PostgresFlywayIntegrationTest` | 1 | 0 | **1** | 0 | 0 | Docker requis (`disabledWithoutDocker = true`) |
| `com.madaimmo.backend.PostgresSchemaIntegrityTest` | 3 | 0 | **3** | 0 | 0 | Docker requis (`disabledWithoutDocker = true`) |

---

## 3. Détail des suites Android (`app/build/test-results/testDebugUnitTest/*.xml`)

| Suite de tests | Total | Passés | Ignorés | Échecs | Erreurs | Couverture principale |
|---|---:|---:|---:|---:|---:|---|
| `com.example.DashboardAnalyticsIntegrationTest` | 4 | 4 | 0 | 0 | 0 | Tableaux de bord & analytics par rôle |
| `com.example.DatabaseModuleTest` | 3 | 3 | 0 | 0 | 0 | Seed & contraintes Room v16 |
| `com.example.ExampleUnitTest` | 1 | 1 | 0 | 0 | 0 | Test unitaire de base |
| `com.example.ExtensionModulesTest` | 5 | 5 | 0 | 0 | 0 | Contrats, échéances, paiements, quittances, commissions |
| `com.example.FullArchitectureIntegrationTest` | 37 | 37 | 0 | 0 | 0 | Parcours complet USER, OWNER, AGENT, ADMIN |
| `com.example.FunctionalScenariosTest` | 25 | 25 | 0 | 0 | 0 | Scénarios fonctionnels & modération |
| `com.example.GeographicSearchAndAutocompleteTest` | 8 | 8 | 0 | 0 | 0 | Recherche hiérarchique Madagascar & coordonnées |
| `com.example.LegalDossierModuleTest` | 6 | 6 | 0 | 0 | 0 | Dossiers juridiques, KYC & historique |
| `com.example.MadagascarGeographyCompletenessTest` | 3 | 3 | 0 | 0 | 0 | Référentiel géographique Madagascar |
| `com.example.MessageManagementTest` | 6 | 6 | 0 | 0 | 0 | Messagerie & édition/suppression |
| `com.example.MigrationAndSyncIntegrationTest` | 5 | 5 | 0 | 0 | 0 | Migration Room `15 -> 16` & métadonnées sync |
| `com.example.ProductionReadinessClientTest` | **9** | **9** | 0 | 0 | 0 | PBKDF2, 401 refresh, upload `file:`, report visite, FCM hors ligne multi-compte, rejeu offline demandes/visites/archives/contrats/échéances/paiements |
| `com.example.PropertyLifecycleArchiveTest` | 7 | 7 | 0 | 0 | 0 | Archivage & réactivation de biens |
| `com.example.PropertyListingRoomTest` | 4 | 4 | 0 | 0 | 0 | Requêtes & DAO Room |
| `com.example.PropertyRepositoryTest` | 8 | 8 | 0 | 0 | 0 | Règles métier `PropertyRepository` |
| `com.example.PropertyStatusAndCategoriesTest` | 12 | 12 | 0 | 0 | 0 | Filtres, catégories & transitions de statut |
| `com.example.PublicListingsPublicationAndDisplayTest` | 15 | 15 | 0 | 0 | 0 | Visibilité catalogue public |

---

## 4. Livrables compilés & vérifications de signature

| Tâche Gradle | Résultat | Fichier produit | Taille exacte | Signature vérifiée (`apksigner` / `jarsigner`) |
|---|---|---|---:|---|
| `./gradlew clean` | BUILD SUCCESSFUL | — | — | — |
| `./gradlew :backend:installDist` | BUILD SUCCESSFUL | `backend/build/install/backend/lib/backend-0.1.0.jar` | `1 634 043` o | N/A |
| `./gradlew :app:assembleDebug` | BUILD SUCCESSFUL | `app/build/outputs/apk/debug/app-debug.apk` | `30 234 865` o | **SIGNÉ Debug** (`CN=Android Debug`, SHA-256 `763d8f...1f3dd`) |
| `./gradlew :app:assembleRelease` | BUILD SUCCESSFUL | `app/build/outputs/apk/release/app-release-unsigned.apk` | `7 161 874` o | **NON SIGNÉ** (`DOES NOT VERIFY / Missing META-INF/MANIFEST.MF`) |
| `./gradlew :app:bundleRelease` | BUILD SUCCESSFUL | `app/build/outputs/bundle/release/app-release.aab` | `12 217 470` o | **NON SIGNÉ** (`no manifest. jar is unsigned.`) |

Vérification de surcharge d'identifiant : `./gradlew :app:processDebugManifest -PMADAIMMO_APPLICATION_ID=mg.madaimmo.app --dry-run` → `BUILD SUCCESSFUL`.

---

## 5. Plan de tests manuels à exécuter sur poste Windows + appareil réel

1. **Docker + PostgreSQL 16 (`.\gradlew.bat :backend:test --rerun-tasks --console=plain`)** :
   - Vérifier que les **5 tests Testcontainers** passent (`35/35 passed, 0 skipped`).
2. **Déploiement local Docker Compose (`docker compose up -d --build`)** :
   - Confirmer `/api/v1/health` HTTP `200`, `flywayVersion="8"`, `44` tables + `3` vues dans PostgreSQL.
3. **Providers réels (SMTP, Mapi SMS, FCM Push)** :
   - Enregistrer un utilisateur sur appareil Android réel (avec `app/google-services.json` et `POST_NOTIFICATIONS` autorisé).
   - Tester réception réelle d'OTP par email SMTP et SMS Mapi Madagascar, puis réception Push FCM sur demande de visite / message / paiement.
4. **Tests offline-first bout-en-bout sur téléphone réel (`adb reverse` ou Wi-Fi TLS)** :
   - Activer le mode avion -> créer une annonce avec photo locale, accepter une demande, reporter une visite, créer un contrat + déclarer un paiement -> couper le mode avion -> vérifier la synchronisation sur PostgreSQL sans doublon ni boucle d'erreur.
   - Se déconnecter en mode avion -> se reconnecter avec un second compte -> vérifier dans `notification_delivery_logs` / `user_fcm_tokens` que l'ancien compte n'a plus le token actif et que le nouveau compte reçoit bien ses propres notifications.
5. **Release signée** :
   - Générer la Release avec `MADAIMMO_RELEASE_KEYSTORE_*` et vérifier `apksigner verify --print-certs` + `jarsigner -verify`.
