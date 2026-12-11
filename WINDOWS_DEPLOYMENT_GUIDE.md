# MadaImmo — Guide Complet de Déploiement sur Windows 10 / 11

Ce guide explique comment démarrer, tester et déployer **MadaImmo** sur un PC **Windows 10 / 11** en utilisant **PowerShell**, **Docker Desktop**, **JDK 21** et **Android Studio / SDK**.

---

## 1. Prérequis à installer sur Windows

1. **Git for Windows** (laisse les scripts Unix `gradlew` en LF via `.gitattributes` et `gradlew.bat` en CRLF).
2. **JDK 21** (Temurin / Eclipse Adoptium ou Android Studio JBR) — vérifier :
   ```powershell
   java -version
   ```
3. **Docker Desktop for Windows** (backend **WSL 2** activé et démarré — indispensable pour PostgreSQL 16, le backend en conteneur et les 5 tests Testcontainers).
   ```powershell
   docker version
   docker compose version
   ```
4. **Android SDK / Android Studio** avec `ANDROID_HOME` configuré (ex. `C:\Users\<Nom>\AppData\Local\Android\Sdk`) et `platform-tools` (`adb.exe`) + `build-tools\36.0.0` (`apksigner.bat`) dans le `PATH`.

---

## 2. Préparation des secrets et de la configuration locale

À la racine du projet dans **PowerShell** :

```powershell
# 1. Créer le fichier .env (ignoré par Git)
Copy-Item .env.example .env

# 2. Créer le dossier des comptes de service Firebase Admin (ignoré par Git)
New-Item -ItemType Directory -Force -Path .\secrets | Out-Null
```

1. **Éditer `.env`** avec vos valeurs réelles :
   - `POSTGRES_DB=madaimmo`, `POSTGRES_USER=madaimmo`, `POSTGRES_PASSWORD=<mot_de_passe_fort>`
   - `POSTGRES_BIND_IP=127.0.0.1`
   - `KTOR_PORT=8080` et `KTOR_BIND_IP=0.0.0.0` en test local Windows (`127.0.0.1` derrière Nginx en production)
   - `MADAIMMO_ENV=production` sur serveur (ou `development` en test local)
   - `JWT_SECRET=<chaine_aleatoire_>=32_caracteres>`
   - `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD`, `SMTP_FROM`
   - `SMS_PROVIDER_URL=https://messaging.mapi.mg/api`, `SMS_API_KEY=<votre_cle_mapi>`
   - `FCM_CREDENTIALS_PATH=/run/secrets/firebase-service-account.json`
   - `API_BASE_URL` selon le mode de test Android ci-dessous.
