# MadaImmo — Runbook de Mise en Production

Ce document détaille la configuration finale, l'identité Android, la signature Release, PostgreSQL/Flyway (`V1` à `V8`), les notifications (SMTP, Mapi SMS, FCM), Docker Compose (Windows PowerShell & Linux/WSL2) et la publication Play Store.  
Pour le pas-à-pas Windows complet (Docker Desktop, émulateur AVD, téléphone USB `adb reverse`, keystore Release), consultez également `WINDOWS_DEPLOYMENT_GUIDE.md`.

---

## 1. Identité Android (`applicationId`) et dépendances Firebase

- **Identifiant actuel par défaut** (`app/build.gradle.kts`) : `com.aistudio.logement.rhvpmk` (conservé par défaut pour préserver la compatibilité avec l'environnement de prévisualisation).
- **Identifiant définitif préparé pour production Play Store** : `mg.madaimmo.app` (configurable sans modifier le code via `-PMADAIMMO_APPLICATION_ID=mg.madaimmo.app` ou la variable d'environnement `MADAIMMO_APPLICATION_ID=mg.madaimmo.app`).
- **Conséquences vérifiées d'un changement d'`applicationId`** :
  1. `namespace` (`com.example`) reste indépendant et n'a pas besoin d'être modifié (`LogementApplication`, `MainActivity`, `MadaImmoFirebaseMessagingService`, `proguard-rules.pro` restent valides).
  2. `AndroidManifest.xml` utilise `android:authorities="${applicationId}.fileprovider"` et `PublishScreen.kt` utilise `"${context.packageName}.fileprovider"` : le `FileProvider` suit automatiquement l'identifiant choisi.
  3. **`app/google-services.json`** : le `package_name` déclaré dans Firebase Console doit correspondre **exactement** à l'`applicationId` compilé (`com.aistudio.logement.rhvpmk` ou `mg.madaimmo.app`). Ne passez sur `mg.madaimmo.app` qu'après avoir généré le `google-services.json` correspondant.
  4. **Appareils existants & Play Store** : une APK portant `mg.madaimmo.app` s'installe comme nouvelle application distincte de `com.aistudio.logement.rhvpmk` ; une fois publiée sur Google Play, l'`applicationId` devient définitif.

---

## 2. Variables d'environnement (`application.conf`, `.env.example` & `docker-compose.yml`)

Copier `.env.example` vers `.env` (fichier **ignoré par Git**, ne jamais commiter de secrets) :

### Base de données PostgreSQL 16
- `POSTGRES_DB=madaimmo`
- `POSTGRES_USER=madaimmo`
- `POSTGRES_PASSWORD=<mot_de_passe_fort_24_chars>`
- `POSTGRES_PORT=5432`
- `POSTGRES_BIND_IP=127.0.0.1` (liaison locale hôte par défaut pour éviter toute exposition directe de PostgreSQL sur Internet)
- `DB_URL=jdbc:postgresql://localhost:5432/madaimmo` (automatiquement surchargé vers `jdbc:postgresql://postgres:5432/...` dans `docker-compose.yml`)
- `DB_USER` / `DB_PASSWORD` (utilisés directement par `application.conf` hors Docker Compose)

### Sécurité JWT, CORS, Réseau & Stockage
- `MADAIMMO_ENV=production` (**obligatoire en production** : refuse le démarrage si `JWT_SECRET` est absent, placeholder ou `< 32` caractères, ou si `CORS_ALLOWED_ORIGINS` contient `*`)
- `KTOR_PORT=8080`
- `KTOR_BIND_IP=127.0.0.1` (**obligatoire derrière Nginx en production** ; valeur par défaut `0.0.0.0` en développement local)
- `JWT_SECRET=<openssl rand -base64 48>`
- `JWT_ISSUER=madaimmo-backend`
- `JWT_AUDIENCE=madaimmo-clients`
- `JWT_ACCESS_TTL_MINUTES=60`
- `JWT_REFRESH_TTL_DAYS=30`
- `UPLOAD_DIR=./backend/storage` (`/app/storage` dans Docker)
- `CORS_ALLOWED_ORIGINS=https://app.madaimmo.mg,https://admin.madaimmo.mg` (aucun `*` en production)

### Notifications Externes (SMS Mapi Madagascar, Email SMTP, Push FCM)
- **SMS (Mapi Madagascar)** :
  - `SMS_PROVIDER_URL=https://messaging.mapi.mg/api` (`POST {SMS_PROVIDER_URL}/msg/send`, header `Token: <SMS_API_KEY>`, corps `multipart/form-data` avec `Recipient`, `Message`, `Channel=sms`)
  - `SMS_API_KEY=<jeton_api_mapi>`
  - `SMS_TIMEOUT_MS=10000` (borné entre `2000` et `30000` ms)
- **Email (SMTP Jakarta/Angus Mail)** :
  - `SMTP_HOST=<smtp.exemple.mg>`
  - `SMTP_PORT=587` (ou `465` avec `SMTP_SSL=true`)
  - `SMTP_USER=<utilisateur_smtp>`
  - `SMTP_PASSWORD=<mot_de_passe_smtp>`
  - `SMTP_FROM=MadaImmo <no-reply@madaimmo.mg>`
  - `SMTP_STARTTLS=true`
  - `SMTP_SSL=false`
  - `SMTP_TIMEOUT_MS=10000` (borné entre `2000` et `30000` ms)
- **Push (Firebase Cloud Messaging / Admin SDK)** :
  - Placer le JSON de compte de service Firebase sur l'hôte dans `./secrets/firebase-service-account.json` (jamais commité dans Git, ni embarqué dans l'APK) avec permissions lisibles par le conteneur non-root (`chmod 644 ./secrets/firebase-service-account.json` sous Linux/WSL2).
  - `FCM_CREDENTIALS_PATH=/run/secrets/firebase-service-account.json` (`./secrets` est monté en lecture seule `:ro` sur `/run/secrets`).
  - Côté Android, placer `app/google-services.json` (ignoré par Git) correspondant à l'`applicationId` actif avant de compiler l'APK/AAB.
  - En cas de déconnexion hors ligne sur Android, la révocation FCM est persistée localement avec l'identifiant de compte et rejouée automatiquement au retour du réseau sans mélanger les comptes lors d'un changement d'utilisateur sur le même appareil.

> **Rotation impérative des clés** : Ne jamais réutiliser d'anciennes clés exposées en clair. Révoquer toute ancienne clé dans **Google Cloud Console / IAM > Service Accounts > Keys**, sur le portail Mapi SMS et auprès du fournisseur SMTP avant déploiement.

---

## 3. Lancement Windows (PowerShell + Docker Desktop) & Linux/WSL2

### URLs Android selon le mode de test sous Windows
La configuration réseau Android (`app/src/main/res/xml/network_security_config.xml`) interdit tout trafic HTTP en clair sauf vers `10.0.2.2`, `localhost` et `127.0.0.1` :
- **Émulateur Android (AVD)** : définir `API_BASE_URL=http://10.0.2.2:8080` dans `.env` avant de rebuilder `:app`.
- **Téléphone réel branché en USB** : exécuter `adb reverse tcp:8080 tcp:8080` et définir `API_BASE_URL=http://127.0.0.1:8080` dans `.env`. *(Une IP LAN `http://192.168.x.x:8080` est bloquée en HTTP non chiffré par `network_security_config.xml`.)*
- **Production HTTPS** : définir `API_BASE_URL=https://api.madaimmo.mg`.

### Commandes Windows PowerShell (Docker Desktop + JDK 21)

```powershell
# 1. Créer le fichier .env et le dossier secrets
Copy-Item .env.example .env
New-Item -ItemType Directory -Force -Path .\secrets | Out-Null
# Copier votre clé JSON Firebase dans .\secrets\firebase-service-account.json
# Compléter .env avec POSTGRES_PASSWORD, JWT_SECRET, SMTP_*, SMS_API_KEY, CORS_ALLOWED_ORIGINS

# 2. Exécuter les 5 tests Testcontainers PostgreSQL 16 + Flyway V1..V8 (Docker Desktop doit être démarré)
.\gradlew.bat :backend:test --rerun-tasks --console=plain

# 3. Exécuter les tests unitaires/Robolectric Android
.\gradlew.bat :app:testDebugUnitTest --rerun-tasks --console=plain

# 4. Lancer PostgreSQL 16 + Backend Ktor
docker compose up -d --build

# 5. Vérifier santé API, Flyway V8 et messagerie
Invoke-RestMethod -Uri http://127.0.0.1:8080/api/v1/health | ConvertTo-Json -Depth 5
```

### Linux / WSL2

```bash
mkdir -p ./secrets
chmod 644 ./secrets/firebase-service-account.json
./gradlew :backend:test --rerun-tasks --console=plain
./gradlew :app:testDebugUnitTest --rerun-tasks --console=plain
docker compose up -d --build
curl -fsS http://127.0.0.1:8080/api/v1/health
```

Critères d'acceptation PostgreSQL :
- Migrations Flyway `V1` à `V8` appliquées sans erreur (`flyway_schema_history`).
- **44 tables applicatives** (`backend_bootstrap_metadata` et 43 tables métier dont `user_fcm_tokens` et `notification_delivery_logs`, plus `flyway_schema_history`) et **3 vues SQL** (`v_finalized_transactions_summary`, `v_property_lifecycle_stats`, `v_agent_commission_summary`).
- L'indisponibilité ou l'absence de configuration Mapi/SMTP/FCM ne bloque ni n'annule les transactions PostgreSQL ni les requêtes HTTP ; les tentatives restent tracées dans `notification_delivery_logs` (`GET /api/v1/admin/notification-logs`) sans exposition de secrets ni de codes OTP bruts.

---

## 4. Tests Smoke en Conditions Réelles (Post-Déploiement)

1. **`GET /api/v1/health`** : HTTP `200`, `status="UP"`, `database.status="UP"`, `database.flywayVersion="8"`, `messaging.smtpConfigured=true`, `messaging.smsConfigured=true`, `messaging.fcmConfigured=true`.
2. **OTP Email / SMS** : tester `POST /api/v1/auth/verify-email/request` puis `/confirm` et `POST /api/v1/auth/password-reset/request` puis `/confirm`.
3. **Synchronisation Offline & Médias** :
   - Créer un bien hors ligne avec photo locale (`file:` URI), reconnecter et vérifier l'upload préalable sur `/api/v1/media/upload` puis `POST /api/v1/properties`.
   - Mettre à jour le statut d'une demande (`PATCH /api/v1/inquiries/{id}/status`), reporter une visite (`POST /api/v1/visits/{id}/reschedule`), archiver/réactiver un bien, créer un contrat locatif et déclarer un paiement hors ligne puis vérifier la réconciliation `SyncManager` sans doublon d'échéance au retour du réseau.
4. **Push FCM** : compiler `:app` avec `app/google-services.json`, accepter `POST_NOTIFICATIONS` (Android 13+) et vérifier `POST /api/v1/users/me/fcm-token` + réception push lors d'une visite/message/paiement.
5. **Logs admin** : `GET /api/v1/admin/notification-logs` (JWT ADMIN) affiche les statuts `SENT` / `FAILED` avec destinataires masqués.

---

## 5. Signature & Build Release Android (APK / AAB signé avec R8)

Les builds `debug` utilisent `debug.keystore` (`debugConfig`). Les builds `release` n'activent la signature `releaseConfig` que lorsque les 4 variables d'environnement du keystore sont définies ; sans elles, Gradle génère `app-release-unsigned.apk` et un `.aab` non signé (à ne **jamais** publier tel quel).

### Création du keystore Release (une seule fois, hors du dépôt Git)

```powershell
mkdir C:\madaimmo-keys
keytool -genkeypair -v -keystore C:\madaimmo-keys\madaimmo-release.jks `
  -alias madaimmo -keyalg RSA -keysize 2048 -validity 10000
```

### Build & vérification cryptographique sous PowerShell

```powershell
$env:MADAIMMO_RELEASE_KEYSTORE_PATH = "C:\madaimmo-keys\madaimmo-release.jks"
$env:MADAIMMO_RELEASE_KEYSTORE_PASSWORD = "<mot_de_passe_store>"
$env:MADAIMMO_RELEASE_KEY_ALIAS = "madaimmo"
$env:MADAIMMO_RELEASE_KEY_PASSWORD = "<mot_de_passe_cle>"

# Optionnel : activer l'identifiant définitif lorsque app/google-services.json correspond à mg.madaimmo.app
# $env:MADAIMMO_APPLICATION_ID = "mg.madaimmo.app"

.\gradlew.bat :app:assembleRelease :app:bundleRelease --no-daemon --console=plain

# Vérification obligatoire des signatures générées :
& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-release.apk
jarsigner -verify -verbose -certs app\build\outputs\bundle\release\app-release.aab
```

---

## 6. Reverse Proxy TLS (Nginx + Let's Encrypt)

1. Installer `nginx` et `certbot` (`python3-certbot-nginx`).
2. Copier `deploy/nginx-madaimmo.conf.example` vers `/etc/nginx/sites-available/madaimmo.conf`.
3. Émettre le certificat TLS (`certbot --nginx -d api.madaimmo.mg`) et activer le site.
4. Maintenir `KTOR_BIND_IP=127.0.0.1` et `POSTGRES_BIND_IP=127.0.0.1` dans `.env` en production.

---

## 7. Sauvegarde & Restauration PostgreSQL et Médias

### Windows PowerShell (évite toute corruption UTF-16 de redirection `>`)

```powershell
$stamp = Get-Date -Format "yyyy-MM-dd"
docker compose exec -T postgres pg_dump -U madaimmo -d madaimmo -Fc -f "/tmp/madaimmo_$stamp.dump"
docker compose cp "postgres:/tmp/madaimmo_$stamp.dump" ".\madaimmo_$stamp.dump"
docker compose exec -T postgres rm -f "/tmp/madaimmo_$stamp.dump"

# Restauration :
docker compose cp ".\madaimmo_$stamp.dump" "postgres:/tmp/restore.dump"
docker compose exec -T postgres pg_restore -U madaimmo -d madaimmo --clean --if-exists /tmp/restore.dump
docker compose exec -T postgres rm -f /tmp/restore.dump
```

### Linux / Bash

```bash
docker compose exec -T postgres pg_dump -U "$POSTGRES_USER" -Fc "$POSTGRES_DB" > "backup_$(date +%F).dump"
tar -czf "private_media_$(date +%F).tar.gz" /var/lib/madaimmo/private
docker compose exec -T postgres pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists < backup_YYYY-MM-DD.dump
```
