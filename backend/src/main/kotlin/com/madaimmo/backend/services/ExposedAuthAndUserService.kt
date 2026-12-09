package com.madaimmo.backend.services

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.config.ConflictException
import com.madaimmo.backend.config.ForbiddenException
import com.madaimmo.backend.config.JwtConfig
import com.madaimmo.backend.config.NotFoundException
import com.madaimmo.backend.config.UnauthorizedException
import com.madaimmo.backend.db.tables.*
import com.madaimmo.backend.models.dto.*
import com.madaimmo.backend.security.AuthPrincipal
import com.madaimmo.backend.security.JwtService
import com.madaimmo.backend.security.PasswordHasher
import com.madaimmo.backend.security.PrivateFileStorage
import com.madaimmo.backend.services.DateTimeUtils.toEpochMillis
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.Base64

class ExposedAuthAndUserService(
    private val db: Database,
    private val jwtConfig: JwtConfig,
    private val jwtService: JwtService,
    private val fileStorage: PrivateFileStorage
) : AuthAndUserService {

    companion object {
        private val ALLOWED_PUBLIC_ROLES = setOf("USER", "OWNER", "AGENT")
        private val ALL_ROLES = setOf("USER", "OWNER", "AGENT", "ADMIN")
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }

    override fun isUserActive(userId: Long): Boolean = transaction(db) {
        UsersTable.selectAll()
            .where { (UsersTable.id eq userId) and UsersTable.deletedAt.isNull() }
            .limit(1)
            .firstOrNull()
            ?.let { !it[UsersTable.isSuspended] && it[UsersTable.accountStatus] != "REJECTED" } ?: false
    }

    override fun resolveActivePrincipal(userId: Long): AuthPrincipal? = transaction(db) {
        UsersTable.selectAll()
            .where { (UsersTable.id eq userId) and UsersTable.deletedAt.isNull() }
            .limit(1)
            .firstOrNull()
            ?.takeIf { !it[UsersTable.isSuspended] && it[UsersTable.accountStatus] != "REJECTED" }
            ?.let { row ->
                AuthPrincipal(
                    userId = row[UsersTable.id].value,
                    email = row[UsersTable.email],
                    role = row[UsersTable.role],
                    accountStatus = row[UsersTable.accountStatus]
                )
            }
    }

    override fun log(
        userId: Long?,
        userEmail: String?,
        userRole: String?,
        action: String,
        resource: String,
        statusCode: Int,
        details: String,
        isThreat: Boolean,
        ipAddress: String?,
        userAgent: String?
    ) {
        runCatching {
            transaction(db) {
                SecurityAuditLogsTable.insert {
                    it[SecurityAuditLogsTable.timestamp] = DateTimeUtils.nowUtc()
                    it[SecurityAuditLogsTable.userId] = userId
                    it[SecurityAuditLogsTable.userEmail] = userEmail
                    it[SecurityAuditLogsTable.userRole] = userRole
                    it[SecurityAuditLogsTable.action] = action.take(100)
                    it[SecurityAuditLogsTable.resource] = resource.take(255)
                    it[SecurityAuditLogsTable.statusCode] = statusCode
                    it[SecurityAuditLogsTable.details] = details
                    it[SecurityAuditLogsTable.isThreat] = isThreat
                    it[SecurityAuditLogsTable.ipAddress] = ipAddress?.take(64)
                    it[SecurityAuditLogsTable.userAgent] = userAgent
                }
            }
        }
    }

    override fun register(request: RegisterRequestDto, ipAddress: String?, userAgent: String?): UserDto {
        val cleanEmail = request.email.trim().lowercase()
        val requestedRole = request.role.trim().uppercase()

        if (requestedRole == "ADMIN") {
            log(
                userEmail = cleanEmail,
                userRole = "ADMIN",
                action = "ROLE_ESCALATION_ATTEMPT_REGISTER",
                resource = "/api/v1/auth/register",
                statusCode = 403,
                details = "Tentative d'inscription publique interdite avec le rôle ADMIN.",
                isThreat = true,
                ipAddress = ipAddress,
                userAgent = userAgent
            )
            throw ForbiddenException("La création publique d'un compte ADMIN est strictement interdite.")
        }
        if (requestedRole !in ALLOWED_PUBLIC_ROLES) {
            throw BadRequestException("Rôle invalide : $requestedRole (autorisés: USER, OWNER, AGENT).")
        }
        if (request.firstName.isBlank() || request.lastName.isBlank()) {
            throw BadRequestException("Le prénom et le nom sont obligatoires.")
        }
        if (!EMAIL_REGEX.matches(cleanEmail)) {
            throw BadRequestException("Adresse email invalide.")
        }
        if (request.password.length < 6) {
            throw BadRequestException("Le mot de passe doit contenir au moins 6 caractères.")
        }

        val mutationUuid = DateTimeUtils.parseUuidOrNull(request.clientMutationUuid)
        val hashed = PasswordHasher.hashPassword(request.password)
        val initialStatus = if (requestedRole == "USER") "ACTIVE" else "PENDING_APPROVAL"

        return transaction(db) {
            if (mutationUuid != null) {
                UsersTable.selectAll()
                    .where { UsersTable.clientMutationUuid eq mutationUuid }
                    .limit(1)
                    .firstOrNull()
                    ?.let { return@transaction it.toUserDto() }
            }

            val existing = UsersTable.selectAll()
                .where { UsersTable.email.lowerCase() eq cleanEmail }
                .limit(1)
                .firstOrNull()
            if (existing != null) {
                throw ConflictException("Un compte existe déjà avec cette adresse email.")
            }

            val resolvedAgencyId = if (requestedRole == "AGENT" && request.agencyId != null) {
                val agencyExists = AgenciesTable.selectAll().where { AgenciesTable.id eq request.agencyId }.limit(1).any()
                if (!agencyExists) throw BadRequestException("Agence introuvable (ID=${request.agencyId}).")
                request.agencyId
            } else null

            val now = DateTimeUtils.nowUtc()
            val insertedId = UsersTable.insertAndGetId {
                it[firstName] = request.firstName.trim()
                it[lastName] = request.lastName.trim()
                it[email] = cleanEmail
                it[phone] = request.phone.trim()
                it[passwordHash] = hashed
                it[role] = requestedRole
                it[accountStatus] = initialStatus
                it[photoUrl] = ""
                it[bio] = ""
                it[emailVerified] = false
                it[isSuspended] = false
                it[agencyId] = resolvedAgencyId
                it[idCardNumber] = request.idCardNumber.trim()
                it[professionalLicense] = request.professionalLicense.trim()
                it[verificationStatus] = if (request.idCardNumber.isNotBlank()) "EN_ATTENTE" else "NON_SOUMIS"
                it[clientMutationUuid] = mutationUuid
                it[createdAt] = now
                it[updatedAt] = now
            }.value

            SecurityAuditLogsTable.insert {
                it[timestamp] = now
                it[userId] = insertedId
                it[userEmail] = cleanEmail
                it[userRole] = requestedRole
                it[action] = "USER_REGISTERED"
                it[resource] = "/api/v1/auth/register"
                it[statusCode] = 201
                it[details] = "Nouvel utilisateur inscrit ($requestedRole / $initialStatus)."
                it[isThreat] = false
                it[SecurityAuditLogsTable.ipAddress] = ipAddress
                it[SecurityAuditLogsTable.userAgent] = userAgent
            }

            UsersTable.selectAll().where { UsersTable.id eq insertedId }.single().toUserDto()
        }
    }

    override fun login(request: LoginRequestDto, ipAddress: String?, userAgent: String?): AuthResponseDto {
        val cleanEmail = request.email.trim().lowercase()
        if (cleanEmail.isBlank() || request.password.isBlank()) {
            throw BadRequestException("Email et mot de passe requis.")
        }

        val row = transaction(db) {
            UsersTable.selectAll()
                .where { (UsersTable.email.lowerCase() eq cleanEmail) and UsersTable.deletedAt.isNull() }
                .limit(1)
                .firstOrNull()
        }

        if (row == null || !PasswordHasher.verifyPassword(request.password, row[UsersTable.passwordHash])) {
            log(
                userId = row?.get(UsersTable.id)?.value,
                userEmail = cleanEmail,
                userRole = row?.get(UsersTable.role) ?: "UNKNOWN",
                action = "FAILED_LOGIN",
                resource = "/api/v1/auth/login",
                statusCode = 401,
                details = "Tentative de connexion avec identifiants invalides.",
                isThreat = true,
                ipAddress = ipAddress,
                userAgent = userAgent
            )
            throw UnauthorizedException("Identifiants incorrects.")
        }

        if (row[UsersTable.isSuspended]) {
            log(
                userId = row[UsersTable.id].value,
                userEmail = cleanEmail,
                userRole = row[UsersTable.role],
                action = "SUSPENDED_ACCOUNT_LOGIN",
                resource = "/api/v1/auth/login",
                statusCode = 403,
                details = "Tentative de connexion d'un compte suspendu.",
                isThreat = true,
                ipAddress = ipAddress,
                userAgent = userAgent
            )
            throw ForbiddenException("Ce compte a été suspendu par un administrateur.")
        }

        if (row[UsersTable.accountStatus] == "REJECTED") {
            log(
                userId = row[UsersTable.id].value,
                userEmail = cleanEmail,
                userRole = row[UsersTable.role],
                action = "REJECTED_ACCOUNT_LOGIN",
                resource = "/api/v1/auth/login",
                statusCode = 403,
                details = "Tentative de connexion d'un compte refusé.",
                isThreat = true,
                ipAddress = ipAddress,
                userAgent = userAgent
            )
            throw ForbiddenException("Votre demande de compte a été refusée par un administrateur.")
        }

        return issueSessionTokens(row.toUserDto(), ipAddress, userAgent)
    }

    override fun refresh(request: RefreshTokenRequestDto, ipAddress: String?, userAgent: String?): AuthResponseDto {
        val rawToken = request.refreshToken.trim()
        if (rawToken.isBlank()) {
            throw BadRequestException("Refresh token requis.")
        }
        val tokenHash = PasswordHasher.sha256Hex(rawToken)
        val now = DateTimeUtils.nowUtc()

        return transaction(db) {
            val tokenRow = RefreshTokensTable.selectAll()
                .where { RefreshTokensTable.tokenHash eq tokenHash }
                .limit(1)
                .firstOrNull()
                ?: throw UnauthorizedException("Refresh token invalide.")

            if (tokenRow[RefreshTokensTable.revokedAt] != null || tokenRow[RefreshTokensTable.expiresAt].isBefore(now)) {
                throw UnauthorizedException("Refresh token révoqué ou expiré.")
            }

            val userRow = UsersTable.selectAll()
                .where { (UsersTable.id eq tokenRow[RefreshTokensTable.userId].value) and UsersTable.deletedAt.isNull() }
                .limit(1)
                .firstOrNull()
                ?: throw UnauthorizedException("Utilisateur associé introuvable.")

            if (userRow[UsersTable.isSuspended]) {
                throw ForbiddenException("Compte suspendu.")
            }
            if (userRow[UsersTable.accountStatus] == "REJECTED") {
                throw ForbiddenException("Compte refusé.")
            }

            val user = userRow.toUserDto()
            val (accessToken, ttlSeconds) = jwtService.generateAccessToken(
                userId = user.id,
                email = user.email,
                role = user.role,
                accountStatus = user.accountStatus,
                fullName = "${user.firstName} ${user.lastName}"
            )
            val newRawRefresh = PasswordHasher.generateSecureToken(32)
            val newHash = PasswordHasher.sha256Hex(newRawRefresh)
            val refreshExp = now.plusDays(jwtConfig.refreshTtlDays)

            val newRefreshId = RefreshTokensTable.insertAndGetId {
                it[userId] = user.id
                it[RefreshTokensTable.tokenHash] = newHash
                it[expiresAt] = refreshExp
                it[RefreshTokensTable.userAgent] = userAgent.orEmpty()
                it[RefreshTokensTable.ipAddress] = ipAddress
                it[createdAt] = now
            }.value

            RefreshTokensTable.update({ RefreshTokensTable.id eq tokenRow[RefreshTokensTable.id].value }) {
                it[revokedAt] = now
                it[replacedByTokenId] = newRefreshId
            }

            AuthResponseDto(
                user = user,
                tokens = AuthTokensDto(
                    accessToken = accessToken,
                    refreshToken = newRawRefresh,
                    expiresIn = ttlSeconds
                )
            )
        }
    }

    override fun logout(principal: AuthPrincipal?, request: LogoutRequestDto?) {
        val now = DateTimeUtils.nowUtc()
        transaction(db) {
            val rawRefresh = request?.refreshToken?.trim()
            if (!rawRefresh.isNullOrBlank()) {
                val hash = PasswordHasher.sha256Hex(rawRefresh)
                RefreshTokensTable.update({
                    (RefreshTokensTable.tokenHash eq hash) and RefreshTokensTable.revokedAt.isNull()
                }) {
                    it[revokedAt] = now
                }
            } else if (principal != null) {
                RefreshTokensTable.update({
                    (RefreshTokensTable.userId eq principal.userId) and RefreshTokensTable.revokedAt.isNull()
                }) {
                    it[revokedAt] = now
                }
            }
        }
    }

    override fun requestPasswordReset(request: PasswordResetRequestDto): MessageResponseDto {
        val cleanEmail = request.email.trim().lowercase()
        if (!EMAIL_REGEX.matches(cleanEmail)) {
            throw BadRequestException("Adresse email invalide.")
        }

        val now = DateTimeUtils.nowUtc()
        transaction(db) {
            val userRow = UsersTable.selectAll()
                .where { (UsersTable.email.lowerCase() eq cleanEmail) and UsersTable.deletedAt.isNull() }
                .limit(1)
                .firstOrNull()
                ?: return@transaction

            if (userRow[UsersTable.isSuspended] || userRow[UsersTable.accountStatus] == "REJECTED") {
                return@transaction
            }

            val otp = PasswordHasher.generateNumericOtp(6)
            PasswordResetTokensTable.insert {
                it[userId] = userRow[UsersTable.id].value
                it[email] = cleanEmail
                it[codeHash] = PasswordHasher.sha256Hex(otp)
                it[expiresAt] = now.plusMinutes(15)
                it[createdAt] = now
            }
            SecurityAuditLogsTable.insert {
                it[timestamp] = now
                it[userId] = userRow[UsersTable.id].value
                it[userEmail] = cleanEmail
                it[userRole] = userRow[UsersTable.role]
                it[action] = "PASSWORD_RESET_REQUESTED"
                it[resource] = "/api/v1/auth/password-reset/request"
                it[statusCode] = 200
                it[details] = "Jeton de réinitialisation généré (valide 15 min)."
                it[isThreat] = false
            }
        }
        return MessageResponseDto("Si un compte actif existe pour cet email, un code de réinitialisation sécurisé a été émis (valide 15 minutes).")
    }

    override fun resetPassword(request: PasswordResetConfirmDto): MessageResponseDto {
        val cleanEmail = request.email.trim().lowercase()
        if (request.newPassword.length < 6) {
            throw BadRequestException("Le nouveau mot de passe doit contenir au moins 6 caractères.")
        }
        if (request.code.isBlank()) {
            throw BadRequestException("Code de vérification requis.")
        }

        val codeHash = PasswordHasher.sha256Hex(request.code.trim())
        val now = DateTimeUtils.nowUtc()
        val newPwdHash = PasswordHasher.hashPassword(request.newPassword)

        transaction(db) {
            val resetRow = PasswordResetTokensTable.selectAll()
                .where {
                    (PasswordResetTokensTable.email.lowerCase() eq cleanEmail) and
                        (PasswordResetTokensTable.codeHash eq codeHash) and
                        PasswordResetTokensTable.usedAt.isNull()
                }
                .orderBy(PasswordResetTokensTable.createdAt to SortOrder.DESC)
                .limit(1)
                .firstOrNull()
                ?: throw UnauthorizedException("Code de réinitialisation invalide.")

            if (resetRow[PasswordResetTokensTable.expiresAt].isBefore(now)) {
                throw UnauthorizedException("Code de réinitialisation expiré.")
            }

            val targetUserId = resetRow[PasswordResetTokensTable.userId].value
            UsersTable.update({ UsersTable.id eq targetUserId }) {
                it[passwordHash] = newPwdHash
                it[updatedAt] = now
            }
            PasswordResetTokensTable.update({ PasswordResetTokensTable.id eq resetRow[PasswordResetTokensTable.id].value }) {
                it[usedAt] = now
            }
            RefreshTokensTable.update({ (RefreshTokensTable.userId eq targetUserId) and RefreshTokensTable.revokedAt.isNull() }) {
                it[revokedAt] = now
            }
        }
        return MessageResponseDto("Mot de passe réinitialisé avec succès.")
    }

    override fun changePassword(principal: AuthPrincipal, request: ChangePasswordRequestDto): MessageResponseDto {
        if (request.newPassword.length < 6) {
            throw BadRequestException("Le nouveau mot de passe doit contenir au moins 6 caractères.")
        }
        val newHash = PasswordHasher.hashPassword(request.newPassword)
        val now = DateTimeUtils.nowUtc()

        transaction(db) {
            val userRow = UsersTable.selectAll()
                .where { (UsersTable.id eq principal.userId) and UsersTable.deletedAt.isNull() }
                .singleOrNull()
                ?: throw NotFoundException("Utilisateur introuvable.")

            if (!PasswordHasher.verifyPassword(request.currentPassword, userRow[UsersTable.passwordHash])) {
                throw UnauthorizedException("Mot de passe actuel incorrect.")
            }

            UsersTable.update({ UsersTable.id eq principal.userId }) {
                it[passwordHash] = newHash
                it[updatedAt] = now
            }
            RefreshTokensTable.update({ (RefreshTokensTable.userId eq principal.userId) and RefreshTokensTable.revokedAt.isNull() }) {
                it[revokedAt] = now
            }
        }
        return MessageResponseDto("Mot de passe mis à jour avec succès.")
    }

    override fun getProfile(principal: AuthPrincipal): UserDto = transaction(db) {
        UsersTable.selectAll()
            .where { (UsersTable.id eq principal.userId) and UsersTable.deletedAt.isNull() }
            .singleOrNull()
            ?.toUserDto()
            ?: throw NotFoundException("Profil utilisateur introuvable.")
    }

    override fun updateProfile(principal: AuthPrincipal, request: ProfileUpdateRequestDto): UserDto {
        if (request.firstName.isBlank() || request.lastName.isBlank()) {
            throw BadRequestException("Le prénom et le nom sont requis.")
        }
        val now = DateTimeUtils.nowUtc()
        return transaction(db) {
            UsersTable.update({ (UsersTable.id eq principal.userId) and UsersTable.deletedAt.isNull() }) {
                it[firstName] = request.firstName.trim()
                it[lastName] = request.lastName.trim()
                it[phone] = request.phone.trim()
                it[bio] = request.bio.trim()
                request.photoUrl?.let { photo -> it[photoUrl] = photo.trim() }
                it[updatedAt] = now
            }
            UsersTable.selectAll().where { UsersTable.id eq principal.userId }.single().toUserDto()
        }
    }

    override fun listOwners(): List<OwnerSummaryDto> = transaction(db) {
        UsersTable.selectAll()
            .where {
                (UsersTable.role eq "OWNER") and
                    (UsersTable.accountStatus eq "ACTIVE") and
                    (UsersTable.isSuspended eq false) and
                    UsersTable.deletedAt.isNull()
            }
            .orderBy(UsersTable.firstName to SortOrder.ASC)
            .map {
                OwnerSummaryDto(
                    id = it[UsersTable.id].value,
                    fullName = "${it[UsersTable.firstName]} ${it[UsersTable.lastName]}",
                    email = it[UsersTable.email],
                    phone = it[UsersTable.phone]
                )
            }
    }

    override fun listUsers(principal: AuthPrincipal): List<UserDto> {
        requireAdmin(principal, "/api/v1/admin/users")
        return transaction(db) {
            UsersTable.selectAll()
                .where { UsersTable.deletedAt.isNull() }
                .orderBy(UsersTable.createdAt to SortOrder.DESC)
                .map { it.toUserDto() }
        }
    }

    override fun adminCreateUser(principal: AuthPrincipal, request: AdminCreateUserRequestDto): UserDto {
        requireAdmin(principal, "/api/v1/admin/users")
        val cleanEmail = request.email.trim().lowercase()
        val roleUpper = request.role.trim().uppercase()
        if (roleUpper !in ALL_ROLES) {
            throw BadRequestException("Rôle invalide : $roleUpper.")
        }
        if (!EMAIL_REGEX.matches(cleanEmail)) {
            throw BadRequestException("Email invalide.")
        }
        if (request.firstName.isBlank() || request.lastName.isBlank() || request.password.length < 6) {
            throw BadRequestException("Prénom, nom et mot de passe (>= 6 car.) requis.")
        }
        val hashed = PasswordHasher.hashPassword(request.password)
        val now = DateTimeUtils.nowUtc()
        return transaction(db) {
            val dup = UsersTable.selectAll().where { UsersTable.email.lowerCase() eq cleanEmail }.any()
            if (dup) throw ConflictException("Un utilisateur existe déjà avec cet email.")

            val status = if (request.approveImmediately || roleUpper == "USER" || roleUpper == "ADMIN") {
                "ACTIVE"
            } else {
                "PENDING_APPROVAL"
            }
            val newId = UsersTable.insertAndGetId {
                it[firstName] = request.firstName.trim()
                it[lastName] = request.lastName.trim()
                it[email] = cleanEmail
                it[phone] = request.phone.trim()
                it[passwordHash] = hashed
                it[role] = roleUpper
                it[accountStatus] = status
                it[emailVerified] = true
                it[isSuspended] = false
                it[agencyId] = request.agencyId
                it[createdAt] = now
                it[updatedAt] = now
            }.value
            UsersTable.selectAll().where { UsersTable.id eq newId }.single().toUserDto()
        }
    }

    override fun adminApproveUser(principal: AuthPrincipal, targetUserId: Long): UserDto {
        requireAdmin(principal, "/api/v1/admin/users/$targetUserId/approve")
        return updateAccountStatus(principal, targetUserId, "ACTIVE", "ADMIN_USER_APPROVED")
    }

    override fun adminRejectUser(principal: AuthPrincipal, targetUserId: Long): UserDto {
        requireAdmin(principal, "/api/v1/admin/users/$targetUserId/reject")
        return updateAccountStatus(principal, targetUserId, "REJECTED", "ADMIN_USER_REJECTED")
    }

    private fun updateAccountStatus(
        principal: AuthPrincipal,
        targetUserId: Long,
        newStatus: String,
        auditAction: String
    ): UserDto {
        val now = DateTimeUtils.nowUtc()
        return transaction(db) {
            val exists = UsersTable.selectAll()
                .where { (UsersTable.id eq targetUserId) and UsersTable.deletedAt.isNull() }
                .limit(1)
                .firstOrNull()
                ?: throw NotFoundException("Utilisateur introuvable (ID=$targetUserId).")

            UsersTable.update({ UsersTable.id eq targetUserId }) {
                it[accountStatus] = newStatus
                it[updatedAt] = now
            }
            if (newStatus == "REJECTED") {
                RefreshTokensTable.update({ (RefreshTokensTable.userId eq targetUserId) and RefreshTokensTable.revokedAt.isNull() }) {
                    it[revokedAt] = now
                }
            }
            NotificationsTable.insert {
                it[userId] = targetUserId
                it[title] = if (newStatus == "ACTIVE") "Compte validé" else "Compte refusé"
                it[message] = if (newStatus == "ACTIVE") {
                    "Votre compte MadaImmo (${exists[UsersTable.role]}) a été approuvé par l'administrateur."
                } else {
                    "Votre demande d'activation de compte a été refusée par l'administrateur."
                }
                it[type] = "ACCOUNT"
                it[isRead] = false
                it[relatedEntityType] = "USER"
                it[relatedEntityId] = targetUserId
                it[createdAt] = now
            }
            SecurityAuditLogsTable.insert {
                it[timestamp] = now
                it[userId] = principal.userId
                it[userEmail] = principal.email
                it[userRole] = principal.role
                it[action] = auditAction
                it[resource] = "/api/v1/admin/users/$targetUserId"
                it[statusCode] = 200
                it[details] = "Statut compte ID=$targetUserId -> $newStatus par Admin ID=${principal.userId}."
                it[isThreat] = false
            }
            UsersTable.selectAll().where { UsersTable.id eq targetUserId }.single().toUserDto()
        }
    }

    override fun adminChangeUserRole(
        principal: AuthPrincipal,
        targetUserId: Long,
        request: AdminChangeRoleRequestDto
    ): UserDto {
        requireAdmin(principal, "/api/v1/admin/users/$targetUserId/role")
        val targetRole = request.role.trim().uppercase()
        if (targetRole !in ALL_ROLES) {
            throw BadRequestException("Rôle invalide : $targetRole.")
        }
        val now = DateTimeUtils.nowUtc()
        return transaction(db) {
            val row = UsersTable.selectAll()
                .where { (UsersTable.id eq targetUserId) and UsersTable.deletedAt.isNull() }
                .singleOrNull()
                ?: throw NotFoundException("Utilisateur introuvable.")
            if (row[UsersTable.id].value == principal.userId && targetRole != "ADMIN") {
                throw BadRequestException("Un administrateur ne peut pas rétrograder son propre rôle.")
            }
            val previousRole = row[UsersTable.role]
            UsersTable.update({ UsersTable.id eq targetUserId }) {
                it[role] = targetRole
                it[updatedAt] = now
            }
            if (previousRole != targetRole) {
                RefreshTokensTable.update({ (RefreshTokensTable.userId eq targetUserId) and RefreshTokensTable.revokedAt.isNull() }) {
                    it[revokedAt] = now
                }
                SecurityAuditLogsTable.insert {
                    it[timestamp] = now
                    it[userId] = principal.userId
                    it[userEmail] = principal.email
                    it[userRole] = principal.role
                    it[action] = "ADMIN_USER_ROLE_CHANGED"
                    it[resource] = "/api/v1/admin/users/$targetUserId/role"
                    it[statusCode] = 200
                    it[details] = "Rôle utilisateur ID=$targetUserId modifié ($previousRole -> $targetRole)."
                    it[isThreat] = false
                }
            }
            UsersTable.selectAll().where { UsersTable.id eq targetUserId }.single().toUserDto()
        }
    }

    override fun adminSetSuspended(
        principal: AuthPrincipal,
        targetUserId: Long,
        request: AdminSuspendRequestDto
    ): UserDto {
        requireAdmin(principal, "/api/v1/admin/users/$targetUserId/suspend")
        if (targetUserId == principal.userId && request.suspended) {
            throw BadRequestException("Impossible de suspendre votre propre compte administrateur.")
        }
        val now = DateTimeUtils.nowUtc()
        return transaction(db) {
            val updated = UsersTable.update({ (UsersTable.id eq targetUserId) and UsersTable.deletedAt.isNull() }) {
                it[isSuspended] = request.suspended
                it[updatedAt] = now
            }
            if (updated == 0) throw NotFoundException("Utilisateur introuvable.")
            if (request.suspended) {
                RefreshTokensTable.update({ (RefreshTokensTable.userId eq targetUserId) and RefreshTokensTable.revokedAt.isNull() }) {
                    it[revokedAt] = now
                }
            }
            UsersTable.selectAll().where { UsersTable.id eq targetUserId }.single().toUserDto()
        }
    }

    override fun adminDeleteUser(principal: AuthPrincipal, targetUserId: Long): MessageResponseDto {
        requireAdmin(principal, "/api/v1/admin/users/$targetUserId")
        if (targetUserId == principal.userId) {
            throw BadRequestException("Impossible de supprimer votre propre compte administrateur.")
        }
        val now = DateTimeUtils.nowUtc()
        transaction(db) {
            val updated = UsersTable.update({ (UsersTable.id eq targetUserId) and UsersTable.deletedAt.isNull() }) {
                it[deletedAt] = now
                it[isSuspended] = true
                it[updatedAt] = now
            }
            if (updated == 0) throw NotFoundException("Utilisateur introuvable.")
            RefreshTokensTable.update({ (RefreshTokensTable.userId eq targetUserId) and RefreshTokensTable.revokedAt.isNull() }) {
                it[revokedAt] = now
            }
        }
        return MessageResponseDto("Compte utilisateur désactivé et archivé.")
    }

    override fun submitKycDocument(principal: AuthPrincipal, request: KycUploadRequestDto): IdentityDocumentDto {
        val docType = request.documentType.trim().uppercase()
        if (docType !in setOf("CIN", "PASSPORT", "PRO_CARD", "NIF_STAT")) {
            throw BadRequestException("Type de pièce d'identité invalide : $docType.")
        }
        if (request.documentNumber.isBlank() || request.contentBase64.isBlank()) {
            throw BadRequestException("Numéro de document et fichier encodé requis.")
        }
        val bytes = fileStorage.decodeBase64WithinLimit(request.contentBase64)
        val stored = fileStorage.storePrivateDocument(
            subDirectory = "kyc/user_${principal.userId}",
            originalFileName = request.fileName,
            bytes = bytes
        )
        val now = DateTimeUtils.nowUtc()
        return transaction(db) {
            val docId = IdentityDocumentsTable.insertAndGetId {
                it[userId] = principal.userId
                it[userRole] = principal.role
                it[documentType] = docType
                it[documentNumber] = request.documentNumber.trim()
                it[professionalReference] = request.professionalReference.trim()
                it[originalFileName] = stored.originalFileName
                it[storedFilePath] = stored.relativePath
                it[mimeType] = stored.mimeType
                it[fileSizeBytes] = stored.fileSizeBytes
                it[sha256Checksum] = stored.sha256Checksum
                it[status] = "PENDING"
                it[submittedAt] = now
                it[updatedAt] = now
            }.value

            UsersTable.update({ UsersTable.id eq principal.userId }) {
                it[idCardNumber] = request.documentNumber.trim()
                if (request.professionalReference.isNotBlank()) {
                    it[professionalLicense] = request.professionalReference.trim()
                }
                it[verificationStatus] = "EN_ATTENTE"
                it[updatedAt] = now
            }

            IdentityReviewLogsTable.insert {
                it[documentId] = docId
                it[targetUserId] = principal.userId
                it[actorUserId] = principal.userId
                it[actorRole] = principal.role
                it[action] = "KYC_SUBMITTED"
                it[previousStatus] = "NON_SOUMIS"
                it[newStatus] = "PENDING"
                it[notes] = "Pièce $docType (${request.documentNumber.trim()}) soumise."
                it[timestamp] = now
            }

            IdentityDocumentsTable.selectAll().where { IdentityDocumentsTable.id eq docId }.single().toIdentityDocumentDto()
        }
    }

    override fun listKycDocuments(principal: AuthPrincipal, targetUserId: Long?): List<IdentityDocumentDto> = transaction(db) {
        val query = if (principal.role == "ADMIN") {
            if (targetUserId != null) {
                IdentityDocumentsTable.selectAll().where { IdentityDocumentsTable.userId eq targetUserId }
            } else {
                IdentityDocumentsTable.selectAll()
            }
        } else {
            if (targetUserId != null && targetUserId != principal.userId) {
                throw ForbiddenException("Accès refusé aux pièces KYC d'un autre utilisateur.")
            }
            IdentityDocumentsTable.selectAll().where { IdentityDocumentsTable.userId eq principal.userId }
        }
        query.orderBy(IdentityDocumentsTable.submittedAt to SortOrder.DESC).map { it.toIdentityDocumentDto() }
    }

    override fun downloadKycDocument(principal: AuthPrincipal, docId: Long): BinaryDownloadResult {
        val row = transaction(db) {
            IdentityDocumentsTable.selectAll().where { IdentityDocumentsTable.id eq docId }.singleOrNull()
        } ?: throw NotFoundException("Pièce KYC introuvable.")

        val ownerId = row[IdentityDocumentsTable.userId].value
        if (principal.role != "ADMIN" && ownerId != principal.userId) {
            log(
                userId = principal.userId,
                userEmail = principal.email,
                userRole = principal.role,
                action = "UNAUTHORIZED_KYC_DOWNLOAD",
                resource = "/api/v1/kyc/documents/$docId/download",
                statusCode = 403,
                details = "Tentative de téléchargement d'une pièce d'identité appartenant à userId=$ownerId.",
                isThreat = true
            )
            throw ForbiddenException("Accès refusé à cette pièce justificative.")
        }

        val (_, bytes) = fileStorage.readPrivateFile(row[IdentityDocumentsTable.storedFilePath])
            ?: throw NotFoundException("Fichier physique introuvable dans le stockage privé.")

        return BinaryDownloadResult(
            fileName = row[IdentityDocumentsTable.originalFileName],
            mimeType = row[IdentityDocumentsTable.mimeType],
            bytes = bytes
        )
    }

    override fun reviewKycDocument(
        principal: AuthPrincipal,
        docId: Long,
        request: KycReviewRequestDto
    ): IdentityDocumentDto {
        requireAdmin(principal, "/api/v1/admin/kyc/documents/$docId/review")
        if (!request.approved && request.notes.isBlank()) {
            throw BadRequestException("Un motif est obligatoire en cas de refus KYC.")
        }
        val newStatus = if (request.approved) "APPROVED" else "REJECTED"
        val userVerifStatus = if (request.approved) "VERIFIE" else "REFUSE"
        val now = DateTimeUtils.nowUtc()

        return transaction(db) {
            val row = IdentityDocumentsTable.selectAll().where { IdentityDocumentsTable.id eq docId }.singleOrNull()
                ?: throw NotFoundException("Document KYC introuvable.")

            val targetUserId = row[IdentityDocumentsTable.userId].value
            val prevStatus = row[IdentityDocumentsTable.status]

            IdentityDocumentsTable.update({ IdentityDocumentsTable.id eq docId }) {
                it[status] = newStatus
                it[reviewNotes] = request.notes.trim()
                it[reviewedByAdminId] = principal.userId
                it[reviewedAt] = now
                it[updatedAt] = now
            }

            UsersTable.update({ UsersTable.id eq targetUserId }) {
                it[verificationStatus] = userVerifStatus
                it[verificationNotes] = request.notes.trim()
                if (request.approved) {
                    it[accountStatus] = "ACTIVE"
                }
                it[updatedAt] = now
            }

            IdentityReviewLogsTable.insert {
                it[documentId] = docId
                it[IdentityReviewLogsTable.targetUserId] = targetUserId
                it[actorUserId] = principal.userId
                it[actorRole] = principal.role
                it[action] = if (request.approved) "KYC_APPROVED" else "KYC_REJECTED"
                it[previousStatus] = prevStatus
                it[IdentityReviewLogsTable.newStatus] = newStatus
                it[notes] = request.notes.trim()
                it[timestamp] = now
            }

            NotificationsTable.insert {
                it[userId] = targetUserId
                it[title] = if (request.approved) "Identité vérifiée" else "Pièce d'identité refusée"
                it[message] = if (request.approved) {
                    "Votre dossier d'identité a été validé."
                } else {
                    "Votre justificatif d'identité a été refusé : ${request.notes.trim()}"
                }
                it[type] = "IDENTITY_VERIFICATION"
                it[isRead] = false
                it[relatedEntityType] = "KYC"
                it[relatedEntityId] = docId
                it[createdAt] = now
            }

            IdentityDocumentsTable.selectAll().where { IdentityDocumentsTable.id eq docId }.single().toIdentityDocumentDto()
        }
    }

    override fun listIdentityReviewLogs(principal: AuthPrincipal, targetUserId: Long?): List<IdentityReviewLogDto> =
        transaction(db) {
            val query = if (principal.role == "ADMIN") {
                if (targetUserId != null) {
                    IdentityReviewLogsTable.selectAll().where { IdentityReviewLogsTable.targetUserId eq targetUserId }
                } else {
                    IdentityReviewLogsTable.selectAll()
                }
            } else {
                IdentityReviewLogsTable.selectAll().where { IdentityReviewLogsTable.targetUserId eq principal.userId }
            }
            query.orderBy(IdentityReviewLogsTable.timestamp to SortOrder.DESC).limit(200).map {
                IdentityReviewLogDto(
                    id = it[IdentityReviewLogsTable.id].value,
                    documentId = it[IdentityReviewLogsTable.documentId].value,
                    targetUserId = it[IdentityReviewLogsTable.targetUserId].value,
                    actorUserId = it[IdentityReviewLogsTable.actorUserId]?.value,
                    actorRole = it[IdentityReviewLogsTable.actorRole],
                    action = it[IdentityReviewLogsTable.action],
                    previousStatus = it[IdentityReviewLogsTable.previousStatus],
                    newStatus = it[IdentityReviewLogsTable.newStatus],
                    notes = it[IdentityReviewLogsTable.notes],
                    timestampMillis = it[IdentityReviewLogsTable.timestamp].toEpochMillis()
                )
            }
        }

    override fun listSecurityLogs(principal: AuthPrincipal, threatsOnly: Boolean, limit: Int): List<SecurityAuditLogDto> {
        requireAdmin(principal, "/api/v1/admin/security-logs")
        return transaction(db) {
            val q = if (threatsOnly) {
                SecurityAuditLogsTable.selectAll().where { SecurityAuditLogsTable.isThreat eq true }
            } else {
                SecurityAuditLogsTable.selectAll()
            }
            q.orderBy(SecurityAuditLogsTable.timestamp to SortOrder.DESC)
                .limit(limit.coerceIn(1, 500))
                .map {
                    SecurityAuditLogDto(
                        id = it[SecurityAuditLogsTable.id].value,
                        timestampMillis = it[SecurityAuditLogsTable.timestamp].toEpochMillis(),
                        userId = it[SecurityAuditLogsTable.userId]?.value,
                        userEmail = it[SecurityAuditLogsTable.userEmail],
                        userRole = it[SecurityAuditLogsTable.userRole],
                        action = it[SecurityAuditLogsTable.action],
                        resource = it[SecurityAuditLogsTable.resource],
                        statusCode = it[SecurityAuditLogsTable.statusCode],
                        details = it[SecurityAuditLogsTable.details],
                        isThreat = it[SecurityAuditLogsTable.isThreat]
                    )
                }
        }
    }

    override fun listAgencies(): List<AgencyDto> = transaction(db) {
        AgenciesTable.selectAll()
            .where { (AgenciesTable.isActive eq true) and AgenciesTable.deletedAt.isNull() }
            .orderBy(AgenciesTable.name to SortOrder.ASC)
            .map {
                AgencyDto(
                    id = it[AgenciesTable.id].value,
                    name = it[AgenciesTable.name],
                    logoUrl = it[AgenciesTable.logoUrl],
                    address = it[AgenciesTable.address],
                    phone = it[AgenciesTable.phone],
                    email = it[AgenciesTable.email],
                    website = it[AgenciesTable.website],
                    isActive = it[AgenciesTable.isActive]
                )
            }
    }

    private fun issueSessionTokens(user: UserDto, ipAddress: String?, userAgent: String?): AuthResponseDto {
        val (accessToken, ttlSeconds) = jwtService.generateAccessToken(
            userId = user.id,
            email = user.email,
            role = user.role,
            accountStatus = user.accountStatus,
            fullName = "${user.firstName} ${user.lastName}"
        )
        val rawRefresh = PasswordHasher.generateSecureToken(32)
        val refreshHash = PasswordHasher.sha256Hex(rawRefresh)
        val now = DateTimeUtils.nowUtc()
        val exp = now.plusDays(jwtConfig.refreshTtlDays)

        transaction(db) {
            RefreshTokensTable.insert {
                it[userId] = user.id
                it[tokenHash] = refreshHash
                it[expiresAt] = exp
                it[RefreshTokensTable.userAgent] = userAgent.orEmpty()
                it[RefreshTokensTable.ipAddress] = ipAddress
                it[createdAt] = now
            }
        }

        return AuthResponseDto(
            user = user,
            tokens = AuthTokensDto(
                accessToken = accessToken,
                refreshToken = rawRefresh,
                expiresIn = ttlSeconds
            )
        )
    }

    private fun requireAdmin(principal: AuthPrincipal, resource: String) {
        if (principal.role != "ADMIN") {
            log(
                userId = principal.userId,
                userEmail = principal.email,
                userRole = principal.role,
                action = "FORBIDDEN_ADMIN_ACTION",
                resource = resource,
                statusCode = 403,
                details = "Rôle ${principal.role} non autorisé sur $resource.",
                isThreat = true
            )
            throw ForbiddenException("Action strictement réservée aux administrateurs.")
        }
    }

    private fun ResultRow.toUserDto() = UserDto(
        id = this[UsersTable.id].value,
        firstName = this[UsersTable.firstName],
        lastName = this[UsersTable.lastName],
        email = this[UsersTable.email],
        phone = this[UsersTable.phone],
        role = this[UsersTable.role],
        accountStatus = this[UsersTable.accountStatus],
        photoUrl = this[UsersTable.photoUrl],
        bio = this[UsersTable.bio],
        emailVerified = this[UsersTable.emailVerified],
        isSuspended = this[UsersTable.isSuspended],
        agencyId = this[UsersTable.agencyId]?.value,
        idCardNumber = this[UsersTable.idCardNumber],
        professionalLicense = this[UsersTable.professionalLicense],
        verificationStatus = this[UsersTable.verificationStatus],
        verificationNotes = this[UsersTable.verificationNotes],
        createdAtMillis = this[UsersTable.createdAt].toEpochMillis(),
        updatedAtMillis = this[UsersTable.updatedAt].toEpochMillis()
    )

    private fun ResultRow.toIdentityDocumentDto() = IdentityDocumentDto(
        id = this[IdentityDocumentsTable.id].value,
        userId = this[IdentityDocumentsTable.userId].value,
        userRole = this[IdentityDocumentsTable.userRole],
        documentType = this[IdentityDocumentsTable.documentType],
        documentNumber = this[IdentityDocumentsTable.documentNumber],
        professionalReference = this[IdentityDocumentsTable.professionalReference],
        originalFileName = this[IdentityDocumentsTable.originalFileName],
        mimeType = this[IdentityDocumentsTable.mimeType],
        fileSizeBytes = this[IdentityDocumentsTable.fileSizeBytes],
        sha256Checksum = this[IdentityDocumentsTable.sha256Checksum],
        status = this[IdentityDocumentsTable.status],
        reviewNotes = this[IdentityDocumentsTable.reviewNotes],
        reviewedByAdminId = this[IdentityDocumentsTable.reviewedByAdminId]?.value,
        reviewedAtMillis = this[IdentityDocumentsTable.reviewedAt]?.toEpochMillis(),
        submittedAtMillis = this[IdentityDocumentsTable.submittedAt].toEpochMillis()
    )
}
