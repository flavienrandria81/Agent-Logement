# MadaImmo — Rapport Final d'Audit, Corrections et Validation

Date : 2026-12-11  
Périmètre : Backend Ktor (`:backend`), Frontend Android Jetpack Compose / Room v16 (`:app`), Migrations Flyway `V1`–`V8`, Docker Compose & Nginx.  
Architecture préservée : Backend unique Ktor Netty + Exposed + PostgreSQL 16 + Flyway `V1`–`V8`; Client Android Kotlin + Jetpack Compose + MVVM + Room v16 + DataStore + Ktor Client + FCM.

---

## 1. Bugs et anomalies identifiés et corrigés

### A. Infrastructure, Docker Compose & Compatibilité Windows
1. **Échec du build Docker isolé sur `:backend`** (`settings.gradle.kts`) : `include(":app")` échouait lorsque seul le module `:backend` était copié dans l'image Docker.  
   - *Correction* : `include(":app")` conditionné à `if (file("app/build.gradle.kts").exists())`.
2. **Risque CRLF sur `gradlew` et scripts sous Windows** (`backend/Dockerfile`, `.gitattributes`) : Un checkout Git sous Windows sans règle LF pouvait casser `./gradlew` dans `eclipse-temurin:21-jdk-alpine` (`exec ./gradlew: not found`).  
   - *Correction* : Ajout de `.gitattributes` (LF forcé sur `gradlew`, `*.sh`, `*.sql`, `*.conf`, `*.yml`, `*.yaml`, `Dockerfile` ; CRLF sur `*.bat`, `*.ps1`) et normalisation `sed -i 's/\r$//' gradlew` + `--max-workers=2` dans `backend/Dockerfile`.
3. **Timeouts notifications et exposition réseau non alignés** (`.env.example`, `docker-compose.yml`) : `SMTP_TIMEOUT_MS` et `SMS_TIMEOUT_MS` lus par `application.conf` n'étaient pas exposés dans `.env.example` ni transmis par `docker-compose.yml`, et le port `8080` était toujours exposé sur `0.0.0.0`.  
   - *Correction* : Exposition de `SMTP_TIMEOUT_MS` et `SMS_TIMEOUT_MS` (défaut `10000`) et support de `${KTOR_BIND_IP:-0.0.0.0}:${KTOR_PORT:-8080}:8080` pour lier `127.0.0.1` en production derrière Nginx.

