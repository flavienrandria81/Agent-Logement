package com.madaimmo.backend.services.messaging

enum class DeliveryChannel {
    EMAIL,
    SMS,
    PUSH
}

enum class DeliveryStatus {
    SENT,
    FAILED,
    SKIPPED_UNCONFIGURED,
    TOKEN_INVALID
}

data class ChannelDeliveryResult(
    val channel: DeliveryChannel,
    val status: DeliveryStatus,
    val recipientMasked: String,
    val providerMessageId: String? = null,
    val errorSummary: String = "",
    val invalidatedToken: String? = null
)

data class NotificationDispatchCommand(
    val userId: Long,
    val notificationId: Long? = null,
    val eventType: String,
    val title: String,
    val body: String,
    val emailSubject: String? = null,
    val emailBody: String? = null,
    val smsBody: String? = null,
    val data: Map<String, String> = emptyMap(),
    val sendEmail: Boolean = true,
    val sendSms: Boolean = false,
    val sendPush: Boolean = true
)

object RecipientMasker {
    fun maskEmail(email: String): String {
        val clean = email.trim()
        val atIdx = clean.indexOf('@')
        if (atIdx <= 1) return "***"
        val local = clean.substring(0, atIdx)
        val domain = clean.substring(atIdx)
        return "${local.take(2)}***$domain"
    }

    fun maskPhone(phone: String): String {
        val clean = phone.trim()
        if (clean.length <= 4) return "***"
        return "${clean.take(4)}***${clean.takeLast(2)}"
    }

    fun maskToken(token: String): String {
        val clean = token.trim()
        if (clean.length <= 10) return "fcm:***"
        return "fcm:${clean.take(6)}...${clean.takeLast(4)}"
    }

    fun sanitizeErrorSummary(raw: String?, vararg secrets: String): String {
        var msg = raw?.trim().orEmpty().ifBlank { "Erreur fournisseur externe" }
        secrets.filter { it.isNotBlank() }.forEach { secret ->
            msg = msg.replace(secret, "[REDACTED]")
        }
        return msg.take(300)
    }

    fun sanitizeErrorSummary(raw: String?, secrets: Collection<String>): String =
        sanitizeErrorSummary(raw, *secrets.toTypedArray())
}
