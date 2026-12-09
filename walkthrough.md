# Security Summary

We completed a security and business-logic review of both the Ktor backend (`:backend`) and the Android client (`:app`) and resolved the following risks:

1. **Immediate Enforcement of Role Demotions and Account Suspensions**: Authentication previously trusted role and status claims inside the JWT until the token expired. The server now resolves live user status and role from the database on each authenticated request and revokes active refresh tokens when an account's role changes or when an account is rejected.
2. **Oversized Upload Memory Exhaustion**: KYC document and legal property document uploads previously decoded the full Base64 string before enforcing the maximum byte size limit. Payload size is now checked prior to full decoding so oversized payloads are rejected immediately.
3. **Account Enumeration via Password Reset**: Password reset requests previously returned distinct HTTP error messages for unknown, suspended, or rejected emails. All reset requests now return a uniform response while only issuing tokens for active accounts.
4. **Unsafe Image URI Schemes**: Property creation and updates now restrict `imageUrls` to `https://`, `http://`, `content://`, `file://`, `android.resource://`, or relative `/...` paths, blocking script and data URIs.
5. **Client-Side Sync Integrity and Temporary Password Generation**: Admin-created offline accounts now receive a cryptographically random temporary password instead of a hardcoded default, and the offline sync client no longer substitutes local database primary keys when a user's backend ID is not yet synced.

## PoC Verification

- **Live Role & Account-Status Enforcement (`SecurityAndWorkflowRegressionTest`)**: Verified in Ktor `testApplication` that an unexpired JWT claiming `AGENT` / `ACTIVE` is immediately denied with `403 FORBIDDEN` when the user's live role in the database is demoted to `USER`, and rejected (`401`) when marked `REJECTED`.
- **Pre-Decode Upload Size Guard (`SecurityAndWorkflowRegressionTest`)**: Verified `PrivateFileStorage.decodeBase64WithinLimit` rejects oversized Base64 inputs with `BadRequestException` before decoding while preserving valid PDF uploads.
- **Image URI Scheme Validation (`SecurityAndWorkflowRegressionTest`)**: Verified `ExposedPropertyService.createProperty` rejects `javascript:` and `data:` image URLs with `BadRequestException`.
- **Password Reset Anti-Enumeration & Out-of-Order Rental Finalization (`PostgresApiEndToEndTest`)**: Added end-to-end assertions verifying identical password-reset responses for existing and unknown emails, plus proper `RENTED` transition when payment confirmation precedes contract confirmation (requires Docker/PostgreSQL to run).
- **Offline Room Migration & Sync Parity (`MigrationAndSyncIntegrationTest`)**: Verified under Robolectric that `MIGRATION_15_16` preserves existing rows while supporting nullable foreign keys for `SALE` payments and platform-only commissions, and that `SyncManager` persists them without dropping rows or pushing unresolved local IDs.