### B. Backend Ktor (`:backend`)
4. **Règles métier & cycle de vie des visites / demandes incomplets** (`ExposedInteractionService.kt`) :
   - `deleteInquiry` n'autorisait pas le propriétaire ni l'agent mandaté (alors que l'UI Android le permet pour les demandes traitées). Alignement effectué (`userId`, `ownerId`, `managedByAgentId`, `ADMIN`).
   - `createVisit` n'imposait pas que le bien soit `PUBLISHED` ou `RESERVED` (permettant des visites sur des biens `DRAFT`, `SOLD`, `RENTED` ou `ARCHIVED`). Correction appliquée (`ConflictException` sinon).
   - `updateVisitStatus` autorisait des transitions invalides (revenir à `PENDING`, muter une visite `COMPLETED`/`CANCELLED`/`REJECTED`, ou passer directement `PENDING -> COMPLETED`). Ajout de `validateVisitStatusTransition`.
   - `rescheduleVisit` ne bloquait pas les visites clôturées ni les conflits de créneau sur `(propertyId, requestedDate, requestedTime)` lors de la reprogrammation. Ajout de `validateVisitReschedulable` et du contrôle `slotBusy`.

### C. Frontend Android (`:app`) — Synchronisation, Réseau & Cohérence
5. **Images locales `file:` non téléversées avant synchronisation** (`SyncManager.kt`, `RealEstateRepository.kt`) :
   - Lorsqu'un bien était créé ou mis à jour avec une image locale (`file:/...` généré par `File.toURI()` ou `file:///...`), l'URL locale était envoyée au serveur au lieu d'être téléversée d'abord sur `/api/v1/media/upload`.
   - *Correction* : Détection de `startsWith("file:")` (couvrant `file:/` et `file:///`) dans `SyncManager.pushPendingProperties()` et `RealEstateRepository.uploadLocalImageUrlsIfNeeded()`, téléversement préalable vers `/api/v1/media/upload`, remplacement de l'URL locale dans Room (`PropertyImage`) et report sécurisé si hors ligne (`isConnectivityFailure`). Les URIs `content://` non résolubles ne sont plus poussées vers le serveur.
6. **Décalage `serverId` après reprogrammation de visite** (`RealEstateRepository.kt`, `InteractionDao.kt`) :
   - Le backend annule l'ancienne visite et crée une nouvelle ligne avec un nouveau `VisitDto.id` et `rescheduledFromVisitId = <ancien_id>`, mais le client conservait l'ancien `serverId` en Room.
   - *Correction* : `RealEstateRepository.rescheduleVisit` récupère le nouvel `id` renvoyé par `/api/v1/visits/{id}/reschedule` et met à jour `serverId`, `rescheduledFromVisitId` et `syncStatus = "SYNCED"`.
7. **Routes backend non câblées sur plusieurs actions du repository** (`ApiDtos.kt`, `MadaImmoApiClient.kt`, `RealEstateRepository.kt`) :
   - Ajout et câblage réel des appels backend pour `deleteInquiry`, `editMessage`, `deleteMessage`, `markConversationRead`, `createReport`, `resolveReport`, `markNotificationRead`, `markAllNotificationsRead`, `reactivateProperty`, `adminCreateUser`, `adminChangeUserRole`, `adminSetSuspended`, et `adminDeleteUser`.
8. **Gestion de session, changement de compte et nettoyage UI** (`MadaImmoApiClient.kt`, `AuthRepository.kt`, `MainViewModel.kt`) :
   - Lorsqu'un appel à `/api/v1/auth/refresh` échoue avec HTTP `401` ou `403`, `MadaImmoApiClient.tryRefreshAccessToken` purge désormais immédiatement la session invalide dans `DataStoreTokenStorage` (tout en conservant la session en cas de simple coupure réseau).
   - Lors d'une connexion sur un compte différent (`AuthRepository.login`), le curseur `lastSyncAtMillis` est réinitialisé à `0L` afin de tirer toutes les données du nouvel utilisateur.
   - `AuthRepository.register` en fallback hors ligne n'injecte plus d'URL externe Unsplash comme photo de profil (`photoUrl = ""`).
   - `MainViewModel` réinitialise l'état de navigation/édition (`_selectedPropertyId`, `_activeConversationId`, `_editingProperty`, `_editingPropertyImages`, et `_currentTab` lors du `logout()`).
   - Suppression de la méthode inutilisée `MainViewModel.triggerRentOrBuy` (0 appelant).

> **Note sur les contraintes de préservation** : Room reste strictement en **version 16** (aucune modification de schéma/entité), les migrations Flyway **V1 à V8** sont intactes, et aucune modification n'a été apportée à `debug.keystore`, `debug.keystore.base64` ni aux `signingConfigs` de `app/build.gradle.kts`.

---

## 2. Liste exacte des fichiers modifiés et créés

### Fichiers modifiés
- `/settings.gradle.kts`
- `/backend/Dockerfile`
- `/.env.example`
- `/docker-compose.yml`
- `/backend/src/main/kotlin/com/madaimmo/backend/services/ExposedInteractionService.kt`
- `/backend/src/test/kotlin/com/madaimmo/backend/SecurityAndWorkflowRegressionTest.kt`
- `/app/src/main/java/com/example/data/remote/ApiDtos.kt`
- `/app/src/main/java/com/example/data/remote/MadaImmoApiClient.kt`
- `/app/src/main/java/com/example/data/remote/SyncManager.kt`
- `/app/src/main/java/com/example/data/local/InteractionDao.kt`
- `/app/src/main/java/com/example/data/repository/RealEstateRepository.kt`
- `/app/src/main/java/com/example/data/auth/AuthRepository.kt`
- `/app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt`
- `/app/src/test/java/com/example/ExtensionModulesTest.kt`
- `/app/src/test/java/com/example/ProductionReadinessClientTest.kt`
- `/PRODUCTION_RUNBOOK.md`
- `/walkthrough.md`

### Fichiers créés
- `/.gitattributes`
- `/FINAL_AUDIT_MADAIMMO.md`

---

## 3. Commandes exactes de lancement (Windows PowerShell + Docker Compose)

Exécuter dans un terminal **PowerShell** à la racine du dépôt après installation de **Docker Desktop** et **JDK 21** :

```powershell
# 1. Préparer la configuration locale et le secret Firebase Admin (optionnel si FCM activé)
Copy-Item .env.example .env
New-Item -ItemType Directory -Force -Path .\secrets | Out-Null
# Copier votre clé JSON vers .\secrets\firebase-service-account.json
# Compléter .env avec vos vraies valeurs (POSTGRES_PASSWORD, JWT_SECRET, SMTP_*, SMS_API_KEY)

# 2. Exécuter la suite complète backend (incluant PostgreSQL 16 + Testcontainers + Flyway V1..V8)
.\gradlew.bat :backend:test --rerun-tasks --console=plain

# 3. Exécuter tous les tests unitaires / Robolectric Android
.\gradlew.bat :app:testDebugUnitTest --rerun-tasks --console=plain

# 4. Construire et démarrer PostgreSQL 16 + Backend Ktor
docker compose up -d --build

# 5. Vérifier le démarrage et les migrants Flyway
docker compose ps
docker compose logs -f backend
Invoke-RestMethod -Uri http://127.0.0.1:8080/api/v1/health | ConvertTo-Json -Depth 5

# 6. Générer le livrable serveur et l'APK/AAB Android
.\gradlew.bat :backend:installDist --console=plain
.\gradlew.bat :app:assembleDebug --console=plain
.\gradlew.bat :app:assembleRelease :app:bundleRelease --console=plain
```

*(Pour émulateur Android sur le même PC Windows, conserver `API_BASE_URL=http://10.0.2.2:8080` dans `.env` avant de rebuilder `:app`. Pour téléphone réel sur LAN, utiliser l'IP locale du PC ou l'URL HTTPS publique Nginx.)*

---

## 4. Résultats exacts des tests exécutés (rapports XML JUnit)

### A. Backend Ktor (`./gradlew :backend:test --rerun-tasks --no-daemon --max-workers=2 --console=plain`)
Statut Gradle : **BUILD SUCCESSFUL**  
Total XML (`backend/build/test-results/test/TEST-*.xml`) : **35 tests — 30 exécutés et réussis, 5 ignorés (`skipped`), 0 échec (`failures`), 0 erreur (`errors`)**.

| Suite | Total | Passés | Ignorés | Échecs | Erreurs |
|---|---:|---:|---:|---:|---:|
| `BackendApiContractTest` | 6 | 6 | 0 | 0 | 0 |
| `MessagingServicesAndRoutesTest` | 7 | 7 | 0 | 0 | 0 |
| `ProductionReadinessSecurityTest` | 4 | 4 | 0 | 0 | 0 |
| `SchemaParityAndMigrationStructureTest` | 5 | 5 | 0 | 0 | 0 |
| `SecurityAndWorkflowRegressionTest` | 4 | 4 | 0 | 0 | 0 |
| `ServerBootstrapTest` | 4 | 4 | 0 | 0 | 0 |
| `PostgresApiEndToEndTest` *(Docker requis)* | 1 | 0 | **1** | 0 | 0 |
| `PostgresFlywayIntegrationTest` *(Docker requis)* | 1 | 0 | **1** | 0 | 0 |
| `PostgresSchemaIntegrityTest` *(Docker requis)* | 3 | 0 | **3** | 0 | 0 |

### B. Frontend Android (`./gradlew :app:testDebugUnitTest --rerun-tasks --no-daemon --max-workers=2 --console=plain`)
Statut Gradle : **BUILD SUCCESSFUL**  
Total XML (`app/build/test-results/testDebugUnitTest/TEST-*.xml`) : **156 tests — 156 exécutés et réussis, 0 ignoré (`skipped`), 0 échec (`failures`), 0 erreur (`errors`)**.

| Suite | Total | Passés | Ignorés | Échecs | Erreurs |
|---|---:|---:|---:|---:|---:|
| `DashboardAnalyticsIntegrationTest` | 4 | 4 | 0 | 0 | 0 |
| `DatabaseModuleTest` | 3 | 3 | 0 | 0 | 0 |
| `ExampleUnitTest` | 1 | 1 | 0 | 0 | 0 |
| `ExtensionModulesTest` | 5 | 5 | 0 | 0 | 0 |
| `FullArchitectureIntegrationTest` | 37 | 37 | 0 | 0 | 0 |
| `FunctionalScenariosTest` | 25 | 25 | 0 | 0 | 0 |
| `GeographicSearchAndAutocompleteTest` | 8 | 8 | 0 | 0 | 0 |
| `LegalDossierModuleTest` | 6 | 6 | 0 | 0 | 0 |
| `MadagascarGeographyCompletenessTest` | 3 | 3 | 0 | 0 | 0 |
| `MessageManagementTest` | 6 | 6 | 0 | 0 | 0 |
| `MigrationAndSyncIntegrationTest` | 5 | 5 | 0 | 0 | 0 |
| `ProductionReadinessClientTest` | 7 | 7 | 0 | 0 | 0 |
| `PropertyLifecycleArchiveTest` | 7 | 7 | 0 | 0 | 0 |
| `PropertyListingRoomTest` | 4 | 4 | 0 | 0 | 0 |
| `PropertyRepositoryTest` | 8 | 8 | 0 | 0 | 0 |
| `PropertyStatusAndCategoriesTest` | 12 | 12 | 0 | 0 | 0 |
| `PublicListingsPublicationAndDisplayTest` | 15 | 15 | 0 | 0 | 0 |

### C. Tests et vérifications NON exécutés dans cet environnement (limites du conteneur)
1. **Suites Testcontainers PostgreSQL 16 (`PostgresApiEndToEndTest`, `PostgresFlywayIntegrationTest`, `PostgresSchemaIntegrityTest`)** : Ignorées automatiquement (`disabledWithoutDocker = true`) car aucun démon Docker n'est disponible dans ce conteneur. À exécuter impérativement sur votre PC Windows avec Docker Desktop actif.
2. **Envois réels SMTP / SMS Mapi Madagascar / Push FCM** : Aucun envoi réel vers un serveur SMTP, l'API `https://messaging.mapi.mg/api` ou Firebase Cloud Messaging n'a été effectué ; seuls les tests mockés/locaux ont été exécutés.
3. **Tests instrumentés Android (`androidTest`) et rendu UI sur appareil physique/émulateur** : Aucun émulateur/ADB disponible dans cet environnement.
4. **Déploiement réel `docker compose up -d --build` et terminaison TLS Nginx** : À exécuter sur l'hôte cible.

---

## 5. Secrets, variables `.env` et fichiers manuels à fournir avant la production

Avant toute mise en production, vous devez créer/fournir manuellement (jamais dans Git) :
1. **`.env`** à la racine du projet :
   - `MADAIMMO_ENV=production`
   - `KTOR_BIND_IP=127.0.0.1` (derrière Nginx)
   - `POSTGRES_PASSWORD` (mot de passe fort unique)
   - `JWT_SECRET` (secret aléatoire >= 32 caractères, ex. 48 octets Base64)
   - `CORS_ALLOWED_ORIGINS` (origines HTTPS réelles sans `*`)
   - `API_BASE_URL` (ex. `https://api.madaimmo.mg`)
   - `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD`, `SMTP_FROM`
   - `SMS_PROVIDER_URL=https://messaging.mapi.mg/api`, `SMS_API_KEY`
2. **`secrets/firebase-service-account.json`** : Clé privée du compte de service Firebase Admin pour l'envoi FCM côté backend.
3. **`app/google-services.json`** : Configuration client Firebase Android (requise pour obtenir un vrai token FCM sur appareil).
4. **Variables de signature Release Android** (environnement ou CI) :
   - `MADAIMMO_RELEASE_KEYSTORE_PATH`
   - `MADAIMMO_RELEASE_KEYSTORE_PASSWORD`
   - `MADAIMMO_RELEASE_KEY_ALIAS`
   - `MADAIMMO_RELEASE_KEY_PASSWORD`
5. **Certificat TLS & Nginx** : Configuration de `/etc/nginx/sites-available/madaimmo.conf` depuis `deploy/nginx-madaimmo.conf.example` et certificat Let's Encrypt.

---

## 6. État des livrables compilés dans ce workspace

Toutes les commandes de build obligatoires ont abouti avec succès (`BUILD SUCCESSFUL`) :

| Livrable | Chemin exact | Taille | État de signature |
|---|---|---:|---|
| Distribution Backend Ktor | `backend/build/install/backend/` (`bin/backend`, `bin/backend.bat`, `lib/backend-0.1.0.jar`) | `1 634 043` octets (JAR app) | Distribution exécutable prête |
| APK Debug Android | `app/build/outputs/apk/debug/app-debug.apk` | `31 659 832` octets (~30,2 Mio) | Signé avec `debugConfig` (`debug.keystore`) |
| APK Release Android (R8) | `app/build/outputs/apk/release/app-release-unsigned.apk` | `7 161 874` octets (~6,83 Mio) | **Non signé** (`MADAIMMO_RELEASE_KEYSTORE_*` absent) |
| App Bundle Release Android (R8) | `app/build/outputs/bundle/release/app-release.aab` | `12 188 969` octets (~11,6 Mio) | **Non signé** (`releaseConfig` non défini sans keystore) |
