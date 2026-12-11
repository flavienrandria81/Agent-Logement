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
import com.madaimmo.backend.security.RateLimitExceededException
import com.madaimmo.backend.security.RateLimitPolicy
import com.madaimmo.backend.security.SlidingWindowRateLimiter
import com.madaimmo.backend.services.DateTimeUtils.toEpochMillis
import com.madaimmo.backend.services.messaging.MessagingGateway
import com.madaimmo.backend.services.messaging.NotificationDispatchCommand
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.Base64

class ExposedAuthAndUserService(
    private val db: Database,
    private val jwtConfig: JwtConfig,
    private val jwtService: JwtService,
    private val fileStorage: PrivateFileStorage,
    private val messagingGateway: MessagingGateway? = null,
    private val otpRequestLimiter: SlidingWindowRateLimiter = SlidingWindowRateLimiter()
) : AuthAndUserService {

    companion object {
        private val ALLOWED_PUBLIC_ROLES = setOf("USER", "OWNER", "AGENT")
        private val ALL_ROLES = setOf("USER", "OWNER", "AGENT", "ADMIN")
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        private const val OTP_TTL_MINUTES = 15L
        private const val MAX_OTP_VERIFY_ATTEMPTS = 5
        private const val OTP_REQUEST_MAX_PER_EMAIL = 5
        private const val OTP_REQUEST_WINDOW_MILLIS = 15L * 60L * 1000L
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

        val result = transaction(db) {
            if (mutationUuid != null) {
                UsersTable.selectAll()
                    .where { UsersTable.clientMutationUuid eq mutationUuid }
                    .limit(1)
                    .firstOrNull()
                    ?.let { return@transaction RegisterResult(it.toUserDto(), null, null, false) }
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

            val verificationOtp = PasswordHasher.generateNumericOtp(6)
            val otpTokenId = PasswordResetTokensTable.insertAndGetId {
                it[userId] = insertedId
                it[email] = cleanEmail
                it[purpose] = "EMAIL_VERIFICATION"
                it[codeHash] = PasswordHasher.sha256Hex(verificationOtp)
                it[expiresAt] = now.plusMinutes(OTP_TTL_MINUTES)
                it[createdAt] = now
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

            val createdDto = UsersTable.selectAll().where { UsersTable.id eq insertedId }.single().toUserDto()
            RegisterResult(createdDto, verificationOtp, otpTokenId, true)
        }

        if (result.isNewUser && result.otpCode != null) {
            messagingGateway?.dispatchOtp(
                userId = result.user.id,
                email = result.user.email,
                phone = result.user.phone,
                fullName = "${result.user.firstName} ${result.user.lastName}".trim(),
                otpCode = result.otpCode,
                purpose = "EMAIL_VERIFICATION",
                otpTokenId = result.otpTokenId
            )
            if (result.user.accountStatus == "PENDING_APPROVAL") {
                messagingGateway?.dispatchToActiveAdmins(
                    eventType = "NEW_ACCOUNT_PENDING_APPROVAL",
                    title = "Nouvelle demande d'inscription (${result.user.role})",
                    body = "${result.user.firstName} ${result.user.lastName} (${result.user.email}) attend une validation administrateur.",
                    sendEmail = true,
                    sendSms = false,
                    sendPush = true
                )
            }
        }
        return result.user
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
            val rawRefresh = request?.refreshToken?.trim()?.takeIf { it.isNotBlank() }
            var resolvedUserId: Long? = principal?.userId

            if (rawRefresh != null) {
                val hash = PasswordHasher.sha256Hex(rawRefresh)
                val tokenRow = RefreshTokensTable.selectAll()
                    .where { RefreshTokensTable.tokenHash eq hash }
                    .limit(1)
                    .firstOrNull()
                val tokenOwnerId = tokenRow?.get(RefreshTokensTable.userId)?.value
                if (resolvedUserId == null && tokenOwnerId != null) {
                    resolvedUserId = tokenOwnerId
                }
                if (tokenRow != null && tokenRow[RefreshTokensTable.revokedAt] == null &&
                    (principal == null || tokenOwnerId == principal.userId)
                ) {
                    RefreshTokensTable.update({
                        (RefreshTokensTable.id eq tokenRow[RefreshTokensTable.id].value) and
                            RefreshTokensTable.revokedAt.isNull()
                    }) {
                        it[revokedAt] = now
                    }
                }
            } else if (principal != null) {
                RefreshTokensTable.update({
                    (RefreshTokensTable.userId eq principal.userId) and RefreshTokensTable.revokedAt.isNull()
                }) {
                    it[revokedAt] = now
                }
            }

            val cleanFcmToken = request?.fcmToken?.trim()?.takeIf { it.isNotBlank() }
            val cleanDeviceId = request?.deviceId?.trim()?.takeIf { it.isNotBlank() }
            if (resolvedUserId != null && (cleanFcmToken != null || cleanDeviceId != null)) {
                if (cleanFcmToken != null) {
                    UserFcmTokensTable.update({
                        (UserFcmTokensTable.userId eq resolvedUserId) and
                            (UserFcmTokensTable.fcmToken eq cleanFcmToken) and
                            (UserFcmTokensTable.isActive eq true)
                    }) {
                        it[isActive] = false
                        it[updatedAt] = now
                    }
                } else if (cleanDeviceId != null) {
                    UserFcmTokensTable.update({
                        (UserFcmTokensTable.userId eq resolvedUserId) and
                            (UserFcmTokensTable.deviceId eq cleanDeviceId) and
                            (UserFcmTokensTable.isActive eq true)
                    }) {
                        it[isActive] = false
                        it[updatedAt] = now
                    }
                }
            }
        }
    }

    override fun requestPasswordReset(request: PasswordResetRequestDto): MessageResponseDto {
        val cleanEmail = request.email.trim().lowercase()
        if (!EMAIL_REGEX.matches(cleanEmail)) {
            throw BadRequestException("Adresse email invalide.")
        }

        otpRequestLimiter.checkOrThrow(
            cleanEmail,
            RateLimitPolicy("OTP_REQ_PASSWORD_RESET", OTP_REQUEST_MAX_PER_EMAIL, OTP_REQUEST_WINDOW_MILLIS)
        )

        val now = DateTimeUtils.nowUtc()
        val dispatchPayload = transaction(db) {
            val userRow = UsersTable.selectAll()
                .where { (UsersTable.email.lowerCase() eq cleanEmail) and UsersTable.deletedAt.isNull() }
                .limit(1)
                .firstOrNull()
                ?: return@transaction null

            if (userRow[UsersTable.isSuspended] || userRow[UsersTable.accountStatus] == "REJECTED") {
                return@transaction null
            }

            val targetId = userRow[UsersTable.id].value
            PasswordResetTokensTable.update({
                (PasswordResetTokensTable.userId eq targetId) and
                    (PasswordResetTokensTable.purpose eq "PASSWORD_RESET") and
                    PasswordResetTokensTable.usedAt.isNull()
            }) {
                it[usedAt] = now
            }

            val otp = PasswordHasher.generateNumericOtp(6)
            val otpTokenId = PasswordResetTokensTable.insertAndGetId {
                it[userId] = targetId
                it[email] = cleanEmail
                it[purpose] = "PASSWORD_RESET"
                it[codeHash] = PasswordHasher.sha256Hex(otp)
                it[expiresAt] = now.plusMinutes(OTP_TTL_MINUTES)
                it[createdAt] = now
            }.value
            SecurityAuditLogsTable.insert {
                it[timestamp] = now
                it[userId] = targetId
                it[userEmail] = cleanEmail
                it[userRole] = userRow[UsersTable.role]
                it[action] = "PASSWORD_RESET_REQUESTED"
                it[resource] = "/api/v1/auth/password-reset/request"
                it[statusCode] = 200
                it[details] = "Jeton de réinitialisation généré (valide 15 min)."
                it[isThreat] = false
            }
            PendingOtpPayload(
                userId = targetId,
                email = cleanEmail,
                phone = userRow[UsersTable.phone],
                fullName = "${userRow[UsersTable.firstName]} ${userRow[UsersTable.lastName]}".trim(),
                otpCode = otp,
                otpTokenId = otpTokenId
            )
        }
        if (dispatchPayload != null) {
            messagingGateway?.dispatchOtp(
                userId = dispatchPayload.userId,
                email = dispatchPayload.email,
                phone = dispatchPayload.phone,
                fullName = dispatchPayload.fullName,
                otpCode = dispatchPayload.otpCode,
                purpose = "PASSWORD_RESET",
                otpTokenId = dispatchPayload.otpTokenId
            )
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

        val now = DateTimeUtils.nowUtc()
        val newPwdHash = PasswordHasher.hashPassword(request.newPassword)
        val outcome = verifyAndConsumeOtp(
            cleanEmail = cleanEmail,
            purpose = "PASSWORD_RESET",
            submittedCode = request.code,
            resource = "/api/v1/auth/password-reset/confirm",
            now = now
        ) { uid ->
            UsersTable.update({ UsersTable.id eq uid }) {
                it[passwordHash] = newPwdHash
                it[updatedAt] = now
            }
            RefreshTokensTable.update({ (RefreshTokensTable.userId eq uid) and RefreshTokensTable.revokedAt.isNull() }) {
                it[revokedAt] = now
            }
        }

        val targetUserId = when (outcome) {
            is OtpVerifyOutcome.Success -> outcome.userId
            OtpVerifyOutcome.Expired -> throw UnauthorizedException("Code de réinitialisation expiré.")
            OtpVerifyOutcome.TooManyAttempts -> throw RateLimitExceededException(
                message = "Trop de tentatives de vérification invalides. Veuillez demander un nouveau code.",
                retryAfterSeconds = OTP_TTL_MINUTES * 60L
            )
            OtpVerifyOutcome.Invalid -> throw UnauthorizedException("Code de réinitialisation invalide.")
        }

        messagingGateway?.dispatchNotification(
            NotificationDispatchCommand(
                userId = targetUserId,
                eventType = "PASSWORD_RESET_COMPLETED",
                title = "Mot de passe réinitialisé",
                body = "Votre mot de passe MadaImmo a été réinitialisé avec succès.",
                sendEmail = true,
                sendSms = false,
                sendPush = true
            )
        )
        return MessageResponseDto("Mot de passe réinitialisé avec succès.")
    }

    override fun requestEmailVerification(
        principal: AuthPrincipal?,
        request: EmailVerificationRequestDto
    ): MessageResponseDto {
        val rawEmail = request.email?.trim()?.lowercase().orEmpty().ifBlank {
            principal?.email?.trim()?.lowercase().orEmpty()
        }
        if (!EMAIL_REGEX.matches(rawEmail)) {
            throw BadRequestException("Adresse email invalide.")
        }

        otpRequestLimiter.checkOrThrow(
            rawEmail,
            RateLimitPolicy("OTP_REQ_EMAIL_VERIFICATION", OTP_REQUEST_MAX_PER_EMAIL, OTP_REQUEST_WINDOW_MILLIS)
        )

        val now = DateTimeUtils.nowUtc()
        val payload = transaction(db) {
            val userRow = UsersTable.selectAll()
                .where { (UsersTable.email.lowerCase() eq rawEmail) and UsersTable.deletedAt.isNull() }
                .limit(1)
                .firstOrNull()
                ?: return@transaction null

            if (userRow[UsersTable.isSuspended] ||
                userRow[UsersTable.accountStatus] == "REJECTED" ||
                userRow[UsersTable.emailVerified]
            ) {
                return@transaction null
            }

            val targetId = userRow[UsersTable.id].value
            PasswordResetTokensTable.update({
                (PasswordResetTokensTable.userId eq targetId) and
                    (PasswordResetTokensTable.purpose eq "EMAIL_VERIFICATION") and
                    PasswordResetTokensTable.usedAt.isNull()
            }) {
                it[usedAt] = now
            }

            val otp = PasswordHasher.generateNumericOtp(6)
            val otpTokenId = PasswordResetTokensTable.insertAndGetId {
                it[userId] = targetId
                it[email] = rawEmail
                it[purpose] = "EMAIL_VERIFICATION"
                it[codeHash] = PasswordHasher.sha256Hex(otp)
                it[expiresAt] = now.plusMinutes(OTP_TTL_MINUTES)
                it[createdAt] = now
            }.value
            SecurityAuditLogsTable.insert {
                it[timestamp] = now
                it[userId] = targetId
                it[userEmail] = rawEmail
                it[userRole] = userRow[UsersTable.role]
                it[action] = "EMAIL_VERIFICATION_REQUESTED"
                it[resource] = "/api/v1/auth/verify-email/request"
                it[statusCode] = 200
                it[details] = "Code de vérification email émis (valide 15 min)."
                it[isThreat] = false
            }
            PendingOtpPayload(
                userId = targetId,
                email = rawEmail,
                phone = userRow[UsersTable.phone],
                fullName = "${userRow[UsersTable.firstName]} ${userRow[UsersTable.lastName]}".trim(),
                otpCode = otp,
                otpTokenId = otpTokenId
            )
        }
        if (payload != null) {
            messagingGateway?.dispatchOtp(
                userId = payload.userId,
                email = payload.email,
                phone = payload.phone,
                fullName = payload.fullName,
                otpCode = payload.otpCode,
                purpose = "EMAIL_VERIFICATION",
                otpTokenId = payload.otpTokenId
            )
        }
        return MessageResponseDto("Si un compte actif non vérifié existe pour cet email, un code de vérification a été envoyé (valide 15 minutes).")
    }

    override fun confirmEmailVerification(request: EmailVerificationConfirmDto): MessageResponseDto {
        val cleanEmail = request.email.trim().lowercase()
        if (!EMAIL_REGEX.matches(cleanEmail)) {
            throw BadRequestException("Adresse email invalide.")
        }
        if (request.code.isBlank()) {
            throw BadRequestException("Code de vérification requis.")
        }

        val now = DateTimeUtils.nowUtc()
        val outcome = verifyAndConsumeOtp(
            cleanEmail = cleanEmail,
            purpose = "EMAIL_VERIFICATION",
            submittedCode = request.code,
            resource = "/api/v1/auth/verify-email/confirm",
            now = now
        ) { uid ->
            UsersTable.update({ UsersTable.id eq uid }) {
                it[emailVerified] = true
                it[updatedAt] = now
            }
        }

        return when (outcome) {
            is OtpVerifyOutcome.Success -> MessageResponseDto("Adresse email vérifiée avec succès.")
            OtpVerifyOutcome.Expired -> throw UnauthorizedException("Code de vérification expiré.")
            OtpVerifyOutcome.TooManyAttempts -> throw RateLimitExceededException(
                message = "Trop de tentatives de vérification invalides. Veuillez demander un nouveau code.",
                retryAfterSeconds = OTP_TTL_MINUTES * 60L
            )
            OtpVerifyOutcome.Invalid -> throw UnauthorizedException("Code de vérification invalide.")
        }
    }

    private fun verifyAndConsumeOtp(
        cleanEmail: String,
        purpose: String,
        submittedCode: String,
        resource: String,
        now: java.time.OffsetDateTime,
        onVerifiedInTransaction: (Long) -> Unit
    ): OtpVerifyOutcome {
        val codeHash = PasswordHasher.sha256Hex(submittedCode.trim())
        val failedAction = "OTP_VERIFY_FAILED_$purpose"

        return transaction(db) {
            val activeTokens = PasswordResetTokensTable.selectAll()
                .where {
                    (PasswordResetTokensTable.email.lowerCase() eq cleanEmail) and
                        (PasswordResetTokensTable.purpose eq purpose) and
                        PasswordResetTokensTable.usedAt.isNull()
                }
                .orderBy(PasswordResetTokensTable.createdAt to SortOrder.DESC)
                .toList()

            val latestActive = activeTokens.firstOrNull()
                ?: return@transaction OtpVerifyOutcome.Invalid

            val matchingRow = activeTokens.firstOrNull { it[PasswordResetTokensTable.codeHash] == codeHash }
            if (matchingRow != null) {
                if (matchingRow[PasswordResetTokensTable.expiresAt].isBefore(now)) {
                    PasswordResetTokensTable.update({
                        (PasswordResetTokensTable.email.lowerCase() eq cleanEmail) and
                            (PasswordResetTokensTable.purpose eq purpose) and
                            PasswordResetTokensTable.usedAt.isNull()
                    }) {
                        it[usedAt] = now
                    }
                    return@transaction OtpVerifyOutcome.Expired
                }

                val uid = matchingRow[PasswordResetTokensTable.userId].value
                onVerifiedInTransaction(uid)
                PasswordResetTokensTable.update({
                    (PasswordResetTokensTable.userId eq uid) and
                        (PasswordResetTokensTable.purpose eq purpose) and
                        PasswordResetTokensTable.usedAt.isNull()
                }) {
                    it[usedAt] = now
                }
                return@transaction OtpVerifyOutcome.Success(uid)
            }

            if (latestActive[PasswordResetTokensTable.expiresAt].isBefore(now)) {
                PasswordResetTokensTable.update({
                    (PasswordResetTokensTable.email.lowerCase() eq cleanEmail) and
                        (PasswordResetTokensTable.purpose eq purpose) and
                        PasswordResetTokensTable.usedAt.isNull()
                }) {
                    it[usedAt] = now
                }
                return@transaction OtpVerifyOutcome.Expired
            }

            val uid = latestActive[PasswordResetTokensTable.userId].value
            SecurityAuditLogsTable.insert {
                it[timestamp] = now
                it[userId] = uid
                it[userEmail] = cleanEmail
                it[userRole] = null
                it[action] = failedAction
                it[SecurityAuditLogsTable.resource] = resource
                it[statusCode] = 401
                it[details] = "Code OTP invalide soumis pour $purpose."
                it[isThreat] = true
            }

            val tokenIssuedAt = latestActive[PasswordResetTokensTable.createdAt]
            val failedAttempts = SecurityAuditLogsTable.selectAll()
                .where {
                    (SecurityAuditLogsTable.userEmail.lowerCase() eq cleanEmail) and
                        (SecurityAuditLogsTable.action eq failedAction) and
                        (SecurityAuditLogsTable.timestamp greaterEq tokenIssuedAt)
                }
                .count()

            if (failedAttempts >= MAX_OTP_VERIFY_ATTEMPTS) {
                PasswordResetTokensTable.update({
                    (PasswordResetTokensTable.email.lowerCase() eq cleanEmail) and
                        (PasswordResetTokensTable.purpose eq purpose) and
                        PasswordResetTokensTable.usedAt.isNull()
                }) {
                    it[usedAt] = now
                }
                return@transaction OtpVerifyOutcome.TooManyAttempts
            }

            OtpVerifyOutcome.Invalid
        }
    }

    override fun registerFcmToken(principal: AuthPrincipal, request: FcmTokenRegisterRequestDto): FcmTokenResponseDto {
        val gateway = messagingGateway ?: throw BadRequestException("Service de notifications push indisponible.")
        return gateway.registerFcmToken(principal, request)
    }

    override fun deleteFcmToken(principal: AuthPrincipal, request: FcmTokenDeleteRequestDto?): MessageResponseDto {
        return messagingGateway?.deleteFcmToken(principal, request)
            ?: MessageResponseDto("Jeton FCM désactivé.")
    }

    override fun listNotificationDeliveryLogs(principal: AuthPrincipal, limit: Int): List<NotificationDeliveryLogDto> {
        requireAdmin(principal, "/api/v1/admin/notification-logs")
        return messagingGateway?.listDeliveryLogs(principal, limit) ?: emptyList()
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
        val (userDto, command) = transaction(db) {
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
            val notifTitle = if (newStatus == "ACTIVE") "Compte validé" else "Compte refusé"
            val notifMessage = if (newStatus == "ACTIVE") {
                "Votre compte MadaImmo (${exists[UsersTable.role]}) a été approuvé par l'administrateur."
            } else {
                "Votre demande d'activation de compte a été refusée par l'administrateur."
            }
            val notifId = NotificationsTable.insertAndGetId {
                it[userId] = targetUserId
                it[title] = notifTitle
                it[message] = notifMessage
                it[type] = "SYSTEM"
                it[isRead] = false
                it[relatedEntityType] = "USER"
                it[relatedEntityId] = targetUserId
                it[createdAt] = now
            }.value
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
            val dto = UsersTable.selectAll().where { UsersTable.id eq targetUserId }.single().toUserDto()
            dto to NotificationDispatchCommand(
                userId = targetUserId,
                notificationId = notifId,
                eventType = if (newStatus == "ACTIVE") "ACCOUNT_APPROVED" else "ACCOUNT_REJECTED",
                title = notifTitle,
                body = notifMessage,
                sendEmail = true,
                sendSms = true,
                sendPush = newStatus == "ACTIVE"
            )
        }
        messagingGateway?.dispatchNotification(command)
        return userDto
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
        val (dto, command) = transaction(db) {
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
            val title = if (request.suspended) "Compte suspendu" else "Compte réactivé"
            val body = if (request.suspended) {
                "Votre compte MadaImmo a été suspendu par l'administrateur."
            } else {
                "Votre compte MadaImmo a été réactivé par l'administrateur."
            }
            val notifId = NotificationsTable.insertAndGetId {
                it[userId] = targetUserId
                it[NotificationsTable.title] = title
                it[message] = body
                it[type] = "SYSTEM"
                it[isRead] = false
                it[relatedEntityType] = "USER"
                it[relatedEntityId] = targetUserId
                it[createdAt] = now
            }.value
            val userDto = UsersTable.selectAll().where { UsersTable.id eq targetUserId }.single().toUserDto()
            userDto to NotificationDispatchCommand(
                userId = targetUserId,
                notificationId = notifId,
                eventType = if (request.suspended) "ACCOUNT_SUSPENDED" else "ACCOUNT_REACTIVATED",
                title = title,
                body = body,
                sendEmail = true,
                sendSms = true,
                sendPush = !request.suspended
            )
        }
        messagingGateway?.dispatchNotification(command)
        return dto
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
        val docDto = transaction(db) {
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
        messagingGateway?.dispatchToActiveAdmins(
            eventType = "KYC_SUBMITTED",
            title = "Nouveau dossier KYC soumis",
            body = "L'utilisateur #${principal.userId} (${principal.role}) a soumis un document $docType pour vérification.",
            sendEmail = true,
            sendSms = false,
            sendPush = true
        )
        return docDto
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

        val (docDto, command) = transaction(db) {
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

            val notifTitle = if (request.approved) "Identité vérifiée" else "Pièce d'identité refusée"
            val notifMessage = if (request.approved) {
                "Votre dossier d'identité a été validé."
            } else {
                "Votre justificatif d'identité a été refusé : ${request.notes.trim()}"
            }
            val notifId = NotificationsTable.insertAndGetId {
                it[userId] = targetUserId
                it[title] = notifTitle
                it[message] = notifMessage
                it[type] = "IDENTITY_VERIFICATION"
                it[isRead] = false
                it[relatedEntityType] = "KYC"
                it[relatedEntityId] = docId
                it[createdAt] = now
            }.value

            val dto = IdentityDocumentsTable.selectAll().where { IdentityDocumentsTable.id eq docId }.single().toIdentityDocumentDto()
            dto to NotificationDispatchCommand(
                userId = targetUserId,
                notificationId = notifId,
                eventType = if (request.approved) "KYC_APPROVED" else "KYC_REJECTED",
                title = notifTitle,
                body = notifMessage,
                sendEmail = true,
                sendSms = true,
                sendPush = true
            )
        }
        messagingGateway?.dispatchNotification(command)
        return docDto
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

    private data class RegisterResult(
        val user: UserDto,
        val otpCode: String?,
        val otpTokenId: Long?,
        val isNewUser: Boolean
    )

    private data class PendingOtpPayload(
        val userId: Long,
        val email: String,
        val phone: String,
        val fullName: String,
        val otpCode: String,
        val otpTokenId: Long
    )

    private sealed interface OtpVerifyOutcome {
        data class Success(val userId: Long) : OtpVerifyOutcome
        data object Expired : OtpVerifyOutcome
        data object TooManyAttempts : OtpVerifyOutcome
        data object Invalid : OtpVerifyOutcome
    }
}
