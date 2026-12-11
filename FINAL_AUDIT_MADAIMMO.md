# MadaImmo — Rapport Final d'Audit et de Mise en Production

Date de vérification : 2026-12-11  
Périmètre audité : Backend Ktor (`:backend`), Frontend Android (`:app`), Room v16 (39 entités), Flyway `V1`–`V8`, Docker Compose, Nginx, sécurité, synchronisation offline-first et livrables compilés.  
Architecture préservée : Backend unique Kotlin Ktor Netty + Exposed + PostgreSQL 16 + Flyway `V1`–`V8` ; Client Android Kotlin + Jetpack Compose + MVVM + Room v16 + DataStore + Ktor Client + FCM.

---

## 1. Corrections réalisées lors de cette phase finale

1. **Wrapper Gradle Windows (`gradlew.bat`)** :
   - Le script Windows `gradlew.bat` était absent à la racine du projet. Il a été généré via `./gradlew wrapper --gradle-version 9.3.1` (`2 896` octets) avec règles de fin de ligne CRLF/LF sécurisées dans `.gitattributes`.
2. **Rejeu complet de la synchronisation offline-first (`SyncManager.kt`, `RealEstateRepository.kt`, `FinanceAndContractRepository.kt`, `InteractionDao.kt`, `ExtensionDao.kt`, `MadaImmoApiClient.kt`)** :
   - **Demandes (`PropertyInquiry`)** : `updateInquiryStatus` conserve désormais `PENDING_UPDATE` hors ligne lorsque `serverId != null` ; `SyncManager.pushPendingInquiries()` rejoue `PATCH /api/v1/inquiries/{id}/status` au lieu de tenter une recréation.
   - **Visites (`VisitRequest`)** : `rescheduleVisit` marque `PENDING_RESCHEDULE` hors ligne ; `SyncManager.pushPendingVisits()` rejoue `POST /api/v1/visits/{id}/reschedule`, met à jour `serverId` et `rescheduledFromVisitId`, et rejoue également `PATCH /api/v1/visits/{id}/status`.
   - **Lifecycle Immobilier (`Property`)** : `archivePropertyManually`, `archiveProperty`, `reactivateProperty` et `updatePropertyStatus` appellent désormais directement l'API REST en ligne (avec rollback Room sur rejet serveur 4xx) et utilisent `PENDING_ARCHIVE`, `PENDING_REACTIVATE` et `PENDING_MODERATE` hors ligne pour rejeu par `SyncManager.pushPendingProperties()`.
   - **Contrats, Échéanciers et Paiements (`PropertyContract`, `RentSchedule`, `PaymentTransaction`)** : ajout de `pushPendingContracts()` et `pushPendingPayments()` dans `SyncManager.syncAll()`, réconciliation des `RentSchedule.serverId` par `(contractId, installmentNumber)` via `GET /api/v1/rent-schedules`, rejeu des confirmations client (`PENDING_CLIENT_CONFIRM`), changements de statut (`PENDING_STATUS_UPDATE`) et validations/rejets de paiements (`PENDING_DECISION`), ainsi que déduplication par `clientMutationUuid` dans `mergePullIntoRoom()`.
   - **Validation administrateur des comptes** : `RealEstateRepository.approveUser()` et `rejectUser()` appellent `/api/v1/admin/users/{id}/approve` et `/reject` lorsqu'un `serverId` est disponible.
   - **Gestion des rejets métier 4xx** : les échecs non réseau (4xx) passent le `syncStatus` à `SYNC_CONFLICT` pour éviter des boucles infinies de rejeu.

---

## 2. Identité de l'application Android

