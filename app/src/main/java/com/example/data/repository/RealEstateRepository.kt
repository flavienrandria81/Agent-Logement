package com.example.data.repository

import android.content.Context
import com.example.data.auth.ForbiddenException
import com.example.data.auth.ServerSecurityManager
import com.example.data.auth.UnauthorizedException
import com.example.data.local.AppDatabase
import com.example.data.local.DatabaseInitializer
import com.example.data.local.InteractionDao
import com.example.data.local.PropertyDao
import com.example.data.local.SecurityDao
import com.example.data.local.UserDao
import com.example.data.model.Agency
import com.example.data.model.Conversation
import com.example.data.model.ConversationParticipant
import com.example.data.model.ConversationWithDetails
import com.example.data.model.Favorite
import com.example.data.model.Message
import com.example.data.model.Notification
import com.example.data.model.NotificationType
import com.example.data.model.Property
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyInquiry
import com.example.data.model.PropertyInquiryWithDetails
import com.example.data.model.InquiryStatus
import com.example.data.model.InquiryType
import com.example.data.model.AvailabilityFilter
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.PropertyView
import com.example.data.model.PropertyWithDetails
import com.example.data.model.Report
import com.example.data.model.ReportStatus
import com.example.data.model.ReportWithDetails
import com.example.data.model.SecurityAuditLog
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.VisitRequest
import com.example.data.model.VisitRequestWithDetails
import com.example.data.model.VisitStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RealEstateRepository(context: Context) {
    private val database = AppDatabase.getDatabase(context)
    private val userDao: UserDao = database.userDao()
    private val propertyDao: PropertyDao = database.propertyDao()
    private val interactionDao: InteractionDao = database.interactionDao()
    val securityDao: SecurityDao = database.securityDao()

    val securityManager: ServerSecurityManager = ServerSecurityManager(userDao, securityDao)
    val propertyRepository: PropertyRepository = PropertyRepository(propertyDao, userDao, interactionDao)

    suspend fun ensureDatabaseReady() = withContext(Dispatchers.IO) {
        DatabaseInitializer.seedDatabaseIfEmpty(database)
    }

    // Users
    fun getUserById(id: Long): Flow<User?> = userDao.getUserById(id)
    suspend fun getUserByIdSync(id: Long): User? = withContext(Dispatchers.IO) { userDao.getUserByIdSync(id) }
    fun getAllUsers(): Flow<List<User>> = userDao.getAllUsers()

    fun getAgencyById(id: Long): Flow<Agency?> = userDao.getAgencyById(id)
    fun getAllAgencies(): Flow<List<Agency>> = userDao.getAllAgencies()

    // Properties
    suspend fun getPropertyByIdSync(id: Long): Property? = withContext(Dispatchers.IO) { propertyDao.getPropertyByIdSync(id) }
    fun getPublishedProperties(): Flow<List<PropertyWithDetails>> {
        return combine(
            propertyDao.getPropertiesByStatus(PropertyStatus.PUBLISHED),
            propertyDao.getAllPropertyImages(),
            userDao.getAllUsers()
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
        }.flowOn(Dispatchers.IO)
    }

    fun getAllPropertiesWithDetails(): Flow<List<PropertyWithDetails>> {
        return combine(
            propertyDao.getAllProperties(),
            propertyDao.getAllPropertyImages(),
            userDao.getAllUsers()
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
        }.flowOn(Dispatchers.IO)
    }

    fun getPropertiesForOwner(ownerId: Long): Flow<List<PropertyWithDetails>> {
        return combine(
            propertyDao.getPropertiesByOwner(ownerId),
            propertyDao.getAllPropertyImages(),
            userDao.getAllUsers()
        ) { properties, allImages, users ->
            val imagesByProp = allImages.groupBy { it.propertyId }
            val usersById = users.associateBy { it.id }
            properties.map { prop ->
                val images = imagesByProp[prop.id].orEmpty()
                val owner = usersById[prop.ownerId]
                PropertyWithDetails(
                    property = prop,
                    images = images,
                    owner = owner
                )
            }
        }.flowOn(Dispatchers.IO)
    }

    fun getPropertiesForAgent(agentId: Long): Flow<List<PropertyWithDetails>> {
        return combine(
            propertyDao.getPropertiesByAgent(agentId),
            propertyDao.getAllPropertyImages(),
            userDao.getAllUsers()
        ) { properties, allImages, users ->
            val imagesByProp = allImages.groupBy { it.propertyId }
            val usersById = users.associateBy { it.id }
            properties.map { prop ->
                val images = imagesByProp[prop.id].orEmpty()
                val owner = usersById[prop.ownerId]
                val agent = usersById[agentId]
                PropertyWithDetails(
                    property = prop,
                    images = images,
                    owner = owner,
                    agent = agent
                )
            }
        }.flowOn(Dispatchers.IO)
    }

    fun getPendingProperties(): Flow<List<PropertyWithDetails>> {
        return combine(
            propertyDao.getPropertiesByStatus(PropertyStatus.PENDING),
            propertyDao.getAllPropertyImages(),
            userDao.getAllUsers()
        ) { properties, allImages, users ->
            val imagesByProp = allImages.groupBy { it.propertyId }
            val usersById = users.associateBy { it.id }
            properties.map { prop ->
                val images = imagesByProp[prop.id].orEmpty()
                val owner = usersById[prop.ownerId]
                PropertyWithDetails(
                    property = prop,
                    images = images,
                    owner = owner
                )
            }
        }.flowOn(Dispatchers.IO)
    }

    fun getPropertyDetails(propertyId: Long, currentUserId: Long? = null): Flow<PropertyWithDetails?> {
        return combine(
            propertyDao.getPropertyById(propertyId),
            propertyDao.getImagesForProperty(propertyId),
            userDao.getAllUsers()
        ) { prop, images, users ->
            if (prop == null) return@combine null
            val usersById = users.associateBy { it.id }
            val owner = usersById[prop.ownerId]
            val agent = prop.managedByAgentId?.let { agentId -> usersById[agentId] }
            val isFav = if (currentUserId != null) {
                interactionDao.getFavorite(currentUserId, prop.id) != null
            } else false

            PropertyWithDetails(
                property = prop,
                images = images,
                owner = owner,
                agent = agent,
                isFavorite = isFav
            )
        }.flowOn(Dispatchers.IO)
    }

    suspend fun recordPropertyView(propertyId: Long, userId: Long?) = withContext(Dispatchers.IO) {
        propertyDao.incrementViewCount(propertyId)
        interactionDao.insertPropertyView(PropertyView(propertyId = propertyId, userId = userId))
    }

    // Filter properties
    fun searchProperties(
        query: String? = null,
        category: PropertyCategory = PropertyCategory.ALL,
        availability: AvailabilityFilter = AvailabilityFilter.AVAILABLE,
        propertyType: PropertyType? = null,
        transactionType: TransactionType? = null,
        status: PropertyStatus? = null,
        maxPrice: Double? = null,
        minBedrooms: Int? = null,
        hasParking: Boolean? = null
    ): Flow<List<PropertyWithDetails>> {
        val cleanQuery = if (query.isNullOrBlank()) null else query.trim()
        val categoryKey = when (category) {
            PropertyCategory.ALL -> null
            PropertyCategory.HOUSES -> "HOUSES"
            PropertyCategory.APARTMENTS -> "APARTMENTS"
            PropertyCategory.LANDS -> "LANDS"
            PropertyCategory.COMMERCIAL -> "COMMERCIAL"
        }

        val effectiveTransaction = when (availability) {
            AvailabilityFilter.FOR_SALE -> TransactionType.SALE
            AvailabilityFilter.FOR_RENT -> TransactionType.RENT
            else -> transactionType
        }

        val effectiveStatus = when (availability) {
            AvailabilityFilter.AVAILABLE, AvailabilityFilter.FOR_SALE, AvailabilityFilter.FOR_RENT -> PropertyStatus.PUBLISHED
            AvailabilityFilter.SOLD -> PropertyStatus.SOLD
            AvailabilityFilter.RENTED -> PropertyStatus.RENTED
            AvailabilityFilter.ALL -> status
            AvailabilityFilter.HISTORY -> null
        }

        val isHistory = availability == AvailabilityFilter.HISTORY
        val allowAny = availability == AvailabilityFilter.ALL && status == null

        return combine(
            propertyDao.filterProperties(
                city = cleanQuery,
                category = categoryKey,
                type = propertyType,
                transaction = effectiveTransaction,
                status = effectiveStatus,
                isHistory = isHistory,
                allowAnyStatus = allowAny,
                maxPrice = maxPrice,
                minBedrooms = minBedrooms,
                hasParking = hasParking
            ),
            propertyDao.getAllPropertyImages(),
            userDao.getAllUsers()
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
        }.flowOn(Dispatchers.IO)
    }


    // Creation & Update with Permissions
    suspend fun createProperty(
        userId: Long,
        title: String,
        description: String,
        price: Double,
        propertyType: PropertyType,
        transactionType: TransactionType,
        address: String,
        city: String,
        district: String,
        latitude: Double,
        longitude: Double,
        area: Double,
        bedrooms: Int,
        bathrooms: Int,
        rooms: Int,
        floor: Int,
        parking: Boolean,
        images: List<String>,
        primaryImageIndex: Int = 0,
        submitForValidation: Boolean
    ): Result<Long> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        if (user.role == UserRole.USER) {
            return@withContext Result.failure(Exception("Seuls les propriétaires et agents peuvent publier un bien"))
        }
        if (user.role != UserRole.ADMIN && user.accountStatus != com.example.data.model.AccountStatus.ACTIVE) {
            return@withContext Result.failure(Exception("Votre compte est en attente d'approbation par un administrateur."))
        }

        val initialStatus = when {
            user.role == UserRole.ADMIN -> {
                if (submitForValidation) PropertyStatus.PUBLISHED else PropertyStatus.DRAFT
            }
            user.isApproved -> {
                if (submitForValidation) PropertyStatus.PUBLISHED else PropertyStatus.DRAFT
            }
            else -> {
                if (submitForValidation) PropertyStatus.PENDING else PropertyStatus.DRAFT
            }
        }

        val property = Property(
            ownerId = if (user.role == UserRole.OWNER) userId else userId,
            managedByAgentId = if (user.role == UserRole.AGENT) userId else null,
            title = title,
            description = description,
            price = price,
            propertyType = propertyType,
            transactionType = transactionType,
            status = initialStatus,
            address = address,
            city = city,
            district = district,
            latitude = latitude,
            longitude = longitude,
            area = area,
            bedrooms = bedrooms,
            bathrooms = bathrooms,
            rooms = rooms,
            floor = floor,
            parking = parking
        )

        val imageEntities = images.mapIndexed { index, url ->
            PropertyImage(
                propertyId = 0,
                imageUrl = url,
                isPrimary = index == primaryImageIndex || (primaryImageIndex !in images.indices && index == 0),
                displayOrder = index
            )
        }

        val propId = propertyDao.insertPropertyWithImages(property, imageEntities)
        Result.success(propId)
    }

    suspend fun getPropertyImages(propertyId: Long): List<PropertyImage> = withContext(Dispatchers.IO) {
        propertyDao.getImagesForPropertySync(propertyId)
    }

    suspend fun updateProperty(
        userId: Long,
        propertyId: Long,
        title: String,
        description: String,
        price: Double,
        propertyType: PropertyType,
        transactionType: TransactionType,
        address: String,
        city: String,
        district: String,
        area: Double,
        bedrooms: Int,
        bathrooms: Int,
        rooms: Int,
        floor: Int,
        parking: Boolean,
        images: List<String>,
        primaryImageIndex: Int = 0,
        submitForValidation: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val existing = propertyDao.getPropertyByIdSync(propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))

        // Strict role & ownership check: OWNER can only edit their own, AGENT only managed properties, ADMIN can edit all
        val canEdit = when (user.role) {
            UserRole.ADMIN -> true
            UserRole.OWNER -> existing.ownerId == userId
            UserRole.AGENT -> existing.managedByAgentId == userId
            UserRole.USER -> false
        }

        if (!canEdit) {
            return@withContext Result.failure(Exception("Accès refusé : vous n'êtes pas autorisé à modifier ce bien"))
        }

        val newStatus = when {
            user.role == UserRole.ADMIN -> {
                if (existing.status == PropertyStatus.DRAFT && submitForValidation) PropertyStatus.PUBLISHED
                else if (existing.status == PropertyStatus.PENDING && submitForValidation) PropertyStatus.PUBLISHED
                else existing.status
            }
            existing.status == PropertyStatus.PUBLISHED -> PropertyStatus.PUBLISHED
            user.isApproved && submitForValidation -> PropertyStatus.PUBLISHED
            submitForValidation -> PropertyStatus.PENDING
            else -> existing.status
        }

        val updated = existing.copy(
            title = title,
            description = description,
            price = price,
            propertyType = propertyType,
            transactionType = transactionType,
            status = newStatus,
            address = address,
            city = city,
            district = district,
            area = area,
            bedrooms = bedrooms,
            bathrooms = bathrooms,
            rooms = rooms,
            floor = floor,
            parking = parking,
            updatedAt = System.currentTimeMillis()
        )

        val imageEntities = images.mapIndexed { index, url ->
            PropertyImage(
                propertyId = propertyId,
                imageUrl = url,
                isPrimary = index == primaryImageIndex || (primaryImageIndex !in images.indices && index == 0),
                displayOrder = index
            )
        }

        propertyDao.updatePropertyWithImages(updated, imageEntities)
        Result.success(Unit)
    }

    suspend fun updatePropertyStatus(
        userId: Long,
        propertyId: Long,
        newStatus: PropertyStatus
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val property = propertyDao.getPropertyByIdSync(propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))

        // Permissions rule:
        // ADMIN can publish/reject/archive/rent/sell
        // OWNER/AGENT can submit (PENDING), mark RENTED, SOLD, DRAFT, ARCHIVED, or republish (PUBLISHED) if approved
        // USER cannot change status
        val isAllowed = when (user.role) {
            UserRole.ADMIN -> true
            UserRole.OWNER -> {
                property.ownerId == userId && (
                    newStatus in listOf(PropertyStatus.PENDING, PropertyStatus.DRAFT, PropertyStatus.RENTED, PropertyStatus.SOLD, PropertyStatus.ARCHIVED) ||
                    (newStatus == PropertyStatus.PUBLISHED && user.isApproved)
                )
            }
            UserRole.AGENT -> {
                property.managedByAgentId == userId && (
                    newStatus in listOf(PropertyStatus.PENDING, PropertyStatus.DRAFT, PropertyStatus.RENTED, PropertyStatus.SOLD, PropertyStatus.ARCHIVED) ||
                    (newStatus == PropertyStatus.PUBLISHED && user.isApproved)
                )
            }
            UserRole.USER -> false
        }

        if (!isAllowed) {
            return@withContext Result.failure(Exception("Permission refusée pour changer ce statut"))
        }

        propertyDao.updatePropertyStatus(propertyId, newStatus)

        // Notification if Admin approved/rejected
        if (user.role == UserRole.ADMIN) {
            val title = if (newStatus == PropertyStatus.PUBLISHED) "Annonce validée !" else "Statut de votre annonce mis à jour"
            val msg = if (newStatus == PropertyStatus.PUBLISHED) {
                "Votre annonce '${property.title}' a été validée par la modération et est maintenant visible."
            } else {
                "Le statut de votre annonce '${property.title}' est désormais : ${newStatus.label}"
            }
            interactionDao.insertNotification(
                Notification(
                    userId = property.ownerId,
                    title = title,
                    message = msg,
                    type = NotificationType.PROPERTY_STATUS,
                    relatedEntityId = propertyId
                )
            )
        }

        Result.success(Unit)
    }

    suspend fun finalizeSale(userId: Long, propertyId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val property = propertyDao.getPropertyByIdSync(propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))
        val canManage = user.role == UserRole.ADMIN || property.ownerId == userId || property.managedByAgentId == userId
        if (!canManage) {
            return@withContext Result.failure(Exception("Action non autorisée"))
        }
        propertyDao.updatePropertyStatus(propertyId, PropertyStatus.SOLD)
        Result.success(Unit)
    }

    suspend fun finalizeRental(userId: Long, propertyId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val property = propertyDao.getPropertyByIdSync(propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))
        val canManage = user.role == UserRole.ADMIN || property.ownerId == userId || property.managedByAgentId == userId
        if (!canManage) {
            return@withContext Result.failure(Exception("Action non autorisée"))
        }
        propertyDao.updatePropertyStatus(propertyId, PropertyStatus.RENTED)
        Result.success(Unit)
    }

    suspend fun reopenProperty(userId: Long, propertyId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val property = propertyDao.getPropertyByIdSync(propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))
        val canManage = user.role == UserRole.ADMIN || property.ownerId == userId || property.managedByAgentId == userId
        if (!canManage) {
            return@withContext Result.failure(Exception("Action non autorisée"))
        }
        val targetStatus = if (user.role == UserRole.ADMIN || user.isApproved) PropertyStatus.PUBLISHED else PropertyStatus.PENDING
        propertyDao.updatePropertyStatus(propertyId, targetStatus)
        Result.success(Unit)
    }


    suspend fun deleteProperty(userId: Long, propertyId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val property = propertyDao.getPropertyByIdSync(propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))

        val canDelete = when (user.role) {
            UserRole.ADMIN -> true
            UserRole.OWNER -> property.ownerId == userId
            UserRole.AGENT -> property.managedByAgentId == userId
            UserRole.USER -> false
        }

        if (!canDelete) {
            return@withContext Result.failure(Exception("Vous n'avez pas le droit de supprimer ce bien"))
        }

        propertyDao.deleteProperty(propertyId)
        Result.success(Unit)
    }

    // Favorites
    suspend fun toggleFavorite(userId: Long, propertyId: Long) = withContext(Dispatchers.IO) {
        val existing = interactionDao.getFavorite(userId, propertyId)
        if (existing != null) {
            interactionDao.deleteFavorite(userId, propertyId)
        } else {
            interactionDao.insertFavorite(Favorite(userId = userId, propertyId = propertyId))
        }
    }

    fun getFavoritesForUser(userId: Long): Flow<List<PropertyWithDetails>> {
        return combine(
            interactionDao.getFavoritesForUser(userId),
            propertyDao.getAllProperties(),
            propertyDao.getAllPropertyImages(),
            userDao.getAllUsers()
        ) { favs, properties, allImages, users ->
            val favPropIds = favs.map { it.propertyId }.toSet()
            val imagesByProp = allImages.groupBy { it.propertyId }
            val usersById = users.associateBy { it.id }
            properties.filter { it.id in favPropIds }.map { prop ->
                val images = imagesByProp[prop.id].orEmpty()
                val owner = usersById[prop.ownerId]
                val agent = prop.managedByAgentId?.let { agentId -> usersById[agentId] }
                PropertyWithDetails(
                    property = prop,
                    images = images,
                    owner = owner,
                    agent = agent,
                    isFavorite = true
                )
            }
        }.flowOn(Dispatchers.IO)
    }

    // Visits
    suspend fun requestVisit(
        userId: Long,
        propertyId: Long,
        requestedDate: String,
        requestedTime: String,
        message: String
    ): Result<Long> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val property = propertyDao.getPropertyByIdSync(propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))

        val req = VisitRequest(
            userId = userId,
            propertyId = propertyId,
            requestedDate = requestedDate,
            requestedTime = requestedTime,
            message = message,
            status = VisitStatus.PENDING
        )
        val id = interactionDao.insertVisitRequest(req)

        // Notify owner and agent
        val targetNotifyId = property.managedByAgentId ?: property.ownerId
        interactionDao.insertNotification(
            Notification(
                userId = targetNotifyId,
                title = "Nouvelle demande de visite",
                message = "${user.fullName} souhaite visiter ${property.title} le $requestedDate à $requestedTime.",
                type = NotificationType.VISIT_REQUEST,
                relatedEntityId = id
            )
        )

        Result.success(id)
    }

    suspend fun updateVisitStatus(
        userId: Long,
        requestId: Long,
        status: VisitStatus
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val allVisits = interactionDao.getAllVisits().firstOrNull() ?: emptyList()
        val visit = allVisits.firstOrNull { it.id == requestId } ?: return@withContext Result.failure(Exception("Demande introuvable"))
        val property = propertyDao.getPropertyByIdSync(visit.propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))

        // Can update: Owner/Agent of the property, or Admin, or the Requester themselves (can only CANCEL)
        val isManager = property.ownerId == userId || property.managedByAgentId == userId || user.role == UserRole.ADMIN
        val isRequester = visit.userId == userId

        if (!isManager && !(isRequester && status == VisitStatus.CANCELLED)) {
            return@withContext Result.failure(Exception("Action non autorisée"))
        }

        interactionDao.updateVisitStatus(requestId, status)

        // Notify seeker
        if (isManager) {
            val statusLabel = when (status) {
                VisitStatus.ACCEPTED -> "acceptée !"
                VisitStatus.REJECTED -> "refusée"
                VisitStatus.COMPLETED -> "effectuée"
                VisitStatus.CANCELLED -> "annulée"
                else -> "mise à jour"
            }
            interactionDao.insertNotification(
                Notification(
                    userId = visit.userId,
                    title = "Visite $statusLabel",
                    message = "Votre demande de visite pour '${property.title}' a été $statusLabel.",
                    type = NotificationType.VISIT_REQUEST,
                    relatedEntityId = requestId
                )
            )
        }

        Result.success(Unit)
    }

    fun getAllVisits(): Flow<List<VisitRequest>> = interactionDao.getAllVisits()

    fun getAllMessages(): Flow<List<Message>> = interactionDao.getAllMessages()

    fun getVisitsWithDetails(userId: Long, role: UserRole): Flow<List<VisitRequestWithDetails>> {
        val visitsFlow = when (role) {
            UserRole.USER -> interactionDao.getVisitsByUser(userId)
            UserRole.OWNER, UserRole.AGENT -> interactionDao.getVisitsForOwner(userId)
            UserRole.ADMIN -> interactionDao.getAllVisits()
        }

        return combine(
            visitsFlow,
            propertyDao.getAllProperties(),
            propertyDao.getAllPropertyImages(),
            userDao.getAllUsers()
        ) { visits, properties, allImages, users ->
            val propsById = properties.associateBy { it.id }
            val usersById = users.associateBy { it.id }
            val imagesByProp = allImages.groupBy { it.propertyId }

            visits.mapNotNull { visit ->
                val prop = propsById[visit.propertyId] ?: return@mapNotNull null
                val requester = usersById[visit.userId] ?: return@mapNotNull null
                val images = imagesByProp[prop.id].orEmpty()
                val imgUrl = images.firstOrNull { it.isPrimary }?.imageUrl
                    ?: images.firstOrNull()?.imageUrl
                    ?: "https://images.unsplash.com/photo-1600585154340-be6161a56a0c?auto=format&fit=crop&w=400&q=80"

                VisitRequestWithDetails(
                    request = visit,
                    property = prop,
                    requester = requester,
                    propertyImageUrl = imgUrl
                )
            }
        }.flowOn(Dispatchers.IO)
    }

    // Inquiries (Rental & Purchase requests)
    suspend fun createInquiry(
        userId: Long,
        propertyId: Long,
        inquiryType: InquiryType,
        applicantName: String,
        applicantEmail: String,
        applicantPhone: String,
        message: String,
        proposedPrice: Double? = null,
        monthlyIncome: Double? = null,
        guarantorAvailable: Boolean = false
    ): Result<Long> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val property = propertyDao.getPropertyByIdSync(propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))

        val inquiry = PropertyInquiry(
            userId = userId,
            propertyId = propertyId,
            inquiryType = inquiryType,
            applicantName = applicantName.ifBlank { user.fullName },
            applicantEmail = applicantEmail.ifBlank { user.email },
            applicantPhone = applicantPhone.ifBlank { user.phone },
            message = message,
            proposedPrice = proposedPrice,
            monthlyIncome = monthlyIncome,
            guarantorAvailable = guarantorAvailable,
            status = InquiryStatus.PENDING
        )
        val id = interactionDao.insertInquiry(inquiry)

        val targetNotifyId = property.managedByAgentId ?: property.ownerId
        val typeLabel = if (inquiryType == InquiryType.RENTAL) "demande de location" else "offre d'achat"
        interactionDao.insertNotification(
            Notification(
                userId = targetNotifyId,
                title = "Nouvelle $typeLabel",
                message = "${user.fullName} a déposé une $typeLabel pour '${property.title}'.",
                type = NotificationType.SYSTEM,
                relatedEntityId = id
            )
        )
        Result.success(id)
    }

    fun getAllInquiries(): Flow<List<PropertyInquiry>> = interactionDao.getAllInquiries()

    fun getInquiriesWithDetails(userId: Long, role: UserRole): Flow<List<PropertyInquiryWithDetails>> {
        val inquiriesFlow = when (role) {
            UserRole.USER -> interactionDao.getInquiriesByUser(userId)
            UserRole.OWNER -> interactionDao.getInquiriesForOwner(userId)
            UserRole.AGENT -> interactionDao.getInquiriesForAgent(userId)
            UserRole.ADMIN -> interactionDao.getAllInquiries()
        }

        return combine(
            inquiriesFlow,
            propertyDao.getAllProperties(),
            propertyDao.getAllPropertyImages(),
            userDao.getAllUsers()
        ) { inquiries, properties, allImages, users ->
            val propsById = properties.associateBy { it.id }
            val usersById = users.associateBy { it.id }
            val imagesByProp = allImages.groupBy { it.propertyId }

            inquiries.mapNotNull { inq ->
                val prop = propsById[inq.propertyId] ?: return@mapNotNull null
                val applicant = usersById[inq.userId] ?: return@mapNotNull null
                val images = imagesByProp[prop.id].orEmpty()
                val imgUrl = images.firstOrNull { it.isPrimary }?.imageUrl
                    ?: images.firstOrNull()?.imageUrl
                    ?: "https://images.unsplash.com/photo-1600585154340-be6161a56a0c?auto=format&fit=crop&w=400&q=80"
                PropertyInquiryWithDetails(
                    inquiry = inq,
                    property = prop,
                    applicant = applicant,
                    propertyImageUrl = imgUrl
                )
            }
        }.flowOn(Dispatchers.IO)
    }

    suspend fun updateInquiryStatus(
        userId: Long,
        inquiryId: Long,
        status: InquiryStatus,
        reason: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val inquiry = interactionDao.getInquiryById(inquiryId) ?: return@withContext Result.failure(Exception("Demande introuvable"))
        val property = propertyDao.getPropertyByIdSync(inquiry.propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))

        val isManager = property.ownerId == userId || property.managedByAgentId == userId || user.role == UserRole.ADMIN
        if (!isManager) {
            return@withContext Result.failure(Exception("Action non autorisée"))
        }

        interactionDao.updateInquiryStatus(inquiryId, status, userId, reason)

        // Automatic transition: When a sale or rental is accepted, transition property to SOLD or RENTED
        if (status == InquiryStatus.ACCEPTED) {
            val targetStatus = if (inquiry.inquiryType == InquiryType.RENTAL) {
                PropertyStatus.RENTED
            } else {
                PropertyStatus.SOLD
            }
            propertyDao.updatePropertyStatus(property.id, targetStatus)
        }

        val statusLabel = when (status) {
            InquiryStatus.ACCEPTED -> "acceptée !"
            InquiryStatus.REJECTED -> "refusée"
            InquiryStatus.ARCHIVED -> "archivée"
            InquiryStatus.PENDING -> "en attente"
        }
        interactionDao.insertNotification(
            Notification(
                userId = inquiry.userId,
                title = "Demande ${inquiry.inquiryType.label} $statusLabel",
                message = "Votre ${inquiry.inquiryType.label.lowercase()} pour '${property.title}' a été $statusLabel." + (if (!reason.isNullOrBlank()) " Motif : $reason" else ""),
                type = NotificationType.SYSTEM,
                relatedEntityId = inquiryId
            )
        )

        Result.success(Unit)
    }

    suspend fun deleteInquiry(userId: Long, inquiryId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val inquiry = interactionDao.getInquiryById(inquiryId) ?: return@withContext Result.failure(Exception("Demande introuvable"))
        val property = propertyDao.getPropertyByIdSync(inquiry.propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))

        val isManager = property.ownerId == userId || property.managedByAgentId == userId || user.role == UserRole.ADMIN
        if (!isManager) {
            return@withContext Result.failure(Exception("Suppression non autorisée"))
        }
        interactionDao.deleteInquiry(inquiryId)
        Result.success(Unit)
    }

    // Messaging
    suspend fun getOrCreateConversation(currentUserId: Long, propertyId: Long, recipientId: Long): Long = withContext(Dispatchers.IO) {
        val existing = interactionDao.getConversationBetweenUsersForProperty(propertyId, currentUserId, recipientId)
            ?: interactionDao.getConversationBetweenUsersForProperty(propertyId, recipientId, currentUserId)
        if (existing != null) {
            return@withContext existing.id
        }

        val convId = interactionDao.insertConversation(Conversation(propertyId = propertyId))
        interactionDao.insertParticipant(ConversationParticipant(conversationId = convId, userId = currentUserId))
        interactionDao.insertParticipant(ConversationParticipant(conversationId = convId, userId = recipientId))
        convId
    }

    suspend fun sendMessage(conversationId: Long, senderId: Long, content: String): Long = withContext(Dispatchers.IO) {
        val msgId = interactionDao.insertMessage(
            Message(
                conversationId = conversationId,
                senderId = senderId,
                content = content
            )
        )
        interactionDao.updateConversationTimestamp(conversationId)

        // Notify participants
        val participants = interactionDao.getParticipants(conversationId)
        val sender = userDao.getUserByIdSync(senderId)
        participants.filter { it.userId != senderId }.forEach { p ->
            interactionDao.insertNotification(
                Notification(
                    userId = p.userId,
                    title = "Nouveau message de ${sender?.fullName ?: "Utilisateur"}",
                    message = content.take(60),
                    type = NotificationType.MESSAGE,
                    relatedEntityId = conversationId
                )
            )
        }

        msgId
    }

    fun getConversationsForUser(userId: Long): Flow<List<ConversationWithDetails>> {
        return combine(
            interactionDao.getConversationsForUser(userId),
            propertyDao.getAllProperties(),
            userDao.getAllUsers()
        ) { convs, properties, users ->
            convs.mapNotNull { conv ->
                val prop = properties.firstOrNull { it.id == conv.propertyId } ?: return@mapNotNull null
                val participants = interactionDao.getParticipants(conv.id)
                val otherParticipantId = participants.firstOrNull { it.userId != userId }?.userId
                    ?: return@mapNotNull null
                val otherUser = users.firstOrNull { it.id == otherParticipantId } ?: return@mapNotNull null
                val lastMsg = interactionDao.getLastMessageForConversation(conv.id)
                val unreadCount = interactionDao.getUnreadCountForConversation(conv.id, userId)
                val propImages = propertyDao.getImagesForPropertySync(conv.propertyId)
                val primaryImage = propImages.firstOrNull { it.isPrimary }?.imageUrl ?: propImages.firstOrNull()?.imageUrl ?: ""

                ConversationWithDetails(
                    conversation = conv,
                    property = prop,
                    otherUser = otherUser,
                    lastMessage = lastMsg,
                    unreadCount = unreadCount,
                    propertyImageUrl = primaryImage
                )
            }
        }.flowOn(Dispatchers.IO)
    }

    fun getMessagesForConversation(conversationId: Long): Flow<List<Message>> {
        return interactionDao.getMessagesForConversation(conversationId)
    }

    suspend fun editMessage(messageId: Long, currentUserId: Long, newContent: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val message = interactionDao.getMessageById(messageId)
                ?: return@withContext Result.failure(IllegalArgumentException("Message introuvable."))

            // Vérification de sécurité : seul l'expéditeur a le droit de modifier son message
            if (message.senderId != currentUserId) {
                return@withContext Result.failure(SecurityException("Action non autorisée : seul l'expéditeur peut modifier son message."))
            }

            val trimmedContent = newContent.trim()
            if (trimmedContent.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Le contenu du message ne peut pas être vide."))
            }

            interactionDao.updateMessageContent(messageId, trimmedContent)
            interactionDao.updateConversationTimestamp(message.conversationId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(messageId: Long, currentUserId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val message = interactionDao.getMessageById(messageId)
                ?: return@withContext Result.failure(IllegalArgumentException("Message introuvable."))

            // Vérification de sécurité : seul l'expéditeur a le droit de supprimer son message
            if (message.senderId != currentUserId) {
                return@withContext Result.failure(SecurityException("Action non autorisée : seul l'expéditeur peut supprimer son message."))
            }

            interactionDao.deleteMessage(messageId)
            interactionDao.updateConversationTimestamp(message.conversationId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markMessagesAsRead(conversationId: Long, currentUserId: Long) = withContext(Dispatchers.IO) {
        interactionDao.markMessagesAsRead(conversationId, currentUserId)
    }

    suspend fun deleteConversation(conversationId: Long) = withContext(Dispatchers.IO) {
        interactionDao.deleteConversation(conversationId)
    }

    // Reports
    suspend fun createReport(userId: Long, propertyId: Long, reason: String, description: String): Long = withContext(Dispatchers.IO) {
        interactionDao.insertReport(
            Report(
                userId = userId,
                propertyId = propertyId,
                reason = reason,
                description = description
            )
        )
    }

    fun getAllReportsWithDetails(): Flow<List<ReportWithDetails>> {
        return combine(
            interactionDao.getAllReports(),
            propertyDao.getAllProperties(),
            userDao.getAllUsers()
        ) { reports, properties, users ->
            reports.mapNotNull { r ->
                val prop = properties.firstOrNull { it.id == r.propertyId } ?: return@mapNotNull null
                val reportingUser = users.firstOrNull { it.id == r.userId } ?: return@mapNotNull null
                val resolver = r.resolvedBy?.let { resId -> users.firstOrNull { it.id == resId } }
                ReportWithDetails(
                    report = r,
                    property = prop,
                    reportingUser = reportingUser,
                    resolverUser = resolver
                )
            }
        }.flowOn(Dispatchers.IO)
    }

    suspend fun resolveReport(adminId: Long, reportId: Long, status: ReportStatus, token: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val check = if (!token.isNullOrBlank()) {
            securityManager.verifyAdminAccess(token, "RESOLVE_REPORT", "/api/admin/reports/$reportId/status")
        } else {
            val admin = userDao.getUserByIdSync(adminId)
            securityManager.verifyAdminUser(admin, "RESOLVE_REPORT", "/api/admin/reports/$reportId/status")
        }
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }
        interactionDao.updateReportStatus(reportId, status, adminId)
        securityManager.recordSecurityLog(
            userId = adminId,
            userEmail = check.getOrNull()?.email,
            userRole = "ADMIN",
            action = "REPORT_RESOLVED",
            resource = "/api/admin/reports/$reportId/status",
            statusCode = 200,
            details = "Signalement ID=$reportId mis à jour au statut $status par l'administrateur ID=$adminId.",
            isThreat = false
        )
        Result.success(Unit)
    }

    // Notifications
    fun getNotificationsForUser(userId: Long): Flow<List<Notification>> = interactionDao.getNotificationsForUser(userId)
    fun getUnreadNotificationCount(userId: Long): Flow<Int> = interactionDao.getUnreadNotificationCount(userId)
    suspend fun markNotificationRead(id: Long) = withContext(Dispatchers.IO) { interactionDao.markNotificationAsRead(id) }
    suspend fun markAllNotificationsRead(userId: Long) = withContext(Dispatchers.IO) { interactionDao.markAllNotificationsAsRead(userId) }

    // Admin User Management - Entièrement protégé par vérification stricte du rôle ADMIN
    suspend fun toggleUserVerification(adminId: Long, targetUserId: Long, token: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val check = if (!token.isNullOrBlank()) {
            securityManager.verifyAdminAccess(token, "TOGGLE_USER_VERIFICATION", "/api/admin/users/$targetUserId/verify")
        } else {
            val admin = userDao.getUserByIdSync(adminId)
            securityManager.verifyAdminUser(admin, "TOGGLE_USER_VERIFICATION", "/api/admin/users/$targetUserId/verify")
        }
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }
        val target = userDao.getUserByIdSync(targetUserId)
            ?: return@withContext Result.failure(IllegalArgumentException("Utilisateur non trouvé"))

        val newVerification = !target.emailVerified
        userDao.updateUser(target.copy(emailVerified = newVerification))
        securityManager.recordSecurityLog(
            userId = adminId,
            userEmail = check.getOrNull()?.email,
            userRole = "ADMIN",
            action = "USER_VERIFICATION_TOGGLED",
            resource = "/api/admin/users/$targetUserId/verify",
            statusCode = 200,
            details = "Statut de vérification email de l'utilisateur ID=$targetUserId changé à $newVerification par ADMIN ID=$adminId.",
            isThreat = false
        )
        Result.success(Unit)
    }

    suspend fun toggleUserSuspension(adminId: Long, targetUserId: Long, token: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val check = if (!token.isNullOrBlank()) {
            securityManager.verifyAdminAccess(token, "TOGGLE_USER_SUSPENSION", "/api/admin/users/$targetUserId/suspend")
        } else {
            val admin = userDao.getUserByIdSync(adminId)
            securityManager.verifyAdminUser(admin, "TOGGLE_USER_SUSPENSION", "/api/admin/users/$targetUserId/suspend")
        }
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }
        if (adminId == targetUserId) {
            return@withContext Result.failure(IllegalArgumentException("Impossible de suspendre son propre compte administrateur"))
        }
        val target = userDao.getUserByIdSync(targetUserId)
            ?: return@withContext Result.failure(IllegalArgumentException("Utilisateur non trouvé"))

        val newSuspension = !target.isSuspended
        userDao.updateUser(target.copy(isSuspended = newSuspension))
        securityManager.recordSecurityLog(
            userId = adminId,
            userEmail = check.getOrNull()?.email,
            userRole = "ADMIN",
            action = "USER_SUSPENSION_TOGGLED",
            resource = "/api/admin/users/$targetUserId/suspend",
            statusCode = 200,
            details = "Suspension de l'utilisateur ID=$targetUserId changée à $newSuspension par ADMIN ID=$adminId.",
            isThreat = false
        )
        Result.success(Unit)
    }

    suspend fun updateUserRole(adminId: Long, targetUserId: Long, newRole: UserRole, token: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val check = if (!token.isNullOrBlank()) {
            securityManager.verifyAdminAccess(token, "UPDATE_USER_ROLE", "/api/admin/users/$targetUserId/role")
        } else {
            val admin = userDao.getUserByIdSync(adminId)
            securityManager.verifyAdminUser(admin, "UPDATE_USER_ROLE", "/api/admin/users/$targetUserId/role")
        }
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }
        val target = userDao.getUserByIdSync(targetUserId)
            ?: return@withContext Result.failure(IllegalArgumentException("Utilisateur non trouvé"))

        userDao.updateUser(target.copy(role = newRole))
        securityManager.recordSecurityLog(
            userId = adminId,
            userEmail = check.getOrNull()?.email,
            userRole = "ADMIN",
            action = "USER_ROLE_UPDATED",
            resource = "/api/admin/users/$targetUserId/role",
            statusCode = 200,
            details = "Attribution du rôle $newRole pour l'utilisateur ID=$targetUserId par ADMIN ID=$adminId.",
            isThreat = false
        )
        Result.success(Unit)
    }

    suspend fun deleteUser(adminId: Long, targetUserId: Long, token: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val check = if (!token.isNullOrBlank()) {
            securityManager.verifyAdminAccess(token, "DELETE_USER", "/api/admin/users/$targetUserId")
        } else {
            val admin = userDao.getUserByIdSync(adminId)
            securityManager.verifyAdminUser(admin, "DELETE_USER", "/api/admin/users/$targetUserId")
        }
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }
        if (adminId == targetUserId) {
            return@withContext Result.failure(IllegalArgumentException("Impossible de supprimer son propre compte administrateur"))
        }
        userDao.deleteUserById(targetUserId)
        securityManager.recordSecurityLog(
            userId = adminId,
            userEmail = check.getOrNull()?.email,
            userRole = "ADMIN",
            action = "USER_DELETED",
            resource = "/api/admin/users/$targetUserId",
            statusCode = 200,
            details = "Suppression définitive de l'utilisateur ID=$targetUserId par ADMIN ID=$adminId.",
            isThreat = false
        )
        Result.success(Unit)
    }

    suspend fun adminDeleteReportedProperty(adminId: Long, reportId: Long, propertyId: Long, token: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val check = if (!token.isNullOrBlank()) {
            securityManager.verifyAdminAccess(token, "ADMIN_DELETE_PROPERTY", "/api/admin/properties/$propertyId")
        } else {
            val admin = userDao.getUserByIdSync(adminId)
            securityManager.verifyAdminUser(admin, "ADMIN_DELETE_PROPERTY", "/api/admin/properties/$propertyId")
        }
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }
        propertyDao.deleteProperty(propertyId)
        interactionDao.updateReportStatus(reportId, ReportStatus.RESOLVED, adminId)
        securityManager.recordSecurityLog(
            userId = adminId,
            userEmail = check.getOrNull()?.email,
            userRole = "ADMIN",
            action = "PROPERTY_DELETED_BY_ADMIN",
            resource = "/api/admin/properties/$propertyId",
            statusCode = 200,
            details = "Suppression de l'annonce signalée ID=$propertyId (signalement ID=$reportId) par ADMIN ID=$adminId.",
            isThreat = false
        )
        Result.success(Unit)
    }

    // Pending User Accounts (Owner & Agent approval by ADMIN)
    fun getPendingApprovalUsers(): Flow<List<User>> = userDao.getPendingApprovalUsers()

    suspend fun approveUser(adminId: Long, targetUserId: Long, token: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val check = if (!token.isNullOrBlank()) {
            securityManager.verifyAdminAccess(token, "APPROVE_USER", "/api/admin/users/$targetUserId/approve")
        } else {
            val admin = userDao.getUserByIdSync(adminId)
            securityManager.verifyAdminUser(admin, "APPROVE_USER", "/api/admin/users/$targetUserId/approve")
        }
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }
        userDao.updateUserStatus(targetUserId, com.example.data.model.AccountStatus.ACTIVE)
        securityManager.recordSecurityLog(
            userId = adminId,
            userEmail = check.getOrNull()?.email,
            userRole = "ADMIN",
            action = "USER_ACCOUNT_APPROVED",
            resource = "/api/admin/users/$targetUserId/approve",
            statusCode = 200,
            details = "Validation du compte professionnel ID=$targetUserId par ADMIN ID=$adminId.",
            isThreat = false
        )
        Result.success(Unit)
    }

    suspend fun rejectUser(adminId: Long, targetUserId: Long, token: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val check = if (!token.isNullOrBlank()) {
            securityManager.verifyAdminAccess(token, "REJECT_USER", "/api/admin/users/$targetUserId/reject")
        } else {
            val admin = userDao.getUserByIdSync(adminId)
            securityManager.verifyAdminUser(admin, "REJECT_USER", "/api/admin/users/$targetUserId/reject")
        }
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }
        userDao.updateUserStatus(targetUserId, com.example.data.model.AccountStatus.REJECTED)
        securityManager.recordSecurityLog(
            userId = adminId,
            userEmail = check.getOrNull()?.email,
            userRole = "ADMIN",
            action = "USER_ACCOUNT_REJECTED",
            resource = "/api/admin/users/$targetUserId/reject",
            statusCode = 200,
            details = "Rejet du compte professionnel ID=$targetUserId par ADMIN ID=$adminId.",
            isThreat = false
        )
        Result.success(Unit)
    }

    suspend fun updateUserProfile(userId: Long, firstName: String, lastName: String, phone: String, bio: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (firstName.isBlank() || lastName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Prénom et nom requis"))
        }
        userDao.updateUserProfile(userId, firstName.trim(), lastName.trim(), phone.trim(), bio.trim())
        Result.success(Unit)
    }

    suspend fun archiveProperty(userId: Long, propertyId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(IllegalArgumentException("Utilisateur non trouvé"))
        val property = propertyDao.getPropertyByIdSync(propertyId) ?: return@withContext Result.failure(IllegalArgumentException("Bien introuvable"))

        val isManager = property.ownerId == userId || property.managedByAgentId == userId || user.role == UserRole.ADMIN
        if (!isManager) {
            securityManager.recordSecurityLog(
                userId = userId,
                userEmail = user.email,
                userRole = user.role.name,
                action = "UNAUTHORIZED_ARCHIVE_PROPERTY",
                resource = "/api/properties/$propertyId/archive",
                statusCode = 403,
                details = "Tentative non autorisée d'archivage du bien $propertyId par l'utilisateur $userId (${user.role.name}).",
                isThreat = true
            )
            return@withContext Result.failure(ForbiddenException("Action non autorisée : vous n'avez pas les droits pour archiver ce bien.", 403, user.role))
        }

        propertyDao.updatePropertyStatus(propertyId, PropertyStatus.ARCHIVED)
        Result.success(Unit)
    }

    suspend fun adminCreateUser(
        adminId: Long,
        firstName: String,
        lastName: String,
        email: String,
        phone: String,
        role: UserRole,
        agencyId: Long? = null,
        token: String? = null
    ): Result<Long> = withContext(Dispatchers.IO) {
        val check = if (!token.isNullOrBlank()) {
            securityManager.verifyAdminAccess(token, "ADMIN_CREATE_USER", "/api/admin/users")
        } else {
            val admin = userDao.getUserByIdSync(adminId)
            securityManager.verifyAdminUser(admin, "ADMIN_CREATE_USER", "/api/admin/users")
        }
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }
        val existing = userDao.getUserByEmail(email.trim().lowercase())
        if (existing != null) {
            return@withContext Result.failure(IllegalArgumentException("Un utilisateur existe déjà avec cet email"))
        }
        val newUser = User(
            firstName = firstName.trim(),
            lastName = lastName.trim(),
            email = email.trim().lowercase(),
            phone = phone.trim(),
            role = role,
            accountStatus = com.example.data.model.AccountStatus.ACTIVE,
            agencyId = if (role == UserRole.AGENT) agencyId else null,
            passwordHash = com.example.data.auth.JwtManager.hashPassword("password123")
        )
        val newId = userDao.insertUser(newUser)
        securityManager.recordSecurityLog(
            userId = adminId,
            userEmail = check.getOrNull()?.email,
            userRole = "ADMIN",
            action = "ADMIN_USER_CREATED",
            resource = "/api/admin/users",
            statusCode = 200,
            details = "Création du compte utilisateur ID=$newId (${newUser.email}, rôle=$role) par ADMIN ID=$adminId.",
            isThreat = false
        )
        Result.success(newId)
    }

    suspend fun updateUserPhoto(userId: Long, photoUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        userDao.updateUserPhoto(userId, photoUrl)
        Result.success(Unit)
    }

    // =========================================================================
    // ACCÈS SÉCURISÉ AUX DONNÉES D'ADMINISTRATION (ISOLATION STRICTE ANTI-FUITE)
    // =========================================================================

    /**
     * Flux des journaux d'audit de sécurité, accessible uniquement par les comptes avec le rôle ADMIN.
     */
    fun getSecurityAuditLogs(adminUser: User?): Flow<List<SecurityAuditLog>> {
        if (adminUser?.role != UserRole.ADMIN) {
            return flowOf(emptyList())
        }
        return securityDao.getAllLogs()
    }

    /**
     * Flux des comptes utilisateurs complets, réservé à la supervision administrative.
     */
    fun getAllUsersForAdmin(adminUser: User?): Flow<List<User>> {
        if (adminUser?.role != UserRole.ADMIN) {
            return flowOf(emptyList())
        }
        return userDao.getAllUsers()
    }

    /**
     * Flux des comptes en attente d'approbation, réservé au rôle ADMIN.
     */
    fun getPendingApprovalUsersForAdmin(adminUser: User?): Flow<List<User>> {
        if (adminUser?.role != UserRole.ADMIN) {
            return flowOf(emptyList())
        }
        return userDao.getPendingApprovalUsers()
    }

    /**
     * Flux des signalements réservé aux administrateurs.
     */
    fun getAllReportsForAdmin(adminUser: User?): Flow<List<ReportWithDetails>> {
        if (adminUser?.role != UserRole.ADMIN) {
            return flowOf(emptyList())
        }
        return getAllReportsWithDetails()
    }
}

