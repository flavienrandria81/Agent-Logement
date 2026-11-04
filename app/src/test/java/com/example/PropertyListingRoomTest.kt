package com.example

import com.example.data.model.Property
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.PropertyWithDetails
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests unitaires validant les entités Room, les types et la structure de données
 * des annonces immobilières (prix, localisation, type, description, images).
 */
class PropertyListingRoomTest {

    private val owner = User(
        id = 10L,
        email = "proprietaire@madaimmo.mg",
        role = UserRole.OWNER,
        firstName = "Andry",
        lastName = "Ravelo"
    )

    private val agent = User(
        id = 20L,
        email = "agent@madaimmo.mg",
        role = UserRole.AGENT,
        firstName = "Faly",
        lastName = "Rakoto"
    )

    @Test
    fun testPropertyEntityAttributesPriceLocationTypeDescription() {
        val property = Property(
            id = 100L,
            ownerId = owner.id,
            managedByAgentId = agent.id,
            title = "Superbe Villa avec vue panoramique",
            description = "Grande villa F5 lumineuse avec jardin arboré, piscine et garage fermé dans un quartier calme.",
            price = 450_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.VILLA,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PUBLISHED,
            address = "Lot II M 45 Ivandry",
            city = "Antananarivo",
            district = "Ivandry",
            latitude = -18.8792,
            longitude = 47.5079,
            area = 280.0,
            bedrooms = 4,
            bathrooms = 3,
            rooms = 6,
            floor = 1,
            parking = true,
            viewCount = 42
        )

        // Validation des attributs obligatoires
        assertEquals("Superbe Villa avec vue panoramique", property.title)
        assertTrue(property.description.contains("piscine") && property.description.contains("jardin"))
        assertEquals(450_000_000.0, property.price, 0.001)
        assertEquals("Ar", property.currency)
        assertEquals(PropertyType.VILLA, property.propertyType)
        assertEquals("Villa", property.propertyType.label)
        assertEquals(TransactionType.SALE, property.transactionType)
        assertEquals("Vente", property.transactionType.label)

        // Localisation (Location)
        assertEquals("Antananarivo", property.city)
        assertEquals("Ivandry", property.district)
        assertEquals("Lot II M 45 Ivandry", property.address)
        assertEquals(-18.8792, property.latitude, 0.0001)
        assertEquals(47.5079, property.longitude, 0.0001)

        // Spécifications & compteur de vues
        assertEquals(4, property.bedrooms)
        assertEquals(3, property.bathrooms)
        assertEquals(280.0, property.area, 0.01)
        assertTrue(property.parking)
        assertEquals(42, property.viewCount)
    }

    @Test
    fun testPropertyTypeAndTransactionTypeCoverage() {
        // Vérification de tous les types immobiliers
        val types = PropertyType.entries
        assertTrue(types.contains(PropertyType.APARTMENT))
        assertTrue(types.contains(PropertyType.HOUSE))
        assertTrue(types.contains(PropertyType.VILLA))
        assertTrue(types.contains(PropertyType.STUDIO))
        assertTrue(types.contains(PropertyType.COMMERCIAL))
        assertTrue(types.contains(PropertyType.LAND))

        assertEquals("Appartement", PropertyType.APARTMENT.label)
        assertEquals("Maison", PropertyType.HOUSE.label)
        assertEquals("Terrain", PropertyType.LAND.label)

        // Types de transaction
        val transactions = TransactionType.entries
        assertTrue(transactions.contains(TransactionType.RENT))
        assertTrue(transactions.contains(TransactionType.SALE))
        assertEquals("Location", TransactionType.RENT.label)
        assertEquals("Vente", TransactionType.SALE.label)
    }

    @Test
    fun testPropertyImagesAssociation() {
        val propId = 200L
        val images = listOf(
            PropertyImage(id = 1L, propertyId = propId, imageUrl = "https://images.example.com/facade.jpg", isPrimary = true, displayOrder = 0),
            PropertyImage(id = 2L, propertyId = propId, imageUrl = "https://images.example.com/salon.jpg", isPrimary = false, displayOrder = 1),
            PropertyImage(id = 3L, propertyId = propId, imageUrl = "https://images.example.com/jardin.jpg", isPrimary = false, displayOrder = 2)
        )

        assertEquals(3, images.size)
        val primaryImage = images.firstOrNull { it.isPrimary }
        assertNotNull(primaryImage)
        assertEquals(1L, primaryImage?.id)
        assertTrue(images.all { it.propertyId == propId })
    }

    @Test
    fun testPropertyWithDetailsRelation() {
        val property = Property(
            id = 300L,
            ownerId = owner.id,
            managedByAgentId = agent.id,
            title = "Appartement T3 Ankorondrano",
            description = "Appartement moderne meublé sécurisé 24h/24.",
            price = 1_500_000.0,
            currency = "Ar",
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo",
            district = "Ankorondrano",
            latitude = -18.8950,
            longitude = 47.5250
        )

        val images = listOf(
            PropertyImage(id = 10L, propertyId = property.id, imageUrl = "https://images.example.com/t3.jpg", isPrimary = true, displayOrder = 0)
        )

        val propertyWithDetails = PropertyWithDetails(
            property = property,
            images = images,
            owner = owner,
            agent = agent,
            isFavorite = true
        )

        assertEquals("Appartement T3 Ankorondrano", propertyWithDetails.property.title)
        assertEquals("Andry", propertyWithDetails.owner?.firstName)
        assertEquals("Faly", propertyWithDetails.agent?.firstName)
        assertEquals(1, propertyWithDetails.images.size)
        assertEquals("https://images.example.com/t3.jpg", propertyWithDetails.primaryImageUrl)
    }
}
