# MadaImmo — Runbook de Mise en Production

Ce document détaille les étapes exactes de configuration, vérification PostgreSQL/Flyway (`V1` à `V8`), sécurisation des secrets, notifications externes (Mapi SMS, SMTP, FCM), déploiement Docker Compose (Linux et Windows PowerShell) et publication Android.

---

## 1. Variables d'environnement (`application.conf`, `.env.example` & `docker-compose.yml`)

Copier `.env.example` vers `.env` (fichier **ignoré par Git**, ne jamais commiter de secrets) :

### Base de données PostgreSQL 16
- `POSTGRES_DB=madaimmo`
- `POSTGRES_USER=madaimmo`
- `POSTGRES_PASSWORD=<mot_de_passe_fort_24_chars>`
- `POSTGRES_PORT=5432`
- `DB_URL=jdbc:postgresql://localhost:5432/madaimmo` (automatiquement surchargé vers `jdbc:postgresql://postgres:5432/...` dans `docker-compose.yml`)
- `DB_USER` / `DB_PASSWORD` (utilisés directement par `application.conf` hors Docker Compose)

### Sécurité JWT, CORS, Réseau & Stockage
- `MADAIMMO_ENV=production` (**obligatoire en production** : refuse le démarrage si `JWT_SECRET` est absent, placeholder ou `< 32` caractères, ou si `CORS_ALLOWED_ORIGINS` contient `*`)
- `KTOR_PORT=8080`
- `KTOR_BIND_IP=127.0.0.1` (**recommandé en production derrière Nginx**, valeur par défaut `0.0.0.0` en local pour permettre l'accès depuis un téléphone physique/émulateur sur le LAN)
- `JWT_SECRET=<openssl rand -base64 48>`
- `JWT_ISSUER=madaimmo-backend`
- `JWT_AUDIENCE=madaimmo-clients`
- `JWT_ACCESS_TTL_MINUTES=60`
- `JWT_REFRESH_TTL_DAYS=30`
- `UPLOAD_DIR=./backend/storage` (`/app/storage` dans Docker)
- `CORS_ALLOWED_ORIGINS=https://app.madaimmo.mg,https://admin.madaimmo.mg` (aucun `*` en production)

### Notifications Externes (SMS Mapi Madagascar, Email SMTP, Push FCM)
- **SMS (Mapi Madagascar)** :
  - `SMS_PROVIDER_URL=https://messaging.mapi.mg/api` (endpoint utilisé : `POST {SMS_PROVIDER_URL}/msg/send`, header `Token: <SMS_API_KEY>`, corps `multipart/form-data` avec `Recipient`, `Message`, `Channel=sms`)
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
  - Placer le JSON de compte de service Firebase sur l'hôte dans `./secrets/firebase-service-account.json` (jamais commité dans Git) avec permissions lisibles par le conteneur non-root (`chmod 644 ./secrets/firebase-service-account.json` sous Linux/WSL2).
  - `FCM_CREDENTIALS_PATH=/run/secrets/firebase-service-account.json` (`./secrets` est monté en lecture seule `:ro` sur `/run/secrets`).
  - Côté Android, placer `app/google-services.json` (également ignoré par Git) avant de compiler l'APK/AAB pour activer l'enregistrement réel des tokens FCM sur l'appareil.
  - En cas de déconnexion hors ligne sur Android, la révocation FCM est persistée localement avec l'identifiant de compte et rejouée automatiquement au retour du réseau sans mélanger les comptes lors d'un changement d'utilisateur sur le même appareil.

> **Gestion sécurisée des clés** : Si une clé JSON Firebase Admin ou une clé API a déjà été exposée en clair, révoquez-la immédiatement dans **Google Cloud Console / IAM > Service Accounts > Keys** (ou portail Mapi / SMTP), générez une nouvelle clé et placez-la uniquement dans `./secrets/` ou `.env`.

---

## 2. Démarrage Docker Compose & Validation PostgreSQL 16 (V1 à V8)

### A. Windows (PowerShell + Docker Desktop)

Le fichier `.gitattributes` garantit les fins de ligne LF sur `gradlew`, `*.sh`, `*.sql`, `*.conf`, `*.yml`, et `backend/Dockerfile` supprime automatiquement tout éventuel `\r` résiduel avant `./gradlew :backend:installDist`.

```powershell
# 1. Créer le fichier .env et le dossier secrets
Copy-Item .env.example .env
New-Item -ItemType Directory -Force -Path .\secrets | Out-Null
# Copier votre clé JSON Firebase dans .\secrets\firebase-service-account.json
# Renseigner dans .env : POSTGRES_PASSWORD, JWT_SECRET, SMTP_*, SMS_API_KEY, CORS_ALLOWED_ORIGINS

# 2. Validation complète PostgreSQL 16 + Testcontainers + Flyway V1..V8
.\gradlew.bat :backend:test --rerun-tasks --console=plain

# 3. Lancement de PostgreSQL 16 + Backend Ktor via Docker Compose
docker compose up -d --build

# 4. Vérification de l'état de santé
Invoke-RestMethod -Uri http://127.0.0.1:8080/api/v1/health | ConvertTo-Json -Depth 5
Invoke-RestMethod -Uri http://127.0.0.1:8080/health | ConvertTo-Json -Depth 5
```

### B. Linux / WSL2

```bash
mkdir -p ./secrets
# Copier le JSON Firebase dans ./secrets/firebase-service-account.json et :
chmod 644 ./secrets/firebase-service-account.json

# Validation complète PostgreSQL 16 + Testcontainers + Flyway V1..V8
./gradlew :backend:test --rerun-tasks --console=plain

# Lancement de la pile Docker (PostgreSQL 16 + Backend Ktor)
docker compose up -d --build

# Vérification de l'état de santé et de la configuration messagerie
curl -fsS http://127.0.0.1:8080/api/v1/health
curl -fsS http://127.0.0.1:8080/health
```

Critères d'acceptation PostgreSQL :
- Migrations Flyway `V1` à `V8` appliquées sans erreur (`flyway_schema_history`).
- **44 tables applicatives** (`backend_bootstrap_metadata` et 43 tables métier dont `user_fcm_tokens` et `notification_delivery_logs`, plus `flyway_schema_history`) et **3 vues SQL** (`v_finalized_transactions_summary`, `v_property_lifecycle_stats`, `v_agent_commission_summary`).
- L'indisponibilité ou l'absence de configuration Mapi/SMTP/FCM ne bloque ni n'annule les transactions PostgreSQL ni les requêtes HTTP ; les tentatives restent tracées dans `notification_delivery_logs` (`GET /api/v1/admin/notification-logs`) sans exposition de secrets ni de codes OTP bruts. Si aucun canal ne parvient à délivrer un OTP, le jeton OTP non délivré est invalidé (`used_at`) afin de ne laisser aucun code actif inexploitable.

---

## 3. Tests Smoke en Conditions Réelles (Post-Déploiement)

Une fois `docker compose up -d --build` démarré avec de vraies variables `.env` :

1. **Vérifier l'état de santé et de la messagerie** : `GET /api/v1/health` doit retourner HTTP `200` avec `status="UP"`, `database.status="UP"`, `database.flywayVersion="8"`, `messaging.smtpConfigured=true`, `messaging.smsConfigured=true` et `messaging.fcmConfigured=true` (aucun champ `messaging.status` n'existe dans `HealthResponse`).
2. **Test OTP Email / SMS** :
   - Authentifier un utilisateur puis appeler `POST /api/v1/auth/verify-email/request` et vérifier la réception de l'email SMTP (et du SMS Mapi si le compte possède un numéro `+261...`). Validité 15 min, usage unique (`used_at`), invalidation des codes précédents non utilisés, maximum 5 demandes par email / 15 min et blocage après 5 tentatives de vérification erronées.
   - Confirmer avec `POST /api/v1/auth/verify-email/confirm`.
   - Tester également `POST /api/v1/auth/password-reset/request` puis `/confirm`.
