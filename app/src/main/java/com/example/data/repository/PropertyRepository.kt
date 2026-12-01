package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.InteractionDao
import com.example.data.local.PropertyDao
import com.example.data.local.UserDao
import com.example.data.model.Property
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.PropertyWithDetails
import com.example.data.model.TransactionType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Repository responsable de l'abstraction du Room [PropertyDao].
 * Fournit une API propre, découplée et réactive pour les ViewModels,
 * en garantissant que toutes les opérations de base de données s'exécutent
 * hors du thread principal (via [ioDispatcher]).
 */
class PropertyRepository(
    private val propertyDao: PropertyDao,
    private val userDao: UserDao? = null,
    private val interactionDao: InteractionDao? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    /**
     * Constructeur de commodité initialisant les DAOs depuis la base Room [AppDatabase].
     */
    constructor(context: Context) : this(
        propertyDao = AppDatabase.getDatabase(context).propertyDao(),
        userDao = AppDatabase.getDatabase(context).userDao(),
        interactionDao = AppDatabase.getDatabase(context).interactionDao(),
        ioDispatcher = Dispatchers.IO
    )

    // =========================================================================
    // FLUX RÉACTIFS (Flow) - Toujours exécutés hors du thread principal
    // =========================================================================

    /**
     * Récupère l'ensemble des annonces triées par date de création décroissante.
     */
    fun getAllProperties(): Flow<List<Property>> =
        propertyDao.getAllProperties().flowOn(ioDispatcher)

    /**
     * Récupère les annonces filtrées par statut (ex: PUBLISHED, PENDING, DRAFT).
     */
    fun getPropertiesByStatus(status: PropertyStatus): Flow<List<Property>> =
        propertyDao.getPropertiesByStatus(status).flowOn(ioDispatcher)

    /**
     * Récupère uniquement les annonces publiées et visibles publiquement.
     */
    fun getPublishedProperties(): Flow<List<Property>> =
        propertyDao.getPropertiesByStatus(PropertyStatus.PUBLISHED).flowOn(ioDispatcher)

    /**
     * Récupère les annonces appartenant à un propriétaire spécifique.
     */
    fun getPropertiesByOwner(ownerId: Long): Flow<List<Property>> =
        propertyDao.getPropertiesByOwner(ownerId).flowOn(ioDispatcher)

    /**
     * Récupère les annonces gérées par un agent immobilier spécifique.
     */
    fun getPropertiesByAgent(agentId: Long): Flow<List<Property>> =
        propertyDao.getPropertiesByAgent(agentId).flowOn(ioDispatcher)

    /**
     * Observe un bien immobilier précis par son identifiant unique.
     */
    fun getPropertyById(id: Long): Flow<Property?> =
        propertyDao.getPropertyById(id).flowOn(ioDispatcher)

    /**
     * Observe la liste des photos associées à une annonce immobilière.
     */
    fun getImagesForProperty(propertyId: Long): Flow<List<PropertyImage>> =
        propertyDao.getImagesForProperty(propertyId).flowOn(ioDispatcher)

    /**
     * Filtre réactivement les annonces selon des critères métier (ville, commune, fokontany, quartier, catégorie, type, transaction, statut, historique, budget max, chambres, parking).
     */
    fun filterProperties(
        city: String? = null,
        commune: String? = null,
        fokontany: String? = null,
        quartier: String? = null,
        category: String? = null,
        type: PropertyType? = null,
        transaction: TransactionType? = null,
        status: PropertyStatus? = null,
        isHistory: Boolean = false,
        allowAnyStatus: Boolean = false,
        maxPrice: Double? = null,
        minBedrooms: Int? = null,
        hasParking: Boolean? = null
    ): Flow<List<Property>> =
        propertyDao.filterProperties(
            city = city,
            commune = commune,
            fokontany = fokontany,
            quartier = quartier,
            category = category,
            type = type,
            transaction = transaction,
            status = status,
            isHistory = isHistory,
            allowAnyStatus = allowAnyStatus,
            maxPrice = maxPrice,
            minBedrooms = minBedrooms,
            hasParking = hasParking
        ).flowOn(ioDispatcher)

    /**
     * Récupère la hiérarchie réelle (Commune -> Fokontany -> Quartier) depuis les biens en base de données.
     */
    fun getLocationHierarchy(
        status: PropertyStatus? = PropertyStatus.PUBLISHED,
        isHistory: Boolean = false,
        allowAnyStatus: Boolean = false
    ): Flow<List<com.example.data.model.LocationHierarchyItem>> =
        propertyDao.getLocationHierarchy(
            status = status,
            isHistory = isHistory,
            allowAnyStatus = allowAnyStatus
        ).flowOn(ioDispatcher)

    /**
     * Récupère les biens vendus (vente finalisée).
     */
    fun getSoldProperties(): Flow<List<Property>> =
        propertyDao.getPropertiesByStatus(PropertyStatus.SOLD).flowOn(ioDispatcher)

    /**
     * Récupère les biens loués (location finalisée).
     */
    fun getRentedProperties(): Flow<List<Property>> =
        propertyDao.getPropertiesByStatus(PropertyStatus.RENTED).flowOn(ioDispatcher)

    /**
     * Récupère l'historique complet des transactions finalisées (biens vendus et loués).
     */
    fun getHistoryProperties(): Flow<List<Property>> =
        propertyDao.filterProperties(isHistory = true).flowOn(ioDispatcher)

    /**
     * Combine les propriétés publiées avec leurs photos, propriétaires et agents respectifs
     * pour fournir un modèle complet [PropertyWithDetails] au ViewModel.
     */
    fun getPublishedPropertiesWithDetails(): Flow<List<PropertyWithDetails>> {
        val uDao = userDao ?: return propertyDao.getPropertiesByStatus(PropertyStatus.PUBLISHED)
            .combine(propertyDao.getAllPropertyImages()) { props, images ->
                val imagesByProp = images.groupBy { it.propertyId }
                props.map { PropertyWithDetails(property = it, images = imagesByProp[it.id].orEmpty()) }
            }.flowOn(ioDispatcher)

        return combine(
            propertyDao.getPropertiesByStatus(PropertyStatus.PUBLISHED),
            propertyDao.getAllPropertyImages(),
            uDao.getAllUsers()
        ) { properties, allImages, users ->
            val imagesByProp = allImages.groupBy { it.propertyId }
            val usersById = users.associateBy { it.id }
            properties.map { prop ->
                val images = imagesByProp[prop.id].orEmpty()
                val owner = usersById[prop.ownerId]
                val agent = prop.managedByAgentId?.let { agentId -> usersById[agentId] }
                PropertyWithDetails(
                    property = prop,
                    images = images,
                    owner = owner,
                    agent = agent
                )
            }
        }.flowOn(ioDispatcher)
    }

    /**
     * Récupère la fiche détaillée d'un bien avec statut favori optionnel pour l'utilisateur connecté.
     */
    fun getPropertyDetails(propertyId: Long, currentUserId: Long? = null): Flow<PropertyWithDetails?> {
        val uDao = userDao
        if (uDao == null) {
            return combine(
                propertyDao.getPropertyById(propertyId),
                propertyDao.getImagesForProperty(propertyId)
            ) { prop, images ->
                if (prop == null) null else PropertyWithDetails(property = prop, images = images)
            }.flowOn(ioDispatcher)
        }

        return combine(
            propertyDao.getPropertyById(propertyId),
            propertyDao.getImagesForProperty(propertyId),
            uDao.getAllUsers()
        ) { prop, images, users ->
            if (prop == null) return@combine null
            val usersById = users.associateBy { it.id }
            val owner = usersById[prop.ownerId]
            val agent = prop.managedByAgentId?.let { agentId -> usersById[agentId] }
            val isFav = if (currentUserId != null && interactionDao != null) {
                interactionDao.getFavorite(currentUserId, prop.id) != null
            } else false

            PropertyWithDetails(
                property = prop,
                images = images,
                owner = owner,
                agent = agent,
                isFavorite = isFav
            )
        }.flowOn(ioDispatcher)
    }

    // =========================================================================
    // OPÉRATIONS D'ÉCRITURE & SYNCHRONES (Suspendues sur Dispatchers.IO)
    // =========================================================================

    /**
     * Récupère un bien de manière ponctuelle hors du thread principal.
     */
    suspend fun getPropertyByIdSync(id: Long): Property? = withContext(ioDispatcher) {
        propertyDao.getPropertyByIdSync(id)
    }

    /**
     * Récupère la liste des biens d'un bailleur de manière ponctuelle hors du thread principal.
     */
    suspend fun getPropertiesByOwnerSync(ownerId: Long): List<Property> = withContext(ioDispatcher) {
        propertyDao.getPropertiesByOwnerSync(ownerId)
    }

    /**
     * Récupère la liste des biens sous mandat d'un agent de manière ponctuelle.
     */
    suspend fun getPropertiesByAgentSync(agentId: Long): List<Property> = withContext(ioDispatcher) {
        propertyDao.getPropertiesByAgentSync(agentId)
    }

    /**
     * Insère un nouveau bien immobilier dans la base de données Room.
     */
    suspend fun insertProperty(property: Property): Long = withContext(ioDispatcher) {
        propertyDao.insertProperty(property)
    }

    /**
     * Insère un lot de biens immobiliers.
     */
    suspend fun insertProperties(properties: List<Property>) = withContext(ioDispatcher) {
        propertyDao.insertProperties(properties)
    }

    /**
     * Met à jour les informations d'un bien existant.
     */
    suspend fun updateProperty(property: Property) = withContext(ioDispatcher) {
        propertyDao.updateProperty(property)
    }

    /**
     * Met à jour le statut d'un bien (ex: validation, archivage, suspension).
     */
    suspend fun updatePropertyStatus(
        id: Long,
        status: PropertyStatus,
        rejectionReason: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    ) = withContext(ioDispatcher) {
        propertyDao.updatePropertyStatus(id = id, status = status, rejectionReason = rejectionReason, updatedAt = updatedAt)
    }

    /**
     * Incrémente le compteur de vues d'un bien de manière asynchrone et sécurisée.
     */
    suspend fun incrementViewCount(id: Long) = withContext(ioDispatcher) {
        propertyDao.incrementViewCount(id)
    }

    /**
     * Supprime définitivement une annonce de la base de données.
     */
    suspend fun deleteProperty(id: Long) = withContext(ioDispatcher) {
        propertyDao.deleteProperty(id)
    }

    /**
     * Insère une annonce et ses photos au sein d'une seule transaction atomique Room.
     */
    suspend fun insertPropertyWithImages(property: Property, images: List<PropertyImage>): Long =
        withContext(ioDispatcher) {
            propertyDao.insertPropertyWithImages(property, images)
        }

    /**
     * Met à jour une annonce et remplace ses photos au sein d'une transaction atomique Room.
     */
    suspend fun updatePropertyWithImages(property: Property, images: List<PropertyImage>) =
        withContext(ioDispatcher) {
            propertyDao.updatePropertyWithImages(property, images)
        }

    /**
     * Insère une photo pour un bien immobilier.
     */
    suspend fun insertPropertyImage(image: PropertyImage): Long = withContext(ioDispatcher) {
        propertyDao.insertPropertyImage(image)
    }

    /**
     * Insère une liste de photos pour un bien immobilier.
     */
    suspend fun insertPropertyImages(images: List<PropertyImage>) = withContext(ioDispatcher) {
        propertyDao.insertPropertyImages(images)
    }

    /**
     * Supprime toutes les photos associées à un bien immobilier.
     */
    suspend fun deleteImagesForProperty(propertyId: Long) = withContext(ioDispatcher) {
        propertyDao.deleteImagesForProperty(propertyId)
    }

    /**
     * Recherche réactive des annonces dans une zone géographique délimitée par des coordonnées (Bounding Box).
     */
    fun getPropertiesInCoordinates(
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        status: PropertyStatus? = PropertyStatus.PUBLISHED
    ): Flow<List<Property>> =
        propertyDao.getPropertiesInCoordinates(minLat, maxLat, minLng, maxLng, status).flowOn(ioDispatcher)

    /**
     * Recherche synchrone des annonces dans une zone géographique délimitée par des coordonnées.
     */
    suspend fun getPropertiesInCoordinatesSync(
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        status: PropertyStatus? = PropertyStatus.PUBLISHED
    ): List<Property> = withContext(ioDispatcher) {
        propertyDao.getPropertiesInCoordinatesSync(minLat, maxLat, minLng, maxLng, status)
    }
}
