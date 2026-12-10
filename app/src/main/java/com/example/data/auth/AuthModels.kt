package com.example.data.auth

import android.content.Context
import android.util.Base64
import com.example.data.model.User
import com.example.data.model.UserRole
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class LoginRequest(
    val email: String,
    val password: String
)

data class RegisterRequest(
    val firstName: String,
    val lastName: String,
    val email: String,
    val phone: String,
    val password: String,
    val role: UserRole
)

data class AuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiresIn: Long = 3600L
)

data class AuthResult(
    val user: User,
    val tokens: AuthTokens
)

class UnauthorizedException(
    message: String = "Non authentifié : veuillez vous connecter.",
    val statusCode: Int = 401
) : SecurityException(message)

class ForbiddenException(
    message: String = "Accès refusé : vous n'avez pas les autorisations nécessaires.",
    val statusCode: Int = 403,
    val attemptedRole: UserRole? = null
) : SecurityException(message)

data class JwtPayload(
    val sub: String,
    val email: String,
    val role: String,
    val status: String = "ACTIVE",
    val name: String,
    val exp: Long,
    val iat: Long,
    val type: String
)

object JwtManager {

    private val ephemeralJwtSecretBytes: ByteArray by lazy {
        ByteArray(48).also { SecureRandom().nextBytes(it) }
    }
    private const val ACCESS_TOKEN_VALIDITY_MS = 60 * 60 * 1000L
    private const val REFRESH_TOKEN_VALIDITY_MS = 30 * 24 * 60 * 60 * 1000L

    fun generateTokens(user: User): AuthTokens {
        val now = System.currentTimeMillis()
        val accessTokenExp = now + ACCESS_TOKEN_VALIDITY_MS
        val refreshTokenExp = now + REFRESH_TOKEN_VALIDITY_MS

        val accessPayload = """{"sub":"${user.id}","email":"${escapeJson(user.email)}","role":"${user.role.name}","status":"${user.accountStatus.name}","name":"${escapeJson(user.fullName)}","iat":${now / 1000},"exp":${accessTokenExp / 1000},"type":"access"}"""
        val refreshPayload = """{"sub":"${user.id}","email":"${escapeJson(user.email)}","role":"${user.role.name}","status":"${user.accountStatus.name}","iat":${now / 1000},"exp":${refreshTokenExp / 1000},"type":"refresh"}"""

        val accessToken = signJwt(accessPayload)
        val refreshToken = signJwt(refreshPayload)

        return AuthTokens(
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresIn = ACCESS_TOKEN_VALIDITY_MS / 1000
        )
    }

    private fun escapeJson(str: String): String {
        return str.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
    }

