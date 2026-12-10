# MadaImmo — Runbook de Mise en Production

Ce document détaille les étapes exactes de configuration, vérification PostgreSQL/Flyway, déploiement sécurisé du backend Ktor, publication Android et sauvegarde pour l'exploitation réelle à Madagascar.

---

## 1. Variables d'environnement obligatoires (`MADAIMMO_ENV=production`)

Compléter `.env` (à partir de `.env.example`, **jamais commité** dans Git) :

- **Base PostgreSQL 16** :
  - `MADAIMMO_DB_URL=jdbc:postgresql://postgres:5432/madaimmo`
  - `MADAIMMO_DB_USER` et `MADAIMMO_DB_PASSWORD` (mot de passe fort ≥ 24 caractères)
  - `MADAIMMO_DB_SSL_MODE=require` (ou `verify-full` si base managée externe)
- **Sécurité JWT & CORS** :
  - `MADAIMMO_JWT_SECRET` (minimum 32 octets aléatoires, ex. `openssl rand -base64 48`)
  - `MADAIMMO_CORS_ORIGINS=https://app.madaimmo.mg,https://admin.madaimmo.mg` (aucun `*` en production)
  - `MADAIMMO_TRUST_PROXY=true` (derrière Nginx TLS)
- **Comptes de démonstration** :
  - `MADAIMMO_SEED_DEMO_ACCOUNTS=false` (**obligatoire en production**)
  - Mot de passe administrateur initial géré hors dépôt ou changé dès la première connexion.
- **Stockage fichiers & médias** :
  - `MADAIMMO_PRIVATE_STORAGE_DIR=/var/lib/madaimmo/private` (volume persistant monté sur Docker)
  - `MADAIMMO_LEGAL_MAX_FILE_BYTES=10485760`
  - `MADAIMMO_MEDIA_MAX_FILE_BYTES=10485760`
- **Messagerie / Notifications (SMTP, SMS, FCM)** :
  - `MADAIMMO_SMTP_HOST`, `MADAIMMO_SMTP_PORT`, `MADAIMMO_SMTP_USER`, `MADAIMMO_SMTP_PASSWORD`, `MADAIMMO_SMTP_FROM`
  - `MADAIMMO_SMS_PROVIDER_URL`, `MADAIMMO_SMS_API_KEY`, `MADAIMMO_FCM_SERVER_KEY`
  - Sans ces clés, `GET /api/v1/health` expose `messaging.status = DEGRADED` (non configuré).

---

## 2. Démarrage Docker Compose & Validation PostgreSQL 16 (V1 à V7)

Sur un hôte Linux / Ubuntu WSL2 disposant de Docker Engine fonctionnel :

```bash
# 1. Validation complète PostgreSQL 16 + Testcontainers + Flyway V1..V7 (0 SKIPPED)
./gradlew :backend:test --rerun-tasks --console=plain

# 2. Lancement de la pile Docker (PostgreSQL 16 + Backend Ktor)
docker compose up -d --build

# 3. Vérification de l'état de santé
curl -fsS http://127.0.0.1:8080/api/v1/health
curl -fsS http://127.0.0.1:8080/api/v1/health/ready
```

Critère d'acceptation PostgreSQL : les migrations Flyway `V1` à `V7` doivent s'appliquer sans erreur (`flyway_schema_history`), et les 42 tables ainsi que les 3 vues SQL (`v_finalized_transactions`, `v_commission_summary`, `v_admin_dashboard_kpi`) doivent être vérifiées sans test ignoré (`SKIPPED = 0`).

---

## 3. Reverse Proxy TLS (Nginx + Let's Encrypt)

1. Installer `nginx` et `certbot` (`python3-certbot-nginx`).
2. Copier `deploy/nginx-madaimmo.conf.example` vers `/etc/nginx/sites-available/madaimmo.conf`.
3. Émettre le certificat TLS (`certbot --nginx -d api.madaimmo.mg`) et activer le site.
4. S'assurer que le port `8080` du conteneur Ktor reste lié uniquement sur `127.0.0.1:8080`.

---

## 4. Build Release Android (APK / AAB signé avec R8)

1. Configurer les variables d'environnement de signature et l'URL API dans `.env` :
   - `API_BASE_URL=https://api.madaimmo.mg`
   - `MADAIMMO_RELEASE_KEYSTORE_PATH=/chemin/vers/madaimmo-release.jks`
   - `MADAIMMO_RELEASE_KEYSTORE_PASSWORD=...`
   - `MADAIMMO_RELEASE_KEY_ALIAS=...`
   - `MADAIMMO_RELEASE_KEY_PASSWORD=...`
2. Générer l'APK et l'App Bundle Play Store avec minification R8 activée (`isMinifyEnabled = true`) :

```bash
./gradlew :app:testDebugUnitTest --rerun-tasks --console=plain
./gradlew :app:assembleRelease :app:bundleRelease --console=plain
```

Note : en variante `release` (`BuildConfig.DEBUG == false`), les boutons et identifiants de démonstration sont automatiquement désactivés de l'interface.

---

## 5. Sauvegarde & Restauration

- **Sauvegarde quotidienne PostgreSQL + médias** :
  ```bash
  docker compose exec -T postgres pg_dump -U "$MADAIMMO_DB_USER" -Fc "$MADAIMMO_DB_NAME" > "backup_$(date +%F).dump"
  tar -czf "private_media_$(date +%F).tar.gz" /var/lib/madaimmo/private
  ```
- **Restauration** :
  ```bash
  docker compose exec -T postgres pg_restore -U "$MADAIMMO_DB_USER" -d "$MADAIMMO_DB_NAME" --clean --if-exists < backup_YYYY-MM-DD.dump
  ```
- Planifier un test trimestriel de restauration sur base isolée avant toute montée de version majeure.