3. **Test Synchronisation Offline & Médias** :
   - Créer une annonce hors ligne avec une photo locale (`file:...`), rétablir la connexion et vérifier que `SyncManager` téléverse d'abord l'image sur `POST /api/v1/media/upload` puis crée le bien avec l'URL distante résolue.
   - Vérifier la réinitialisation du curseur `lastSyncAtMillis` lors d'un changement de compte sur un même appareil, ainsi que la purge de session si `/api/v1/auth/refresh` retourne `401`/`403`.
4. **Test Push FCM** :
   - Lancer l'app Android buildée avec `app/google-services.json`, accepter la permission `POST_NOTIFICATIONS` (Android 13+) et vérifier l'appel automatique à `POST /api/v1/users/me/fcm-token`.
   - Déclencher une demande de visite, un message chat ou une validation de paiement pour confirmer la réception push sur l'appareil.
5. **Audit des logs de livraison** :
   - `GET /api/v1/admin/notification-logs` (avec JWT ADMIN) doit retourner les statuts `SENT` / `FAILED` avec destinataires masqués.

---

## 4. Reverse Proxy TLS (Nginx + Let's Encrypt)

1. Installer `nginx` et `certbot` (`python3-certbot-nginx`).
2. Copier `deploy/nginx-madaimmo.conf.example` vers `/etc/nginx/sites-available/madaimmo.conf`.
3. Émettre le certificat TLS (`certbot --nginx -d api.madaimmo.mg`) et activer le site.
4. S'assurer que `.env` définit `KTOR_BIND_IP=127.0.0.1` en production afin que le port `8080` du conteneur Ktor ne soit jamais exposé directement sur l'interface publique.

---

## 5. Build Release Android (APK / AAB signé avec R8)

1. Configurer l'URL API et les variables de signature dans `.env` / l'environnement CI (PowerShell ou Bash) :
   - `API_BASE_URL=https://api.madaimmo.mg`
   - `MADAIMMO_RELEASE_KEYSTORE_PATH=/chemin/vers/madaimmo-release.jks`
   - `MADAIMMO_RELEASE_KEYSTORE_PASSWORD=...`
   - `MADAIMMO_RELEASE_KEY_ALIAS=...`
   - `MADAIMMO_RELEASE_KEY_PASSWORD=...`
   *(Note : en l'absence de `MADAIMMO_RELEASE_KEYSTORE_*`, Gradle génère `app-release-unsigned.apk` et un `.aab` non signé pour Play Store).*
2. Placer `app/google-services.json` puis compiler avec minification R8 activée (`isMinifyEnabled = true`) :

```bash
./gradlew :app:testDebugUnitTest --rerun-tasks --console=plain
./gradlew :app:assembleRelease :app:bundleRelease --console=plain
```

---

## 6. Sauvegarde & Restauration

- **Sauvegarde quotidienne PostgreSQL + médias** :
  ```bash
  docker compose exec -T postgres pg_dump -U "$POSTGRES_USER" -Fc "$POSTGRES_DB" > "backup_$(date +%F).dump"
  tar -czf "private_media_$(date +%F).tar.gz" /var/lib/madaimmo/private
  ```
- **Restauration** :
  ```bash
  docker compose exec -T postgres pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists < backup_YYYY-MM-DD.dump
  ```