2. **Placer les fichiers Firebase (ignorés par Git)** :
   - Backend : `.\secrets\firebase-service-account.json`
   - Android : `.\app\google-services.json` (généré pour l'`applicationId` compilé : `com.aistudio.logement.rhvpmk` par défaut, ou `mg.madaimmo.app` si vous activez `MADAIMMO_APPLICATION_ID=mg.madaimmo.app`).

---

## 3. Démarrer PostgreSQL 16 + Backend Ktor via Docker Desktop

```powershell
# Construire et démarrer PostgreSQL 16 + Ktor Netty
docker compose up -d --build

# Suivre les logs de démarrage (Flyway V1..V8 + Ktor sur :8080)
docker compose logs -f backend

# Vérifier l'état de santé et les indicateurs Flyway / SMTP / SMS / FCM
Invoke-RestMethod -Uri http://127.0.0.1:8080/api/v1/health | ConvertTo-Json -Depth 5
```

Critères attendus sur `/api/v1/health` :
- `status`: `"UP"`
- `database.status`: `"UP"`, `database.flywayVersion`: `"8"`
- `messaging.smtpConfigured`, `messaging.smsConfigured`, `messaging.fcmConfigured` cohérents avec `.env` et `.\secrets`.

---

## 4. Exécuter tous les tests (y compris les 5 tests Testcontainers PostgreSQL)

> **Important :** Docker Desktop doit être ouvert et actif avant d'exécuter `:backend:test`.

```powershell
# 1. Suite complète Backend (30 tests Ktor/unitaires + 5 tests Testcontainers PostgreSQL 16 + Flyway V1..V8)
.\gradlew.bat :backend:test --rerun-tasks --console=plain

# 2. Suite complète Android (158 tests unitaires + Robolectric + Room v16 + SyncManager)
.\gradlew.bat :app:testDebugUnitTest --rerun-tasks --console=plain
```

Si les 5 tests `PostgresApiEndToEndTest`, `PostgresFlywayIntegrationTest` et `PostgresSchemaIntegrityTest` passent, la chaîne complète Flyway `V1`–`V8`, PostgreSQL 16, Exposed (`44` tables + `3` vues) et les endpoints Ktor est intégralement validée sur votre poste.

---

## 5. Tester l'application Android sous Windows

Le fichier `app/src/main/res/xml/network_security_config.xml` bloque le HTTP non chiffré (`cleartextTrafficPermitted="false"`) sauf pour `10.0.2.2`, `localhost` et `127.0.0.1`.

### Option A — Émulateur Android Studio (AVD)
1. Dans `.env`, définir :
   ```dotenv
   API_BASE_URL=http://10.0.2.2:8080
   ```
2. Compiler et installer l'APK Debug :
   ```powershell
   .\gradlew.bat :app:assembleDebug --console=plain
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   ```

### Option B — Téléphone Android réel branché en USB
> N'utilisez **pas** `http://192.168.x.x:8080` : le HTTP sur IP LAN est bloqué par Android. Passez par le tunnel USB `adb reverse`.

1. Activer le **Débogage USB** sur le téléphone et vérifier `adb devices`.
2. Ouvrir le tunnel USB vers le port `8080` du PC Windows :
   ```powershell
   adb reverse tcp:8080 tcp:8080
   ```
3. Dans `.env`, définir :
   ```dotenv
   API_BASE_URL=http://127.0.0.1:8080
   ```
4. Compiler et installer :
   ```powershell
   .\gradlew.bat :app:assembleDebug --console=plain
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   ```

---

## 6. Signature et Build Release Android (Play Store)

Ne distribuez **jamais** `app-release-unsigned.apk` ni un `.aab` non signé. Créez votre keystore Release hors du dossier Git :

```powershell
mkdir C:\madaimmo-keys
keytool -genkeypair -v -keystore C:\madaimmo-keys\madaimmo-release.jks `
  -alias madaimmo -keyalg RSA -keysize 2048 -validity 10000
```

Compilez ensuite la Release signée (avec `app/google-services.json` adapté à l'`applicationId` choisi) :

```powershell
$env:MADAIMMO_RELEASE_KEYSTORE_PATH = "C:\madaimmo-keys\madaimmo-release.jks"
$env:MADAIMMO_RELEASE_KEYSTORE_PASSWORD = "<mot_de_passe_store>"
$env:MADAIMMO_RELEASE_KEY_ALIAS = "madaimmo"
$env:MADAIMMO_RELEASE_KEY_PASSWORD = "<mot_de_passe_cle>"

# Pour basculer sur l'identifiant définitif Google Play (exige app/google-services.json pour mg.madaimmo.app) :
# $env:MADAIMMO_APPLICATION_ID = "mg.madaimmo.app"

.\gradlew.bat :app:assembleRelease :app:bundleRelease --no-daemon --console=plain

# Vérifier impérativement la signature réelle des fichiers produits :
& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-release.apk
jarsigner -verify -verbose -certs app\build\outputs\bundle\release\app-release.aab
```

---

## 7. Sauvegarde et restauration PostgreSQL sous PowerShell

Sous PowerShell, ne redirigez jamais `pg_dump` avec `>` (PowerShell < 7 écrit en UTF-16LE et corrompt les dumps binaires). Passez par un fichier dans le conteneur puis `docker compose cp` :

```powershell
# Sauvegarde :
$stamp = Get-Date -Format "yyyy-MM-dd_HHmm"
docker compose exec -T postgres pg_dump -U madaimmo -d madaimmo -Fc -f "/tmp/madaimmo_$stamp.dump"
docker compose cp "postgres:/tmp/madaimmo_$stamp.dump" ".\madaimmo_$stamp.dump"
docker compose exec -T postgres rm -f "/tmp/madaimmo_$stamp.dump"

# Restauration :
docker compose cp ".\madaimmo_$stamp.dump" "postgres:/tmp/restore.dump"
docker compose exec -T postgres pg_restore -U madaimmo -d madaimmo --clean --if-exists /tmp/restore.dump
docker compose exec -T postgres rm -f /tmp/restore.dump
```

En production publique, utilisez `API_BASE_URL=https://api.madaimmo.mg`, configurez Nginx avec TLS (`deploy/nginx-madaimmo.conf.example`) et laissez `KTOR_BIND_IP=127.0.0.1` et `POSTGRES_BIND_IP=127.0.0.1` dans `.env`.
