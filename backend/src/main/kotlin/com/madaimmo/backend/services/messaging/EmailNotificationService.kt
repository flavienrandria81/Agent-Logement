package com.madaimmo.backend.services.messaging

import com.madaimmo.backend.config.SmtpConfig
import jakarta.mail.Authenticator
import jakarta.mail.Message
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import org.slf4j.LoggerFactory
import java.util.Properties

interface SmtpTransportAdapter {
    fun send(message: MimeMessage, username: String, password: String)
}

object DefaultSmtpTransportAdapter : SmtpTransportAdapter {
    override fun send(message: MimeMessage, username: String, password: String) {
        if (username.isNotBlank() && password.isNotBlank()) {
            Transport.send(message, username, password)
        } else {
            Transport.send(message)
        }
    }
}

class EmailNotificationService(
    private val config: SmtpConfig,
    private val transportAdapter: SmtpTransportAdapter = DefaultSmtpTransportAdapter
) {
    private val logger = LoggerFactory.getLogger(EmailNotificationService::class.java)

    fun isConfigured(): Boolean = config.isConfigured

    fun buildMailProperties(): Properties = Properties().apply {
        put("mail.transport.protocol", "smtp")
        put("mail.smtp.host", config.host)
        put("mail.smtp.port", config.port.toString())
        val useAuth = config.user.isNotBlank() && config.password.isNotBlank()
        put("mail.smtp.auth", useAuth.toString())
        put("mail.smtp.starttls.enable", config.startTls.toString())
        put("mail.smtp.starttls.required", config.startTls.toString())
        if (config.ssl) {
            put("mail.smtp.ssl.enable", "true")
        }
        put("mail.smtp.connectiontimeout", config.timeoutMs.toString())
        put("mail.smtp.timeout", config.timeoutMs.toString())
        put("mail.smtp.writetimeout", config.timeoutMs.toString())
    }

    fun sendEmail(
        recipientEmail: String,
        subject: String,
        bodyText: String,
        extraSecrets: List<String> = emptyList()
    ): ChannelDeliveryResult {
        val cleanRecipient = recipientEmail.trim()
        val masked = RecipientMasker.maskEmail(cleanRecipient)
        if (!config.isConfigured) {
            return ChannelDeliveryResult(
                channel = DeliveryChannel.EMAIL,
                status = DeliveryStatus.SKIPPED_UNCONFIGURED,
                recipientMasked = masked,
                errorSummary = "SMTP_HOST ou SMTP_FROM non configuré."
            )
        }
        if (cleanRecipient.isBlank() || !cleanRecipient.contains('@')) {
            return ChannelDeliveryResult(
                channel = DeliveryChannel.EMAIL,
                status = DeliveryStatus.FAILED,
                recipientMasked = masked,
                errorSummary = "Adresse email destinataire invalide."
            )
        }

        return try {
            val props = buildMailProperties()
            val useAuth = config.user.isNotBlank() && config.password.isNotBlank()
            val session = if (useAuth) {
                Session.getInstance(
                    props,
                    object : Authenticator() {
                        override fun getPasswordAuthentication(): PasswordAuthentication {
                            return PasswordAuthentication(config.user, config.password)
                        }
                    }
                )
            } else {
                Session.getInstance(props)
            }

            val mimeMessage = MimeMessage(session).apply {
                setFrom(InternetAddress(config.from))
                setRecipients(Message.RecipientType.TO, InternetAddress.parse(cleanRecipient, false))
                setSubject(subject.trim(), "UTF-8")
                setText(bodyText, "UTF-8")
            }

            transportAdapter.send(mimeMessage, config.user, config.password)
            val msgId = runCatching { mimeMessage.messageID }.getOrNull()
            logger.info("Email SMTP envoyé vers {} (sujet='{}')", masked, subject.take(60))
            ChannelDeliveryResult(
                channel = DeliveryChannel.EMAIL,
                status = DeliveryStatus.SENT,
                recipientMasked = masked,
                providerMessageId = msgId
            )
        } catch (ex: Exception) {
            val summary = RecipientMasker.sanitizeErrorSummary(
                ex.message ?: ex::class.simpleName,
                listOf(config.password) + extraSecrets
            )
            logger.error("Échec envoi email SMTP vers {} : {}", masked, summary)
            ChannelDeliveryResult(
                channel = DeliveryChannel.EMAIL,
                status = DeliveryStatus.FAILED,
                recipientMasked = masked,
                errorSummary = summary
            )
        }
    }
}
