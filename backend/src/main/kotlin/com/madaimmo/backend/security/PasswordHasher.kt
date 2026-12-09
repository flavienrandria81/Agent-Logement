package com.madaimmo.backend.security

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object PasswordHasher {
    private const val SALT_BYTES = 16
    private const val HASH_BYTES = 32
    private const val MEMORY_KIB = 19456
    private const val ITERATIONS = 2
    private const val PARALLELISM = 1
    private val secureRandom = SecureRandom()

    fun hashPassword(password: String): String {
        require(password.length >= 6) { "Le mot de passe doit contenir au moins 6 caractères." }
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)

        val hash = computeArgon2id(
            password = password.toCharArray(),
            salt = salt,
            memoryKiB = MEMORY_KIB,
            iterations = ITERATIONS,
            parallelism = PARALLELISM,
            hashLength = HASH_BYTES
        )

        val b64Salt = Base64.getEncoder().withoutPadding().encodeToString(salt)
        val b64Hash = Base64.getEncoder().withoutPadding().encodeToString(hash)
        return "\$argon2id\$v=19\$m=$MEMORY_KIB,t=$ITERATIONS,p=$PARALLELISM\$$b64Salt\$$b64Hash"
    }

    fun verifyPassword(password: String, storedHash: String): Boolean {
        if (password.isEmpty() || storedHash.isBlank()) return false
        if (!storedHash.startsWith("\$argon2id\$")) return false

        return try {
            val parts = storedHash.split('$').filter { it.isNotEmpty() }
            if (parts.size != 5 || parts[0] != "argon2id") return false
            val params = parts[2].split(',').associate { kv ->
                val pair = kv.split('=')
                pair[0] to pair[1].toInt()
            }
            val memory = params["m"] ?: return false
            val iterations = params["t"] ?: return false
            val parallelism = params["p"] ?: return false
            val salt = Base64.getDecoder().decode(parts[3])
            val expectedHash = Base64.getDecoder().decode(parts[4])

            val computed = computeArgon2id(
                password = password.toCharArray(),
                salt = salt,
                memoryKiB = memory,
                iterations = iterations,
                parallelism = parallelism,
                hashLength = expectedHash.size
            )
            MessageDigest.isEqual(computed, expectedHash)
        } catch (_: Exception) {
            false
        }
    }

    private fun computeArgon2id(
        password: CharArray,
        salt: ByteArray,
        memoryKiB: Int,
        iterations: Int,
        parallelism: Int,
        hashLength: Int
    ): ByteArray {
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withSalt(salt)
            .withMemoryAsKB(memoryKiB)
            .withIterations(iterations)
            .withParallelism(parallelism)
            .build()
        val generator = Argon2BytesGenerator()
        generator.init(params)
        val out = ByteArray(hashLength)
        generator.generateBytes(password, out)
        return out
    }

    fun generateSecureToken(byteLength: Int = 32): String {
        val bytes = ByteArray(byteLength)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun generateNumericOtp(digits: Int = 6): String {
        val bound = 10
        return (1..digits).joinToString("") { secureRandom.nextInt(bound).toString() }
    }

    fun sha256Hex(input: String): String = sha256Hex(input.toByteArray(StandardCharsets.UTF_8))

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