- **Identifiant configuré par défaut** (`app/build.gradle.kts`) : `com.aistudio.logement.rhvpmk` (conservé par défaut afin de ne casser ni l'émulateur de prévisualisation ni un éventuel `app/google-services.json` existant).
- **Identifiant définitif préparé pour la production** : `mg.madaimmo.app`, activable sans modifier le code via `-PMADAIMMO_APPLICATION_ID=mg.madaimmo.app` ou la variable d'environnement `MADAIMMO_APPLICATION_ID=mg.madaimmo.app` (vérifié via `:app:processDebugManifest -PMADAIMMO_APPLICATION_ID=mg.madaimmo.app --dry-run`).
- **Références et dépendances vérifiées** :
  - `namespace` Kotlin : `com.example` (indépendant de `applicationId` sous AGP 9.x).
  - `FileProvider` : `AndroidManifest.xml` utilise `${applicationId}.fileprovider` et `PublishScreen.kt` utilise `"${context.packageName}.fileprovider"`.
  - `app/google-services.json` : absent du dépôt (ignoré dans `.gitignore` et `app/.gitignore`). Le plugin `com.google.gms.google-services` est appliqué conditionnellement uniquement si le fichier existe.
- **Conséquences d'un passage vers `mg.madaimmo.app`** : générer un `app/google-services.json` dédié à `mg.madaimmo.app` dans Firebase Console, désinstaller l'ancienne variante `com.aistudio.logement.rhvpmk` sur les appareils de test, et figer `mg.madaimmo.app` avant publication sur Google Play.

---

## 3. Signature Android (Debug & Release)

| Variante | Configuration Gradle | Résultat réel vérifié (`apksigner` / `jarsigner`) | Chemin & taille exacte |
|---|---|---|---|
| **Debug APK** | `debugConfig` (`debug.keystore`) | **SIGNÉ (Debug)** — `CN=Android Debug, O=Android, C=US` (`SHA-256: 763d8f576c8be167ba486ba2a546ea2954dbe632f6fa7662f8b7290c2a01f3dd`) | `app/build/outputs/apk/debug/app-debug.apk` (`30 234 865` octets) |
| **Release APK** | `releaseConfig` conditionnel (`MADAIMMO_RELEASE_KEYSTORE_*`) | **NON SIGNÉ (`UNSIGNED`)** — `apksigner verify`: `DOES NOT VERIFY / Missing META-INF/MANIFEST.MF` | `app/build/outputs/apk/release/app-release-unsigned.apk` (`7 161 874` octets) |
| **Release AAB** | `releaseConfig` conditionnel (`MADAIMMO_RELEASE_KEYSTORE_*`) | **NON SIGNÉ (`UNSIGNED`)** — `jarsigner -verify`: `no manifest. jar is unsigned.` | `app/build/outputs/bundle/release/app-release.aab` (`12 217 470` octets) |

- **Audit sécurité de la signature** :
  - `debug.keystore`, `debug.keystore.base64` et les `signingConfigs` de `app/build.gradle.kts` n'ont pas été altérés.
  - Aucun keystore Release ni mot de passe n'est présent dans le dépôt (`.gitignore` exclut `*.jks` et `*.keystore`).
  - `secrets.ignoreList` exclut `MADAIMMO_.*` et `KTOR_.*` afin d'empêcher toute fuite vers `BuildConfig`.
  - **Statut Release** : les artefacts Release actuels sont **strictement NON SIGNÉS** faute de keystore Release dans l'environnement de build ; il est impératif de rebuilder avec `MADAIMMO_RELEASE_KEYSTORE_*` sur votre poste/CI avant diffusion.

---

## 4. PostgreSQL 16, Flyway et Docker Compose

- **Migrations Flyway `V1` à `V8`** : intactes et non modifiées dans `backend/src/main/resources/db/migration/` (`V1__init_bootstrap.sql` à `V8__notifications_fcm_tokens_and_delivery_logs.sql`). La parité Exposed/SQL (`44` tables applicatives : `backend_bootstrap_metadata` + `43` tables métier, plus `3` vues SQL) est vérifiée par `SchemaParityAndMigrationStructureTest` (`5/5` passés).
- **Docker Compose (`docker-compose.yml`)** :
  - Volumes persistants : `madaimmo_pgdata:/var/lib/postgresql/data`, `madaimmo_storage:/app/storage`, plus `./secrets:/run/secrets:ro`.
  - Ports sécurisés : `POSTGRES_BIND_IP=127.0.0.1` par défaut et `KTOR_BIND_IP` configurable (`127.0.0.1` recommandé derrière Nginx TLS).
- **Tests Testcontainers (`PostgresApiEndToEndTest`, `PostgresFlywayIntegrationTest`, `PostgresSchemaIntegrityTest`)** :
  - **NON EXÉCUTÉS (`5/5 skipped`) dans ce conteneur** par absence de démon Docker (`@Testcontainers(disabledWithoutDocker = true)`). À exécuter impérativement sur Windows avec Docker Desktop démarré (voir `WINDOWS_DEPLOYMENT_GUIDE.md`).

---

## 5. Firebase, Notifications (SMTP, Mapi SMS, FCM) et Secrets

- **Configuration Android (`app/google-services.json`)** : absente du dépôt. `FcmTokenManager` gère l'absence de `FirebaseApp` sans exception ainsi que la révocation FCM hors ligne par compte lors d'une déconnexion ou d'un changement d'utilisateur.
- **Compte de service Firebase Admin & `FCM_CREDENTIALS_PATH`** : aucun `.json` secret présent dans le dépôt. En production Docker, `./secrets/firebase-service-account.json` est monté sur `/run/secrets/firebase-service-account.json` (`FCM_CREDENTIALS_PATH`).
- **SMTP, Mapi SMS et FCM** : validés par tests unitaires/mockés (`MessagingServicesAndRoutesTest`, `7/7` passés) : normalisation MSISDN Madagascar, masquage des destinataires/OTP/API key dans les logs, timeouts SMTP et Mapi bornés (`2000`–`30000` ms), `POST {SMS_PROVIDER_URL}/msg/send` avec header `Token` et `multipart/form-data`. Aucun appel réseau externe réel n'a été effectué depuis ce conteneur.

---

## 6. Résultats réels des tests et compilations exécutés

### A. Tests Backend (`./gradlew :backend:test --rerun-tasks --no-daemon --max-workers=2 --console=plain`)
Statut : **BUILD SUCCESSFUL** — **35 tests XML : 30 passés, 5 ignorés (`skipped`), 0 échec, 0 erreur** (voir détail complet dans `TEST_REPORT_MADAIMMO.md`).

### B. Tests Android (`./gradlew :app:testDebugUnitTest --rerun-tasks --no-daemon --max-workers=2 --console=plain`)
Statut : **BUILD SUCCESSFUL** — **158 tests XML : 158 passés, 0 ignoré, 0 échec, 0 erreur** (voir détail complet dans `TEST_REPORT_MADAIMMO.md`).

### C. Livrables générés
- `gradlew.bat` (`2 896` octets)
- `:backend:installDist` (`backend/build/install/backend/lib/backend-0.1.0.jar`, `1 634 043` octets)
- `:app:assembleDebug` (`app/build/outputs/apk/debug/app-debug.apk`, `30 234 865` octets — signé Debug)
- `:app:assembleRelease` (`app/build/outputs/apk/release/app-release-unsigned.apk`, `7 161 874` octets — non signé)
- `:app:bundleRelease` (`app/build/outputs/bundle/release/app-release.aab`, `12 217 470` octets — non signé)

---

## 7. Fichiers modifiés / ajoutés et actions manuelles restantes

### Fichiers modifiés / ajoutés dans cette phase finale
- `/gradlew.bat` (nouveau wrapper Windows Gradle 9.3.1)
- `/app/src/main/java/com/example/data/local/InteractionDao.kt`
- `/app/src/main/java/com/example/data/local/ExtensionDao.kt`
- `/app/src/main/java/com/example/data/remote/MadaImmoApiClient.kt`
- `/app/src/main/java/com/example/data/remote/SyncManager.kt`
- `/app/src/main/java/com/example/data/repository/RealEstateRepository.kt`
- `/app/src/main/java/com/example/data/repository/FinanceAndContractRepository.kt`
- `/app/src/test/java/com/example/ProductionReadinessClientTest.kt`
- `/app/src/test/java/com/example/DashboardAnalyticsIntegrationTest.kt`
- `/app/src/test/java/com/example/ExtensionModulesTest.kt`
- `/FINAL_AUDIT_MADAIMMO.md`
- `/PRODUCTION_RUNBOOK.md`
- `/walkthrough.md`
- `/WINDOWS_DEPLOYMENT_GUIDE.md` (nouveau)
- `/TEST_REPORT_MADAIMMO.md` (nouveau)

### Actions manuelles obligatoires avant mise en production
1. Configurer `.env`, `./secrets/firebase-service-account.json` et `app/google-services.json` (et définir `MADAIMMO_APPLICATION_ID=mg.madaimmo.app` si bascule Play Store).
2. Exécuter `.\gradlew.bat :backend:test --rerun-tasks --console=plain` sur Windows avec **Docker Desktop actif** pour valider les **5 tests Testcontainers PostgreSQL** actuellement ignorés.
3. Lancer `docker compose up -d --build`, tester une sauvegarde/restauration PostgreSQL, et exécuter les tests smoke réels SMTP / Mapi SMS / Push FCM sur appareil Android.
4. Générer et signer les livrables Release (`app-release.apk` / `app-release.aab`) avec un keystore Release réel via `MADAIMMO_RELEASE_KEYSTORE_*` puis déployer Nginx + TLS en production.