    private fun extractJsonString(json: String, key: String, default: String = ""): String {
        val regex = Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"")
        return regex.find(json)?.groupValues?.get(1) ?: default
    }

    private fun extractJsonLong(json: String, key: String, default: Long = 0L): Long {
        val regex = Regex("\"$key\"\\s*:\\s*([0-9]+)")
        return regex.find(json)?.groupValues?.get(1)?.toLongOrNull() ?: default
    }

    private fun signJwt(payloadString: String): String {
        val header = """{"alg":"HS256","typ":"JWT"}"""

        val headerBase64 = base64UrlEncode(header.toByteArray(StandardCharsets.UTF_8))
        val payloadBase64 = base64UrlEncode(payloadString.toByteArray(StandardCharsets.UTF_8))
        val contentToSign = "$headerBase64.$payloadBase64"

        val signature = hmacSha256(contentToSign, ephemeralJwtSecretBytes)
        val signatureBase64 = base64UrlEncode(signature)

        return "$contentToSign.$signatureBase64"
    }

    fun verifyAndDecode(token: String): JwtPayload? {
        val parts = token.split(".")
        if (parts.size != 3) return null

        val contentToSign = "${parts[0]}.${parts[1]}"
        val expectedSig = base64UrlEncode(hmacSha256(contentToSign, ephemeralJwtSecretBytes))

        if (expectedSig != parts[2]) {
            return null
        }

        return try {
            val payloadJson = String(base64UrlDecode(parts[1]), StandardCharsets.UTF_8)
            val exp = extractJsonLong(payloadJson, "exp", 0L)
            val nowSec = System.currentTimeMillis() / 1000

            if (exp > 0 && exp < nowSec) {
                return null
            }

            val sub = extractJsonString(payloadJson, "sub", "")
            val email = extractJsonString(payloadJson, "email", "")
            if (sub.isBlank() || email.isBlank()) {
                return null
            }

            JwtPayload(
                sub = sub,
                email = email,
                role = extractJsonString(payloadJson, "role", UserRole.USER.name),
                status = extractJsonString(payloadJson, "status", "ACTIVE"),
                name = extractJsonString(payloadJson, "name", ""),
                exp = exp,
                iat = extractJsonLong(payloadJson, "iat", 0L),
                type = extractJsonString(payloadJson, "type", "access")
            )
        } catch (e: Exception) {
            null
        }
    }

    fun hashPassword(password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(password.toByteArray(StandardCharsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    private const val PBKDF2_PREFIX = "PBKDF2"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val PBKDF2_KEY_BITS = 256

    fun hashPasswordSalted(password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val derived = derivePbkdf2(password.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        val saltB64 = base64UrlEncode(salt)
        val hashB64 = base64UrlEncode(derived)
        return "$PBKDF2_PREFIX\$$PBKDF2_ITERATIONS\$$saltB64\$$hashB64"
    }

    fun verifyPassword(password: String, storedHash: String): Boolean {
        if (storedHash.isBlank() || password.isBlank()) return false
        if (storedHash.startsWith("$PBKDF2_PREFIX$")) {
            val parts = storedHash.split('$')
            if (parts.size != 4) return false
            val iterations = parts[1].toIntOrNull() ?: return false
            val salt = runCatching { base64UrlDecode(parts[2]) }.getOrNull() ?: return false
            val expected = runCatching { base64UrlDecode(parts[3]) }.getOrNull() ?: return false
            val actual = derivePbkdf2(password.toCharArray(), salt, iterations, expected.size * 8)
            return MessageDigest.isEqual(actual, expected)
        }
        val legacyInput = hashPassword(password).toByteArray(StandardCharsets.UTF_8)
        val legacyStored = storedHash.toByteArray(StandardCharsets.UTF_8)
        return MessageDigest.isEqual(legacyInput, legacyStored)
    }

    private fun derivePbkdf2(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
        keyBits: Int
    ): ByteArray {
        val spec = javax.crypto.spec.PBEKeySpec(password, salt, iterations, keyBits)
        val factory = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    private fun hmacSha256(data: String, secret: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        val secretKey = SecretKeySpec(secret, "HmacSHA256")
        mac.init(secretKey)
        return mac.doFinal(data.toByteArray(StandardCharsets.UTF_8))
    }

    private fun base64UrlEncode(bytes: ByteArray): String {
        return try {
            Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        } catch (e: Throwable) {
            java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }

    private fun base64UrlDecode(str: String): ByteArray {
        return try {
            Base64.decode(str, Base64.URL_SAFE or Base64.NO_WRAP)
        } catch (e: Throwable) {
            java.util.Base64.getUrlDecoder().decode(str)
        }
    }
}

class TokenStorage(context: Context) {
    private val prefs = context.getSharedPreferences("logement_secure_auth_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_ACCESS_TOKEN = "jwt_access_token"
        private const val KEY_REFRESH_TOKEN = "jwt_refresh_token"
        private const val KEY_USER_ID = "auth_user_id"
        private const val KEY_USER_EMAIL = "auth_user_email"
        private const val KEY_USER_ROLE = "auth_user_role"
    }

    fun saveTokens(tokens: AuthTokens, user: User) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, tokens.accessToken)
            .putString(KEY_REFRESH_TOKEN, tokens.refreshToken)
            .putLong(KEY_USER_ID, user.id)
            .putString(KEY_USER_EMAIL, user.email)
            .putString(KEY_USER_ROLE, user.role.name)
            .apply()
    }

    fun getAccessToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)
    fun getRefreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)
    fun getSavedUserId(): Long? {
        val id = prefs.getLong(KEY_USER_ID, -1L)
        return if (id != -1L) id else null
    }

    fun clearSession() {
        prefs.edit().clear().apply()
    }
}
