package com.example.data.repository

import android.content.Context
import com.example.data.auth.ForbiddenException
import com.example.data.auth.ServerSecurityManager
import com.example.data.auth.UnauthorizedException
import com.example.data.geo.GeoApiSyncResult
import com.example.data.geo.GeoImportSummary
import com.example.data.geo.LocalizationApiService
import com.example.data.geo.MadagascarLocalizationImporter
import com.example.data.legal.LegalDocumentSecurityValidator
import com.example.data.legal.LegalDossierRepository
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.DatabaseInitializer
import com.example.data.local.GeoDao
import com.example.data.local.InteractionDao
import com.example.data.local.LegalDocumentDao
import com.example.data.local.PropertyDao
import com.example.data.local.SecurityDao
import com.example.data.local.UserDao
import java.io.File
import com.example.data.model.Agency
import com.example.data.model.Conversation
import com.example.data.model.ConversationParticipant
import com.example.data.model.ConversationWithDetails
import com.example.data.model.Favorite
import com.example.data.model.GeoCommune
import com.example.data.model.GeoCoverageStats
import com.example.data.model.GeoDistrict
import com.example.data.model.GeoFokontany
import com.example.data.model.GeoQuartier
import com.example.data.model.GeoRegion
import com.example.data.model.GeoSyncMetadata
import com.example.data.model.Message
import com.example.data.model.AccountStatus
import com.example.data.model.ContractStatus
import com.example.data.model.LocationHierarchyItem
import com.example.data.model.MadagascarLocation
import com.example.data.model.PropertyAlert
import com.example.data.model.PropertyChangeLog
import com.example.data.model.PropertyContract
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
import com.example.util.LocationSuggestionEngine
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

