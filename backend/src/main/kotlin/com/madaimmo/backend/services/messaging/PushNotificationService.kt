package com.madaimmo.backend.services.messaging

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.AndroidConfig
import com.google.firebase.messaging.AndroidNotification
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.Message
import com.google.firebase.messaging.MessagingErrorCode
import com.google.firebase.messaging.Notification
import com.madaimmo.backend.config.FcmConfig
import org.slf4j.LoggerFactory
import java.io.File
import java.io.FileInputStream

data class PushTargetMessage(
    val token: String,
    val title: String,
    val body: String,
    val data: Map<String, String> = emptyMap()
)

interface FcmSenderAdapter {
    fun isReady(): Boolean
    fun sendBatch(messages: List<PushTargetMessage>): List<ChannelDeliveryResult>
}

class FirebaseAdminFcmSender(
    private val config: FcmConfig
) : FcmSenderAdapter {

    private val logger = LoggerFactory.getLogger(FirebaseAdminFcmSender::class.java)
    private val lock = Any()

    @Volatile
    private var initFailed = false

    override fun isReady(): Boolean {
        if (!config.isConfigured || initFailed) return false
        return getOrInitFirebaseApp() != null
    }

    private fun getOrInitFirebaseApp(): FirebaseApp? {
        if (!config.isConfigured || initFailed) return null
        val appName = "madaimmo-fcm"
        synchronized(lock) {
            val existing = FirebaseApp.getApps().firstOrNull { it.name == appName }
            if (existing != null) return existing

            return try {
                val file = File(config.credentialsPath)
                FileInputStream(file).use { stream ->
                    val credentials = GoogleCredentials.fromStream(stream)
                    val options = FirebaseOptions.builder()
                        .setCredentials(credentials)
                        .build()
                    FirebaseApp.initializeApp(options, appName)
                }
            } catch (ex: Exception) {
                initFailed = true
                logger.error("Impossible d'initialiser Firebase Admin SDK depuis FCM_CREDENTIALS_PATH : {}", ex.message)
                null
            }
        }
    }

    override fun sendBatch(messages: List<PushTargetMessage>): List<ChannelDeliveryResult> {
        if (messages.isEmpty()) return emptyList()
        val app = getOrInitFirebaseApp()
            ?: return messages.map { target ->
                ChannelDeliveryResult(
                    channel = DeliveryChannel.PUSH,
                    status = DeliveryStatus.SKIPPED_UNCONFIGURED,
                    recipientMasked = RecipientMasker.maskToken(target.token),
                    errorSummary = "Firebase Admin SDK non configuré ou credentials illisibles."
                )
            }

        return try {
            val fcmMessages = messages.map { payload ->
                Message.builder()
                    .setToken(payload.token)
                    .setNotification(
                        Notification.builder()
                            .setTitle(payload.title)
                            .setBody(payload.body)
                            .build()
                    )
                    .putAllData(payload.data)
                    .setAndroidConfig(
                        AndroidConfig.builder()
                            .setPriority(AndroidConfig.Priority.HIGH)
                            .setNotification(
                                AndroidNotification.builder()
                                    .setChannelId("madaimmo_notifications")
                                    .build()
                            )
                            .build()
                    )
                    .build()
            }

            val batchResponse = FirebaseMessaging.getInstance(app).sendEach(fcmMessages)
            batchResponse.responses.mapIndexed { index, sendResponse ->
                val targetToken = messages[index].token
                val masked = RecipientMasker.maskToken(targetToken)
                if (sendResponse.isSuccessful) {
                    ChannelDeliveryResult(
                        channel = DeliveryChannel.PUSH,
                        status = DeliveryStatus.SENT,
                        recipientMasked = masked,
                        providerMessageId = sendResponse.messageId
                    )
                } else {
                    val fcmEx = sendResponse.exception
                    val code = fcmEx?.messagingErrorCode
                    val isInvalidToken = code == MessagingErrorCode.UNREGISTERED ||
                        code == MessagingErrorCode.INVALID_ARGUMENT ||
                        code == MessagingErrorCode.SENDER_ID_MISMATCH
                    ChannelDeliveryResult(
                        channel = DeliveryChannel.PUSH,
                        status = if (isInvalidToken) DeliveryStatus.TOKEN_INVALID else DeliveryStatus.FAILED,
                        recipientMasked = masked,
                        errorSummary = RecipientMasker.sanitizeErrorSummary(
                            "${code?.name ?: "FCM_ERROR"}: ${fcmEx?.message ?: "Échec push"}"
                        ),
                        invalidatedToken = if (isInvalidToken) targetToken else null
                    )
                }
            }
        } catch (ex: Exception) {
            val summary = RecipientMasker.sanitizeErrorSummary(ex.message ?: ex::class.simpleName)
            logger.error("Erreur lors de l'envoi FCM batch : {}", summary)
            messages.map { target ->
                ChannelDeliveryResult(
                    channel = DeliveryChannel.PUSH,
                    status = DeliveryStatus.FAILED,
                    recipientMasked = RecipientMasker.maskToken(target.token),
                    errorSummary = summary
                )
            }
        }
    }
}

class PushNotificationService(
    private val senderAdapter: FcmSenderAdapter
) {
    constructor(config: FcmConfig) : this(FirebaseAdminFcmSender(config))

    private val logger = LoggerFactory.getLogger(PushNotificationService::class.java)

    fun isConfigured(): Boolean = senderAdapter.isReady()

    fun sendToTokens(
        tokens: List<String>,
        title: String,
        body: String,
        data: Map<String, String> = emptyMap()
    ): List<ChannelDeliveryResult> {
        val cleanTokens = tokens.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanTokens.isEmpty()) return emptyList()

        if (!senderAdapter.isReady()) {
            return cleanTokens.map { token ->
                ChannelDeliveryResult(
                    channel = DeliveryChannel.PUSH,
                    status = DeliveryStatus.SKIPPED_UNCONFIGURED,
                    recipientMasked = RecipientMasker.maskToken(token),
                    errorSummary = "FCM_CREDENTIALS_PATH non configuré."
                )
            }
        }

        val payloads = cleanTokens.map { token ->
            PushTargetMessage(
                token = token,
                title = title,
                body = body,
                data = data
            )
        }
        val results = senderAdapter.sendBatch(payloads)
        results.forEach { res ->
            when (res.status) {
                DeliveryStatus.SENT -> logger.info("Push FCM envoyé vers {}", res.recipientMasked)
                DeliveryStatus.TOKEN_INVALID -> logger.warn("Jeton FCM invalide détecté et désactivé : {}", res.recipientMasked)
                DeliveryStatus.FAILED -> logger.warn("Échec Push FCM vers {} : {}", res.recipientMasked, res.errorSummary)
                DeliveryStatus.SKIPPED_UNCONFIGURED -> Unit
            }
        }
        return results
    }
}
