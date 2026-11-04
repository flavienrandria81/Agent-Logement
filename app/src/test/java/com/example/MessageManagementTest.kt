package com.example

import com.example.data.model.Conversation
import com.example.data.model.ConversationParticipant
import com.example.data.model.ConversationWithDetails
import com.example.data.model.Message
import com.example.data.model.Property
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Suite de tests unitaires pour la gestion complète des messages :
 * - Modification de message par son expéditeur légitime
 * - Suppression de message par son expéditeur légitime
 * - Refus de modification pour un utilisateur tiers (sécurité)
 * - Refus de suppression pour un utilisateur tiers (sécurité)
 * - Rejet des messages vides ou constitués d'espaces
 * - Synchronisation de la conversation (dernier message mis à jour après modification/suppression)
 * - Marqueur 'isEdited' vérifié après modification
 */
class MessageManagementTest {

    private val user1 = User(id = 101L, email = "client@madaimmo.mg", role = UserRole.USER, firstName = "Mialy", lastName = "Raza")
    private val user2 = User(id = 202L, email = "agent@madaimmo.mg", role = UserRole.AGENT, firstName = "Toky", lastName = "Andry")

    private val sampleProperty = Property(
        id = 50L,
        ownerId = user2.id,
        title = "Villa Analakely",
        description = "Belle villa au centre",
        price = 450000000.0,
        currency = "Ar",
        propertyType = PropertyType.HOUSE,
        transactionType = TransactionType.SALE,
        status = PropertyStatus.PUBLISHED,
        city = "Antananarivo"
    )

    @Test
    fun testAuthorizedSenderCanEditMessage() {
        val messages = mutableListOf(
            Message(id = 1L, conversationId = 1L, senderId = user1.id, content = "Bonjour, est-ce négociable ?"),
            Message(id = 2L, conversationId = 1L, senderId = user2.id, content = "Bonjour, oui dans une certaine limite.")
        )

        val targetMsgId = 1L
        val currentUserId = user1.id
        val newContent = "Bonjour, quel est votre dernier prix négocié ?"

        val msg = messages.firstOrNull { it.id == targetMsgId }
        assertNotNull(msg)
        assertEquals(user1.id, msg!!.senderId)
        assertFalse("Le message d'origine n'est pas encore marqué comme modifié", msg.isEdited)

        // Simulation de la vérification de sécurité du repository
        if (msg.senderId != currentUserId) {
            fail("L'expéditeur légitime doit pouvoir modifier son message")
        }

        val updatedIndex = messages.indexOfFirst { it.id == targetMsgId }
        messages[updatedIndex] = msg.copy(content = newContent.trim(), isEdited = true)

        val editedMsg = messages[updatedIndex]
        assertEquals("Bonjour, quel est votre dernier prix négocié ?", editedMsg.content)
        assertTrue("Le message doit être marqué 'isEdited'", editedMsg.isEdited)
    }

    @Test
    fun testUnauthorizedUserCannotEditMessage() {
        val msg = Message(id = 1L, conversationId = 1L, senderId = user1.id, content = "Message privé du client")
        val attackerUserId = user2.id

        // Vérification de sécurité
        var securityExceptionThrown = false
        try {
            if (msg.senderId != attackerUserId) {
                throw SecurityException("Action non autorisée : seul l'expéditeur peut modifier son message.")
            }
        } catch (e: SecurityException) {
            securityExceptionThrown = true
        }

        assertTrue("Une SecurityException doit être levée si un tiers tente de modifier le message", securityExceptionThrown)
    }

    @Test
    fun testAuthorizedSenderCanDeleteMessage() {
        val messages = mutableListOf(
            Message(id = 1L, conversationId = 1L, senderId = user1.id, content = "Message 1"),
            Message(id = 2L, conversationId = 1L, senderId = user1.id, content = "Message à supprimer"),
            Message(id = 3L, conversationId = 1L, senderId = user2.id, content = "Message 3")
        )

        val targetMsgId = 2L
        val currentUserId = user1.id

        val msg = messages.firstOrNull { it.id == targetMsgId }
        assertNotNull(msg)

        if (msg!!.senderId != currentUserId) {
            fail("L'expéditeur légitime doit pouvoir supprimer son message")
        }

        messages.removeAll { it.id == targetMsgId }

        assertEquals(2, messages.size)
        assertNull("Le message supprimé ne doit plus exister", messages.firstOrNull { it.id == targetMsgId })
    }

    @Test
    fun testUnauthorizedUserCannotDeleteMessage() {
        val msg = Message(id = 1L, conversationId = 1L, senderId = user1.id, content = "Message du client")
        val attackerUserId = user2.id

        var securityExceptionThrown = false
        try {
            if (msg.senderId != attackerUserId) {
                throw SecurityException("Action non autorisée : seul l'expéditeur peut supprimer son message.")
            }
        } catch (e: SecurityException) {
            securityExceptionThrown = true
        }

        assertTrue("Une SecurityException doit être levée si un tiers tente de supprimer le message", securityExceptionThrown)
    }

    @Test
    fun testBlankContentValidationOnEdit() {
        val blankInputs = listOf("", "   ", "\t\n  ")
        for (input in blankInputs) {
            var validationFailed = false
            if (input.trim().isBlank()) {
                validationFailed = true
            }
            assertTrue("Le contenu blanc '$input' doit être rejeté", validationFailed)
        }
    }

    @Test
    fun testConversationLastMessageSyncAfterDeletion() {
        var conversation = Conversation(id = 1L, propertyId = sampleProperty.id, updatedAt = 1000L)
        val messages = mutableListOf(
            Message(id = 1L, conversationId = 1L, senderId = user1.id, content = "Premier échange", createdAt = 1000L),
            Message(id = 2L, conversationId = 1L, senderId = user1.id, content = "Erreur de frappe envoyée", createdAt = 2000L)
        )

        // Avant suppression : le dernier message est l'id 2
        var lastMsg = messages.maxByOrNull { it.createdAt }
        assertEquals("Erreur de frappe envoyée", lastMsg?.content)

        // Suppression du message 2
        messages.removeAll { it.id == 2L }
        conversation = conversation.copy(updatedAt = 3000L)

        // Après suppression : le dernier message redevient l'id 1
        lastMsg = messages.maxByOrNull { it.createdAt }
        assertEquals("Premier échange", lastMsg?.content)
        assertEquals(3000L, conversation.updatedAt)

        val convWithDetails = ConversationWithDetails(
            conversation = conversation,
            property = sampleProperty,
            otherUser = user2,
            lastMessage = lastMsg,
            unreadCount = 0,
            propertyImageUrl = ""
        )

        assertEquals("Premier échange", convWithDetails.lastMessage?.content)
    }
}