class RealEstateRepository(
    context: Context,
    private val apiClientOverride: com.example.data.remote.MadaImmoApiClient? = null
) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.getDatabase(appContext)
    private val userDao: UserDao = database.userDao()
    private val propertyDao: PropertyDao = database.propertyDao()
    private val interactionDao: InteractionDao = database.interactionDao()
    private val geoDao: GeoDao = database.geoDao()
    private val legalDocumentDao: LegalDocumentDao = database.legalDocumentDao()
    val securityDao: SecurityDao = database.securityDao()

    val securityManager: ServerSecurityManager = ServerSecurityManager(userDao, securityDao)
    val propertyRepository: PropertyRepository = PropertyRepository(propertyDao, userDao, interactionDao)
    val legalDossierRepository: LegalDossierRepository = LegalDossierRepository(
        userDao = userDao,
        propertyDao = propertyDao,
        interactionDao = interactionDao,
        securityDao = securityDao,
        legalDocumentDao = legalDocumentDao,
        privateStorageRootDir = File(appContext.filesDir, LegalDocumentSecurityValidator.PRIVATE_DOCS_DIR_NAME)
    )
    val propertyLifecycleRepository: PropertyLifecycleRepository = PropertyLifecycleRepository(
        userDao = userDao,
        propertyDao = propertyDao,
        interactionDao = interactionDao,
        securityDao = securityDao,
        runInTransaction = { block -> database.withTransaction { block() } }
    )
    val financeAndContractRepository: FinanceAndContractRepository by lazy {
        FinanceAndContractRepository(
            database = database,
            apiClientProvider = { apiClient },
            tokenProvider = { safeAccessToken() }
        )
    }
    val identityVerificationRepository: IdentityVerificationRepository = IdentityVerificationRepository(appContext, database)
    val analyticsRepository: AnalyticsRepository by lazy { AnalyticsRepository(database, this) }

    private val tokenStorage by lazy { com.example.di.DatabaseModule.provideTokenStorage(appContext) }
    private val apiClient by lazy { apiClientOverride ?: com.example.di.DatabaseModule.provideApiClient(appContext) }
    private val syncManager by lazy { com.example.di.DatabaseModule.provideSyncManager(appContext) }

    private suspend fun safeAccessToken(): String? = runCatching { tokenStorage.getAccessToken() }.getOrNull()

    suspend fun ensureDatabaseReady() = withContext(Dispatchers.IO) {
        DatabaseInitializer.seedDatabaseIfEmpty(database)
        DatabaseInitializer.ensureExtensionSeedData(database)
        legalDossierRepository.ensureCategoriesSeeded()
        MadagascarLocalizationImporter.importBundledAssetIfNeeded(appContext, database)
    }

    fun getUserById(id: Long): Flow<User?> = userDao.getUserById(id)
    suspend fun getUserByIdSync(id: Long): User? = withContext(Dispatchers.IO) { userDao.getUserByIdSync(id) }
    fun getAllUsers(): Flow<List<User>> = userDao.getAllUsers()
    fun getActiveOwners(): Flow<List<User>> = userDao.getActiveOwners()

    suspend fun syncWithBackend(user: User?): com.example.data.remote.SyncReport = withContext(Dispatchers.IO) {
        runCatching { syncManager.syncAll(user) }
            .getOrElse { com.example.data.remote.SyncReport(errorMessage = it.message) }
    }

    suspend fun refreshOwnersFromBackend(): Result<List<User>> = withContext(Dispatchers.IO) {
        if (safeAccessToken().isNullOrBlank()) {
            return@withContext Result.success(emptyList())
        }
        val remote = apiClient.listOwners()
        if (remote.isFailure) {
            return@withContext Result.failure(remote.exceptionOrNull() ?: IllegalStateException("Erreur réseau"))
        }
        val now = System.currentTimeMillis()
        val updatedOwners = mutableListOf<User>()
        database.withTransaction {
            for (dto in remote.getOrThrow()) {
                val cleanEmail = dto.email.trim().lowercase()
                val existing = userDao.getUserByServerIdSync(dto.id) ?: userDao.getUserByEmail(cleanEmail)
                val parts = dto.fullName.trim().split(" ", limit = 2)
                val firstName = parts.getOrNull(0)?.ifBlank { "Propriétaire" } ?: "Propriétaire"
                val lastName = parts.getOrNull(1).orEmpty()
                if (existing == null) {
                    val u = User(
                        firstName = firstName,
                        lastName = lastName,
                        email = cleanEmail,
                        phone = dto.phone,
                        passwordHash = "",
                        role = UserRole.OWNER,
                        accountStatus = AccountStatus.ACTIVE,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now
                    )
                    val newId = userDao.insertUser(u)
                    updatedOwners.add(u.copy(id = newId))
                } else {
                    userDao.updateUserSyncState(existing.id, dto.id, "SYNCED", now)
                    updatedOwners.add(existing.copy(serverId = dto.id, syncStatus = "SYNCED", lastSyncedAt = now))
                }
            }
        }
        Result.success(updatedOwners)
    }

    fun getAgencyById(id: Long): Flow<Agency?> = userDao.getAgencyById(id)
    fun getAllAgencies(): Flow<List<Agency>> = userDao.getAllAgencies()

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
                val agent = prop.managedByAgentId?.let { usersById[it] }
                PropertyWithDetails(
                    property = prop,
                    images = images,
                    owner = owner,
                    agent = agent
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

    fun searchProperties(
        query: String? = null,
        commune: String? = null,
        fokontany: String? = null,
        quartier: String? = null,
        category: PropertyCategory = PropertyCategory.ALL,
        availability: AvailabilityFilter = AvailabilityFilter.AVAILABLE,
        propertyType: PropertyType? = null,
        transactionType: TransactionType? = null,
        status: PropertyStatus? = null,
        maxPrice: Double? = null,
        minBedrooms: Int? = null,
        hasParking: Boolean? = null,
        publicOnly: Boolean = true
    ): Flow<List<PropertyWithDetails>> {
        val cleanQuery = if (query.isNullOrBlank()) null else query.trim()
        val cleanCommune = if (commune.isNullOrBlank()) null else commune.trim()
        val cleanFokontany = if (fokontany.isNullOrBlank()) null else fokontany.trim()
        val cleanQuartier = if (quartier.isNullOrBlank()) null else quartier.trim()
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

        val effectiveStatus = if (publicOnly) {
            PropertyStatus.PUBLISHED
        } else {
            when (availability) {
                AvailabilityFilter.AVAILABLE, AvailabilityFilter.FOR_SALE, AvailabilityFilter.FOR_RENT -> PropertyStatus.PUBLISHED
                AvailabilityFilter.SOLD -> PropertyStatus.SOLD
                AvailabilityFilter.RENTED -> PropertyStatus.RENTED
                AvailabilityFilter.ALL -> status
                AvailabilityFilter.HISTORY -> null
            }
        }

        val isHistory = !publicOnly && availability == AvailabilityFilter.HISTORY
        val allowAny = !publicOnly && availability == AvailabilityFilter.ALL && status == null

        return combine(
            propertyDao.filterProperties(
                city = cleanQuery,
                commune = cleanCommune,
                fokontany = cleanFokontany,
                quartier = cleanQuartier,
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

    fun getLocationHierarchy(
        availability: AvailabilityFilter = AvailabilityFilter.AVAILABLE,
        status: PropertyStatus? = null,
        publicOnly: Boolean = true
    ): Flow<List<LocationHierarchyItem>> {
        val effectiveStatus = if (publicOnly) {
            PropertyStatus.PUBLISHED
        } else {
            when (availability) {
                AvailabilityFilter.AVAILABLE, AvailabilityFilter.FOR_SALE, AvailabilityFilter.FOR_RENT -> PropertyStatus.PUBLISHED
                AvailabilityFilter.SOLD -> PropertyStatus.SOLD
                AvailabilityFilter.RENTED -> PropertyStatus.RENTED
                AvailabilityFilter.ALL -> status
                AvailabilityFilter.HISTORY -> null
            }
        }
        val isHistory = !publicOnly && availability == AvailabilityFilter.HISTORY
        val allowAny = !publicOnly && availability == AvailabilityFilter.ALL && status == null
        return combine(
            geoDao.getAllFlatGeoLocations(),
            propertyDao.getLocationHierarchy(
                status = effectiveStatus,
                isHistory = isHistory,
                allowAnyStatus = allowAny
            )
        ) { geoRows, propHierarchy ->
            LocationSuggestionEngine.mergeCatalogWithPropertyCounts(geoRows, propHierarchy)
        }.flowOn(Dispatchers.IO)
    }

    fun getAllLocationHierarchy(): Flow<List<LocationHierarchyItem>> {
        return combine(
            geoDao.getAllFlatGeoLocations(),
            propertyDao.getLocationHierarchy(
                status = null,
                isHistory = false,
                allowAnyStatus = true
            )
        ) { geoRows, propHierarchy ->
            LocationSuggestionEngine.mergeCatalogWithPropertyCounts(geoRows, propHierarchy)
        }.flowOn(Dispatchers.IO)
    }

    private suspend fun resolveRegionAndDistrict(
        communeName: String,
        providedRegion: String,
        providedDistrict: String
    ): Pair<String, String> {
        var resolvedRegion = providedRegion.trim()
        var resolvedDistrict = providedDistrict.trim()
        if (resolvedRegion.isNotBlank() && resolvedDistrict.isNotBlank()) {
            return resolvedRegion to resolvedDistrict
        }
        val matchedCommune = geoDao.findCommuneByName(communeName)
        if (matchedCommune != null) {
            val dist = geoDao.getAllDistrictsSync().firstOrNull { it.id == matchedCommune.districtId }
            if (dist != null) {
                if (resolvedDistrict.isBlank()) resolvedDistrict = dist.name
                if (resolvedRegion.isBlank()) {
                    val reg = geoDao.getRegionById(dist.regionId)
                    if (reg != null) resolvedRegion = reg.name
                }
            }
        }
        return resolvedRegion to resolvedDistrict
    }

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
        commune: String = city,
        fokontany: String = district,
        quartier: String = address,
        region: String = "",
        adminDistrict: String = "",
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
        submitForValidation: Boolean,
        ownerId: Long? = null
    ): Result<Long> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        if (user.role == UserRole.USER) {
            return@withContext Result.failure(Exception("Seuls les propriétaires et agents peuvent publier un bien"))
        }
        if (user.role != UserRole.ADMIN && user.accountStatus != AccountStatus.ACTIVE) {
            return@withContext Result.failure(Exception("Votre compte est en attente d'approbation par un administrateur."))
        }

        val (resolvedOwner, resolvedAgentId) = when (user.role) {
            UserRole.OWNER -> user to null
            UserRole.AGENT -> {
                if (ownerId == null || ownerId <= 0L) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Un agent doit sélectionner le propriétaire mandatant (OWNER) du bien.")
                    )
                }
                if (ownerId == userId) {
                    return@withContext Result.failure(
                        IllegalArgumentException("L'agent ne peut pas être défini comme propriétaire de son propre mandat.")
                    )
                }
                val designatedOwner = userDao.getUserByIdSync(ownerId)
                    ?: return@withContext Result.failure(IllegalArgumentException("Propriétaire mandatant introuvable."))
                if (designatedOwner.role != UserRole.OWNER || designatedOwner.accountStatus != AccountStatus.ACTIVE || designatedOwner.isSuspended) {
                    return@withContext Result.failure(IllegalArgumentException("Le compte sélectionné n'est pas un propriétaire actif."))
                }
                designatedOwner to userId
            }
            UserRole.ADMIN -> {
                val explicitOwner = ownerId?.takeIf { it > 0L }?.let { oid ->
                    userDao.getUserByIdSync(oid)?.takeIf { it.role == UserRole.OWNER && !it.isSuspended }
                }
                (explicitOwner ?: user) to null
            }
            UserRole.USER -> return@withContext Result.failure(ForbiddenException("Action interdite."))
        }

        val initialStatus = when {
            user.role == UserRole.ADMIN -> {
                if (submitForValidation) PropertyStatus.PUBLISHED else PropertyStatus.DRAFT
            }
            else -> {
                if (submitForValidation) PropertyStatus.PENDING else PropertyStatus.DRAFT
            }
        }

        val resolvedCommune = commune.trim().ifBlank { city.trim() }
        val resolvedFokontany = fokontany.trim().ifBlank { district.trim() }
        val resolvedQuartier = quartier.trim().ifBlank { address.trim() }
        val (resolvedRegion, resolvedAdminDistrict) = resolveRegionAndDistrict(
            communeName = resolvedCommune,
            providedRegion = region,
            providedDistrict = adminDistrict
        )

        val mutationUuid = java.util.UUID.randomUUID().toString()
        val property = Property(
            ownerId = resolvedOwner.id,
            managedByAgentId = resolvedAgentId,
            title = title,
            description = description,
            price = price,
            propertyType = propertyType,
            transactionType = transactionType,
            status = initialStatus,
            address = address,
            city = city.ifBlank { resolvedCommune },
            district = district.ifBlank { resolvedFokontany },
            commune = resolvedCommune,
            fokontany = resolvedFokontany,
            quartier = resolvedQuartier,
            region = resolvedRegion,
            adminDistrict = resolvedAdminDistrict,
            latitude = latitude,
            longitude = longitude,
            area = area,
            bedrooms = bedrooms,
            bathrooms = bathrooms,
            rooms = rooms,
            floor = floor,
            parking = parking,
            syncStatus = "PENDING_CREATE",
            clientMutationUuid = mutationUuid
        )

        val canRemoteCreate = !safeAccessToken().isNullOrBlank() &&
            resolvedOwner.serverId != null &&
            (resolvedAgentId == null || user.serverId != null)
        val resolvedImages = if (canRemoteCreate) {
            uploadLocalImageUrlsIfNeeded(images)
        } else {
            images
        }

        val imageEntities = resolvedImages.mapIndexed { index, url ->
            PropertyImage(
                propertyId = 0,
                imageUrl = url,
                isPrimary = index == primaryImageIndex || (primaryImageIndex !in resolvedImages.indices && index == 0),
                displayOrder = index
            )
        }

        val propId = propertyDao.insertPropertyWithImages(property, imageEntities)

        if (canRemoteCreate) {
            val hasMadaCoords = latitude in -26.0..-11.5 && longitude in 42.5..51.0
            val remoteResult = apiClient.createProperty(
                com.example.data.remote.CreatePropertyRequestDto(
                    ownerId = resolvedOwner.serverId,
                    managedByAgentId = resolvedAgentId?.let { user.serverId },
                    title = title,
                    description = description,
                    price = price,
                    currency = property.currency,
                    propertyType = propertyType.name,
                    transactionType = transactionType.name,
                    address = address,
                    city = property.city,
                    district = property.district,
                    region = resolvedRegion,
                    adminDistrict = resolvedAdminDistrict,
                    commune = resolvedCommune,
                    fokontany = resolvedFokontany,
                    quartier = resolvedQuartier,
                    latitude = latitude.takeIf { hasMadaCoords },
                    longitude = longitude.takeIf { hasMadaCoords },
                    area = area,
                    bedrooms = bedrooms,
                    bathrooms = bathrooms,
                    rooms = rooms,
                    floor = floor,
                    parking = parking,
                    imageUrls = resolvedImages,
                    primaryImageIndex = primaryImageIndex,
                    submitForValidation = submitForValidation,
                    clientMutationUuid = mutationUuid
                )
            )
            if (remoteResult.isSuccess) {
                val dto = remoteResult.getOrThrow()
                propertyDao.updatePropertySyncState(
                    id = propId,
                    serverId = dto.id,
                    syncStatus = "SYNCED",
                    lastSyncedAt = System.currentTimeMillis(),
                    mutationUuid = mutationUuid
                )
            } else {
                val err = remoteResult.exceptionOrNull()
                if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                    propertyDao.deleteProperty(propId)
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la création."))
                }
            }
        }

        Result.success(propId)
    }

    private suspend fun uploadLocalImageUrlsIfNeeded(imageUrls: List<String>): List<String> {
        if (safeAccessToken().isNullOrBlank()) return imageUrls
        return imageUrls.mapIndexed { index, raw ->
            val trimmed = raw.trim()
            if (trimmed.startsWith("file:")) {
                val file = runCatching { File(java.net.URI(trimmed)) }.getOrNull()
                    ?: File(trimmed.removePrefix("file://").removePrefix("file:"))
                if (file.exists() && file.isFile && file.length() in 1L..(15L * 1024L * 1024L)) {
                    val bytes = runCatching { file.readBytes() }.getOrNull()
                    if (bytes != null && bytes.isNotEmpty()) {
                        val uploaded = apiClient.uploadMedia(
                            fileName = file.name.ifBlank { "property_$index.jpg" },
                            category = "properties",
                            bytes = bytes
                        )
                        if (uploaded.isSuccess) {
                            return@mapIndexed apiClient.resolveMediaUrl(uploaded.getOrThrow().url)
                        }
                    }
                }
            }
            trimmed
        }
    }

    suspend fun isPropertySynced(propertyId: Long): Boolean = withContext(Dispatchers.IO) {
        propertyDao.getPropertyByIdSync(propertyId)?.serverId != null
    }

    suspend fun uploadPropertyMediaBytes(fileName: String, bytes: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        if (safeAccessToken().isNullOrBlank()) {
            return@withContext Result.failure(UnauthorizedException("Session hors ligne."))
        }
        val remote = apiClient.uploadMedia(fileName = fileName, category = "properties", bytes = bytes)
        remote.map { dto -> apiClient.resolveMediaUrl(dto.url) }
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
        commune: String = city,
        fokontany: String = district,
        quartier: String = address,
        region: String = "",
        adminDistrict: String = "",
        latitude: Double? = null,
        longitude: Double? = null,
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
                if ((existing.status == PropertyStatus.DRAFT || existing.status == PropertyStatus.PENDING || existing.status == PropertyStatus.REJECTED) && submitForValidation) PropertyStatus.PUBLISHED
                else existing.status
            }
            existing.status == PropertyStatus.PUBLISHED -> PropertyStatus.PUBLISHED
            (existing.status == PropertyStatus.REJECTED || existing.status == PropertyStatus.DRAFT) && submitForValidation -> PropertyStatus.PENDING
            submitForValidation -> PropertyStatus.PENDING
            else -> existing.status
        }

        val resolvedCommune = commune.trim().ifBlank { city.trim() }
        val resolvedFokontany = fokontany.trim().ifBlank { district.trim() }
        val resolvedQuartier = quartier.trim().ifBlank { address.trim() }
        val (resolvedRegion, resolvedAdminDistrict) = resolveRegionAndDistrict(
            communeName = resolvedCommune,
            providedRegion = region.ifBlank { existing.region },
            providedDistrict = adminDistrict.ifBlank { existing.adminDistrict }
        )

        val now = System.currentTimeMillis()
        var remoteSynced = false
        val canRemoteUpdate = existing.serverId != null && !safeAccessToken().isNullOrBlank()
        val resolvedImages = if (canRemoteUpdate) {
            uploadLocalImageUrlsIfNeeded(images)
        } else {
            images
        }
        if (canRemoteUpdate) {
            val hasMadaCoords = (latitude ?: existing.latitude) in -26.0..-11.5 &&
                (longitude ?: existing.longitude) in 42.5..51.0
            val remote = apiClient.updateProperty(
                propertyServerId = existing.serverId!!,
                request = com.example.data.remote.UpdatePropertyRequestDto(
                    title = title,
                    description = description,
                    price = price,
                    propertyType = propertyType.name,
                    transactionType = transactionType.name,
                    address = address,
                    city = city.ifBlank { resolvedCommune },
                    district = district.ifBlank { resolvedFokontany },
                    region = resolvedRegion,
                    adminDistrict = resolvedAdminDistrict,
                    commune = resolvedCommune,
                    fokontany = resolvedFokontany,
                    quartier = resolvedQuartier,
                    latitude = (latitude ?: existing.latitude).takeIf { hasMadaCoords },
                    longitude = (longitude ?: existing.longitude).takeIf { hasMadaCoords },
                    area = area,
                    bedrooms = bedrooms,
                    bathrooms = bathrooms,
                    rooms = rooms,
                    floor = floor,
                    parking = parking,
                    imageUrls = resolvedImages,
                    primaryImageIndex = primaryImageIndex,
                    submitForValidation = submitForValidation
                )
            )
            if (remote.isSuccess) {
                remoteSynced = true
            } else {
                val err = remote.exceptionOrNull()
                if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la mise à jour."))
                }
            }
        }

        val updated = existing.copy(
            title = title,
            description = description,
            price = price,
            propertyType = propertyType,
            transactionType = transactionType,
            status = newStatus,
            rejectionReason = if (newStatus == PropertyStatus.PENDING || newStatus == PropertyStatus.PUBLISHED) null else existing.rejectionReason,
            address = address,
            city = city.ifBlank { resolvedCommune },
            district = district.ifBlank { resolvedFokontany },
            commune = resolvedCommune,
            fokontany = resolvedFokontany,
            quartier = resolvedQuartier,
            region = resolvedRegion,
            adminDistrict = resolvedAdminDistrict,
            latitude = latitude ?: existing.latitude,
            longitude = longitude ?: existing.longitude,
            area = area,
            bedrooms = bedrooms,
            bathrooms = bathrooms,
            rooms = rooms,
            floor = floor,
            parking = parking,
            updatedAt = now,
            syncStatus = when {
                remoteSynced -> "SYNCED"
                existing.serverId != null -> "PENDING_UPDATE"
                else -> "PENDING_CREATE"
            },
            lastSyncedAt = if (remoteSynced) now else existing.lastSyncedAt,
            clientMutationUuid = existing.clientMutationUuid ?: java.util.UUID.randomUUID().toString()
        )

        val imageEntities = resolvedImages.mapIndexed { index, url ->
            PropertyImage(
                propertyId = propertyId,
                imageUrl = url,
                isPrimary = index == primaryImageIndex || (primaryImageIndex !in resolvedImages.indices && index == 0),
                displayOrder = index
            )
        }

        propertyDao.updatePropertyWithImages(updated, imageEntities)
        Result.success(Unit)
    }

    suspend fun updatePropertyStatus(
        userId: Long,
        propertyId: Long,
        newStatus: PropertyStatus,
        rejectionReason: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val property = propertyDao.getPropertyByIdSync(propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))

        val isAllowed = when (user.role) {
            UserRole.ADMIN -> true
            UserRole.OWNER -> {
                property.ownerId == userId && newStatus in listOf(
                    PropertyStatus.PENDING,
                    PropertyStatus.DRAFT,
                    PropertyStatus.RENTED,
                    PropertyStatus.SOLD,
                    PropertyStatus.ARCHIVED
                )
            }
            UserRole.AGENT -> {
                property.managedByAgentId == userId && newStatus in listOf(
                    PropertyStatus.PENDING,
                    PropertyStatus.DRAFT,
                    PropertyStatus.RENTED,
                    PropertyStatus.SOLD,
                    PropertyStatus.ARCHIVED
                )
            }
            UserRole.USER -> false
        }

        if (!isAllowed) {
            return@withContext Result.failure(Exception("Action non autorisée : seul un administrateur peut approuver ou refuser une annonce"))
        }

        if (property.status == PropertyStatus.SOLD && newStatus == PropertyStatus.PUBLISHED) {
            return@withContext Result.failure(IllegalStateException("Un bien vendu ne peut pas être republié automatiquement."))
        }

        val reasonToSave = if (newStatus == PropertyStatus.REJECTED) rejectionReason else null
        var remoteSynced = false
        if (property.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remoteResult = when {
                user.role == UserRole.ADMIN && (newStatus == PropertyStatus.PUBLISHED || newStatus == PropertyStatus.REJECTED) ->
                    apiClient.moderateProperty(property.serverId, newStatus.name, reasonToSave)
                newStatus == PropertyStatus.ARCHIVED ->
                    apiClient.archiveProperty(property.serverId, rejectionReason ?: "")
                else -> null
            }
            if (remoteResult != null) {
                if (remoteResult.isSuccess) {
                    remoteSynced = true
                } else {
                    val err = remoteResult.exceptionOrNull()
                    if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                        return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors du changement de statut."))
                    }
                }
            }
        }
        propertyDao.updatePropertyStatus(propertyId, newStatus, reasonToSave)
        if (property.serverId != null) {
            val nowSync = System.currentTimeMillis()
            when {
                remoteSynced -> propertyDao.updatePropertySyncState(propertyId, property.serverId, "SYNCED", nowSync)
                newStatus == PropertyStatus.ARCHIVED ->
                    propertyDao.updatePropertySyncState(propertyId, property.serverId, "PENDING_ARCHIVE", property.lastSyncedAt)
                user.role == UserRole.ADMIN && (newStatus == PropertyStatus.PUBLISHED || newStatus == PropertyStatus.REJECTED) ->
                    propertyDao.updatePropertySyncState(propertyId, property.serverId, "PENDING_MODERATE", property.lastSyncedAt)
            }
        }

        if (user.role == UserRole.ADMIN) {
            val title = when (newStatus) {
                PropertyStatus.PUBLISHED -> "Annonce validée et publiée !"
                PropertyStatus.REJECTED -> "Annonce refusée par la modération"
                else -> "Statut de votre annonce mis à jour"
            }
            val msg = when (newStatus) {
                PropertyStatus.PUBLISHED ->
                    "Votre annonce '${property.title}' a été approuvée par l'administrateur et est maintenant visible sur l'accueil public de MadaImmo."
                PropertyStatus.REJECTED -> {
                    val motif = if (!rejectionReason.isNullOrBlank()) "\nMotif : $rejectionReason" else ""
                    "Votre annonce '${property.title}' a été refusée.$motif\nVous pouvez la modifier et la soumettre à nouveau."
                }
                else ->
                    "Le statut de votre annonce '${property.title}' est désormais : ${newStatus.label}."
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

            if (property.managedByAgentId != null && property.managedByAgentId != property.ownerId) {
                interactionDao.insertNotification(
                    Notification(
                        userId = property.managedByAgentId,
                        title = title,
                        message = msg,
                        type = NotificationType.PROPERTY_STATUS,
                        relatedEntityId = propertyId
                    )
                )
            }
        }

        Result.success(Unit)
    }

    suspend fun markPropertyAsSold(
        userId: Long,
        propertyId: Long,
        finalPrice: Double? = null,
        transactionDate: Long? = null,
        reason: String? = null
    ): Result<Property> = propertyLifecycleRepository.markPropertyAsSold(
        actorUserId = userId,
        propertyId = propertyId,
        finalPrice = finalPrice,
        transactionDate = transactionDate,
        reason = reason
    )

    suspend fun markPropertyAsRented(
        userId: Long,
        propertyId: Long,
        finalPrice: Double? = null,
        transactionDate: Long? = null,
        reason: String? = null
    ): Result<Property> = propertyLifecycleRepository.markPropertyAsRented(
        actorUserId = userId,
        propertyId = propertyId,
        finalPrice = finalPrice,
        transactionDate = transactionDate,
        reason = reason
    )

    suspend fun archivePropertyManually(
        userId: Long,
        propertyId: Long,
        reason: String? = null
    ): Result<Property> = withContext(Dispatchers.IO) {
        val before = propertyDao.getPropertyByIdSync(propertyId)
        val localResult = propertyLifecycleRepository.archivePropertyManually(
            actorUserId = userId,
            propertyId = propertyId,
            reason = reason
        )
        val archived = localResult.getOrElse { return@withContext localResult }
        val serverId = before?.serverId ?: archived.serverId
        if (serverId != null) {
            var remoteSynced = false
            if (!safeAccessToken().isNullOrBlank()) {
                val remote = apiClient.archiveProperty(serverId, archived.archivedReason ?: reason.orEmpty())
                if (remote.isSuccess) {
                    remoteSynced = true
                } else {
                    val err = remote.exceptionOrNull()
                    if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                        before?.let { propertyDao.updateProperty(it) }
                        return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de l'archivage du bien."))
                    }
                }
            }
            val now = System.currentTimeMillis()
            val syncState = if (remoteSynced) "SYNCED" else "PENDING_ARCHIVE"
            val lastSync = if (remoteSynced) now else archived.lastSyncedAt
            propertyDao.updatePropertySyncState(propertyId, serverId, syncState, lastSync)
            return@withContext Result.success(archived.copy(syncStatus = syncState, lastSyncedAt = lastSync))
        }
        Result.success(archived)
    }

    suspend fun reactivateProperty(
        userId: Long,
        propertyId: Long,
        confirmEndOfRental: Boolean = false,
        confirmAvailabilityChecked: Boolean = false,
        verificationNote: String = ""
    ): Result<Property> = withContext(Dispatchers.IO) {
        val before = propertyDao.getPropertyByIdSync(propertyId)
        val localResult = propertyLifecycleRepository.reactivateProperty(
            actorUserId = userId,
            propertyId = propertyId,
            confirmEndOfRental = confirmEndOfRental,
            confirmAvailabilityChecked = confirmAvailabilityChecked,
            verificationNote = verificationNote
        )
        val reactivated = localResult.getOrElse { return@withContext localResult }
        val serverId = before?.serverId ?: reactivated.serverId
        if (serverId != null) {
            var remoteSynced = false
            if (!safeAccessToken().isNullOrBlank()) {
                val remote = apiClient.reactivateProperty(
                    propertyServerId = serverId,
                    request = com.example.data.remote.ReactivatePropertyRequestDto(
                        confirmEndOfRental = confirmEndOfRental,
                        confirmAvailabilityChecked = confirmAvailabilityChecked,
                        verificationNote = verificationNote.trim()
                    )
                )
                if (remote.isSuccess) {
                    remoteSynced = true
                } else {
                    val err = remote.exceptionOrNull()
                    if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                        before?.let { propertyDao.updateProperty(it) }
                        return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la réactivation du bien."))
                    }
                }
            }
            val now = System.currentTimeMillis()
            val syncState = if (remoteSynced) "SYNCED" else "PENDING_REACTIVATE"
            val lastSync = if (remoteSynced) now else reactivated.lastSyncedAt
            propertyDao.updatePropertySyncState(propertyId, serverId, syncState, lastSync)
            return@withContext Result.success(reactivated.copy(syncStatus = syncState, lastSyncedAt = lastSync))
        }
        Result.success(reactivated)
    }

    fun getArchivedPropertiesForActor(actorUser: User?): Flow<List<PropertyWithDetails>> =
        propertyLifecycleRepository.getArchivedPropertiesForActor(actorUser)

    suspend fun canActorAccessArchive(actorUserId: Long, propertyId: Long): Result<PropertyWithDetails> =
        propertyLifecycleRepository.canActorAccessArchive(actorUserId, propertyId)

    suspend fun finalizeSale(
        userId: Long,
        propertyId: Long,
        finalPrice: Double? = null,
        transactionDate: Long? = null,
        reason: String? = null
    ): Result<Unit> = markPropertyAsSold(userId, propertyId, finalPrice, transactionDate, reason).map { }

    suspend fun finalizeRental(
        userId: Long,
        propertyId: Long,
        finalPrice: Double? = null,
        transactionDate: Long? = null,
        reason: String? = null
    ): Result<Unit> = markPropertyAsRented(userId, propertyId, finalPrice, transactionDate, reason).map { }

    suspend fun reopenProperty(
        userId: Long,
        propertyId: Long,
        confirmEndOfRental: Boolean = false,
        confirmAvailabilityChecked: Boolean = false,
        verificationNote: String = ""
    ): Result<Unit> = reactivateProperty(
        userId = userId,
        propertyId = propertyId,
        confirmEndOfRental = confirmEndOfRental,
        confirmAvailabilityChecked = confirmAvailabilityChecked,
        verificationNote = verificationNote
    ).map { }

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

        if (property.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.deleteProperty(property.serverId)
            val err = remote.exceptionOrNull()
            if (remote.isFailure && !com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la suppression du bien."))
            }
        }

        propertyDao.deleteProperty(propertyId)
        Result.success(Unit)
    }

    suspend fun toggleFavorite(userId: Long, propertyId: Long) = withContext(Dispatchers.IO) {
        val existing = interactionDao.getFavorite(userId, propertyId)
        if (existing != null) {
            interactionDao.deleteFavorite(userId, propertyId)
        } else {
            interactionDao.insertFavorite(Favorite(userId = userId, propertyId = propertyId))
        }
        if (!safeAccessToken().isNullOrBlank()) {
            propertyDao.getPropertyByIdSync(propertyId)?.serverId?.let { serverPropId ->
                runCatching { apiClient.toggleFavorite(serverPropId) }
            }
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

    suspend fun requestVisit(
        userId: Long,
        propertyId: Long,
        requestedDate: String,
        requestedTime: String,
        message: String
    ): Result<Long> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        if (user.isSuspended) {
            return@withContext Result.failure(ForbiddenException("Compte suspendu."))
        }
        val property = propertyDao.getPropertyByIdSync(propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))
        if (property.status != PropertyStatus.PUBLISHED) {
            return@withContext Result.failure(IllegalStateException("Les visites ne peuvent être demandées que sur une annonce publiée."))
        }
        if (property.ownerId == userId || property.managedByAgentId == userId) {
            return@withContext Result.failure(IllegalArgumentException("Vous ne pouvez pas demander une visite sur votre propre bien."))
        }
        val cleanDate = requestedDate.trim()
        val cleanTime = requestedTime.trim()
        if (cleanDate.isBlank() || cleanTime.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("La date et l'heure de visite sont obligatoires."))
        }
        val conflicts = interactionDao.countConflictingVisits(propertyId, cleanDate, cleanTime)
        if (conflicts > 0) {
            return@withContext Result.failure(
                IllegalStateException("Ce créneau ($cleanDate à $cleanTime) est déjà réservé pour ce bien. Choisissez un autre horaire.")
            )
        }

        val mutationUuid = java.util.UUID.randomUUID().toString()
        val req = VisitRequest(
            userId = userId,
            propertyId = propertyId,
            requestedDate = cleanDate,
            requestedTime = cleanTime,
            message = message.trim(),
            status = VisitStatus.PENDING,
            syncStatus = "PENDING_CREATE",
            clientMutationUuid = mutationUuid
        )
        val id = interactionDao.insertVisitRequest(req)

        if (!safeAccessToken().isNullOrBlank() && property.serverId != null) {
            val remote = apiClient.createVisit(
                com.example.data.remote.CreateVisitRequestDto(
                    propertyId = property.serverId,
                    requestedDate = cleanDate,
                    requestedTime = cleanTime,
                    message = message.trim(),
                    clientMutationUuid = mutationUuid
                )
            )
            if (remote.isSuccess) {
                interactionDao.updateVisitSyncState(
                    id = id,
                    serverId = remote.getOrThrow().id,
                    syncStatus = "SYNCED",
                    lastSyncedAt = System.currentTimeMillis()
                )
            } else {
                val err = remote.exceptionOrNull()
                if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                    interactionDao.deleteVisitRequest(id)
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur lors de la demande de visite."))
                }
            }
        }

        val targetNotifyId = property.managedByAgentId ?: property.ownerId
        interactionDao.insertNotification(
            Notification(
                userId = targetNotifyId,
                title = "Nouvelle demande de visite",
                message = "${user.fullName} souhaite visiter ${property.title} le $cleanDate à $cleanTime.",
                type = NotificationType.VISIT_REQUEST,
                relatedEntityId = id
            )
        )

        Result.success(id)
    }

    suspend fun updateVisitStatus(
        userId: Long,
        requestId: Long,
        status: VisitStatus,
        reasonOrNotes: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val visit = interactionDao.getVisitById(requestId)
            ?: return@withContext Result.failure(Exception("Demande introuvable"))
        val property = propertyDao.getPropertyByIdSync(visit.propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))

        val isManager = property.ownerId == userId || property.managedByAgentId == userId || user.role == UserRole.ADMIN
        val isRequester = visit.userId == userId

        if (!isManager && !(isRequester && status == VisitStatus.CANCELLED)) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = user.id,
                    userEmail = user.email,
                    userRole = user.role.name,
                    action = "UNAUTHORIZED_VISIT_STATUS_UPDATE",
                    resource = "/api/visits/$requestId",
                    statusCode = 403,
                    details = "Tentative non autorisée de modification de visite ID=$requestId.",
                    isThreat = true
                )
            )
            return@withContext Result.failure(ForbiddenException("Action non autorisée sur cette visite."))
        }

        if (status == VisitStatus.COMPLETED && visit.status != VisitStatus.ACCEPTED) {
            return@withContext Result.failure(IllegalStateException("Seule une visite confirmée peut être marquée comme effectuée."))
        }

        val now = System.currentTimeMillis()
        val cleanText = reasonOrNotes.trim()
        var remoteSynced = false
        if (visit.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.updateVisitStatus(
                visitServerId = visit.serverId,
                status = status.name,
                reason = if (status == VisitStatus.REJECTED || status == VisitStatus.CANCELLED) cleanText else "",
                completedNotes = if (status == VisitStatus.COMPLETED) cleanText else ""
            )
            if (remote.isSuccess) {
                remoteSynced = true
            } else {
                val err = remote.exceptionOrNull()
                if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la mise à jour de la visite."))
                }
            }
        }

        interactionDao.updateVisitDetails(
            requestId = requestId,
            status = status,
            cancellationReason = if (status == VisitStatus.REJECTED || status == VisitStatus.CANCELLED) cleanText else visit.cancellationReason,
            completedNotes = if (status == VisitStatus.COMPLETED) cleanText else visit.completedNotes,
            completedAt = if (status == VisitStatus.COMPLETED) now else visit.completedAt,
            updatedAt = now
        )
        if (remoteSynced) {
            interactionDao.updateVisitSyncState(requestId, visit.serverId, "SYNCED", now)
        } else if (visit.serverId != null) {
            interactionDao.updateVisitSyncState(requestId, visit.serverId, "PENDING_UPDATE", visit.lastSyncedAt)
        }

        if (isManager) {
            val statusLabel = when (status) {
                VisitStatus.ACCEPTED -> "acceptée !"
                VisitStatus.REJECTED -> "refusée"
                VisitStatus.COMPLETED -> "effectuée"
                VisitStatus.CANCELLED -> "annulée"
                else -> "mise à jour"
            }
            val extra = if (cleanText.isNotBlank()) " ($cleanText)" else ""
            interactionDao.insertNotification(
                Notification(
                    userId = visit.userId,
                    title = "Visite $statusLabel",
                    message = "Votre demande de visite pour '${property.title}' a été $statusLabel$extra.",
                    type = NotificationType.VISIT_REQUEST,
                    relatedEntityId = requestId
                )
            )
        } else {
            val targetNotifyId = property.managedByAgentId ?: property.ownerId
            interactionDao.insertNotification(
                Notification(
                    userId = targetNotifyId,
                    title = "Visite annulée par le demandeur",
                    message = "${user.fullName} a annulé la visite du ${visit.requestedDate} à ${visit.requestedTime}${if (cleanText.isNotBlank()) " : $cleanText" else ""}.",
                    type = NotificationType.VISIT_REQUEST,
                    relatedEntityId = requestId
                )
            )
        }

        Result.success(Unit)
    }

    suspend fun rescheduleVisit(
        userId: Long,
        requestId: Long,
        newDate: String,
        newTime: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(Exception("Utilisateur non trouvé"))
        val visit = interactionDao.getVisitById(requestId)
            ?: return@withContext Result.failure(Exception("Demande de visite introuvable."))
        val property = propertyDao.getPropertyByIdSync(visit.propertyId)
            ?: return@withContext Result.failure(Exception("Bien introuvable."))

        val isAllowed = visit.userId == userId || property.ownerId == userId || property.managedByAgentId == userId || user.role == UserRole.ADMIN
        if (!isAllowed) {
            return@withContext Result.failure(ForbiddenException("Action non autorisée."))
        }
        val cleanDate = newDate.trim()
        val cleanTime = newTime.trim()
        if (cleanDate.isBlank() || cleanTime.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Veuillez indiquer la nouvelle date et heure."))
        }
        if (interactionDao.countConflictingVisits(visit.propertyId, cleanDate, cleanTime, excludeVisitId = visit.id) > 0) {
            return@withContext Result.failure(IllegalStateException("Ce nouveau créneau ($cleanDate à $cleanTime) est déjà occupé."))
        }
        val now = System.currentTimeMillis()
        var remoteSynced = false
        var updatedServerId = visit.serverId
        val previousServerId = visit.serverId
        if (visit.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.rescheduleVisit(visit.serverId, cleanDate, cleanTime)
            if (remote.isSuccess) {
                remoteSynced = true
                updatedServerId = remote.getOrThrow().id
            } else {
                val err = remote.exceptionOrNull()
                if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors du report de la visite."))
                }
            }
        }
        interactionDao.rescheduleVisitSlot(
            requestId = requestId,
            newDate = cleanDate,
            newTime = cleanTime,
            rescheduledFromVisitId = if (remoteSynced) previousServerId else null,
            updatedAt = now
        )
        if (remoteSynced) {
            interactionDao.updateVisitSyncState(requestId, updatedServerId, "SYNCED", now)
        } else if (visit.serverId != null) {
            interactionDao.updateVisitSyncState(requestId, visit.serverId, "PENDING_RESCHEDULE", visit.lastSyncedAt)
        }
        val recipientId = if (visit.userId == userId) (property.managedByAgentId ?: property.ownerId) else visit.userId
        interactionDao.insertNotification(
            Notification(
                userId = recipientId,
                title = "Report de visite proposé",
                message = "Nouveau créneau proposé pour '${property.title}' : $cleanDate à $cleanTime.",
                type = NotificationType.VISIT_REQUEST,
                relatedEntityId = requestId
            )
        )
        Result.success(Unit)
    }

    fun getAllVisits(): Flow<List<VisitRequest>> = interactionDao.getAllVisits()

    fun getAllMessages(): Flow<List<Message>> = interactionDao.getAllMessages()

    fun getVisitsWithDetails(userId: Long, role: UserRole): Flow<List<VisitRequestWithDetails>> {
        val visitsFlow = when (role) {
            UserRole.USER -> interactionDao.getVisitsByUser(userId)
            UserRole.OWNER -> interactionDao.getVisitsForOwner(userId)
            UserRole.AGENT -> interactionDao.getVisitsForAgent(userId)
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
        if (user.isSuspended) {
            return@withContext Result.failure(ForbiddenException("Votre compte est suspendu."))
        }
        val property = propertyDao.getPropertyByIdSync(propertyId) ?: return@withContext Result.failure(Exception("Bien introuvable"))
        if (property.ownerId == userId || property.managedByAgentId == userId) {
            return@withContext Result.failure(IllegalArgumentException("Vous ne pouvez pas soumettre une offre sur votre propre annonce."))
        }
        if (property.status != PropertyStatus.PUBLISHED && property.status != PropertyStatus.RESERVED) {
            return@withContext Result.failure(IllegalStateException("Cette annonce n'accepte pas de nouvelles offres (${property.status.label})."))
        }
        if (interactionDao.countActiveInquiriesForProperty(userId, propertyId, inquiryType) > 0) {
            return@withContext Result.failure(IllegalStateException("Vous avez déjà une demande active de ce type pour ce bien."))
        }

        val mutationUuid = java.util.UUID.randomUUID().toString()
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
            status = InquiryStatus.PENDING,
            syncStatus = "PENDING_CREATE",
            clientMutationUuid = mutationUuid
        )
        val id = interactionDao.insertInquiry(inquiry)

        if (!safeAccessToken().isNullOrBlank() && property.serverId != null) {
            val remote = apiClient.createInquiry(
                com.example.data.remote.CreateInquiryRequestDto(
                    propertyId = property.serverId,
                    inquiryType = inquiryType.name,
                    applicantPhone = inquiry.applicantPhone,
                    message = message,
                    proposedPrice = proposedPrice,
                    monthlyIncome = monthlyIncome,
                    guarantorAvailable = guarantorAvailable,
                    clientMutationUuid = mutationUuid
                )
            )
            if (remote.isSuccess) {
                interactionDao.updateInquirySyncState(
                    id = id,
                    serverId = remote.getOrThrow().id,
                    syncStatus = "SYNCED",
                    lastSyncedAt = System.currentTimeMillis()
                )
            } else {
                val err = remote.exceptionOrNull()
                if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                    interactionDao.deleteInquiry(id)
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur lors de l'envoi de l'offre."))
                }
            }
        }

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

        var remoteSynced = false
        if (inquiry.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.updateInquiryStatus(inquiry.serverId, status.name, reason)
            if (remote.isSuccess) {
                remoteSynced = true
            } else {
                val err = remote.exceptionOrNull()
                if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la mise à jour de l'offre."))
                }
            }
        }

        val nowInquiry = System.currentTimeMillis()
        interactionDao.updateInquiryStatus(inquiryId, status, userId, reason, updatedAt = nowInquiry)
        if (inquiry.serverId != null) {
            interactionDao.updateInquirySyncState(
                id = inquiryId,
                serverId = inquiry.serverId,
                syncStatus = if (remoteSynced) "SYNCED" else "PENDING_UPDATE",
                lastSyncedAt = if (remoteSynced) nowInquiry else inquiry.lastSyncedAt
            )
        }

        // Une offre acceptée réserve le bien sans finaliser automatiquement la vente/location.
        // La finalisation réelle dépend du contrat actif et des paiements confirmés.
        if (status == InquiryStatus.ACCEPTED && property.status == PropertyStatus.PUBLISHED) {
            val now = System.currentTimeMillis()
            propertyDao.updatePropertyStatus(property.id, PropertyStatus.RESERVED, updatedAt = now)
            interactionDao.insertChangeLog(
                PropertyChangeLog(
                    propertyId = property.id,
                    propertyTitle = property.title,
                    authorName = user.fullName,
                    authorRole = user.role.name,
                    actionType = "OFFRE_ACCEPTEE_RESERVATION",
                    description = "Offre acceptée (${inquiry.applicantName}) : bien passé au statut Réservé en attente de finalisation contractuelle et financière.",
                    oldValue = property.status.name,
                    newValue = PropertyStatus.RESERVED.name,
                    timestamp = now
                )
            )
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
        val isApplicant = inquiry.userId == userId
        if (!isManager && !isApplicant) {
            return@withContext Result.failure(Exception("Suppression non autorisée"))
        }
        if (inquiry.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.deleteInquiry(inquiry.serverId)
            val err = remote.exceptionOrNull()
            if (remote.isFailure && !com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la suppression de la demande."))
            }
        }
        interactionDao.deleteInquiry(inquiryId)
        Result.success(Unit)
    }

    suspend fun getOrCreateConversation(currentUserId: Long, propertyId: Long, recipientId: Long): Long = withContext(Dispatchers.IO) {
        val sender = userDao.getUserByIdSync(currentUserId)
            ?: throw ForbiddenException("Session utilisateur invalide.")
        if (sender.isSuspended) {
            throw ForbiddenException("Compte suspendu.")
        }
        if (currentUserId == recipientId) {
            throw IllegalArgumentException("Impossible de démarrer une conversation avec vous-même.")
        }
        val property = propertyDao.getPropertyByIdSync(propertyId)
            ?: throw IllegalArgumentException("Bien immobilier introuvable.")
        val existing = interactionDao.getConversationBetweenUsersForProperty(propertyId, currentUserId, recipientId)
            ?: interactionDao.getConversationBetweenUsersForProperty(propertyId, recipientId, currentUserId)
        if (existing != null) {
            return@withContext existing.id
        }
        if (property.status != PropertyStatus.PUBLISHED && sender.role != UserRole.ADMIN &&
            property.ownerId != currentUserId && property.managedByAgentId != currentUserId
        ) {
            throw IllegalStateException("Cette annonce n'est plus ouverte aux nouvelles discussions.")
        }

        val now = System.currentTimeMillis()
        var remoteServerId: Long? = null
        if (!safeAccessToken().isNullOrBlank() && property.serverId != null) {
            val recipient = userDao.getUserByIdSync(recipientId)
            val recipientServerId = recipient?.serverId
            if (recipientServerId != null) {
                val remote = apiClient.startOrGetConversation(property.serverId, recipientServerId)
                if (remote.isSuccess) {
                    remoteServerId = remote.getOrThrow().id
                } else {
                    val err = remote.exceptionOrNull()
                    if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                        throw (err ?: IllegalStateException("Impossible d'ouvrir la conversation."))
                    }
                }
            }
        }

        val convId = interactionDao.insertConversation(
            Conversation(
                propertyId = propertyId,
                createdAt = now,
                updatedAt = now,
                serverId = remoteServerId,
                syncStatus = if (remoteServerId != null) "SYNCED" else "PENDING_CREATE",
                lastSyncedAt = if (remoteServerId != null) now else null
            )
        )
        interactionDao.insertParticipant(ConversationParticipant(conversationId = convId, userId = currentUserId))
        interactionDao.insertParticipant(ConversationParticipant(conversationId = convId, userId = recipientId))
        convId
    }

    suspend fun sendMessage(conversationId: Long, senderId: Long, content: String): Long = withContext(Dispatchers.IO) {
        val trimmed = content.trim()
        require(trimmed.isNotBlank()) { "Le message ne peut pas être vide." }
        val participants = interactionDao.getParticipants(conversationId)
        if (participants.none { it.userId == senderId }) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = senderId,
                    userEmail = null,
                    userRole = "USER",
                    action = "UNAUTHORIZED_MESSAGE_SEND",
                    resource = "/api/conversations/$conversationId/messages",
                    statusCode = 403,
                    details = "Tentative d'envoi de message hors participation sur la conversation ID=$conversationId.",
                    isThreat = true
                )
            )
            throw ForbiddenException("Vous ne participez pas à cette conversation.")
        }

        val now = System.currentTimeMillis()
        val mutationUuid = java.util.UUID.randomUUID().toString()
        val msgId = interactionDao.insertMessage(
            Message(
                conversationId = conversationId,
                senderId = senderId,
                content = trimmed,
                createdAt = now,
                syncStatus = "PENDING_CREATE",
                clientMutationUuid = mutationUuid
            )
        )

        val conv = interactionDao.getConversationByIdSync(conversationId)
        if (conv?.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.sendMessage(
                conversationServerId = conv.serverId,
                request = com.example.data.remote.SendMessageRequestDto(
                    content = trimmed,
                    clientMutationUuid = mutationUuid
                )
            )
            if (remote.isSuccess) {
                val dto = remote.getOrThrow()
                interactionDao.updateMessageSyncState(msgId, dto.id, "SYNCED", System.currentTimeMillis())
            } else {
                val err = remote.exceptionOrNull()
                if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                    interactionDao.deleteMessage(msgId)
                    throw (err ?: IllegalStateException("Erreur serveur lors de l'envoi du message."))
                }
            }
        }

        interactionDao.updateConversationTimestamp(conversationId)

        val sender = userDao.getUserByIdSync(senderId)
        participants.filter { it.userId != senderId }.forEach { p ->
            interactionDao.insertNotification(
                Notification(
                    userId = p.userId,
                    title = "Nouveau message de ${sender?.fullName ?: "Utilisateur"}",
                    message = trimmed.take(60),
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

            if (message.senderId != currentUserId) {
                return@withContext Result.failure(SecurityException("Action non autorisée : seul l'expéditeur peut modifier son message."))
            }

            val trimmedContent = newContent.trim()
            if (trimmedContent.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Le contenu du message ne peut pas être vide."))
            }

            if (message.serverId != null && !safeAccessToken().isNullOrBlank()) {
                val remote = apiClient.editMessage(message.serverId, trimmedContent)
                val err = remote.exceptionOrNull()
                if (remote.isFailure && !com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la modification du message."))
                }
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

            if (message.senderId != currentUserId) {
                return@withContext Result.failure(SecurityException("Action non autorisée : seul l'expéditeur peut supprimer son message."))
            }

            if (message.serverId != null && !safeAccessToken().isNullOrBlank()) {
                val remote = apiClient.deleteMessage(message.serverId)
                val err = remote.exceptionOrNull()
                if (remote.isFailure && !com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la suppression du message."))
                }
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
        val conv = interactionDao.getConversationByIdSync(conversationId)
        if (conv?.serverId != null && !safeAccessToken().isNullOrBlank()) {
            runCatching { apiClient.markConversationRead(conv.serverId) }
        }
    }

    suspend fun deleteConversation(conversationId: Long, actorUserId: Long? = null): Result<Unit> = withContext(Dispatchers.IO) {
        if (actorUserId != null) {
            val actor = userDao.getUserByIdSync(actorUserId)
            val participants = interactionDao.getParticipants(conversationId)
            val allowed = actor?.role == UserRole.ADMIN || participants.any { it.userId == actorUserId }
            if (!allowed) {
                return@withContext Result.failure(ForbiddenException("Vous ne pouvez pas supprimer cette conversation."))
            }
        }
        interactionDao.deleteConversation(conversationId)
        Result.success(Unit)
    }

    suspend fun createReport(userId: Long, propertyId: Long, reason: String, description: String): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        var remoteServerId: Long? = null
        if (!safeAccessToken().isNullOrBlank()) {
            val serverPropId = propertyDao.getPropertyByIdSync(propertyId)?.serverId
            if (serverPropId != null) {
                val remote = apiClient.createReport(serverPropId, reason, description)
                if (remote.isSuccess) {
                    remoteServerId = remote.getOrThrow().id
                } else {
                    val err = remote.exceptionOrNull()
                    if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                        throw (err ?: IllegalStateException("Erreur serveur lors du signalement."))
                    }
                }
            }
        }
        interactionDao.insertReport(
            Report(
                userId = userId,
                propertyId = propertyId,
                reason = reason,
                description = description,
                serverId = remoteServerId,
                syncStatus = if (remoteServerId != null) "SYNCED" else "PENDING_CREATE",
                lastSyncedAt = if (remoteServerId != null) now else null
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
        val report = interactionDao.getReportById(reportId)
        if (report?.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.resolveReport(report.serverId, status.name)
            val err = remote.exceptionOrNull()
            if (remote.isFailure && !com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors du traitement du signalement."))
            }
            if (remote.isSuccess) {
                interactionDao.updateReportSyncState(reportId, report.serverId, "SYNCED", System.currentTimeMillis())
            }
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

    fun getNotificationsForUser(userId: Long): Flow<List<Notification>> = interactionDao.getNotificationsForUser(userId)
    fun getUnreadNotificationCount(userId: Long): Flow<Int> = interactionDao.getUnreadNotificationCount(userId)

    suspend fun markNotificationRead(id: Long) = withContext(Dispatchers.IO) {
        interactionDao.markNotificationAsRead(id)
        val notif = interactionDao.getNotificationById(id)
        if (notif?.serverId != null && !safeAccessToken().isNullOrBlank()) {
            runCatching { apiClient.markNotificationRead(notif.serverId) }
        }
    }

    suspend fun markAllNotificationsRead(userId: Long) = withContext(Dispatchers.IO) {
        interactionDao.markAllNotificationsAsRead(userId)
        if (!safeAccessToken().isNullOrBlank()) {
            runCatching { apiClient.markAllNotificationsRead() }
        }
    }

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
        if (target.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.adminSetSuspended(target.serverId, newSuspension)
            val err = remote.exceptionOrNull()
            if (remote.isFailure && !com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la modification du statut de suspension."))
            }
        }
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

        if (target.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.adminChangeUserRole(target.serverId, newRole.name)
            val err = remote.exceptionOrNull()
            if (remote.isFailure && !com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors du changement de rôle."))
            }
        }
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
        val target = userDao.getUserByIdSync(targetUserId)
        if (target?.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.adminDeleteUser(target.serverId)
            val err = remote.exceptionOrNull()
            if (remote.isFailure && !com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la suppression du compte."))
            }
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
        val targetUser = userDao.getUserByIdSync(targetUserId)
        if (targetUser?.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.approveUser(targetUser.serverId)
            val err = remote.exceptionOrNull()
            if (remote.isFailure && !com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de l'approbation."))
            }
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
        val targetUser = userDao.getUserByIdSync(targetUserId)
        if (targetUser?.serverId != null && !safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.rejectUser(targetUser.serverId)
            val err = remote.exceptionOrNull()
            if (remote.isFailure && !com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors du rejet."))
            }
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

    suspend fun archiveProperty(userId: Long, propertyId: Long, reason: String? = null): Result<Unit> =
        archivePropertyManually(
            userId = userId,
            propertyId = propertyId,
            reason = reason
        ).map { }

    suspend fun adminCreateUser(
        adminId: Long,
        firstName: String,
        lastName: String,
        email: String,
        phone: String,
        role: UserRole,
        agencyId: Long? = null,
        token: String? = null,
        temporaryPassword: String? = null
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
        val rawTempPassword = temporaryPassword?.trim()?.takeIf { it.length >= 6 } ?: run {
            val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$"
            val rng = java.security.SecureRandom()
            buildString(16) { repeat(16) { append(alphabet[rng.nextInt(alphabet.length)]) } }
        }
        val cleanEmail = email.trim().lowercase()
        var remoteServerId: Long? = null
        val now = System.currentTimeMillis()
        if (!safeAccessToken().isNullOrBlank()) {
            val remote = apiClient.adminCreateUser(
                com.example.data.remote.AdminCreateUserRequestDto(
                    firstName = firstName.trim(),
                    lastName = lastName.trim(),
                    email = cleanEmail,
                    phone = phone.trim(),
                    password = rawTempPassword,
                    role = role.name,
                    agencyId = if (role == UserRole.AGENT) agencyId else null,
                    approveImmediately = true
                )
            )
            if (remote.isSuccess) {
                remoteServerId = remote.getOrThrow().id
            } else {
                val err = remote.exceptionOrNull()
                if (!com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la création du compte."))
                }
            }
        }
        val newUser = User(
            firstName = firstName.trim(),
            lastName = lastName.trim(),
            email = cleanEmail,
            phone = phone.trim(),
            role = role,
            accountStatus = com.example.data.model.AccountStatus.ACTIVE,
            agencyId = if (role == UserRole.AGENT) agencyId else null,
            passwordHash = com.example.data.auth.JwtManager.hashPassword(rawTempPassword),
            serverId = remoteServerId,
            syncStatus = if (remoteServerId != null) "SYNCED" else "PENDING_CREATE",
            lastSyncedAt = if (remoteServerId != null) now else null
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
        val current = userDao.getUserByIdSync(userId)
        if (!safeAccessToken().isNullOrBlank() && current != null && !photoUrl.startsWith("file://")) {
            val remote = apiClient.updateMe(
                com.example.data.remote.ProfileUpdateRequestDto(
                    firstName = current.firstName,
                    lastName = current.lastName,
                    phone = current.phone,
                    bio = current.bio,
                    photoUrl = photoUrl
                )
            )
            val err = remote.exceptionOrNull()
            if (remote.isFailure && !com.example.data.remote.MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la mise à jour de la photo."))
            }
        }
        userDao.updateUserPhoto(userId, photoUrl)
        Result.success(Unit)
    }

    fun getSecurityAuditLogs(adminUser: User?): Flow<List<SecurityAuditLog>> {
        if (adminUser?.role != UserRole.ADMIN) {
            return flowOf(emptyList())
        }
        return securityDao.getAllLogs()
    }

    fun getAllUsersForAdmin(adminUser: User?): Flow<List<User>> {
        if (adminUser?.role != UserRole.ADMIN) {
            return flowOf(emptyList())
        }
        return userDao.getAllUsers()
    }

    fun getPendingApprovalUsersForAdmin(adminUser: User?): Flow<List<User>> {
        if (adminUser?.role != UserRole.ADMIN) {
            return flowOf(emptyList())
        }
        return userDao.getPendingApprovalUsers()
    }

    fun getAllReportsForAdmin(adminUser: User?): Flow<List<ReportWithDetails>> {
        if (adminUser?.role != UserRole.ADMIN) {
            return flowOf(emptyList())
        }
        return getAllReportsWithDetails()
    }

    fun getAlertsForUser(userId: Long): Flow<List<PropertyAlert>> {
        return interactionDao.getAlertsForUser(userId).flowOn(Dispatchers.IO)
    }

    suspend fun createAlert(alert: PropertyAlert): Long = withContext(Dispatchers.IO) {
        interactionDao.insertAlert(alert)
    }

    suspend fun deleteAlert(alertId: Long) = withContext(Dispatchers.IO) {
        interactionDao.deleteAlert(alertId)
    }

    suspend fun toggleAlertActive(alertId: Long, isActive: Boolean) = withContext(Dispatchers.IO) {
        interactionDao.updateAlertActiveState(alertId, isActive)
    }

    fun getContractsForOwner(ownerId: Long): Flow<List<PropertyContract>> {
        return interactionDao.getContractsForOwner(ownerId).flowOn(Dispatchers.IO)
    }

    fun getContractsForAgent(agentId: Long): Flow<List<PropertyContract>> {
        return interactionDao.getContractsForAgent(agentId).flowOn(Dispatchers.IO)
    }

    fun getAllContracts(): Flow<List<PropertyContract>> {
        return interactionDao.getAllContracts().flowOn(Dispatchers.IO)
    }

    suspend fun createContract(contract: PropertyContract): Long = withContext(Dispatchers.IO) {
        interactionDao.insertContract(contract)
    }

    suspend fun updateContractStatus(contractId: Long, status: ContractStatus) = withContext(Dispatchers.IO) {
        interactionDao.updateContractStatus(contractId, status)
    }

    fun getChangeLogsForProperty(propertyId: Long): Flow<List<PropertyChangeLog>> {
        return interactionDao.getChangeLogsForProperty(propertyId).flowOn(Dispatchers.IO)
    }

    fun getRecentChangeLogs(limit: Int = 100): Flow<List<PropertyChangeLog>> {
        return interactionDao.getRecentChangeLogs(limit).flowOn(Dispatchers.IO)
    }

    suspend fun logPropertyChange(
        propertyId: Long,
        propertyTitle: String,
        user: User?,
        actionType: String,
        description: String,
        oldValue: String = "",
        newValue: String = ""
    ) = withContext(Dispatchers.IO) {
        val log = PropertyChangeLog(
            propertyId = propertyId,
            propertyTitle = propertyTitle,
            authorName = user?.fullName ?: "Système",
            authorRole = user?.role?.name ?: "SYSTEM",
            actionType = actionType,
            description = description,
            oldValue = oldValue,
            newValue = newValue,
            timestamp = System.currentTimeMillis()
        )
        interactionDao.insertChangeLog(log)
    }

    fun getAllLocations(): Flow<List<MadagascarLocation>> {
        return interactionDao.getAllLocations().flowOn(Dispatchers.IO)
    }

    suspend fun createLocation(location: MadagascarLocation): Long = withContext(Dispatchers.IO) {
        val existing = interactionDao.findLocationByCityAndRegion(location.city, location.region)
        if (existing != null) existing.id else interactionDao.insertLocation(location)
    }

    suspend fun updateLocation(location: MadagascarLocation) = withContext(Dispatchers.IO) {
        interactionDao.updateLocation(location)
    }

    suspend fun toggleLocationStatus(locationId: Long, isEnabled: Boolean) = withContext(Dispatchers.IO) {
        interactionDao.updateLocationStatus(locationId, isEnabled)
    }

    suspend fun deleteLocation(locationId: Long) = withContext(Dispatchers.IO) {
        interactionDao.deleteLocation(locationId)
    }

    fun getAllGeoRegions(): Flow<List<GeoRegion>> = geoDao.getAllRegions().flowOn(Dispatchers.IO)
    fun getAllGeoDistricts(): Flow<List<GeoDistrict>> = geoDao.getAllDistricts().flowOn(Dispatchers.IO)
    fun getAllGeoCommunes(): Flow<List<GeoCommune>> = geoDao.getAllCommunes().flowOn(Dispatchers.IO)
    fun getAllGeoFokontany(): Flow<List<GeoFokontany>> = geoDao.getAllFokontany().flowOn(Dispatchers.IO)
    fun getAllGeoQuartiers(): Flow<List<GeoQuartier>> = geoDao.getAllQuartiers().flowOn(Dispatchers.IO)
    fun getGeoSyncMetadata(): Flow<GeoSyncMetadata?> = geoDao.getSyncMetadata().flowOn(Dispatchers.IO)

    suspend fun getGeoCoverageStats(): GeoCoverageStats = withContext(Dispatchers.IO) {
        MadagascarLocalizationImporter.computeCoverageStats(geoDao)
    }

    suspend fun syncMadagascarGeographyFromApi(): GeoApiSyncResult = withContext(Dispatchers.IO) {
        LocalizationApiService().syncWithRoom(geoDao)
    }

    suspend fun reimportBundledGeography(): GeoImportSummary = withContext(Dispatchers.IO) {
        MadagascarLocalizationImporter.importBundledAssetIfNeeded(appContext, database, forceRefresh = true)
    }

    private suspend fun refreshGeoMetadataCounts(source: String = "ADMIN") {
        val prev = geoDao.getSyncMetadataSync()
        val r = geoDao.countRegionsSync()
        val d = geoDao.countDistrictsSync()
        val c = geoDao.countCommunesSync()
        val f = geoDao.countFokontanySync()
        val q = geoDao.countQuartiersSync()
        geoDao.upsertSyncMetadata(
            GeoSyncMetadata(
                id = 1,
                lastSyncAt = System.currentTimeMillis(),
                source = prev?.source ?: source,
                apiBaseUrl = prev?.apiBaseUrl ?: LocalizationApiService.DEFAULT_BASE_URL,
                statusMessage = "Catalogue actif : $r régions, $d districts, $c communes, $f fokontany, $q quartiers.",
                regionsCount = r,
                districtsCount = d,
                communesCount = c,
                fokontanyCount = f,
                quartiersCount = q
            )
        )
    }

    suspend fun saveGeoRegion(
        editingId: Long? = null,
        name: String,
        province: String,
        code: String = "",
        chefLieu: String = "",
        latitude: Double = -18.8792,
        longitude: Double = 47.5079
    ): Result<Long> = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return@withContext Result.failure(IllegalArgumentException("Le nom de la région est requis."))
        val duplicate = geoDao.findRegionByName(cleanName)
        val now = System.currentTimeMillis()
        if (editingId != null && editingId > 0L) {
            if (duplicate != null && duplicate.id != editingId) {
                return@withContext Result.failure(IllegalArgumentException("Une région portant ce nom existe déjà."))
            }
            val current = geoDao.getRegionById(editingId)
                ?: return@withContext Result.failure(IllegalArgumentException("Région introuvable."))
            geoDao.updateRegion(
                current.copy(
                    name = cleanName,
                    province = province.trim().ifBlank { current.province },
                    code = code.trim(),
                    chefLieu = chefLieu.trim(),
                    latitude = latitude,
                    longitude = longitude,
                    source = "ADMIN",
                    updatedAt = now
                )
            )
            refreshGeoMetadataCounts()
            return@withContext Result.success(editingId)
        }
        if (duplicate != null) {
            return@withContext Result.failure(IllegalArgumentException("La région « $cleanName » existe déjà."))
        }
        val newId = geoDao.insertRegionIgnore(
            GeoRegion(
                code = code.trim(),
                name = cleanName,
                province = province.trim().ifBlank { "Madagascar" },
                chefLieu = chefLieu.trim(),
                latitude = latitude,
                longitude = longitude,
                source = "ADMIN",
                updatedAt = now
            )
        )
        refreshGeoMetadataCounts()
        Result.success(newId)
    }

    suspend fun saveGeoDistrict(
        editingId: Long? = null,
        regionId: Long,
        name: String,
        code: String = "",
        chefLieu: String = ""
    ): Result<Long> = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return@withContext Result.failure(IllegalArgumentException("Le nom du district est requis."))
        val region = geoDao.getRegionById(regionId)
            ?: return@withContext Result.failure(IllegalArgumentException("Région parente introuvable."))
        val duplicate = geoDao.findDistrictByRegionAndName(regionId, cleanName)
        val now = System.currentTimeMillis()
        if (editingId != null && editingId > 0L) {
            if (duplicate != null && duplicate.id != editingId) {
                return@withContext Result.failure(IllegalArgumentException("Ce district existe déjà dans ${region.name}."))
            }
            val current = geoDao.getAllDistrictsSync().firstOrNull { it.id == editingId }
                ?: return@withContext Result.failure(IllegalArgumentException("District introuvable."))
            geoDao.updateDistrict(
                current.copy(
                    regionId = regionId,
                    name = cleanName,
                    code = code.trim(),
                    chefLieu = chefLieu.trim(),
                    source = "ADMIN",
                    updatedAt = now
                )
            )
            refreshGeoMetadataCounts()
            return@withContext Result.success(editingId)
        }
        if (duplicate != null) {
            return@withContext Result.failure(IllegalArgumentException("Le district « $cleanName » existe déjà dans ${region.name}."))
        }
        val newId = geoDao.insertDistrictIgnore(
            GeoDistrict(
                regionId = regionId,
                code = code.trim(),
                name = cleanName,
                chefLieu = chefLieu.trim().ifBlank { cleanName },
                latitude = region.latitude,
                longitude = region.longitude,
                source = "ADMIN",
                updatedAt = now
            )
        )
        refreshGeoMetadataCounts()
        Result.success(newId)
    }

    suspend fun saveGeoCommune(
        editingId: Long? = null,
        districtId: Long,
        name: String,
        communeType: String = "Rurale",
        code: String = ""
    ): Result<Long> = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return@withContext Result.failure(IllegalArgumentException("Le nom de la commune est requis."))
        val district = geoDao.getAllDistrictsSync().firstOrNull { it.id == districtId }
            ?: return@withContext Result.failure(IllegalArgumentException("District parent introuvable."))
        val duplicate = geoDao.findCommuneByDistrictAndName(districtId, cleanName)
        val now = System.currentTimeMillis()
        if (editingId != null && editingId > 0L) {
            if (duplicate != null && duplicate.id != editingId) {
                return@withContext Result.failure(IllegalArgumentException("Cette commune existe déjà dans ${district.name}."))
            }
            val current = geoDao.getAllCommunesSync().firstOrNull { it.id == editingId }
                ?: return@withContext Result.failure(IllegalArgumentException("Commune introuvable."))
            geoDao.updateCommune(
                current.copy(
                    districtId = districtId,
                    name = cleanName,
                    communeType = communeType.trim().ifBlank { "Rurale" },
                    code = code.trim(),
                    source = "ADMIN",
                    updatedAt = now
                )
            )
            refreshGeoMetadataCounts()
            return@withContext Result.success(editingId)
        }
        if (duplicate != null) {
            return@withContext Result.failure(IllegalArgumentException("La commune « $cleanName » existe déjà dans ${district.name}."))
        }
        val newId = geoDao.insertCommuneIgnore(
            GeoCommune(
                districtId = districtId,
                code = code.trim(),
                name = cleanName,
                communeType = communeType.trim().ifBlank { "Rurale" },
                latitude = district.latitude,
                longitude = district.longitude,
                source = "ADMIN",
                updatedAt = now
            )
        )
        refreshGeoMetadataCounts()
        Result.success(newId)
    }

    suspend fun saveGeoFokontany(
        editingId: Long? = null,
        communeId: Long,
        name: String,
        code: String = ""
    ): Result<Long> = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return@withContext Result.failure(IllegalArgumentException("Le nom du fokontany est requis."))
        val commune = geoDao.getAllCommunesSync().firstOrNull { it.id == communeId }
            ?: return@withContext Result.failure(IllegalArgumentException("Commune parente introuvable."))
        val duplicate = geoDao.findFokontanyByCommuneAndName(communeId, cleanName)
        val now = System.currentTimeMillis()
        if (editingId != null && editingId > 0L) {
            if (duplicate != null && duplicate.id != editingId) {
                return@withContext Result.failure(IllegalArgumentException("Ce fokontany existe déjà dans ${commune.name}."))
            }
            val current = geoDao.getFokontanyByCommuneSync(communeId).firstOrNull { it.id == editingId }
                ?: return@withContext Result.failure(IllegalArgumentException("Fokontany introuvable."))
            geoDao.updateFokontany(
                current.copy(
                    communeId = communeId,
                    name = cleanName,
                    code = code.trim(),
                    source = "ADMIN",
                    updatedAt = now
                )
            )
            refreshGeoMetadataCounts()
            return@withContext Result.success(editingId)
        }
        if (duplicate != null) {
            return@withContext Result.failure(IllegalArgumentException("Le fokontany « $cleanName » existe déjà dans ${commune.name}."))
        }
        val newId = geoDao.insertFokontanyIgnore(
            GeoFokontany(
                communeId = communeId,
                code = code.trim(),
                name = cleanName,
                source = "ADMIN",
                updatedAt = now
            )
        )
        refreshGeoMetadataCounts()
        Result.success(newId)
    }

    suspend fun saveGeoQuartier(
        editingId: Long? = null,
        communeId: Long,
        fokontanyId: Long?,
        fokontanyName: String,
        name: String
    ): Result<Long> = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        val cleanFkt = fokontanyName.trim()
        if (cleanName.isBlank() || cleanFkt.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Le fokontany et le nom du quartier sont requis."))
        }
        val duplicate = geoDao.findQuartierByKeys(communeId, cleanFkt, cleanName)
        val now = System.currentTimeMillis()
        if (editingId != null && editingId > 0L) {
            if (duplicate != null && duplicate.id != editingId) {
                return@withContext Result.failure(IllegalArgumentException("Ce quartier existe déjà dans $cleanFkt."))
            }
            geoDao.updateQuartier(
                GeoQuartier(
                    id = editingId,
                    communeId = communeId,
                    fokontanyId = fokontanyId,
                    fokontanyName = cleanFkt,
                    name = cleanName,
                    source = "ADMIN",
                    updatedAt = now
                )
            )
            refreshGeoMetadataCounts()
            return@withContext Result.success(editingId)
        }
        if (duplicate != null) {
            return@withContext Result.failure(IllegalArgumentException("Le quartier « $cleanName » existe déjà dans $cleanFkt."))
        }
        val newId = geoDao.insertQuartierIgnore(
            GeoQuartier(
                communeId = communeId,
                fokontanyId = fokontanyId,
                fokontanyName = cleanFkt,
                name = cleanName,
                source = "ADMIN",
                updatedAt = now
            )
        )
        refreshGeoMetadataCounts()
        Result.success(newId)
    }

    suspend fun submitVerificationDocuments(
        userId: Long,
        idCardNumber: String,
        professionalLicense: String,
        documentUrl: String
    ) = withContext(Dispatchers.IO) {
        userDao.submitVerificationDocuments(
            userId = userId,
            idCard = idCardNumber,
            license = professionalLicense,
            docUrl = documentUrl,
            status = "EN_ATTENTE"
        )
    }

    suspend fun reviewUserVerification(
        adminUser: User?,
        targetUserId: Long,
        approve: Boolean,
        verificationNotes: String = ""
    ) = withContext(Dispatchers.IO) {
        if (adminUser?.role != UserRole.ADMIN) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = adminUser?.id,
                    userEmail = adminUser?.email,
                    userRole = adminUser?.role?.name ?: "ANONYMOUS",
                    action = "UNAUTHORIZED_VERIFICATION_REVIEW",
                    resource = "/api/admin/users/$targetUserId/verify",
                    statusCode = 403,
                    details = "Tentative de validation de documents non autorisée",
                    isThreat = true
                )
            )
            throw ForbiddenException("Seul un administrateur peut valider les dossiers professionnels.")
        }

        val accountStatus = if (approve) AccountStatus.ACTIVE else AccountStatus.REJECTED
        val verifStatus = if (approve) "VERIFIE" else "REJETE"
        userDao.reviewUserVerification(
            userId = targetUserId,
            status = accountStatus,
            verifStatus = verifStatus,
            notes = verificationNotes
        )

        securityDao.insertLog(
            SecurityAuditLog(
                userId = adminUser.id,
                userEmail = adminUser.email,
                userRole = adminUser.role.name,
                action = if (approve) "PRO_DOCUMENTS_APPROVED" else "PRO_DOCUMENTS_REJECTED",
                resource = "/api/admin/users/$targetUserId/verify",
                statusCode = 200,
                details = "Vérification des documents de l'utilisateur $targetUserId: $verifStatus. Notes: $verificationNotes",
                isThreat = false
            )
        )
    }
}
