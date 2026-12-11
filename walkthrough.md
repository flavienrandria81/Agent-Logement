# Security Summary

We completed a security, synchronization, and business-logic review across both the Ktor backend (`:backend`) and the Android client (`:app`).

### Reviewed Files
- Backend services and configuration: `ExposedInteractionService.kt`, `ExposedPropertyService.kt`, `AppConfig.kt`, `AuthRoutes.kt`, `PropertyRoutes.kt`, `InteractionRoutes.kt`, `docker-compose.yml`, `.env.example`.
- Android client, storage, and synchronization: `MadaImmoApiClient.kt`, `SyncManager.kt`, `RealEstateRepository.kt`, `AuthRepository.kt`, `DataStoreTokenStorage.kt`, `MainViewModel.kt`, `InteractionDao.kt`, `FcmTokenManager.kt`.

### Issues Resolved
1. **Immediate Enforcement of Role Demotions and Account Suspensions**: Authentication previously trusted role and status claims inside the JWT until expiry. The server now resolves live user status and role from the database on each authenticated request and revokes active refresh tokens when an account's role changes or when an account is rejected.
2. **Oversized Upload Memory Exhaustion**: KYC document and legal property document uploads previously decoded the full Base64 payload before enforcing the byte limit. Payload length is now validated prior to full decoding so oversized uploads are rejected immediately.
3. **Account Enumeration via Password Reset**: Password reset requests previously returned distinct HTTP errors for unknown, suspended, or rejected accounts. All reset requests now return a uniform response while issuing tokens only for active accounts.
4. **Unsafe Image URI Schemes & Offline Local Media Upload Gap**: Property creation and updates restrict `imageUrls` to approved schemes (`https://`, `http://`, `content://`, `file://`, `android.resource://`, or relative `/...` paths), rejecting `javascript:` and `data:` URIs. On Android, offline-captured local `file:` photos (both `file:/` and `file:///`) are now uploaded via `/api/v1/media/upload` and rewritten to server URLs before sending `createProperty`/`updateProperty` requests, while unresolvable `content://` URIs are omitted rather than leaked to the backend.
5. **Visit State-Machine & Slot-Collision Integrity**: Visits previously allowed invalid state transitions (such as mutating `COMPLETED`/`CANCELLED`/`REJECTED` records, reverting to `PENDING`, or jumping from `PENDING` to `COMPLETED`), creation on non-bookable properties, and rescheduling onto already occupied date/time slots. Server validation now enforces property availability (`PUBLISHED`/`RESERVED`), valid visit state transitions, reschedule eligibility (`PENDING`/`ACCEPTED`), and double-booking checks before committing updates.
6. **Client Authorization & Session Lifecycle Hygiene**: Admin actions (creating users, changing roles, suspending/deleting users, resolving reports), conversation message edits/deletes, inquiry withdrawals (by applicant, owner, or mandated agent), and notification read receipts now synchronize with authenticated backend routes. Expired or revoked refresh tokens (`401`/`403` from `/api/v1/auth/refresh`) clear stored credentials safely, offline fallback no longer sets external placeholder profile photos, and switching accounts resets the incremental sync cursor and UI view selections cleanly.
7. **Network Exposure Hardening**: Docker port mapping now supports `KTOR_BIND_IP` so production deployments behind Nginx can bind Ktor exclusively to `127.0.0.1`, while notification HTTP/SMTP timeouts (`SMTP_TIMEOUT_MS`, `SMS_TIMEOUT_MS`) are bounded cleanly between 2s and 30s.

### Safeguards Verified
- Live database role/status enforcement overrides stale JWT claims across protected routes.
- Pre-decode payload limits guard `/api/v1` upload endpoints against oversized payloads.
- Visit state transitions and reschedule slot collision checks enforce domain invariants before DB writes.
- Offline FCM logout revocations persist account context and replay without mixing accounts upon sign-in switches.
- Incremental sync resets cleanly across account switches, clears invalid refresh sessions on `401`/`403`, and uploads local `file:` photos before syncing pending listings.

## PoC Verification

- **Live Role, Status, Pre-Decode Upload, Image URI & Visit Guardrails (`SecurityAndWorkflowRegressionTest`)**: Verified via Ktor `testApplication` and unit tests (`4/4` passed) that demoted/rejected JWTs are denied (`403`/`401`), oversized Base64 payloads throw `BadRequestException` before decoding, `javascript:` and `data:` image URIs are rejected, and invalid visit status transitions or closed-visit reschedules throw `ConflictException`/`BadRequestException`.
- **Messaging Config, Mapi SMS, SMTP, FCM Tokens & Offline Logout Replay (`MessagingServicesAndRoutesTest`)**: Verified (`7/7` passed) secret redaction in logs, Malagasy MSISDN normalization, OTP abuse/expiration handling, admin notification log RBAC (`403` for non-admin), and FCM registration/revocation routes.
- **Android Client Refresh Clearing, Offline Photo Sync, Visit Reschedule ID Parity, Report Sync & Account-Switch Cursor Reset (`ProductionReadinessClientTest`)**: Verified under Robolectric (`7/7` passed) that `SyncManager` uploads temporary `file:` photos via `/api/v1/media/upload` before creating properties on `/api/v1/properties`, `401` on `/api/v1/auth/refresh` clears stored session tokens while preserving compared IDs, `RealEstateRepository.rescheduleVisit` updates Room `serverId` and `rescheduledFromVisitId`, `resolveReport` hits `/api/v1/reports/{id}/resolve`, and switching accounts via `AuthRepository.login` resets `lastSyncAtMillis` to `0L`.
- **Offline Room Migration & Sync Parity (`MigrationAndSyncIntegrationTest`)**: Verified under Robolectric (`5/5` passed) that `MIGRATION_15_16` preserves existing records while supporting nullable foreign keys for `SALE` payments and platform-only commissions.
- **PostgreSQL Live Database End-to-End Suites (`PostgresApiEndToEndTest`, `PostgresFlywayIntegrationTest`, `PostgresSchemaIntegrityTest`)**: Not executed in this container because no Docker daemon is available (`5/5` Testcontainers tests skipped cleanly via `@Testcontainers(disabledWithoutDocker = true)`).
