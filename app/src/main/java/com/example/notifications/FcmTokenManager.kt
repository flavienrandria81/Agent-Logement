package com.example.notifications

import android.content.Context
import android.content.SharedPreferences
import com.example.data.auth.DataStoreTokenStorage
import com.example.data.remote.ApiHttpException
import com.example.data.remote.MadaImmoApiClient
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import kotlin.coroutines.resume

class FcmTokenManager(
    context: Context,
    private val apiClient: MadaImmoApiClient,
    private val tokenStorage: DataStoreTokenStorage,
    private val tokenFetcher: suspend () -> String? = { fetchFirebaseMessagingTokenSafely(context.applicationContext) }
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutex = Mutex()

    fun getOrCreateDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)?.trim()
        if (!existing.isNullOrEmpty()) return existing
        val generated = "android-${UUID.randomUUID()}"
        prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        return generated
    }

    fun getCachedFcmToken(): String? = prefs.getString(KEY_FCM_TOKEN, null)?.trim()?.ifBlank { null }

    fun hasPendingRevocation(): Boolean =
        prefs.getString(KEY_PENDING_REVOKE_TOKEN, null)?.isNotBlank() == true ||
            prefs.getString(KEY_PENDING_REVOKE_REFRESH_TOKEN, null)?.isNotBlank() == true

    suspend fun syncTokenIfAuthenticated(accountKey: String? = null): Boolean = mutex.withLock {
        val accessToken = runCatching { tokenStorage.getAccessToken() }.getOrNull()
        if (accessToken.isNullOrBlank()) return@withLock false

        val resolvedAccountKey = resolveAccountKey(accountKey)
        val token = runCatching { tokenFetcher() }.getOrNull()?.trim()?.ifBlank { null }
            ?: getCachedFcmToken()
            ?: return@withLock false

        flushPendingRevocationLocked(
            currentAccountKey = resolvedAccountKey,
            activeTokenOverride = token
        )

        prefs.edit().apply {
            putString(KEY_FCM_TOKEN, token)
            if (!resolvedAccountKey.isNullOrBlank()) {
                putString(KEY_ACTIVE_ACCOUNT_KEY, resolvedAccountKey)
            }
            apply()
        }

        val result = runCatching {
            apiClient.registerFcmToken(
                fcmToken = token,
                deviceId = getOrCreateDeviceId(),
                platform = "ANDROID"
            )
        }.getOrNull()
        result?.isSuccess == true
    }

    suspend fun onNewToken(newToken: String, accountKey: String? = null): Boolean = mutex.withLock {
        val clean = newToken.trim()
        if (clean.isBlank()) return@withLock false

        val accessToken = runCatching { tokenStorage.getAccessToken() }.getOrNull()
        if (accessToken.isNullOrBlank()) {
            prefs.edit().putString(KEY_FCM_TOKEN, clean).apply()
            return@withLock false
        }

        val resolvedAccountKey = resolveAccountKey(accountKey)
        flushPendingRevocationLocked(
            currentAccountKey = resolvedAccountKey,
            activeTokenOverride = clean
        )

        prefs.edit().apply {
            putString(KEY_FCM_TOKEN, clean)
            if (!resolvedAccountKey.isNullOrBlank()) {
                putString(KEY_ACTIVE_ACCOUNT_KEY, resolvedAccountKey)
            }
            apply()
        }

        val result = runCatching {
            apiClient.registerFcmToken(
                fcmToken = clean,
                deviceId = getOrCreateDeviceId(),
                platform = "ANDROID"
            )
        }.getOrNull()
        result?.isSuccess == true
    }

    suspend fun unregisterCurrentToken(
        accountKey: String? = null,
        refreshToken: String? = null
    ): Boolean = mutex.withLock {
        val accessToken = runCatching { tokenStorage.getAccessToken() }.getOrNull()
        val cachedToken = getCachedFcmToken()
        val resolvedAccountKey = accountKey?.trim()?.ifBlank { null }
            ?: resolveAccountKey(null)
            ?: prefs.getString(KEY_ACTIVE_ACCOUNT_KEY, null)?.trim()?.ifBlank { null }
        val resolvedRefreshToken = refreshToken?.trim()?.ifBlank { null }
            ?: runCatching { tokenStorage.getRefreshToken() }.getOrNull()?.trim()?.ifBlank { null }

        if (accessToken.isNullOrBlank() && cachedToken == null && resolvedRefreshToken == null) {
            return@withLock false
        }

        val deviceId = getOrCreateDeviceId()
        if (!accessToken.isNullOrBlank()) {
            val result = runCatching {
                apiClient.deleteFcmToken(fcmToken = cachedToken, deviceId = deviceId)
            }.getOrNull()

            if (result?.isSuccess == true) {
                prefs.edit().apply {
                    if (cachedToken == null || getCachedFcmToken() == cachedToken) {
                        remove(KEY_FCM_TOKEN)
                    }
                    remove(KEY_ACTIVE_ACCOUNT_KEY)
                    clearPendingRevocationFields()
                    apply()
                }
                return@withLock true
            }
        }

        // Preserve KEY_FCM_TOKEN until backend revocation actually succeeds (or same-user re-login supersedes it).
        prefs.edit().apply {
            remove(KEY_ACTIVE_ACCOUNT_KEY)
            if (!cachedToken.isNullOrBlank()) {
                putString(KEY_PENDING_REVOKE_TOKEN, cachedToken)
            } else {
                remove(KEY_PENDING_REVOKE_TOKEN)
            }
            putString(KEY_PENDING_REVOKE_DEVICE_ID, deviceId)
            if (!resolvedAccountKey.isNullOrBlank()) {
                putString(KEY_PENDING_REVOKE_ACCOUNT_KEY, resolvedAccountKey)
            } else {
                remove(KEY_PENDING_REVOKE_ACCOUNT_KEY)
            }
            if (!resolvedRefreshToken.isNullOrBlank()) {
                putString(KEY_PENDING_REVOKE_REFRESH_TOKEN, resolvedRefreshToken)
            } else {
                remove(KEY_PENDING_REVOKE_REFRESH_TOKEN)
            }
            apply()
        }
        false
    }

    suspend fun markPendingRevocationProcessed(accountKey: String? = null) = mutex.withLock {
        val pendingAccount = prefs.getString(KEY_PENDING_REVOKE_ACCOUNT_KEY, null)?.trim()?.ifBlank { null }
        val pendingToken = prefs.getString(KEY_PENDING_REVOKE_TOKEN, null)?.trim()?.ifBlank { null }
        if (accountKey != null && pendingAccount != null && accountKey != pendingAccount) {
            return@withLock
        }
        prefs.edit().apply {
            if (pendingToken != null &&
                getCachedFcmToken() == pendingToken &&
                prefs.getString(KEY_ACTIVE_ACCOUNT_KEY, null).isNullOrBlank()
            ) {
                remove(KEY_FCM_TOKEN)
            }
            clearPendingRevocationFields()
            apply()
        }
    }

    suspend fun flushPendingRevocation(
        currentAccountKey: String? = null,
        activeTokenOverride: String? = null
    ): Boolean = mutex.withLock {
        val resolvedAccountKey = resolveAccountKey(currentAccountKey)
        flushPendingRevocationLocked(
            currentAccountKey = resolvedAccountKey,
            activeTokenOverride = activeTokenOverride
        )
    }

    private suspend fun flushPendingRevocationLocked(
        currentAccountKey: String?,
        activeTokenOverride: String?
    ): Boolean {
        val pendingToken = prefs.getString(KEY_PENDING_REVOKE_TOKEN, null)?.trim()?.ifBlank { null }
        val pendingDeviceId = prefs.getString(KEY_PENDING_REVOKE_DEVICE_ID, null)?.trim()?.ifBlank { null }
        val pendingAccountKey = prefs.getString(KEY_PENDING_REVOKE_ACCOUNT_KEY, null)?.trim()?.ifBlank { null }
        val pendingRefreshToken = prefs.getString(KEY_PENDING_REVOKE_REFRESH_TOKEN, null)?.trim()?.ifBlank { null }

        if (pendingToken == null && pendingRefreshToken == null) {
            return true
        }

        val isSameAccount = !currentAccountKey.isNullOrBlank() &&
            !pendingAccountKey.isNullOrBlank() &&
            currentAccountKey == pendingAccountKey

        if (isSameAccount) {
            val activeToken = activeTokenOverride?.trim()?.ifBlank { null }
                ?: runCatching { tokenFetcher() }.getOrNull()?.trim()?.ifBlank { null }
                ?: getCachedFcmToken()
            if (pendingToken != null && activeToken == pendingToken) {
                // Same user logged back in with the exact same FCM token -> no backend deactivation needed.
                prefs.edit().apply {
                    clearPendingRevocationFields()
                    apply()
                }
                return true
            }
        }

        val result = when {
            !pendingRefreshToken.isNullOrBlank() -> runCatching {
                apiClient.replayOfflineLogout(
                    refreshToken = pendingRefreshToken,
                    fcmToken = pendingToken,
                    deviceId = pendingDeviceId ?: getOrCreateDeviceId()
                )
            }.getOrNull()

            isSameAccount && !runCatching { tokenStorage.getAccessToken() }.getOrNull().isNullOrBlank() -> runCatching {
                apiClient.deleteFcmToken(
                    fcmToken = pendingToken,
                    deviceId = pendingDeviceId ?: getOrCreateDeviceId()
                )
            }.getOrNull()

            else -> {
                // No refresh token and either unauthenticated or switched to another account:
                // never send User B's JWT to revoke User A's token.
                if (!currentAccountKey.isNullOrBlank() && currentAccountKey != pendingAccountKey) {
                    prefs.edit().apply {
                        clearPendingRevocationFields()
                        apply()
                    }
                }
                return false
            }
        } ?: return false

        if (result.isSuccess) {
            val activeAccount = prefs.getString(KEY_ACTIVE_ACCOUNT_KEY, null)?.trim()?.ifBlank { null }
            prefs.edit().apply {
                if (pendingToken != null &&
                    getCachedFcmToken() == pendingToken &&
                    activeAccount.isNullOrBlank()
                ) {
                    remove(KEY_FCM_TOKEN)
                }
                clearPendingRevocationFields()
                apply()
            }
            return true
        }

        val error = result.exceptionOrNull()
        val isTransient = MadaImmoApiClient.isConnectivityFailure(error) ||
            (error is ApiHttpException && error.statusCode >= 500)
        if (!isTransient) {
            val activeAccount = prefs.getString(KEY_ACTIVE_ACCOUNT_KEY, null)?.trim()?.ifBlank { null }
            prefs.edit().apply {
                if (pendingToken != null &&
                    getCachedFcmToken() == pendingToken &&
                    activeAccount.isNullOrBlank()
                ) {
                    remove(KEY_FCM_TOKEN)
                }
                clearPendingRevocationFields()
                apply()
            }
        }
        return false
    }

    private suspend fun resolveAccountKey(explicitAccountKey: String?): String? {
        explicitAccountKey?.trim()?.ifBlank { null }?.let { return it }
        val session = runCatching { tokenStorage.sessionFlow.firstOrNull() }.getOrNull() ?: return null
        val uid = session.userId ?: return null
        val email = session.email?.trim()?.lowercase().orEmpty()
        return if (email.isNotBlank()) "$uid:$email" else uid.toString()
    }

    private fun SharedPreferences.Editor.clearPendingRevocationFields() {
        remove(KEY_PENDING_REVOKE_TOKEN)
        remove(KEY_PENDING_REVOKE_DEVICE_ID)
        remove(KEY_PENDING_REVOKE_ACCOUNT_KEY)
        remove(KEY_PENDING_REVOKE_REFRESH_TOKEN)
    }

    companion object {
        private const val PREFS_NAME = "madaimmo_fcm_prefs"
        private const val KEY_DEVICE_ID = "fcm_device_id"
        private const val KEY_FCM_TOKEN = "last_fcm_token"
        private const val KEY_ACTIVE_ACCOUNT_KEY = "active_fcm_account_key"
        private const val KEY_PENDING_REVOKE_TOKEN = "pending_revoke_fcm_token"
        private const val KEY_PENDING_REVOKE_DEVICE_ID = "pending_revoke_device_id"
        private const val KEY_PENDING_REVOKE_ACCOUNT_KEY = "pending_revoke_account_key"
        private const val KEY_PENDING_REVOKE_REFRESH_TOKEN = "pending_revoke_refresh_token"

        suspend fun fetchFirebaseMessagingTokenSafely(context: Context): String? {
            val initialized = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
            if (!initialized) {
                return null
            }
            return runCatching {
                suspendCancellableCoroutine<String?> { continuation ->
                    FirebaseMessaging.getInstance().token
                        .addOnCompleteListener { task ->
                            if (continuation.isActive) {
                                continuation.resume(if (task.isSuccessful) task.result else null)
                            }
                        }
                }
            }.getOrNull()
        }
    }
}
