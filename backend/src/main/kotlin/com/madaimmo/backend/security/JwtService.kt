package com.madaimmo.backend.security

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.interfaces.DecodedJWT
import com.madaimmo.backend.config.JwtConfig
import io.ktor.server.auth.Principal
import java.time.Instant
import java.util.Date
import java.util.UUID

data class AuthPrincipal(
    val userId: Long,
    val email: String,
    val role: String,
    val accountStatus: String
)

class JwtService(private val config: JwtConfig) {
    private val algorithm: Algorithm = Algorithm.HMAC256(config.secret)

    val verifier: JWTVerifier = JWT.require(algorithm)
        .withIssuer(config.issuer)
        .withAudience(config.audience)
        .withClaim("tokenType", "access")
        .build()

    fun generateAccessToken(
        userId: Long,
        email: String,
        role: String,
        accountStatus: String,
        fullName: String
    ): Pair<String, Long> {
        val now = Instant.now()
        val ttlSeconds = config.accessTtlMinutes * 60L
        val exp = now.plusSeconds(ttlSeconds)
        val token = JWT.create()
            .withIssuer(config.issuer)
            .withAudience(config.audience)
            .withSubject(userId.toString())
            .withJWTId(UUID.randomUUID().toString())
            .withClaim("email", email)
            .withClaim("role", role)
            .withClaim("status", accountStatus)
            .withClaim("name", fullName)
            .withClaim("tokenType", "access")
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(exp))
            .sign(algorithm)
        return token to ttlSeconds
    }

    fun decodeAccessToken(token: String): DecodedJWT? = try {
        verifier.verify(token)
    } catch (_: Exception) {
        null
    }
}
