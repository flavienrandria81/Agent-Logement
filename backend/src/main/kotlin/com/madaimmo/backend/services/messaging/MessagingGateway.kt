package com.madaimmo.backend.services.messaging

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.config.ForbiddenException
import com.madaimmo.backend.db.tables.NotificationDeliveryLogsTable
import com.madaimmo.backend.db.tables.PasswordResetTokensTable
import com.madaimmo.backend.db.tables.UserFcmTokensTable
import com.madaimmo.backend.db.tables.UsersTable
import com.madaimmo.backend.models.dto.FcmTokenDeleteRequestDto
import com.madaimmo.backend.models.dto.FcmTokenRegisterRequestDto
import com.madaimmo.backend.models.dto.FcmTokenResponseDto
import com.madaimmo.backend.models.dto.MessageResponseDto
import com.madaimmo.backend.models.dto.NotificationDeliveryLogDto
import com.madaimmo.backend.security.AuthPrincipal
import com.madaimmo.backend.services.DateTimeUtils
import com.madaimmo.backend.services.DateTimeUtils.toEpochMillis
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.slf4j.LoggerFactory
import java.io.Closeable
import java.util.concurrent.ExecutorService

class MessagingGateway(
    private val db: Database,
    private val emailService: EmailNotificationService,
    private val smsService: SmsNotificationService,
    private val pushService: PushNotificationService,
    private val backgroundExecutor: ExecutorService? = null
) : Closeable {

    private val logger = LoggerFactory.getLogger(MessagingGateway::class.java)

    companion object {
        private val ALLOWED_PLATFORMS = setOf("ANDROID", "IOS", "WEB")
    }

    fun registerFcmToken(
        principal: AuthPrincipal,
        request: FcmTokenRegisterRequestDto
    ): FcmTokenResponseDto {
        val cleanToken = request.fcmToken.trim()
        if (cleanToken.isBlank() || cleanToken.length < 12) {
            throw BadRequestException("Jeton FCM invalide ou vide.")
        }
        val platform = request.platform.trim().uppercase().ifBlank { "ANDROID" }
        if (platform !in ALLOWED_PLATFORMS) {
            throw BadRequestException("Plateforme FCM invalide : $platform.")
        }
        val cleanDeviceId = request.deviceId.trim().take(120)
        val now = DateTimeUtils.nowUtc()

        return transaction(db) {
            val existing = UserFcmTokensTable.selectAll()
                .where { UserFcmTokensTable.fcmToken eq cleanToken }
                .singleOrNull()

            val tokenId = if (existing != null) {
                val id = existing[UserFcmTokensTable.id].value
                UserFcmTokensTable.update({ UserFcmTokensTable.id eq id }) {
                    it[userId] = principal.userId
                    it[deviceId] = cleanDeviceId
                    it[UserFcmTokensTable.platform] = platform
                    it[isActive] = true
                    it[lastSeenAt] = now
                    it[updatedAt] = now
                }
                id
            } else {
                UserFcmTokensTable.insertAndGetId {
                    it[userId] = principal.userId
                    it[fcmToken] = cleanToken
                    it[deviceId] = cleanDeviceId
                    it[UserFcmTokensTable.platform] = platform
                    it[isActive] = true
                    it[lastSeenAt] = now
                    it[createdAt] = now
                    it[updatedAt] = now
                }.value
            }

            val saved = UserFcmTokensTable.selectAll().where { UserFcmTokensTable.id eq tokenId }.single()
            FcmTokenResponseDto(
                id = saved[UserFcmTokensTable.id].value,
                userId = saved[UserFcmTokensTable.userId].value,
                platform = saved[UserFcmTokensTable.platform],
                deviceId = saved[UserFcmTokensTable.deviceId],
                isActive = saved[UserFcmTokensTable.isActive],
                lastSeenAtMillis = saved[UserFcmTokensTable.lastSeenAt].toEpochMillis()
            )
        }
    }

    fun deleteFcmToken(
        principal: AuthPrincipal,
        request: FcmTokenDeleteRequestDto?
    ): MessageResponseDto {
        val now = DateTimeUtils.nowUtc()
        val token = request?.fcmToken?.trim()?.takeIf { it.isNotBlank() }
        val deviceId = request?.deviceId?.trim()?.takeIf { it.isNotBlank() }

        val updatedCount = transaction(db) {
            when {
                token != null -> UserFcmTokensTable.update({
                    (UserFcmTokensTable.userId eq principal.userId) and
                        (UserFcmTokensTable.fcmToken eq token) and
                        (UserFcmTokensTable.isActive eq true)
                }) {
                    it[isActive] = false
                    it[updatedAt] = now
                }
                deviceId != null -> UserFcmTokensTable.update({
                    (UserFcmTokensTable.userId eq principal.userId) and
                        (UserFcmTokensTable.deviceId eq deviceId) and
                        (UserFcmTokensTable.isActive eq true)
                }) {
                    it[isActive] = false
                    it[updatedAt] = now
                }
                else -> UserFcmTokensTable.update({
                    (UserFcmTokensTable.userId eq principal.userId) and
                        (UserFcmTokensTable.isActive eq true)
                }) {
                    it[isActive] = false
                    it[updatedAt] = now
                }
            }
        }
        return MessageResponseDto("Jeton(s) FCM désactivé(s) ($updatedCount).")
    }

    fun listDeliveryLogs(principal: AuthPrincipal, limit: Int = 100): List<NotificationDeliveryLogDto> {
        if (principal.role != "ADMIN") {
            throw ForbiddenException("Accès strictement réservé aux administrateurs.")
        }
        return transaction(db) {
            NotificationDeliveryLogsTable.selectAll()
                .orderBy(NotificationDeliveryLogsTable.createdAt to SortOrder.DESC)
                .limit(limit.coerceIn(1, 500))
                .map {
                    NotificationDeliveryLogDto(
                        id = it[NotificationDeliveryLogsTable.id].value,
                        notificationId = it[NotificationDeliveryLogsTable.notificationId]?.value,
                        userId = it[NotificationDeliveryLogsTable.userId]?.value,
                        channel = it[NotificationDeliveryLogsTable.channel],
                        eventType = it[NotificationDeliveryLogsTable.eventType],
                        recipientMasked = it[NotificationDeliveryLogsTable.recipientMasked],
                        status = it[NotificationDeliveryLogsTable.status],
                        providerMessageId = it[NotificationDeliveryLogsTable.providerMessageId],
                        errorSummary = it[NotificationDeliveryLogsTable.errorSummary],
                        createdAtMillis = it[NotificationDeliveryLogsTable.createdAt].toEpochMillis()
                    )
                }
        }
    }

    fun dispatchOtp(
        userId: Long,
        email: String,
        phone: String,
        fullName: String,
        otpCode: String,
        purpose: String,
        otpTokenId: Long? = null
    ) {
        val task = Runnable {
            runCatching {
                executeDispatchOtp(
                    userId = userId,
                    email = email,
                    phone = phone,
                    fullName = fullName,
                    otpCode = otpCode,
                    purpose = purpose,
                    otpTokenId = otpTokenId
                )
            }.onFailure { ex ->
                logger.error(
                    "Erreur isolée lors du dispatch OTP (purpose={}, userId={})",
                    purpose,
                    userId,
                    ex
                )
                if (otpTokenId != null) {
                    invalidateUndeliveredOtpToken(otpTokenId)
                }
            }
        }
        val executor = backgroundExecutor
        if (executor != null && !executor.isShutdown) {
            runCatching { executor.submit(task) }.onFailure { task.run() }
        } else {
            task.run()
        }
    }

    private fun executeDispatchOtp(
        userId: Long,
        email: String,
        phone: String,
        fullName: String,
        otpCode: String,
        purpose: String,
        otpTokenId: Long?
    ) {
        val isPasswordReset = purpose == "PASSWORD_RESET"
        val subject = if (isPasswordReset) {
            "MadaImmo — Code de réinitialisation de mot de passe"
        } else {
            "MadaImmo — Vérification de votre adresse email"
        }
        val greeting = fullName.trim().ifBlank { "Utilisateur" }
        val emailBody = if (isPasswordReset) {
            """
            Bonjour $greeting,

            Vous avez demandé la réinitialisation de votre mot de passe MadaImmo.
            Votre code de vérification (valide 15 minutes) : $otpCode

            Si vous n'êtes pas à l'origine de cette demande, ignorez ce message.
            """.trimIndent()
        } else {
            """
            Bonjour $greeting,

            Bienvenue sur MadaImmo.
            Votre code de vérification d'adresse email (valide 15 minutes) : $otpCode

            Saisissez ce code dans l'application pour confirmer votre email.
            """.trimIndent()
        }
        val smsBody = if (isPasswordReset) {
            "MadaImmo: votre code de reinitialisation est $otpCode (valide 15 min)."
        } else {
            "MadaImmo: votre code de verification est $otpCode (valide 15 min)."
        }

        val otpSecrets = listOf(otpCode)
        val results = mutableListOf<ChannelDeliveryResult>()
        runCatching {
            val emailResult = emailService.sendEmail(email, subject, emailBody, extraSecrets = otpSecrets)
            results += emailResult
        }.onFailure { ex ->
            logger.error("Erreur inattendue lors de l'envoi Email OTP pour userId={}: {}", userId, RecipientMasker.sanitizeErrorSummary(ex.message, otpSecrets))
        }

        if (phone.isNotBlank()) {
            runCatching {
                val smsResult = runBlocking { smsService.sendSms(phone, smsBody, extraSecrets = otpSecrets) }
                results += smsResult
            }.onFailure { ex ->
                logger.error("Erreur inattendue lors de l'envoi SMS OTP pour userId={}: {}", userId, RecipientMasker.sanitizeErrorSummary(ex.message, otpSecrets))
            }
        }

        val sanitizedResults = results.map { res ->
            if (res.errorSummary.isBlank()) res
            else res.copy(errorSummary = RecipientMasker.sanitizeErrorSummary(res.errorSummary, otpSecrets))
        }

        recordDeliveryLogs(
            notificationId = null,
            userId = userId,
            eventType = purpose,
            results = sanitizedResults
        )

        if (otpTokenId != null && sanitizedResults.none { it.status == DeliveryStatus.SENT }) {
            invalidateUndeliveredOtpToken(otpTokenId)
        }
    }

    private fun invalidateUndeliveredOtpToken(otpTokenId: Long) {
        val now = DateTimeUtils.nowUtc()
        runCatching {
            transaction(db) {
                PasswordResetTokensTable.update({
                    (PasswordResetTokensTable.id eq otpTokenId) and PasswordResetTokensTable.usedAt.isNull()
                }) {
                    it[usedAt] = now
                }
            }
        }.onFailure { ex ->
            logger.warn("Impossible d'invalider le jeton OTP non délivré (id={}) : {}", otpTokenId, ex.message)
        }
    }

    fun dispatchNotification(command: NotificationDispatchCommand) {
        val task = Runnable {
            runCatching {
                executeDispatch(command)
            }.onFailure { ex ->
                logger.error(
                    "Erreur isolée lors du dispatch multi-canal (eventType={}, userId={})",
                    command.eventType,
                    command.userId,
                    ex
                )
            }
        }
        val executor = backgroundExecutor
        if (executor != null && !executor.isShutdown) {
            runCatching { executor.submit(task) }.onFailure { task.run() }
        } else {
            task.run()
        }
    }

    fun dispatchToActiveAdmins(
        eventType: String,
        title: String,
        body: String,
        sendEmail: Boolean = true,
        sendSms: Boolean = false,
        sendPush: Boolean = true
    ) {
        val adminIds = runCatching {
            transaction(db) {
                UsersTable.selectAll().where {
                    (UsersTable.role eq "ADMIN") and
                        (UsersTable.accountStatus eq "ACTIVE") and
                        (UsersTable.isSuspended eq false) and
                        UsersTable.deletedAt.isNull()
                }.map { it[UsersTable.id].value }
            }
        }.getOrElse { emptyList() }

        adminIds.forEach { adminId ->
            dispatchNotification(
                NotificationDispatchCommand(
                    userId = adminId,
                    eventType = eventType,
                    title = title,
                    body = body,
                    sendEmail = sendEmail,
                    sendSms = sendSms,
                    sendPush = sendPush
                )
            )
        }
    }

    private fun executeDispatch(command: NotificationDispatchCommand) {
        val recipient = runCatching {
            transaction(db) {
                val userRow = UsersTable.selectAll()
                    .where { (UsersTable.id eq command.userId) and UsersTable.deletedAt.isNull() }
                    .singleOrNull()
                    ?: return@transaction null
                if (userRow[UsersTable.isSuspended] || userRow[UsersTable.accountStatus] == "REJECTED") {
                    // Autoriser néanmoins l'envoi d'une notification de statut compte (rejet/suspension) par Email/SMS si explicitement demandé
                    if (command.eventType !in setOf("ACCOUNT_REJECTED", "ACCOUNT_SUSPENDED")) {
                        return@transaction null
                    }
                }
                val tokens = if (command.sendPush) {
                    UserFcmTokensTable.selectAll().where {
                        (UserFcmTokensTable.userId eq command.userId) and (UserFcmTokensTable.isActive eq true)
                    }.map { it[UserFcmTokensTable.fcmToken] }
                } else {
                    emptyList()
                }
                Triple(
                    userRow[UsersTable.email],
                    userRow[UsersTable.phone],
                    tokens
                )
            }
        }.getOrNull() ?: return

        val (email, phone, fcmTokens) = recipient
        val results = mutableListOf<ChannelDeliveryResult>()

        if (command.sendPush && fcmTokens.isNotEmpty()) {
            val pushData = buildMap {
                put("eventType", command.eventType)
                command.notificationId?.let { put("notificationId", it.toString()) }
                putAll(command.data)
            }
            val pushResults = pushService.sendToTokens(
                tokens = fcmTokens,
                title = command.title,
                body = command.body,
                data = pushData
            )
            results += pushResults
            val invalidTokens = pushResults.mapNotNull { it.invalidatedToken }
            if (invalidTokens.isNotEmpty()) {
                deactivateTokens(invalidTokens)
            }
        }

        if (command.sendEmail && email.isNotBlank()) {
            val subject = command.emailSubject?.ifBlank { null } ?: "MadaImmo — ${command.title}"
            val emailText = command.emailBody?.ifBlank { null } ?: """
                Bonjour,

                ${command.title}
                ${command.body}

                --
                L'équipe MadaImmo
            """.trimIndent()
            results += emailService.sendEmail(email, subject, emailText)
        }

        if (command.sendSms && phone.isNotBlank()) {
            val smsText = command.smsBody?.ifBlank { null }
                ?: "MadaImmo: ${command.title} - ${command.body}".take(160)
            results += runBlocking { smsService.sendSms(phone, smsText) }
        }

        recordDeliveryLogs(
            notificationId = command.notificationId,
            userId = command.userId,
            eventType = command.eventType,
            results = results
        )
    }

    private fun deactivateTokens(tokens: List<String>) {
        if (tokens.isEmpty()) return
        val now = DateTimeUtils.nowUtc()
        runCatching {
            transaction(db) {
                UserFcmTokensTable.update({ UserFcmTokensTable.fcmToken inList tokens }) {
                    it[isActive] = false
                    it[updatedAt] = now
                }
            }
        }.onFailure { ex ->
            logger.warn("Impossible de désactiver les jetons FCM invalides : {}", ex.message)
        }
    }

    private fun recordDeliveryLogs(
        notificationId: Long?,
        userId: Long?,
        eventType: String,
        results: List<ChannelDeliveryResult>
    ) {
        if (results.isEmpty()) return
        val now = DateTimeUtils.nowUtc()
        runCatching {
            transaction(db) {
                results.forEach { res ->
                    NotificationDeliveryLogsTable.insert {
                        it[NotificationDeliveryLogsTable.notificationId] = notificationId
                        it[NotificationDeliveryLogsTable.userId] = userId
                        it[channel] = res.channel.name
                        it[NotificationDeliveryLogsTable.eventType] = eventType.take(80)
                        it[recipientMasked] = res.recipientMasked.take(180)
                        it[status] = res.status.name
                        it[providerMessageId] = res.providerMessageId?.take(160)
                        it[errorSummary] = res.errorSummary.take(500)
                        it[createdAt] = now
                    }
                }
            }
        }.onFailure { ex ->
            logger.warn("Impossible d'enregistrer notification_delivery_logs : {}", ex.message)
        }
    }

    override fun close() {
        runCatching { smsService.close() }
        runCatching { backgroundExecutor?.shutdown() }
    }
}
