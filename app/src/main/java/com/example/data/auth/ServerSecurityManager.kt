package com.example.data.auth

import com.example.data.local.AppDatabase
import com.example.data.local.SecurityDao
import com.example.data.local.UserDao
import com.example.data.model.SecurityAuditLog
import com.example.data.model.User
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Gestionnaire de sécurité serveur et contrôleur d'accès RBAC (Role-Based Access Control).
 * Responsable de la validation cryptographique des jetons JWT, de la vérification de l'authenticité
 * des rôles dans la base de données Room et de l'enregistrement immuable des incidents de sécurité (HTTP 401/403).
 */
class ServerSecurityManager(
    private val userDao: UserDao,
    private val securityDao: SecurityDao
) {
    companion object {
        fun fromDatabase(database: AppDatabase): ServerSecurityManager {
            return ServerSecurityManager(database.userDao(), database.securityDao())
        }
    }

    /**
     * Valide de manière stricte les droits d'accès administrateur à partir d'un jeton JWT
     * ET d'une vérification directe dans la base de données Room.
     * Ne fait JAMAIS confiance au rôle envoyé par le frontend sans validation cryptographique et serveur.
     */
    suspend fun verifyAdminAccess(
        token: String?,
        action: String,
        resource: String
    ): Result<User> = withContext(Dispatchers.IO) {
        // 1. Vérification de la présence du jeton
        if (token.isNullOrBlank()) {
            recordSecurityLog(
                userId = null,
                userEmail = null,
                userRole = "ANONYMOUS",
                action = action,
                resource = resource,
                statusCode = 401,
                details = "Tentative d'accès non authentifié à une ressource protégée.",
                isThreat = true
            )
            return@withContext Result.failure(
                UnauthorizedException("HTTP 401: Non authentifié. Jeton d'accès manquant.")
            )
        }

        // 2. Décodage et vérification cryptographique de la signature HMAC-SHA256
        val payload = JwtManager.verifyAndDecode(token)
        if (payload == null) {
            recordSecurityLog(
                userId = null,
                userEmail = null,
                userRole = "UNKNOWN",
                action = action,
                resource = resource,
                statusCode = 401,
                details = "Jeton JWT invalide, corrompu ou expiré lors d'une requête administrative.",
                isThreat = true
            )
            return@withContext Result.failure(
                UnauthorizedException("HTTP 401: Jeton de session invalide ou expiré.")
            )
        }

        val userId = payload.sub.toLongOrNull()
        if (userId == null) {
            recordSecurityLog(
                userId = null,
                userEmail = payload.email,
                userRole = payload.role,
                action = action,
                resource = resource,
                statusCode = 401,
                details = "Identifiant utilisateur ('sub') invalide dans le jeton.",
                isThreat = true
            )
            return@withContext Result.failure(
                UnauthorizedException("HTTP 401: Identifiant utilisateur invalide.")
            )
        }

        // 3. Vérification du rôle dans les revendications du JWT
        if (payload.role != UserRole.ADMIN.name) {
            recordSecurityLog(
                userId = userId,
                userEmail = payload.email,
                userRole = payload.role,
                action = action,
                resource = resource,
                statusCode = 403,
                details = "Refus d'accès : rôle '${payload.role}' insuffisant pour accéder aux fonctions ADMIN.",
                isThreat = true
            )
            return@withContext Result.failure(
                ForbiddenException(
                    message = "Accès refusé : vous n'avez pas les autorisations nécessaires.",
                    statusCode = 403,
                    attemptedRole = try { UserRole.valueOf(payload.role) } catch (_: Exception) { null }
                )
            )
        }

        // 4. VÉRIFICATION STRICTE CÔTÉ BASE DE DONNÉES (Source de Vérité Réelle)
        val dbUser = userDao.getUserByIdSync(userId)
        if (dbUser == null) {
            recordSecurityLog(
                userId = userId,
                userEmail = payload.email,
                userRole = payload.role,
                action = action,
                resource = resource,
                statusCode = 401,
                details = "Utilisateur $userId inexistant dans la base de données.",
                isThreat = true
            )
            return@withContext Result.failure(
                UnauthorizedException("HTTP 401: Utilisateur introuvable.")
            )
        }

        if (dbUser.isSuspended) {
            recordSecurityLog(
                userId = dbUser.id,
                userEmail = dbUser.email,
                userRole = dbUser.role.name,
                action = action,
                resource = resource,
                statusCode = 403,
                details = "Compte administrateur suspendu.",
                isThreat = true
            )
            return@withContext Result.failure(
                ForbiddenException("HTTP 403: Ce compte administrateur est suspendu.", 403, dbUser.role)
            )
        }

        // Anti-tampering : Vérification que le rôle réel en base est bien ADMIN
        if (dbUser.role != UserRole.ADMIN) {
            recordSecurityLog(
                userId = dbUser.id,
                userEmail = dbUser.email,
                userRole = dbUser.role.name,
                action = "TAMPERED_ROLE_DETECTED",
                resource = resource,
                statusCode = 403,
                details = "ALERTE SÉCURITÉ : Discordance entre le jeton et la base Room (rôle réel=${dbUser.role.name}).",
                isThreat = true
            )
            return@withContext Result.failure(
                ForbiddenException("Accès refusé : vous n'avez pas les autorisations nécessaires.", 403, dbUser.role)
            )
        }

        Result.success(dbUser)
    }

    /**
     * Vérification directe basée sur l'utilisateur actif et son rôle dans la base de données Room.
     */
    suspend fun verifyAdminUser(
        adminUser: User?,
        action: String,
        resource: String
    ): Result<User> = withContext(Dispatchers.IO) {
        if (adminUser == null) {
            recordSecurityLog(
                userId = null,
                userEmail = null,
                userRole = "ANONYMOUS",
                action = action,
                resource = resource,
                statusCode = 401,
                details = "Tentative d'action administrative sans authentification.",
                isThreat = true
            )
            return@withContext Result.failure(
                UnauthorizedException("Non authentifié : veuillez vous connecter avec un compte administrateur.")
            )
        }

        // Re-vérification en direct dans la base Room
        val dbUser = userDao.getUserByIdSync(adminUser.id)
        if (dbUser == null || dbUser.role != UserRole.ADMIN || dbUser.isSuspended) {
            recordSecurityLog(
                userId = adminUser.id,
                userEmail = adminUser.email,
                userRole = adminUser.role.name,
                action = action,
                resource = resource,
                statusCode = 403,
                details = "Tentative d'accès non autorisé par un utilisateur non-admin (${adminUser.role.name}).",
                isThreat = true
            )
            return@withContext Result.failure(
                ForbiddenException("Accès refusé : vous n'avez pas les autorisations nécessaires.", 403, adminUser.role)
            )
        }

        Result.success(dbUser)
    }

    /**
     * Enregistre un événement dans le journal d'audit de sécurité.
     */
    suspend fun recordSecurityLog(
        userId: Long?,
        userEmail: String?,
        userRole: String?,
        action: String,
        resource: String,
        statusCode: Int,
        details: String,
        isThreat: Boolean
    ) = withContext(Dispatchers.IO) {
        try {
            val log = SecurityAuditLog(
                userId = userId,
                userEmail = userEmail,
                userRole = userRole,
                action = action,
                resource = resource,
                statusCode = statusCode,
                details = details,
                isThreat = isThreat
            )
            securityDao.insertLog(log)
        } catch (_: Exception) {
            // Failure to log must not crash the application
        }
    }
}
