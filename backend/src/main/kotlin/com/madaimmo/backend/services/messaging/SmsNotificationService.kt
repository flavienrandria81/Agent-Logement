package com.madaimmo.backend.services.messaging

import com.madaimmo.backend.config.SmsConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.slf4j.LoggerFactory
import java.io.Closeable
import java.util.concurrent.TimeUnit

/**
 * Client SMS officiel Mapi Madagascar :
 * - Endpoint : POST {SMS_PROVIDER_URL}/msg/send (défaut : https://messaging.mapi.mg/api/msg/send)
 * - Header d'authentification : Token: <SMS_API_KEY>
 * - Corps multipart/form-data : Recipient, Message, Channel=sms
 * - Réponse JSON : { "status": true|false, ... }
 */
class SmsNotificationService(
    private val config: SmsConfig,
    engine: HttpClientEngine? = null
) : Closeable {

    private val logger = LoggerFactory.getLogger(SmsNotificationService::class.java)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client: HttpClient = if (engine != null) {
        HttpClient(engine) {
            expectSuccess = false
            install(HttpTimeout) {
                requestTimeoutMillis = config.timeoutMs
                connectTimeoutMillis = config.timeoutMs
                socketTimeoutMillis = config.timeoutMs
            }
        }
    } else {
        HttpClient(OkHttp) {
            expectSuccess = false
            engine {
                config {
                    connectTimeout(config.timeoutMs, TimeUnit.MILLISECONDS)
                    readTimeout(config.timeoutMs, TimeUnit.MILLISECONDS)
                    writeTimeout(config.timeoutMs, TimeUnit.MILLISECONDS)
                    callTimeout(config.timeoutMs, TimeUnit.MILLISECONDS)
                }
            }
            install(HttpTimeout) {
                requestTimeoutMillis = config.timeoutMs
                connectTimeoutMillis = config.timeoutMs
                socketTimeoutMillis = config.timeoutMs
            }
        }
    }

    fun isConfigured(): Boolean = config.isConfigured

    suspend fun sendSms(
        recipientPhone: String,
        messageText: String,
        extraSecrets: List<String> = emptyList()
    ): ChannelDeliveryResult {
        val masked = RecipientMasker.maskPhone(recipientPhone)
        if (!config.isConfigured) {
            return ChannelDeliveryResult(
                channel = DeliveryChannel.SMS,
                status = DeliveryStatus.SKIPPED_UNCONFIGURED,
                recipientMasked = masked,
                errorSummary = "SMS_API_KEY ou SMS_PROVIDER_URL non configuré."
            )
        }

        val normalizedPhone = normalizeRecipientPhone(recipientPhone)
            ?: return ChannelDeliveryResult(
                channel = DeliveryChannel.SMS,
                status = DeliveryStatus.FAILED,
                recipientMasked = masked,
                errorSummary = "Numéro de téléphone destinataire invalide pour Mapi."
            )

        val cleanMessage = messageText.trim()
        if (cleanMessage.isBlank()) {
            return ChannelDeliveryResult(
                channel = DeliveryChannel.SMS,
                status = DeliveryStatus.FAILED,
                recipientMasked = RecipientMasker.maskPhone(normalizedPhone),
                errorSummary = "Le contenu du SMS est vide."
            )
        }

        val endpoint = buildSendEndpoint(config.providerUrl)
        return try {
            val response = client.post(endpoint) {
                header("Token", config.apiKey)
                setBody(
                    MultiPartFormDataContent(
                        formData {
                            append("Recipient", normalizedPhone)
                            append("Message", cleanMessage)
                            append("Channel", "sms")
                        }
                    )
                )
            }

            val rawBody = runCatching { response.bodyAsText() }.getOrDefault("")
            val parsedObj = runCatching { json.parseToJsonElement(rawBody).jsonObject }.getOrNull()
            val apiStatus = parsedObj?.get("status")?.jsonPrimitive?.booleanOrNull
            val providerId = parsedObj?.get("id")?.jsonPrimitive?.content
                ?: parsedObj?.get("message_id")?.jsonPrimitive?.content
                ?: parsedObj?.get("messageId")?.jsonPrimitive?.content
            val providerMsg = parsedObj?.get("message")?.jsonPrimitive?.content
                ?: parsedObj?.get("error")?.jsonPrimitive?.content

            if (response.status.isSuccess() && apiStatus == true) {
                logger.info("SMS Mapi envoyé avec succès vers {}", RecipientMasker.maskPhone(normalizedPhone))
                ChannelDeliveryResult(
                    channel = DeliveryChannel.SMS,
                    status = DeliveryStatus.SENT,
                    recipientMasked = RecipientMasker.maskPhone(normalizedPhone),
                    providerMessageId = providerId
                )
            } else {
                val summary = RecipientMasker.sanitizeErrorSummary(
                    "HTTP ${response.status.value}${providerMsg?.let { " - $it" } ?: ""}",
                    listOf(config.apiKey) + extraSecrets
                )
                logger.warn("Échec envoi SMS Mapi vers {} : {}", RecipientMasker.maskPhone(normalizedPhone), summary)
                ChannelDeliveryResult(
                    channel = DeliveryChannel.SMS,
                    status = DeliveryStatus.FAILED,
                    recipientMasked = RecipientMasker.maskPhone(normalizedPhone),
                    errorSummary = summary
                )
            }
        } catch (ex: Exception) {
            val summary = RecipientMasker.sanitizeErrorSummary(
                ex.message ?: ex::class.simpleName,
                listOf(config.apiKey) + extraSecrets
            )
            logger.error("Erreur réseau/technique lors de l'envoi SMS Mapi vers {} : {}", RecipientMasker.maskPhone(normalizedPhone), summary)
            ChannelDeliveryResult(
                channel = DeliveryChannel.SMS,
                status = DeliveryStatus.FAILED,
                recipientMasked = RecipientMasker.maskPhone(normalizedPhone),
                errorSummary = summary
            )
        }
    }

    override fun close() {
        client.close()
    }

    companion object {
        fun buildSendEndpoint(baseUrl: String): String {
            val trimmed = baseUrl.trim().trimEnd('/')
            return if (trimmed.endsWith("/msg/send", ignoreCase = true)) {
                trimmed
            } else {
                "$trimmed/msg/send"
            }
        }

        /**
         * Normalise les numéros malgaches et internationaux sans altérer un format +261 valide :
         * - "034 12 345 67" -> "0341234567" (10 chiffres)
         * - "+261 34 12 345 67" -> "+261341234567"
         * - "261341234567" -> "+261341234567"
         */
        fun normalizeRecipientPhone(rawPhone: String): String? {
            val stripped = rawPhone.trim().replace(Regex("[\\s().-]+"), "")
            if (stripped.isBlank()) return null

            if (stripped.startsWith("+")) {
                val digits = stripped.substring(1)
                if (!digits.all { it.isDigit() }) return null
                return when {
                    digits.startsWith("261") && digits.length == 12 -> "+$digits"
                    digits.length in 9..15 -> "+$digits"
                    else -> null
                }
            }

            if (!stripped.all { it.isDigit() }) return null
            return when {
                stripped.startsWith("261") && stripped.length == 12 -> "+$stripped"
                stripped.startsWith("0") && stripped.length == 10 -> stripped
                stripped.length in 9..15 -> stripped
                else -> null
            }
        }
    }
}
