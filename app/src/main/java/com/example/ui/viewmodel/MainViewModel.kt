package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.provider.OpenableColumns
import com.example.data.auth.AuthRepository
import com.example.data.auth.DataStoreTokenStorage
import com.example.data.auth.ForbiddenException
import com.example.data.auth.LoginRequest
import com.example.data.auth.RegisterRequest
import com.example.data.auth.UnauthorizedException
import com.example.data.legal.LegalDocumentSecurityValidator
import com.example.data.model.AccountStatus
import com.example.data.model.Agency
import com.example.data.model.CommissionConfig
import com.example.data.model.CommissionRecord
import com.example.data.model.ContractEvent
import com.example.data.model.ConversationWithDetails
import com.example.data.model.DocumentVerificationStatus
import com.example.data.model.FinancialAuditLog
import com.example.data.model.IdentityDocType
import com.example.data.model.IdentityDocument
import com.example.data.model.IdentityReviewLog
import com.example.data.model.LegalDossierPublicSummary
import com.example.data.model.LegalDossierSummaryItem
import com.example.data.model.LegalTenureRegime
import com.example.data.model.Message
import com.example.data.model.Notification
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PropertyLegalDossierDetail
import com.example.data.model.RentSchedule
import com.example.data.model.SecureDocumentContent
import com.example.data.model.Property
import com.example.data.model.PropertyImage
import com.example.data.model.AvailabilityFilter
import com.example.data.model.ContractStatus
import com.example.data.model.GeoCommune
import com.example.data.model.GeoCoverageStats
import com.example.data.model.GeoDistrict
import com.example.data.model.GeoFokontany
import com.example.data.model.GeoQuartier
import com.example.data.model.GeoRegion
import com.example.data.model.GeoSyncMetadata
import com.example.data.model.LocationHierarchyItem
import com.example.data.model.LocationLevel
import com.example.data.model.LocationSuggestion
import com.example.data.model.MadagascarLocation
import com.example.data.model.PropertyAlert
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyChangeLog
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyInquiry
import com.example.data.model.PropertyInquiryWithDetails
import com.example.data.model.InquiryStatus
import com.example.data.model.InquiryType
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.PropertyWithDetails
import com.example.data.model.ReportStatus
import com.example.data.model.ReportWithDetails
import com.example.data.model.SecurityAuditLog
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.VisitRequest
import com.example.data.model.VisitRequestWithDetails
import com.example.data.model.VisitStatus
import com.example.data.model.AdminStats
import com.example.data.model.OwnerStats
import com.example.data.model.AgentStats
import com.example.data.repository.PropertyRepository
import com.example.data.repository.RealEstateRepository
import com.example.data.repository.SecureIdentityDocumentContent
import com.example.util.LocationSuggestionEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

enum class AppTab(val title: String) {
    HOME("Accueil"),
    SEARCH("Rechercher"),
    FAVORITES("Favoris"),
    MY_PROPERTIES("Mes biens"),
    PUBLISH("Déposer"),
    VISITS("Visites"),
    MESSAGES("Messages"),
    ADMIN("Administration"),
    PROFILE("Profil")
}

sealed class PendingAction {
    data class OpenProperty(val propertyId: Long) : PendingAction()
    data class ToggleFavorite(val propertyId: Long) : PendingAction()
    data class ContactOwner(val propertyId: Long, val targetUser: User) : PendingAction()
    data class RequestVisit(val propertyId: Long) : PendingAction()
    data class RentOrBuy(val propertyId: Long, val transactionType: TransactionType) : PendingAction()
    data class NavigateToTab(val tab: AppTab) : PendingAction()
}

enum class SearchDisplayMode {
    LIST,
    MAP
}

data class SearchFilter(
    val query: String = "",
    val commune: String? = null,
    val fokontany: String? = null,
    val quartier: String? = null,
    val category: PropertyCategory = PropertyCategory.ALL,
    val availability: AvailabilityFilter = AvailabilityFilter.AVAILABLE,
    val propertyType: PropertyType? = null,
    val transactionType: TransactionType? = null,
    val status: PropertyStatus? = null,
    val maxPrice: Double? = null,
    val minBedrooms: Int? = null,
    val hasParking: Boolean? = null,
    val minLat: Double? = null,
    val maxLat: Double? = null,
    val minLon: Double? = null,
    val maxLon: Double? = null,
    val geoZoneLabel: String? = null
) {
    val isGeoFilterActive: Boolean
        get() = minLat != null && maxLat != null && minLon != null && maxLon != null

    val isLocationFilterActive: Boolean
        get() = !commune.isNullOrBlank() || !fokontany.isNullOrBlank() || !quartier.isNullOrBlank()
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RealEstateRepository(application)
    private val propertyRepository = repository.propertyRepository
    private val authRepository = AuthRepository(application)
    private val tokenStorage = DataStoreTokenStorage(application.applicationContext)

    private val _isSessionChecking = MutableStateFlow(true)
    val isSessionChecking: StateFlow<Boolean> = _isSessionChecking.asStateFlow()

    private val _isAuthenticated = MutableStateFlow(false)
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _isGuestMode = MutableStateFlow(true)
    val isGuestMode: StateFlow<Boolean> = _isGuestMode.asStateFlow()

    private val _pendingAction = MutableStateFlow<PendingAction?>(null)
    val pendingAction: StateFlow<PendingAction?> = _pendingAction.asStateFlow()

    private val _showPublishAuthPrompt = MutableStateFlow(false)
    val showPublishAuthPrompt: StateFlow<Boolean> = _showPublishAuthPrompt.asStateFlow()

    fun dismissPublishAuthPrompt() {
        _showPublishAuthPrompt.value = false
    }

    private val _pendingRegistrationNotice = MutableStateFlow<String?>(null)
    val pendingRegistrationNotice: StateFlow<String?> = _pendingRegistrationNotice.asStateFlow()

    private val _isUploadingPhoto = MutableStateFlow(false)
    val isUploadingPhoto: StateFlow<Boolean> = _isUploadingPhoto.asStateFlow()

    private val _photoUploadError = MutableStateFlow<String?>(null)
    val photoUploadError: StateFlow<String?> = _photoUploadError.asStateFlow()

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _registrationSuccess = MutableStateFlow(false)
    val registrationSuccess: StateFlow<Boolean> = _registrationSuccess.asStateFlow()

    private val _requestedAuthMode = MutableStateFlow<String?>(null)
    val requestedAuthMode: StateFlow<String?> = _requestedAuthMode.asStateFlow()

    private val _autoOpenVisitDialog = MutableStateFlow<Long?>(null)
    val autoOpenVisitDialog: StateFlow<Long?> = _autoOpenVisitDialog.asStateFlow()

    private val _autoOpenRentOrBuyDialog = MutableStateFlow<Long?>(null)
    val autoOpenRentOrBuyDialog: StateFlow<Long?> = _autoOpenRentOrBuyDialog.asStateFlow()

    private val _currentUserId = MutableStateFlow(1L)
    val currentUserId: StateFlow<Long> = _currentUserId.asStateFlow()

    val currentUser: StateFlow<User?> = _currentUserId
        .flatMapLatest { id -> repository.getUserById(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    val availableOwners: StateFlow<List<User>> = currentUser
        .flatMapLatest { user ->
            if (user?.role == UserRole.AGENT || user?.role == UserRole.ADMIN) {
                repository.getActiveOwners()
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {

        checkExistingSession()
        viewModelScope.launch(Dispatchers.IO) {
            val savedIds = tokenStorage.comparedPropertyIdsFlow.first()
            if (savedIds.isNotEmpty() && _comparedPropertyIds.value.isEmpty()) {
                _comparedPropertyIds.value = savedIds.toSet()
            }
        }
    }

    fun syncNow() {
        if (_isSyncing.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isSyncing.value = true
            try {
                val user = currentUser.value
                if (user?.role == UserRole.AGENT || user?.role == UserRole.ADMIN) {
                    repository.refreshOwnersFromBackend()
                }
                val report = repository.syncWithBackend(user)
                if (!report.offlineSkipped && report.errorMessage != null) {
                    _uiMessage.value = "Synchronisation partielle : ${report.errorMessage}"
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    private fun checkExistingSession() {
        viewModelScope.launch(Dispatchers.IO) {
            _isSessionChecking.value = true
            repository.ensureDatabaseReady()
            val existingUser = authRepository.initializeSession()
            if (existingUser != null) {
                _currentUserId.value = existingUser.id
                _isAuthenticated.value = true

                _currentTab.value = AppTab.HOME
                syncNow()
            } else {

                _currentUserId.value = 0L
                _isAuthenticated.value = false
                _isGuestMode.value = true
                _currentTab.value = AppTab.HOME
            }
            _isSessionChecking.value = false
        }
    }

    val allUsers: StateFlow<List<User>> = currentUser
        .flatMapLatest { user ->
            if (user?.role == UserRole.ADMIN) repository.getAllUsers() else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingApprovalUsers: StateFlow<List<User>> = currentUser
        .flatMapLatest { user ->
            if (user?.role == UserRole.ADMIN) repository.getPendingApprovalUsers() else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val securityAuditLogs: StateFlow<List<SecurityAuditLog>> = currentUser
        .flatMapLatest { user ->
            if (user?.role == UserRole.ADMIN) repository.getSecurityAuditLogs(user) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _selectedPropertyId = MutableStateFlow<Long?>(null)
    val selectedPropertyId: StateFlow<Long?> = _selectedPropertyId.asStateFlow()

    val selectedProperty: StateFlow<PropertyWithDetails?> = combine(_selectedPropertyId, _currentUserId) { propId, uId ->
        propId to uId
    }.flatMapLatest { (propId, uId) ->
        if (propId != null) repository.getPropertyDetails(propId, uId) else flowOf(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _editingProperty = MutableStateFlow<Property?>(null)
    val editingProperty: StateFlow<Property?> = _editingProperty.asStateFlow()

    private val _editingPropertyImages = MutableStateFlow<List<String>>(emptyList())
    val editingPropertyImages: StateFlow<List<String>> = _editingPropertyImages.asStateFlow()

    private val _searchFilter = MutableStateFlow(SearchFilter())
    val searchFilter: StateFlow<SearchFilter> = _searchFilter.asStateFlow()

    val searchQuery: StateFlow<String> = _searchFilter
        .map { it.query }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private val _searchDisplayMode = MutableStateFlow(SearchDisplayMode.LIST)
    val searchDisplayMode: StateFlow<SearchDisplayMode> = _searchDisplayMode.asStateFlow()

    private val _mapFocusedPropertyId = MutableStateFlow<Long?>(null)
    val mapFocusedPropertyId: StateFlow<Long?> = _mapFocusedPropertyId.asStateFlow()

    val publishedProperties: StateFlow<List<PropertyWithDetails>> = repository.getPublishedProperties()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val locationHierarchyItems: StateFlow<List<LocationHierarchyItem>> = _searchFilter
        .map { it.availability to it.status }
        .distinctUntilChanged()
        .flatMapLatest { (availability, status) ->
            repository.getLocationHierarchy(
                availability = availability,
                status = status,
                publicOnly = true
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLocationHierarchyItems: StateFlow<List<LocationHierarchyItem>> = repository.getAllLocationHierarchy()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val locationSuggestions: StateFlow<List<LocationSuggestion>> = combine(
        locationHierarchyItems,
        _searchFilter
    ) { items, filter ->
        LocationSuggestionEngine.buildSuggestions(
            hierarchyItems = items,
            query = filter.query,
            selectedCommune = filter.commune,
            selectedFokontany = filter.fokontany,
            selectedQuartier = filter.quartier
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredProperties: StateFlow<List<PropertyWithDetails>> = _searchFilter
        .flatMapLatest { filter ->
            repository.searchProperties(
                query = filter.query,
                commune = filter.commune,
                fokontany = filter.fokontany,
                quartier = filter.quartier,
                category = filter.category,
                availability = filter.availability,
                propertyType = filter.propertyType,
                transactionType = filter.transactionType,
                status = filter.status,
                maxPrice = filter.maxPrice,
                minBedrooms = filter.minBedrooms,
                hasParking = filter.hasParking,
                publicOnly = true
            ).map { list ->
                if (filter.isGeoFilterActive) {
                    val minLat = filter.minLat!!
                    val maxLat = filter.maxLat!!
                    val minLon = filter.minLon!!
                    val maxLon = filter.maxLon!!
                    list.filter { item ->
                        val p = item.property
                        p.latitude in minLat..maxLat && p.longitude in minLon..maxLon
                    }
                } else {
                    list
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allProperties: StateFlow<List<PropertyWithDetails>> = repository.getAllPropertiesWithDetails()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myProperties: StateFlow<List<PropertyWithDetails>> = combine(_currentUserId, currentUser) { id, user ->
        id to user
    }.flatMapLatest { (id, user) ->
        if (user != null && !user.isApproved && (user.role == UserRole.OWNER || user.role == UserRole.AGENT)) {
            flowOf(emptyList())
        } else {
            when (user?.role) {
                UserRole.OWNER -> repository.getPropertiesForOwner(id)
                UserRole.AGENT -> repository.getPropertiesForAgent(id)
                UserRole.ADMIN -> repository.getAllPropertiesWithDetails()
                else -> flowOf(emptyList())
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val archivedProperties: StateFlow<List<PropertyWithDetails>> = combine(_currentUserId, currentUser) { _, user ->
        user
    }.flatMapLatest { user ->
        repository.getArchivedPropertiesForActor(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingProperties: StateFlow<List<PropertyWithDetails>> = repository.getPendingProperties()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myFavorites: StateFlow<List<PropertyWithDetails>> = _currentUserId
        .flatMapLatest { id -> repository.getFavoritesForUser(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val visitRequests: StateFlow<List<VisitRequestWithDetails>> = combine(_currentUserId, currentUser) { id, user ->
        id to (user?.role ?: UserRole.USER)
    }.flatMapLatest { (id, role) ->
        repository.getVisitsWithDetails(id, role)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversations: StateFlow<List<ConversationWithDetails>> = _currentUserId
        .flatMapLatest { id -> repository.getConversationsForUser(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    val activeMessages: StateFlow<List<Message>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId != null) repository.getMessagesForConversation(convId) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<Notification>> = _currentUserId
        .flatMapLatest { id -> repository.getNotificationsForUser(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNotificationsCount: StateFlow<Int> = _currentUserId
        .flatMapLatest { id -> repository.getUnreadNotificationCount(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val allReports: StateFlow<List<ReportWithDetails>> = currentUser
        .flatMapLatest { user ->
            if (user?.role == UserRole.ADMIN) {
                repository.getAllReportsWithDetails()
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val agencyForCurrentAgent: StateFlow<Agency?> = currentUser
        .flatMapLatest { user ->
            val agencyId = user?.agencyId
            if (agencyId != null) repository.getAgencyById(agencyId) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allVisits: StateFlow<List<VisitRequest>> = currentUser
        .flatMapLatest { user ->
            if (user?.role == UserRole.ADMIN) repository.getAllVisits() else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMessages: StateFlow<List<Message>> = currentUser
        .flatMapLatest { user ->
            if (user?.role == UserRole.ADMIN) repository.getAllMessages() else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allInquiries: StateFlow<List<PropertyInquiry>> = currentUser
        .flatMapLatest { user ->
            if (user?.role == UserRole.ADMIN) repository.getAllInquiries() else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inquiriesWithDetails: StateFlow<List<PropertyInquiryWithDetails>> = combine(_currentUserId, currentUser) { id, user ->
        id to (user?.role ?: UserRole.USER)
    }.flatMapLatest { (id, role) ->
        repository.getInquiriesWithDetails(id, role)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminStats: StateFlow<AdminStats> = combine(
        allProperties,
        allUsers,
        allReports,
        allVisits,
        allInquiries
    ) { props, users, reports, visits, inqs ->
        val totalUsers = users.size
        val owners = users.count { it.role == UserRole.OWNER }
        val agents = users.count { it.role == UserRole.AGENT }
        val regular = users.count { it.role == UserRole.USER }
        val admins = users.count { it.role == UserRole.ADMIN }
        val pendingPro = users.count { it.accountStatus == AccountStatus.PENDING_APPROVAL }

        val pending = props.count { it.property.status == PropertyStatus.PENDING }
        val published = props.count { it.property.status == PropertyStatus.PUBLISHED }
        val rejected = props.count { it.property.status == PropertyStatus.REJECTED }
        val rented = props.count { it.property.status == PropertyStatus.RENTED }
        val sold = props.count { it.property.status == PropertyStatus.SOLD }
        val archived = props.count { it.property.status == PropertyStatus.ARCHIVED || it.property.status == PropertyStatus.DRAFT }

        val houses = props.count { it.property.propertyType == PropertyType.HOUSE || it.property.propertyType == PropertyType.VILLA }
        val apartments = props.count { it.property.propertyType == PropertyType.APARTMENT || it.property.propertyType == PropertyType.STUDIO }
        val lands = props.count { it.property.propertyType == PropertyType.LAND }
        val commercial = props.count { it.property.propertyType == PropertyType.COMMERCIAL }

        val forRent = props.count { it.property.transactionType == TransactionType.RENT }
        val forSale = props.count { it.property.transactionType == TransactionType.SALE }

        val views = props.sumOf { it.property.viewCount }
        val visitCount = visits.size
        val rentalInqs = inqs.count { it.inquiryType == InquiryType.RENTAL }
        val purchaseInqs = inqs.count { it.inquiryType == InquiryType.PURCHASE }

        AdminStats(
            totalUsersCount = totalUsers,
            ownersCount = owners,
            agentsCount = agents,
            regularUsersCount = regular,
            adminsCount = admins,
            pendingProAccountsCount = pendingPro,
            totalProperties = props.size,
            housesCount = houses,
            apartmentsCount = apartments,
            landsCount = lands,
            commercialCount = commercial,
            forRentCount = forRent,
            forSaleCount = forSale,
            pendingCount = pending,
            publishedCount = published,
            rejectedCount = rejected,
            rentedCount = rented,
            soldCount = sold,
            archivedCount = archived,
            rentalInquiriesCount = rentalInqs,
            purchaseInquiriesCount = purchaseInqs,
            visitRequestsCount = visitCount,
            rentalAndPurchaseRequestsCount = rentalInqs + purchaseInqs,
            totalReportsCount = reports.count { it.report.status == ReportStatus.PENDING },
            totalViewsCount = views
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AdminStats())

    val ownerStats: StateFlow<OwnerStats> = combine(myProperties, visitRequests, inquiriesWithDetails) { props, visits, inqs ->
        val total = props.size
        val pub = props.count { it.property.status == PropertyStatus.PUBLISHED }
        val pend = props.count { it.property.status == PropertyStatus.PENDING }
        val rej = props.count { it.property.status == PropertyStatus.REJECTED }
        val arch = props.count { it.property.status == PropertyStatus.ARCHIVED }
        val done = props.count { it.property.status == PropertyStatus.RENTED || it.property.status == PropertyStatus.SOLD }
        val views = props.sumOf { it.property.viewCount }
        val pendingVis = visits.count { it.request.status == VisitStatus.PENDING }

        val rentalInqs = inqs.count { it.inquiry.inquiryType == InquiryType.RENTAL }
        val purchaseInqs = inqs.count { it.inquiry.inquiryType == InquiryType.PURCHASE }
        val pendReqs = inqs.count { it.inquiry.status == InquiryStatus.PENDING }
        val accReqs = inqs.count { it.inquiry.status == InquiryStatus.ACCEPTED }
        val rejReqs = inqs.count { it.inquiry.status == InquiryStatus.REJECTED }

        OwnerStats(
            totalProperties = total,
            publishedCount = pub,
            pendingCount = pend,
            rejectedCount = rej,
            archivedCount = arch,
            rentedOrSoldCount = done,
            rentalInquiriesCount = rentalInqs,
            purchaseInquiriesCount = purchaseInqs,
            visitRequestsCount = visits.size,
            pendingRequestsCount = pendReqs,
            acceptedRequestsCount = accReqs,
            rejectedRequestsCount = rejReqs,
            totalViews = views,
            pendingVisitsCount = pendingVis
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OwnerStats())

    val agentStats: StateFlow<AgentStats> = combine(myProperties, visitRequests, inquiriesWithDetails, conversations) { props, visits, inqs, convs ->
        val total = props.size
        val pub = props.count { it.property.status == PropertyStatus.PUBLISHED }
        val pend = props.count { it.property.status == PropertyStatus.PENDING }
        val arch = props.count { it.property.status == PropertyStatus.ARCHIVED }

        val assignedInqs = inqs.size
        val pendingInqs = inqs.count { it.inquiry.status == InquiryStatus.PENDING }
        val processedInqs = inqs.count { it.inquiry.status == InquiryStatus.ACCEPTED || it.inquiry.status == InquiryStatus.REJECTED }

        val schedVis = visits.count { it.request.status == VisitStatus.PENDING || it.request.status == VisitStatus.ACCEPTED }
        val compVis = visits.count { it.request.status == VisitStatus.COMPLETED }
        val cancVis = visits.count { it.request.status == VisitStatus.CANCELLED }
        val pendingVis = visits.count { it.request.status == VisitStatus.PENDING }
        val views = props.sumOf { it.property.viewCount }

        AgentStats(
            managedPropertiesCount = total,
            publishedCount = pub,
            pendingCount = pend,
            archivedCount = arch,
            assignedInquiriesCount = assignedInqs,
            pendingInquiriesCount = pendingInqs,
            processedInquiriesCount = processedInqs,
            scheduledVisitsCount = schedVis,
            completedVisitsCount = compVis,
            cancelledVisitsCount = cancVis,
            pendingVisitsCount = pendingVis,
            activeConversationsCount = convs.size,
            totalViews = views
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AgentStats())

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    fun clearUiMessage() {
        _uiMessage.value = null
    }

    fun navigateToTab(tab: AppTab) {
        if (!_isAuthenticated.value) {
            when (tab) {
                AppTab.HOME, AppTab.SEARCH -> {
                    _currentTab.value = tab
                    _selectedPropertyId.value = null
                }
                AppTab.PROFILE -> {
                    _isGuestMode.value = false
                    _selectedPropertyId.value = null
                }
                AppTab.PUBLISH -> {
                    _showPublishAuthPrompt.value = true
                }
                AppTab.ADMIN -> {

                    viewModelScope.launch {
                        repository.securityDao.insertLog(
                            com.example.data.model.SecurityAuditLog(
                                userId = null,
                                userEmail = null,
                                userRole = "ANONYMOUS",
                                action = "UNAUTHORIZED_ADMIN_NAVIGATION",
                                resource = "/admin",
                                statusCode = 401,
                                details = "Tentative d'accès anonyme à l'espace ADMIN bloquée.",
                                isThreat = true
                            )
                        )
                    }
                    _uiMessage.value = "Accès refusé : vous n'avez pas les autorisations nécessaires."
                    _isGuestMode.value = false
                    _selectedPropertyId.value = null
                    _requestedAuthMode.value = "ADMIN_LOGIN"
                }
                else -> {
                    _pendingAction.value = PendingAction.NavigateToTab(tab)
                    _isGuestMode.value = false
                    _selectedPropertyId.value = null
                    _uiMessage.value = "Connectez-vous pour accéder à cette rubrique."
                }
            }
            return
        }

        val user = currentUser.value

        if (tab == AppTab.ADMIN && user?.role != UserRole.ADMIN) {

            viewModelScope.launch {
                repository.securityDao.insertLog(
                    com.example.data.model.SecurityAuditLog(
                        userId = user?.id,
                        userEmail = user?.email,
                        userRole = user?.role?.name ?: "UNKNOWN",
                        action = "FORBIDDEN_ADMIN_NAVIGATION",
                        resource = "/admin",
                        statusCode = 403,
                        details = "Tentative d'accès non autorisé à l'espace ADMIN avec le rôle ${user?.role?.name}.",
                        isThreat = true
                    )
                )
            }
            _uiMessage.value = "Accès refusé : vous n'avez pas les autorisations nécessaires."

            if (_currentTab.value == AppTab.ADMIN) {
                _currentTab.value = AppTab.HOME
            }
            return
        }
        if (tab == AppTab.MY_PROPERTIES) {
            if (user?.role == UserRole.USER) {
                _uiMessage.value = "L'espace 'Mes biens' est réservé aux propriétaires et agents."
                return
            }
            if ((user?.role == UserRole.OWNER || user?.role == UserRole.AGENT) && !user.isApproved) {
                _uiMessage.value = "Votre compte est en attente de validation par l'administrateur."
                return
            }
        }
        if (tab == AppTab.VISITS && user?.role == UserRole.AGENT && !user.isApproved) {
            _uiMessage.value = "Votre compte est en attente de validation par l'administrateur."
            return
        }

        _currentTab.value = tab
        _selectedPropertyId.value = null
    }

    fun recordUnauthorizedAccessAttempt(resource: String, attemptedRole: String) {
        viewModelScope.launch {
            val user = currentUser.value
            val isUnauth = user == null
            val statusCode = if (isUnauth) 401 else 403
            val role = user?.role?.name ?: attemptedRole
            repository.securityDao.insertLog(
                com.example.data.model.SecurityAuditLog(
                    userId = user?.id,
                    userEmail = user?.email,
                    userRole = role,
                    action = if (isUnauth) "UNAUTHORIZED_DIRECT_ACCESS" else "FORBIDDEN_DIRECT_ACCESS",
                    resource = resource,
                    statusCode = statusCode,
                    details = "Tentative d'accès direct illégitime à $resource bloquée. Rôle: $role.",
                    isThreat = true
                )
            )
        }
    }

    fun setGuestMode(enabled: Boolean) {
        _isGuestMode.value = enabled
        if (enabled) {
            _currentTab.value = AppTab.HOME
            _selectedPropertyId.value = null
        }
    }

    fun setPendingAction(action: PendingAction?) {
        _pendingAction.value = action
    }

    fun clearPendingAction() {
        _pendingAction.value = null
    }

    fun triggerPendingNotice() {
        _uiMessage.value = "Votre compte est en attente de validation par l'administrateur."
    }

    fun dismissRegistrationNotice() {
        _pendingRegistrationNotice.value = null
    }

    fun clearRegistrationSuccess() {
        _registrationSuccess.value = false
    }

    fun requestAuth(mode: String = "LOGIN") {
        _isGuestMode.value = false
        _requestedAuthMode.value = mode
    }

    fun clearRequestedAuthMode() {
        _requestedAuthMode.value = null
    }

    fun clearAutoOpenDialogs() {
        _autoOpenVisitDialog.value = null
        _autoOpenRentOrBuyDialog.value = null
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            val result = authRepository.login(LoginRequest(email = email, password = password))
            result.onSuccess { authResult ->
                _selectedPropertyId.value = null
                _activeConversationId.value = null
                _editingProperty.value = null
                _editingPropertyImages.value = emptyList()
                _currentUserId.value = authResult.user.id
                _isAuthenticated.value = true
                _isGuestMode.value = false

                val pending = _pendingAction.value
                if (pending != null) {
                    _pendingAction.value = null
                    handlePendingAction(pending, authResult.user)
                } else {
                    _currentTab.value = when (authResult.user.role) {

                        UserRole.ADMIN -> AppTab.HOME
                        UserRole.OWNER, UserRole.AGENT -> {
                            if (authResult.user.isApproved) AppTab.MY_PROPERTIES else AppTab.HOME
                        }
                        UserRole.USER -> AppTab.HOME
                    }
                }

                if (!authResult.user.isApproved && (authResult.user.role == UserRole.OWNER || authResult.user.role == UserRole.AGENT)) {
                    _uiMessage.value = "Votre compte est en attente de validation par l'administrateur."
                } else if (authResult.user.role == UserRole.ADMIN) {
                    _uiMessage.value = "Bienvenue Administrateur ${authResult.user.firstName} ! Vous pouvez accéder au dashboard via l'onglet dédié."
                } else {
                    _uiMessage.value = "Bienvenue ${authResult.user.firstName} !"
                }
                syncNow()
            }.onFailure { err ->
                _authError.value = err.message ?: "Échec de connexion"
            }
            _authLoading.value = false
        }
    }

    fun loginAsAdmin(email: String, password: String) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            val result = authRepository.login(LoginRequest(email = email.trim(), password = password))
            result.onSuccess { authResult ->

                if (authResult.user.role != UserRole.ADMIN) {
                    authRepository.logout()
                    _currentUserId.value = 0L
                    _isAuthenticated.value = false
                    _authError.value = "Accès refusé : Ce compte (${authResult.user.email}) ne dispose pas des privilèges administrateur requis."
                } else {
                    _selectedPropertyId.value = null
                    _activeConversationId.value = null
                    _editingProperty.value = null
                    _editingPropertyImages.value = emptyList()
                    _currentUserId.value = authResult.user.id
                    _isAuthenticated.value = true
                    _isGuestMode.value = false
                    _currentTab.value = AppTab.ADMIN
                    _uiMessage.value = "Session administrateur ouverte avec succès."
                    syncNow()
                }
            }.onFailure { err ->
                _authError.value = err.message ?: "Identifiants administrateur incorrects."
            }
            _authLoading.value = false
        }
    }

    fun requestPasswordReset(email: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = authRepository.requestPasswordReset(email)
            result.onSuccess { msg ->
                _uiMessage.value = msg
                onResult(true, msg)
            }.onFailure { err ->
                val errorMsg = err.message ?: "Échec de la demande de réinitialisation"
                _uiMessage.value = errorMsg
                onResult(false, errorMsg)
            }
        }
    }

    fun resetPassword(
        email: String,
        newPassword: String,
        resetCode: String = "",
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val result = authRepository.resetPassword(email, newPassword, resetCode)
            result.onSuccess {
                val msg = "Mot de passe réinitialisé avec succès ! Vous pouvez maintenant vous connecter."
                _uiMessage.value = msg
                onResult(true, msg)
            }.onFailure { err ->
                val errorMsg = err.message ?: "Impossible de réinitialiser le mot de passe."
                _uiMessage.value = errorMsg
                onResult(false, errorMsg)
            }
        }
    }

    fun syncFcmToken() {
        viewModelScope.launch {
            authRepository.syncFcmToken()
        }
    }

    fun onNetworkAvailable() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { authRepository.flushPendingFcmRevocation() }
            if (_isAuthenticated.value) {
                runCatching { authRepository.syncFcmToken() }
            }
        }
    }

    fun requestEmailVerification(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        val email = currentUser.value?.email
        viewModelScope.launch {
            val result = authRepository.requestEmailVerification(email)
            result.onSuccess { msg ->
                _uiMessage.value = msg
                onResult(true, msg)
            }.onFailure { err ->
                val msg = err.message ?: "Erreur lors de l'envoi du code de vérification."
                _uiMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun confirmEmailVerification(code: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        val email = currentUser.value?.email
        if (email.isNullOrBlank()) {
            onResult(false, "Aucun utilisateur connecté.")
            return
        }
        viewModelScope.launch {
            val result = authRepository.confirmEmailVerification(email, code)
            result.onSuccess { msg ->
                _uiMessage.value = msg
                onResult(true, msg)
            }.onFailure { err ->
                val msg = err.message ?: "Code OTP invalide ou expiré."
                _uiMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun register(firstName: String, lastName: String, email: String, phone: String, password: String, role: UserRole) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            val result = authRepository.register(
                RegisterRequest(
                    firstName = firstName,
                    lastName = lastName,
                    email = email,
                    phone = phone,
                    password = password,
                    role = role
                )
            )
            result.onSuccess { createdUser ->

                _registrationSuccess.value = true
                _uiMessage.value = when (createdUser.role) {
                    UserRole.USER -> "Compte créé avec succès ! Vous pouvez maintenant vous connecter directement avec vos identifiants."
                    UserRole.OWNER -> "Inscription enregistrée avec succès ! Votre compte propriétaire est créé et sera validé par l'administrateur sous peu."
                    UserRole.AGENT -> "Inscription enregistrée avec succès ! Votre compte agent immobilier est créé et sera validé par l'administrateur sous peu."
                    else -> "Compte créé avec succès ! Veuillez vous connecter."
                }
            }.onFailure { err ->
                _authError.value = err.message ?: "Échec d'inscription"
            }
            _authLoading.value = false
        }
    }

    private fun handlePendingAction(action: PendingAction, user: User) {
        when (action) {
            is PendingAction.OpenProperty -> {
                openPropertyDetail(action.propertyId)
            }
            is PendingAction.ToggleFavorite -> {
                openPropertyDetail(action.propertyId)
                toggleFavorite(action.propertyId)
                _uiMessage.value = "Bien ajouté aux favoris !"
            }
            is PendingAction.ContactOwner -> {
                openPropertyDetail(action.propertyId)
                startConversationWithPropertyOwner(action.propertyId, action.targetUser)
            }
            is PendingAction.RequestVisit -> {
                openPropertyDetail(action.propertyId)
                _autoOpenVisitDialog.value = action.propertyId
            }
            is PendingAction.RentOrBuy -> {
                openPropertyDetail(action.propertyId)
                _autoOpenRentOrBuyDialog.value = action.propertyId
            }
            is PendingAction.NavigateToTab -> {
                if (action.tab == AppTab.ADMIN && user.role != UserRole.ADMIN) {
                    _uiMessage.value = "Accès refusé : espace réservé aux administrateurs."
                    _currentTab.value = AppTab.HOME
                } else if ((action.tab == AppTab.MY_PROPERTIES || action.tab == AppTab.PUBLISH) &&
                    (user.role == UserRole.USER || !user.isApproved)) {
                    if (user.role == UserRole.USER) {
                        _uiMessage.value = "L'espace publication est réservé aux propriétaires et agents."
                    } else {
                        _uiMessage.value = "Votre compte est en attente de validation par l'administrateur."
                    }
                    _currentTab.value = AppTab.HOME
                } else {
                    _currentTab.value = action.tab
                }
            }
        }
    }

    fun submitRentalOrPurchaseApplication(
        propertyId: Long,
        transactionType: TransactionType,
        proposedPrice: Double,
        desiredDateOrFinancing: String,
        applicantMessage: String
    ) {
        val user = currentUser.value
        if (user == null || !_isAuthenticated.value) {
            _uiMessage.value = "Veuillez vous connecter pour soumettre votre demande."
            return
        }
        viewModelScope.launch {
            val prop = repository.getPropertyByIdSync(propertyId)
            val recipientId = prop?.managedByAgentId ?: prop?.ownerId
            val actionName = if (transactionType == TransactionType.RENT) "Dossier de location" else "Offre d'achat"
            val inquiryType = if (transactionType == TransactionType.RENT) InquiryType.RENTAL else InquiryType.PURCHASE
            val body = if (transactionType == TransactionType.RENT) {
                "Bonjour,\nJe vous transmets ma candidature officielle de location pour ce bien immobilier :\n- Date souhaitée d'entrée : $desiredDateOrFinancing\n- Loyer proposé : ${com.example.util.CurrencyFormatter.formatRent(proposedPrice)}\n- Notes du candidat : $applicantMessage\n\nCoordonnées du candidat : ${user.fullName} (${user.email}, ${user.phone})"
            } else {
                "Bonjour,\nJe vous transmets mon offre d'achat officielle pour ce bien immobilier :\n- Montant proposé : ${com.example.util.CurrencyFormatter.formatSale(proposedPrice)}\n- Plan de financement : $desiredDateOrFinancing\n- Notes de l'acquéreur : $applicantMessage\n\nCoordonnées de l'acquéreur : ${user.fullName} (${user.email}, ${user.phone})"
            }

            val inquiryMessage = buildString {
                if (desiredDateOrFinancing.isNotBlank()) {
                    append(if (transactionType == TransactionType.RENT) "Entrée souhaitée : " else "Financement : ")
                    append(desiredDateOrFinancing.trim())
                    append(" • ")
                }
                append(applicantMessage.trim().ifBlank { "Dossier transmis via l'application" })
            }

            val inquiryResult = repository.createInquiry(
                userId = user.id,
                propertyId = propertyId,
                inquiryType = inquiryType,
                applicantName = user.fullName,
                applicantEmail = user.email,
                applicantPhone = user.phone,
                message = inquiryMessage,
                proposedPrice = proposedPrice.takeIf { it > 0.0 }
            )
            if (inquiryResult.isFailure) {
                _uiMessage.value = inquiryResult.exceptionOrNull()?.message
                    ?: "Impossible d'enregistrer votre demande."
                return@launch
            }

            if (recipientId != null && recipientId != user.id) {
                runCatching {
                    val convId = repository.getOrCreateConversation(user.id, propertyId, recipientId)
                    repository.sendMessage(convId, user.id, body)
                }
            }
            _uiMessage.value = "$actionName enregistré(e) et transmis(e) avec succès !"
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _currentUserId.value = 0L
            _isAuthenticated.value = false
            _isGuestMode.value = false
            _currentTab.value = AppTab.HOME
            _selectedPropertyId.value = null
            _activeConversationId.value = null
            _editingProperty.value = null
            _editingPropertyImages.value = emptyList()
            _pendingAction.value = null
            _uiMessage.value = "Déconnexion réussie."
        }
    }

    fun approveUser(targetUserId: Long) {
        viewModelScope.launch {
            val token = authRepository.getAccessToken()
            val result = repository.approveUser(_currentUserId.value, targetUserId, token = token)
            result.onSuccess {
                _uiMessage.value = "Compte validé et autorisé avec succès !"
            }.onFailure { err ->
                _uiMessage.value = err.message ?: "Erreur de validation"
            }
        }
    }

    fun rejectUser(targetUserId: Long) {
        viewModelScope.launch {
            val token = authRepository.getAccessToken()
            val result = repository.rejectUser(_currentUserId.value, targetUserId, token = token)
            result.onSuccess {
                _uiMessage.value = "Compte refusé."
            }.onFailure { err ->
                _uiMessage.value = err.message ?: "Erreur lors du refus"
            }
        }
    }

    fun updateUserProfile(firstName: String, lastName: String, phone: String, bio: String) {
        viewModelScope.launch {
            val result = repository.updateUserProfile(_currentUserId.value, firstName, lastName, phone, bio)
            result.onSuccess {
                _uiMessage.value = "Profil mis à jour avec succès !"
            }.onFailure { err ->
                _uiMessage.value = err.message ?: "Erreur lors de la mise à jour"
            }
        }
    }

    fun uploadProfilePhoto(uri: Uri, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            _isUploadingPhoto.value = true
            _photoUploadError.value = null
            try {
                val contentResolver = context.contentResolver
                val mimeType = contentResolver.getType(uri)
                if (mimeType == null || !mimeType.startsWith("image/")) {
                    _photoUploadError.value = "Veuillez sélectionner un fichier image valide (JPG, PNG, WebP)."
                    _isUploadingPhoto.value = false
                    return@launch
                }

                val inputStream = contentResolver.openInputStream(uri)
                    ?: throw IOException("Impossible de lire l'image sélectionnée.")

                val bytes = inputStream.use { it.readBytes() }
                if (bytes.size > 10 * 1024 * 1024) {
                    _photoUploadError.value = "L'image ne doit pas dépasser 10 Mo."
                    _isUploadingPhoto.value = false
                    return@launch
                }

                val profileDir = File(context.filesDir, "profile_pictures")
                if (!profileDir.exists()) {
                    profileDir.mkdirs()
                }
                val targetFile = File(profileDir, "avatar_${_currentUserId.value}_${System.currentTimeMillis()}.jpg")
                targetFile.writeBytes(bytes)

                val photoUrl = "file://${targetFile.absolutePath}"
                val updateResult = authRepository.uploadProfilePhotoBytes(
                    userId = _currentUserId.value,
                    fileName = targetFile.name,
                    bytes = bytes,
                    localFallbackUrl = photoUrl
                )
                updateResult.onSuccess {
                    _uiMessage.value = "Photo de profil enregistrée avec succès !"
                }.onFailure {
                    _photoUploadError.value = it.message ?: "Erreur lors de l'enregistrement de la photo en base."
                }
            } catch (e: Exception) {
                _photoUploadError.value = e.message ?: "Erreur lors de l'import de l'image."
            } finally {
                _isUploadingPhoto.value = false
            }
        }
    }

    fun removeProfilePhoto() {
        viewModelScope.launch {
            val result = authRepository.updateUserPhoto(_currentUserId.value, "")
            result.onSuccess {
                _uiMessage.value = "Photo de profil supprimée."
            }
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun openPropertyDetail(propertyId: Long) {
        _selectedPropertyId.value = propertyId
        viewModelScope.launch {
            repository.recordPropertyView(propertyId, _currentUserId.value)
        }
    }

    fun closePropertyDetail() {
        _selectedPropertyId.value = null
    }

    fun focusPropertyOnMap(propertyId: Long) {
        _selectedPropertyId.value = null
        _mapFocusedPropertyId.value = propertyId
        _searchDisplayMode.value = SearchDisplayMode.MAP
        _currentTab.value = AppTab.SEARCH
    }

    fun clearMapFocusedProperty() {
        _mapFocusedPropertyId.value = null
    }

    fun startEditingProperty(property: Property) {
        val user = currentUser.value
        if (user?.role == UserRole.USER) {
            _uiMessage.value = "Non autorisé pour un compte USER."
            return
        }
        if (user?.role == UserRole.OWNER && property.ownerId != user.id) {
            _uiMessage.value = "Vous ne pouvez modifier que vos propres logements !"
            return
        }
        _editingProperty.value = property
        _editingPropertyImages.value = emptyList()
        viewModelScope.launch {
            val imgs = repository.getPropertyImages(property.id)
            _editingPropertyImages.value = imgs.map { it.imageUrl }
        }
        _currentTab.value = AppTab.PUBLISH
    }

    fun cancelEditingProperty() {
        _editingProperty.value = null
        _editingPropertyImages.value = emptyList()
    }

    fun importPropertyImages(context: Context, uris: List<Uri>, onImagesImported: (List<String>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            _isUploadingPhoto.value = true
            _photoUploadError.value = null
            try {
                val propertyImagesDir = File(context.filesDir, "property_images")
                if (!propertyImagesDir.exists()) {
                    propertyImagesDir.mkdirs()
                }

                val savedPaths = mutableListOf<String>()
                for (uri in uris) {
                    val inputStream = context.contentResolver.openInputStream(uri) ?: continue
                    val bytes = inputStream.use { it.readBytes() }
                    if (bytes.size > 15 * 1024 * 1024) {
                        continue
                    }
                    val fileName = "prop_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}.jpg"
                    val uploadedUrl = repository.uploadPropertyMediaBytes(fileName, bytes).getOrNull()
                    if (!uploadedUrl.isNullOrBlank()) {
                        savedPaths.add(uploadedUrl)
                    } else {
                        val targetFile = File(propertyImagesDir, fileName)
                        targetFile.writeBytes(bytes)
                        savedPaths.add("file://${targetFile.absolutePath}")
                    }
                }
                if (savedPaths.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        onImagesImported(savedPaths)
                    }
                }
            } catch (e: Exception) {
                _photoUploadError.value = "Erreur lors de l'import des images : ${e.message}"
            } finally {
                _isUploadingPhoto.value = false
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchFilter.value = _searchFilter.value.copy(query = query)
    }

    fun selectLocationSuggestion(suggestion: LocationSuggestion) {
        val current = _searchFilter.value
        _searchFilter.value = when (suggestion.level) {
            LocationLevel.COMMUNE -> current.copy(
                query = "",
                commune = suggestion.value,
                fokontany = null,
                quartier = null
            )
            LocationLevel.FOKONTANY -> current.copy(
                query = "",
                commune = suggestion.commune.ifBlank { current.commune },
                fokontany = suggestion.value,
                quartier = null
            )
            LocationLevel.QUARTIER -> current.copy(
                query = "",
                commune = suggestion.commune.ifBlank { current.commune },
                fokontany = suggestion.fokontany.ifBlank { current.fokontany },
                quartier = suggestion.value
            )
        }
    }

    fun selectCommune(commune: String?) {
        _searchFilter.value = _searchFilter.value.copy(
            query = "",
            commune = commune?.takeIf { it.isNotBlank() },
            fokontany = null,
            quartier = null
        )
    }

    fun selectFokontany(fokontany: String?) {
        _searchFilter.value = _searchFilter.value.copy(
            query = "",
            fokontany = fokontany?.takeIf { it.isNotBlank() },
            quartier = null
        )
    }

    fun selectQuartier(quartier: String?) {
        _searchFilter.value = _searchFilter.value.copy(
            query = "",
            quartier = quartier?.takeIf { it.isNotBlank() }
        )
    }

    fun clearLocationFilters() {
        _searchFilter.value = _searchFilter.value.copy(
            query = "",
            commune = null,
            fokontany = null,
            quartier = null
        )
    }

    fun searchByCityOrKeyword(query: String) {
        updateSearchQuery(query)
    }

    fun filterByCityOrKeyword(query: String) {
        updateSearchQuery(query)
    }

    fun onSearchQueryChanged(query: String) {
        updateSearchQuery(query)
    }

    fun updateCategory(category: PropertyCategory) {
        _searchFilter.value = _searchFilter.value.copy(category = category)
    }

    fun updateAvailability(availability: AvailabilityFilter) {
        val safeAvailability = if (availability in AvailabilityFilter.publicFilters) {
            availability
        } else {
            AvailabilityFilter.AVAILABLE
        }
        _searchFilter.value = _searchFilter.value.copy(availability = safeAvailability)
    }

    fun updatePropertyType(type: PropertyType?) {
        _searchFilter.value = _searchFilter.value.copy(propertyType = type)
    }

    fun updateTransactionType(transaction: TransactionType?) {
        _searchFilter.value = _searchFilter.value.copy(transactionType = transaction)
    }

    fun updateMaxPrice(maxPrice: Double?) {
        _searchFilter.value = _searchFilter.value.copy(maxPrice = maxPrice)
    }

    fun applySearchFilter(filter: SearchFilter) {
        val safeAvailability = if (filter.availability in AvailabilityFilter.publicFilters) {
            filter.availability
        } else {
            AvailabilityFilter.AVAILABLE
        }
        _searchFilter.value = filter.copy(availability = safeAvailability, status = null)
    }

    fun searchByGeoBoundingBox(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double,
        zoneLabel: String? = "Zone sélectionnée sur la carte"
    ) {
        _searchFilter.value = _searchFilter.value.copy(
            minLat = minLat,
            maxLat = maxLat,
            minLon = minLon,
            maxLon = maxLon,
            geoZoneLabel = zoneLabel
        )
    }

    fun clearGeoFilter() {
        _searchFilter.value = _searchFilter.value.copy(
            minLat = null,
            maxLat = null,
            minLon = null,
            maxLon = null,
            geoZoneLabel = null
        )
    }

    fun clearSearchFilters() {
        _searchFilter.value = SearchFilter()
    }

    fun setSearchDisplayMode(mode: SearchDisplayMode) {
        _searchDisplayMode.value = mode
    }

    fun toggleFavorite(propertyId: Long) {
        viewModelScope.launch {
            repository.toggleFavorite(_currentUserId.value, propertyId)
        }
    }

    fun requestVisit(propertyId: Long, date: String, time: String, message: String) {
        viewModelScope.launch {
            val result = repository.requestVisit(_currentUserId.value, propertyId, date, time, message)
            result.onSuccess {
                _uiMessage.value = "Demande de visite transmise avec succès !"
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur lors de la demande de visite"
            }
        }
    }

    fun updateVisitStatus(requestId: Long, status: VisitStatus, reasonOrNotes: String = "") {
        viewModelScope.launch {
            val result = repository.updateVisitStatus(_currentUserId.value, requestId, status, reasonOrNotes)
            result.onSuccess {
                _uiMessage.value = "Statut de la visite mis à jour : ${status.label}"
            }.onFailure {
                _uiMessage.value = it.message ?: "Impossible de modifier la visite"
            }
        }
    }

    fun rescheduleVisit(requestId: Long, newDate: String, newTime: String) {
        viewModelScope.launch {
            val result = repository.rescheduleVisit(_currentUserId.value, requestId, newDate, newTime)
            result.onSuccess {
                _uiMessage.value = "Visite reportée au $newDate à $newTime."
            }.onFailure {
                _uiMessage.value = it.message ?: "Impossible de reporter cette visite"
            }
        }
    }

    fun startConversationWithPropertyOwner(propertyId: Long, recipientUser: User) {
        viewModelScope.launch {
            try {
                val convId = repository.getOrCreateConversation(_currentUserId.value, propertyId, recipientUser.id)
                _activeConversationId.value = convId
                _currentTab.value = AppTab.MESSAGES
                _selectedPropertyId.value = null
            } catch (e: Exception) {
                _uiMessage.value = e.message ?: "Impossible de démarrer la discussion."
            }
        }
    }

    fun openConversation(conversationId: Long) {
        _activeConversationId.value = conversationId
        viewModelScope.launch {
            repository.markMessagesAsRead(conversationId, _currentUserId.value)
        }
    }

    fun closeConversation() {
        _activeConversationId.value = null
    }

    fun sendMessage(content: String) {
        val convId = _activeConversationId.value ?: return
        if (content.isBlank()) return
        viewModelScope.launch {
            try {
                repository.sendMessage(convId, _currentUserId.value, content.trim())
            } catch (e: Exception) {
                _uiMessage.value = e.message ?: "Impossible d'envoyer le message."
            }
        }
    }

    fun editMessage(messageId: Long, newContent: String) {
        val trimmed = newContent.trim()
        if (trimmed.isBlank()) {
            _uiMessage.value = "Le message ne peut pas être vide."
            return
        }
        viewModelScope.launch {
            val result = repository.editMessage(messageId, _currentUserId.value, trimmed)
            result.onSuccess {
                _uiMessage.value = "Message modifié avec succès."
            }.onFailure { err ->
                _uiMessage.value = err.message ?: "Impossible de modifier le message."
            }
        }
    }

    fun deleteMessage(messageId: Long) {
        viewModelScope.launch {
            val result = repository.deleteMessage(messageId, _currentUserId.value)
            result.onSuccess {
                _uiMessage.value = "Message supprimé avec succès."
            }.onFailure { err ->
                _uiMessage.value = err.message ?: "Impossible de supprimer le message."
            }
        }
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId, _currentUserId.value)
                .onSuccess {
                    if (_activeConversationId.value == conversationId) {
                        _activeConversationId.value = null
                    }
                    _uiMessage.value = "Discussion supprimée avec succès."
                }
                .onFailure { err ->
                    _uiMessage.value = err.message ?: "Suppression de la discussion refusée."
                }
        }
    }

    fun markNotificationRead(id: Long) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead(_currentUserId.value)
        }
    }

    fun reportProperty(propertyId: Long, reason: String, description: String) {
        viewModelScope.launch {
            runCatching {
                repository.createReport(_currentUserId.value, propertyId, reason, description)
            }.onSuccess {
                _uiMessage.value = "Bien signalé aux administrateurs. Merci pour votre vigilance."
            }.onFailure { err ->
                _uiMessage.value = err.message ?: "Impossible d'envoyer le signalement."
            }
        }
    }

    fun publishProperty(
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
    ) {
        viewModelScope.launch {
            val result = repository.createProperty(
                userId = _currentUserId.value,
                title = title,
                description = description,
                price = price,
                propertyType = propertyType,
                transactionType = transactionType,
                address = address,
                city = city,
                district = district,
                commune = commune,
                fokontany = fokontany,
                quartier = quartier,
                region = region,
                adminDistrict = adminDistrict,
                latitude = latitude,
                longitude = longitude,
                area = area,
                bedrooms = bedrooms,
                bathrooms = bathrooms,
                rooms = rooms,
                floor = floor,
                parking = parking,
                images = images,
                primaryImageIndex = primaryImageIndex,
                submitForValidation = submitForValidation,
                ownerId = ownerId
            )
            result.onSuccess { propId ->
                val user = currentUser.value
                val isSynced = repository.isPropertySynced(propId)
                val isDirectlyPublished = user?.role == UserRole.ADMIN || (user?.isApproved == true && submitForValidation)
                _uiMessage.value = when {
                    !submitForValidation -> "Annonce enregistrée en tant que brouillon !"
                    !isSynced -> "Annonce enregistrée localement (en attente de synchronisation serveur)."
                    isDirectlyPublished -> "Annonce publiée avec succès ! Elle est immédiatement visible en ligne."
                    else -> "Annonce créée et soumise pour validation par les administrateurs !"
                }
                _currentTab.value = when (user?.role) {
                    UserRole.OWNER, UserRole.AGENT -> AppTab.MY_PROPERTIES
                    UserRole.ADMIN -> AppTab.ADMIN
                    else -> AppTab.HOME
                }
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur de publication"
            }
        }
    }

    fun saveEditedProperty(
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
    ) {
        viewModelScope.launch {
            val result = repository.updateProperty(
                userId = _currentUserId.value,
                propertyId = propertyId,
                title = title,
                description = description,
                price = price,
                propertyType = propertyType,
                transactionType = transactionType,
                address = address,
                city = city,
                district = district,
                commune = commune,
                fokontany = fokontany,
                quartier = quartier,
                region = region,
                adminDistrict = adminDistrict,
                latitude = latitude,
                longitude = longitude,
                area = area,
                bedrooms = bedrooms,
                bathrooms = bathrooms,
                rooms = rooms,
                floor = floor,
                parking = parking,
                images = images,
                primaryImageIndex = primaryImageIndex,
                submitForValidation = submitForValidation
            )
            result.onSuccess {
                _uiMessage.value = "Modifications enregistrées avec succès !"
                _editingProperty.value = null
                _editingPropertyImages.value = emptyList()
                val userRole = currentUser.value?.role
                _currentTab.value = if (userRole == UserRole.ADMIN) AppTab.ADMIN else AppTab.MY_PROPERTIES
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur lors de la mise à jour"
            }
        }
    }

    fun updatePropertyStatus(propertyId: Long, newStatus: PropertyStatus, rejectionReason: String? = null) {
        viewModelScope.launch {
            val result = repository.updatePropertyStatus(_currentUserId.value, propertyId, newStatus, rejectionReason)
            result.onSuccess {
                _uiMessage.value = when (newStatus) {
                    PropertyStatus.PUBLISHED -> "Annonce approuvée et publiée avec succès !"
                    PropertyStatus.REJECTED -> "Annonce refusée. Le motif a été transmis au propriétaire."
                    PropertyStatus.PENDING -> "Annonce soumise pour validation par les administrateurs."
                    else -> "Statut mis à jour : ${newStatus.label}"
                }
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur de changement de statut"
            }
        }
    }

    fun markPropertyAsSold(
        propertyId: Long,
        finalPrice: Double? = null,
        transactionDate: Long? = null,
        reason: String? = null
    ) {
        viewModelScope.launch {
            val result = repository.markPropertyAsSold(
                userId = _currentUserId.value,
                propertyId = propertyId,
                finalPrice = finalPrice,
                transactionDate = transactionDate,
                reason = reason
            )
            result.onSuccess {
                _uiMessage.value = "Bien marqué comme vendu, retiré des recherches publiques et déplacé dans les Archives."
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur lors de la finalisation de la vente"
            }
        }
    }

    fun markPropertyAsRented(
        propertyId: Long,
        finalPrice: Double? = null,
        transactionDate: Long? = null,
        reason: String? = null
    ) {
        viewModelScope.launch {
            val result = repository.markPropertyAsRented(
                userId = _currentUserId.value,
                propertyId = propertyId,
                finalPrice = finalPrice,
                transactionDate = transactionDate,
                reason = reason
            )
            result.onSuccess {
                _uiMessage.value = "Bien marqué comme loué, retiré des recherches publiques et déplacé dans les Archives."
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur lors de la finalisation de la location"
            }
        }
    }

    fun archivePropertyManually(propertyId: Long, reason: String? = null) {
        viewModelScope.launch {
            val result = repository.archivePropertyManually(
                userId = _currentUserId.value,
                propertyId = propertyId,
                reason = reason
            )
            result.onSuccess {
                _uiMessage.value = "Annonce archivée manuellement et retirée de l'affichage public."
            }.onFailure {
                _uiMessage.value = it.message ?: "Impossible d'archiver l'annonce"
            }
        }
    }

    fun reactivateProperty(
        propertyId: Long,
        confirmEndOfRental: Boolean = false,
        confirmAvailabilityChecked: Boolean = false,
        verificationNote: String = ""
    ) {
        viewModelScope.launch {
            val result = repository.reactivateProperty(
                userId = _currentUserId.value,
                propertyId = propertyId,
                confirmEndOfRental = confirmEndOfRental,
                confirmAvailabilityChecked = confirmAvailabilityChecked,
                verificationNote = verificationNote
            )
            result.onSuccess { updated ->
                _uiMessage.value = if (updated.status == PropertyStatus.PUBLISHED) {
                    "Annonce réactivée et remise en ligne avec succès !"
                } else {
                    "Annonce réactivée et transmise à l'administrateur pour validation."
                }
            }.onFailure {
                _uiMessage.value = it.message ?: "Réactivation impossible"
            }
        }
    }

    fun finalizeSale(propertyId: Long) = markPropertyAsSold(propertyId)

    fun finalizeRental(propertyId: Long) = markPropertyAsRented(propertyId)

    fun reopenProperty(propertyId: Long) = reactivateProperty(
        propertyId = propertyId,
        confirmEndOfRental = true,
        confirmAvailabilityChecked = true
    )

    fun deleteProperty(propertyId: Long) {
        viewModelScope.launch {
            val result = repository.deleteProperty(_currentUserId.value, propertyId)
            result.onSuccess {
                _uiMessage.value = "Annonce supprimée."
                if (_selectedPropertyId.value == propertyId) {
                    _selectedPropertyId.value = null
                }
            }.onFailure {
                _uiMessage.value = it.message ?: "Impossible de supprimer ce bien"
            }
        }
    }

    fun resolveReport(reportId: Long, status: ReportStatus) {
        viewModelScope.launch {
            val token = authRepository.getAccessToken()
            val result = repository.resolveReport(_currentUserId.value, reportId, status, token = token)
            result.onSuccess {
                _uiMessage.value = "Signalement traité (${status.label})"
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur"
            }
        }
    }

    fun toggleUserVerification(targetUserId: Long) {
        viewModelScope.launch {
            val token = authRepository.getAccessToken()
            val result = repository.toggleUserVerification(_currentUserId.value, targetUserId, token = token)
            result.onSuccess {
                _uiMessage.value = "Statut de vérification utilisateur modifié"
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur"
            }
        }
    }

    fun toggleUserSuspension(targetUserId: Long) {
        viewModelScope.launch {
            val token = authRepository.getAccessToken()
            val result = repository.toggleUserSuspension(_currentUserId.value, targetUserId, token = token)
            result.onSuccess {
                _uiMessage.value = "Statut de suspension de l'utilisateur mis à jour"
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur"
            }
        }
    }

    fun updateUserRole(targetUserId: Long, newRole: UserRole) {
        viewModelScope.launch {
            val token = authRepository.getAccessToken()
            val result = repository.updateUserRole(_currentUserId.value, targetUserId, newRole, token = token)
            result.onSuccess {
                _uiMessage.value = "Rôle mis à jour : ${newRole.name}"
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur"
            }
        }
    }

    fun deleteUser(targetUserId: Long) {
        viewModelScope.launch {
            val token = authRepository.getAccessToken()
            val result = repository.deleteUser(_currentUserId.value, targetUserId, token = token)
            result.onSuccess {
                _uiMessage.value = "Utilisateur supprimé de la base de données"
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur"
            }
        }
    }

    fun adminDeleteReportedProperty(reportId: Long, propertyId: Long) {
        viewModelScope.launch {
            val token = authRepository.getAccessToken()
            val result = repository.adminDeleteReportedProperty(_currentUserId.value, reportId, propertyId, token = token)
            result.onSuccess {
                _uiMessage.value = "Bien supprimé et signalement résolu !"
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur"
            }
        }
    }

    fun submitInquiry(
        propertyId: Long,
        inquiryType: InquiryType,
        applicantName: String,
        applicantEmail: String,
        applicantPhone: String,
        message: String,
        proposedPrice: Double? = null,
        monthlyIncome: Double? = null,
        guarantorAvailable: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.createInquiry(
                userId = _currentUserId.value,
                propertyId = propertyId,
                inquiryType = inquiryType,
                applicantName = applicantName,
                applicantEmail = applicantEmail,
                applicantPhone = applicantPhone,
                message = message,
                proposedPrice = proposedPrice,
                monthlyIncome = monthlyIncome,
                guarantorAvailable = guarantorAvailable
            )
            result.onSuccess {
                _uiMessage.value = "Votre demande a été transmise avec succès !"
                onSuccess()
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur lors de l'envoi de la demande"
            }
        }
    }

    fun updateInquiryStatus(inquiryId: Long, status: InquiryStatus, reason: String? = null) {
        viewModelScope.launch {
            val result = repository.updateInquiryStatus(_currentUserId.value, inquiryId, status, reason)
            result.onSuccess {
                _uiMessage.value = "Demande mise à jour : ${status.label}"
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur de mise à jour de la demande"
            }
        }
    }

    fun deleteInquiry(inquiryId: Long) {
        viewModelScope.launch {
            val result = repository.deleteInquiry(_currentUserId.value, inquiryId)
            result.onSuccess {
                _uiMessage.value = "Demande supprimée."
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur de suppression"
            }
        }
    }

    fun archiveProperty(propertyId: Long, reason: String? = null) = archivePropertyManually(propertyId, reason)

    fun adminCreateUser(
        firstName: String,
        lastName: String,
        email: String,
        phone: String,
        role: UserRole,
        agencyId: Long? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val token = authRepository.getAccessToken()
            val result = repository.adminCreateUser(
                adminId = _currentUserId.value,
                firstName = firstName,
                lastName = lastName,
                email = email,
                phone = phone,
                role = role,
                agencyId = agencyId,
                token = token
            )
            result.onSuccess {
                _uiMessage.value = "Utilisateur $firstName $lastName créé avec succès."
                onSuccess()
            }.onFailure {
                _uiMessage.value = it.message ?: "Erreur lors de la création de l'utilisateur"
            }
        }
    }

    private val _comparedPropertyIds = MutableStateFlow<Set<Long>>(emptySet())
    val comparedPropertyIds: StateFlow<Set<Long>> = _comparedPropertyIds.asStateFlow()

    val comparedProperties: StateFlow<List<PropertyWithDetails>> = combine(
        allProperties,
        _comparedPropertyIds
    ) { properties, ids ->
        properties.filter { it.property.id in ids }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val comparedPropertiesLegalStatus: StateFlow<Map<Long, DocumentVerificationStatus>> = _comparedPropertyIds
        .flatMapLatest { ids ->
            if (ids.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(
                    ids.map { propId ->
                        repository.legalDossierRepository.getPublicSummaryForProperty(propId)
                            .map { summary -> propId to summary?.overallStatus }
                    }
                ) { pairs ->
                    pairs.mapNotNull { (id, status) -> status?.let { id to it } }.toMap()
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _showComparatorDialog = MutableStateFlow(false)
    val showComparatorDialog: StateFlow<Boolean> = _showComparatorDialog.asStateFlow()

    fun openComparator() {
        if (_comparedPropertyIds.value.isNotEmpty()) {
            _showComparatorDialog.value = true
        } else {
            _uiMessage.value = "Sélectionnez au moins un bien pour afficher le comparateur."
        }
    }

    fun closeComparator() {
        _showComparatorDialog.value = false
    }

    fun toggleCompareProperty(propertyId: Long) {
        val current = _comparedPropertyIds.value.toMutableSet()
        if (current.contains(propertyId)) {
            current.remove(propertyId)
            _uiMessage.value = "Bien retiré du comparateur."
        } else {
            if (current.size >= 3) {
                _uiMessage.value = "Le comparateur accepte au maximum 3 biens. Retirez-en un d'abord."
                return
            }
            current.add(propertyId)
            _uiMessage.value = "Bien ajouté au comparateur (${current.size}/3)."
        }
        _comparedPropertyIds.value = current
        viewModelScope.launch(Dispatchers.IO) {
            tokenStorage.saveComparedPropertyIds(current)
        }
    }

    fun removeComparedProperty(propertyId: Long) {
        val current = _comparedPropertyIds.value.toMutableSet()
        current.remove(propertyId)
        _comparedPropertyIds.value = current
        if (current.isEmpty()) {
            _showComparatorDialog.value = false
        }
        viewModelScope.launch(Dispatchers.IO) {
            tokenStorage.saveComparedPropertyIds(current)
        }
    }

    fun clearComparedProperties() {
        _comparedPropertyIds.value = emptySet()
        _showComparatorDialog.value = false
        _uiMessage.value = "Comparateur réinitialisé."
        viewModelScope.launch(Dispatchers.IO) {
            tokenStorage.saveComparedPropertyIds(emptyList())
        }
    }

    val userAlerts: StateFlow<List<PropertyAlert>> = currentUser.flatMapLatest { user ->
        if (user == null) flowOf(emptyList())
        else repository.getAlertsForUser(user.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createSearchAlert(
        title: String,
        query: String = "",
        city: String = "",
        propertyType: PropertyType? = null,
        transactionType: TransactionType? = null,
        maxPrice: Double? = null,
        minArea: Double? = null
    ) {
        val user = currentUser.value
        if (user == null) {
            _uiMessage.value = "Veuillez vous connecter pour enregistrer une alerte personnalisée."
            return
        }
        viewModelScope.launch {
            val alert = PropertyAlert(
                userId = user.id,
                title = title.ifBlank {
                    val pType = propertyType?.label ?: "Logements"
                    val pCity = if (city.isNotBlank()) " à $city" else ""
                    "$pType$pCity"
                },
                query = query,
                city = city,
                propertyType = propertyType,
                transactionType = transactionType,
                maxPrice = maxPrice,
                minArea = minArea,
                isActive = true
            )
            repository.createAlert(alert)
            _uiMessage.value = "Alerte de recherche activée avec succès."
        }
    }

    fun deleteAlert(alertId: Long) {
        viewModelScope.launch {
            repository.deleteAlert(alertId)
            _uiMessage.value = "Alerte supprimée."
        }
    }

    fun toggleAlertActive(alertId: Long, isActive: Boolean) {
        viewModelScope.launch {
            repository.toggleAlertActive(alertId, isActive)
            _uiMessage.value = if (isActive) "Alerte activée." else "Alerte désactivée."
        }
    }

    val contracts: StateFlow<List<PropertyContract>> = currentUser.flatMapLatest { user ->
        repository.financeAndContractRepository.getContractsForUser(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun getContractEvents(contractId: Long): Flow<List<ContractEvent>> =
        repository.financeAndContractRepository.getContractEvents(contractId)

    val rentSchedules: StateFlow<List<RentSchedule>> = currentUser.flatMapLatest { user ->
        repository.financeAndContractRepository.getRentSchedulesForUser(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paymentTransactions: StateFlow<List<PaymentTransaction>> = currentUser.flatMapLatest { user ->
        repository.financeAndContractRepository.getPaymentTransactionsForUser(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paymentReceipts: StateFlow<List<PaymentReceipt>> = currentUser.flatMapLatest { user ->
        repository.financeAndContractRepository.getReceiptsForUser(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val financialAuditLogs: StateFlow<List<FinancialAuditLog>> = currentUser.flatMapLatest { user ->
        repository.financeAndContractRepository.getFinancialAuditLogsForUser(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val commissionConfig: StateFlow<CommissionConfig?> =
        repository.financeAndContractRepository.getCommissionConfig()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val commissions: StateFlow<List<CommissionRecord>> = currentUser.flatMapLatest { user ->
        repository.financeAndContractRepository.getCommissionsForUser(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createContract(
        propertyId: Long,
        clientName: String,
        clientEmail: String,
        clientPhone: String,
        contractType: TransactionType,
        amount: Double,
        depositAmount: Double,
        startDate: String,
        endDate: String = "",
        specialTerms: String = "",
        activateImmediately: Boolean = true,
        rentalMonthsCount: Int = 6
    ) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            repository.financeAndContractRepository.createContractWithSchedule(
                actorUserId = user.id,
                propertyId = propertyId,
                clientName = clientName,
                clientEmail = clientEmail,
                clientPhone = clientPhone,
                contractType = contractType,
                amountMga = amount,
                depositAmountMga = depositAmount,
                startDate = startDate,
                endDate = endDate,
                specialTerms = specialTerms,
                activateImmediately = activateImmediately,
                rentalMonthsCount = rentalMonthsCount
            ).onSuccess { created ->
                _uiMessage.value = "Contrat ${created.contractReference} enregistré avec échéancier MGA."
            }.onFailure { err ->
                _uiMessage.value = err.message ?: "Impossible de créer le contrat."
            }
        }
    }

    fun updateContractStatus(contractId: Long, status: ContractStatus, reason: String = "") {
        val actorId = _currentUserId.value
        viewModelScope.launch {
            repository.financeAndContractRepository.updateContractStatusSecure(actorId, contractId, status, reason)
                .onSuccess {
                    _uiMessage.value = "Statut du contrat mis à jour (${status.label})."
                }
                .onFailure { err ->
                    _uiMessage.value = err.message ?: "Mise à jour du contrat refusée."
                }
        }
    }

    fun confirmContractAsClient(contractId: Long) {
        val actorId = _currentUserId.value
        viewModelScope.launch {
            repository.financeAndContractRepository.confirmContractAsClient(actorId, contractId)
                .onSuccess {
                    _uiMessage.value = "Contrat confirmé électroniquement avec succès."
                }
                .onFailure { err ->
                    _uiMessage.value = err.message ?: "Confirmation impossible."
                }
        }
    }

    fun submitPaymentDeclaration(
        scheduleId: Long,
        amountMga: Double,
        paymentMethod: PaymentMethod,
        referenceCode: String,
        note: String = ""
    ) {
        val actorId = _currentUserId.value
        viewModelScope.launch {
            repository.financeAndContractRepository.submitPaymentDeclaration(
                payerUserId = actorId,
                scheduleId = scheduleId,
                amountMga = amountMga,
                paymentMethod = paymentMethod,
                referenceCode = referenceCode,
                note = note
            ).onSuccess {
                _uiMessage.value = "Paiement déclaré (${paymentMethod.label}). En attente de confirmation par le bailleur/agent."
            }.onFailure { err ->
                _uiMessage.value = err.message ?: "Erreur lors de la déclaration de paiement."
            }
        }
    }

    fun confirmOrRejectPayment(transactionId: Long, confirm: Boolean, rejectionReason: String = "") {
        val actorId = _currentUserId.value
        viewModelScope.launch {
            repository.financeAndContractRepository.confirmOrRejectPayment(
                actorUserId = actorId,
                transactionId = transactionId,
                confirm = confirm,
                rejectionReason = rejectionReason
            ).onSuccess { receipt ->
                _uiMessage.value = if (confirm && receipt != null) {
                    "Paiement confirmé ! Quittance ${receipt.receiptNumber} générée."
                } else {
                    "Déclaration de paiement rejetée."
                }
            }.onFailure { err ->
                _uiMessage.value = err.message ?: "Opération refusée."
            }
        }
    }

    fun updateCommissionConfig(saleRatePercent: Double, rentRatePercent: Double, agentSharePercent: Double) {
        val adminId = _currentUserId.value
        viewModelScope.launch {
            repository.financeAndContractRepository.updateCommissionConfig(
                adminUserId = adminId,
                saleRatePercent = saleRatePercent,
                rentRatePercent = rentRatePercent,
                agentSharePercent = agentSharePercent
            ).onSuccess {
                _uiMessage.value = "Barème des commissions MGA mis à jour."
            }.onFailure { err ->
                _uiMessage.value = err.message ?: "Mise à jour du barème impossible."
            }
        }
    }

    fun validateCommission(commissionId: Long, notes: String = "") {
        val adminId = _currentUserId.value
        viewModelScope.launch {
            repository.financeAndContractRepository.validateCommission(adminId, commissionId, notes)
                .onSuccess {
                    _uiMessage.value = "Commission validée."
                }
                .onFailure { err ->
                    _uiMessage.value = err.message ?: "Validation refusée."
                }
        }
    }

    fun markCommissionPaid(commissionId: Long, payoutReference: String, notes: String = "") {
        val adminId = _currentUserId.value
        viewModelScope.launch {
            repository.financeAndContractRepository.markCommissionPaid(adminId, commissionId, payoutReference, notes)
                .onSuccess {
                    _uiMessage.value = "Commission marquée comme versée (Réf : $payoutReference)."
                }
                .onFailure { err ->
                    _uiMessage.value = err.message ?: "Versement impossible."
                }
        }
    }

    val recentChangeLogs: StateFlow<List<PropertyChangeLog>> = repository.getRecentChangeLogs(60)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun getChangeLogsForProperty(propertyId: Long): Flow<List<PropertyChangeLog>> {
        return repository.getChangeLogsForProperty(propertyId)
    }

    val madagascarLocations: StateFlow<List<MadagascarLocation>> = repository.getAllLocations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val geoRegions: StateFlow<List<GeoRegion>> = repository.getAllGeoRegions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val geoDistricts: StateFlow<List<GeoDistrict>> = repository.getAllGeoDistricts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val geoCommunes: StateFlow<List<GeoCommune>> = repository.getAllGeoCommunes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val geoFokontany: StateFlow<List<GeoFokontany>> = repository.getAllGeoFokontany()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val geoQuartiers: StateFlow<List<GeoQuartier>> = repository.getAllGeoQuartiers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val geoSyncMetadata: StateFlow<GeoSyncMetadata?> = repository.getGeoSyncMetadata()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _isSyncingGeography = MutableStateFlow(false)
    val isSyncingGeography: StateFlow<Boolean> = _isSyncingGeography.asStateFlow()

    val geoCoverageStats: StateFlow<GeoCoverageStats> = combine(
        geoRegions,
        geoDistricts,
        geoCommunes,
        geoFokontany,
        geoSyncMetadata
    ) { _, _, _, _, _ ->
        repository.getGeoCoverageStats()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GeoCoverageStats())

    fun syncGeographyFromApi() {
        if (_isSyncingGeography.value) return
        viewModelScope.launch {
            _isSyncingGeography.value = true
            try {
                val res = repository.syncMadagascarGeographyFromApi()
                _uiMessage.value = res.message
            } catch (e: Exception) {
                _uiMessage.value = "Synchronisation impossible : ${e.message ?: "erreur réseau"}"
            } finally {
                _isSyncingGeography.value = false
            }
        }
    }

    fun reimportBundledGeography() {
        if (_isSyncingGeography.value) return
        viewModelScope.launch {
            _isSyncingGeography.value = true
            try {
                val summary = repository.reimportBundledGeography()
                _uiMessage.value = "Référentiel national vérifié : ${summary.totalRegions} régions, ${summary.totalDistricts} districts, ${summary.totalCommunes} communes (+${summary.communesAdded} ajouts)."
            } catch (e: Exception) {
                _uiMessage.value = "Réimportation impossible : ${e.message ?: "erreur"}"
            } finally {
                _isSyncingGeography.value = false
            }
        }
    }

    fun saveGeoRegion(
        editingId: Long? = null,
        name: String,
        province: String,
        code: String = "",
        chefLieu: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveGeoRegion(editingId, name, province, code, chefLieu)
                .onSuccess {
                    _uiMessage.value = if (editingId != null) "Région « $name » mise à jour." else "Région « $name » ajoutée."
                    onSuccess()
                }
                .onFailure { _uiMessage.value = it.message ?: "Erreur lors de l'enregistrement de la région" }
        }
    }

    fun saveGeoDistrict(
        editingId: Long? = null,
        regionId: Long,
        name: String,
        code: String = "",
        chefLieu: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveGeoDistrict(editingId, regionId, name, code, chefLieu)
                .onSuccess {
                    _uiMessage.value = if (editingId != null) "District « $name » mis à jour." else "District « $name » ajouté."
                    onSuccess()
                }
                .onFailure { _uiMessage.value = it.message ?: "Erreur lors de l'enregistrement du district" }
        }
    }

    fun saveGeoCommune(
        editingId: Long? = null,
        districtId: Long,
        name: String,
        communeType: String = "Rurale",
        code: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveGeoCommune(editingId, districtId, name, communeType, code)
                .onSuccess {
                    _uiMessage.value = if (editingId != null) "Commune « $name » mise à jour." else "Commune « $name » ajoutée."
                    onSuccess()
                }
                .onFailure { _uiMessage.value = it.message ?: "Erreur lors de l'enregistrement de la commune" }
        }
    }

    fun saveGeoFokontany(
        editingId: Long? = null,
        communeId: Long,
        name: String,
        code: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveGeoFokontany(editingId, communeId, name, code)
                .onSuccess {
                    _uiMessage.value = if (editingId != null) "Fokontany « $name » mis à jour." else "Fokontany « $name » ajouté."
                    onSuccess()
                }
                .onFailure { _uiMessage.value = it.message ?: "Erreur lors de l'enregistrement du fokontany" }
        }
    }

    fun saveGeoQuartier(
        editingId: Long? = null,
        communeId: Long,
        fokontanyId: Long?,
        fokontanyName: String,
        name: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveGeoQuartier(editingId, communeId, fokontanyId, fokontanyName, name)
                .onSuccess {
                    _uiMessage.value = if (editingId != null) "Quartier « $name » mis à jour." else "Quartier « $name » ajouté."
                    onSuccess()
                }
                .onFailure { _uiMessage.value = it.message ?: "Erreur lors de l'enregistrement du quartier" }
        }
    }

    fun createLocation(province: String, region: String, city: String, districts: String) {
        viewModelScope.launch {
            val loc = MadagascarLocation(
                province = province.trim(),
                region = region.trim(),
                city = city.trim(),
                districts = districts.trim(),
                isEnabled = true
            )
            repository.createLocation(loc)
            _uiMessage.value = "Zone $city ($region) ajoutée à Madagascar."
        }
    }

    fun updateLocation(location: MadagascarLocation) {
        viewModelScope.launch {
            repository.updateLocation(location)
            _uiMessage.value = "Zone ${location.city} (${location.region}) mise à jour."
        }
    }

    fun toggleLocationStatus(locationId: Long, isEnabled: Boolean) {
        viewModelScope.launch {
            repository.toggleLocationStatus(locationId, isEnabled)
        }
    }

    fun deleteLocation(locationId: Long) {
        viewModelScope.launch {
            repository.deleteLocation(locationId)
            _uiMessage.value = "Zone géographique supprimée."
        }
    }

    val myIdentityDocuments: StateFlow<List<IdentityDocument>> = combine(_currentUserId, _isAuthenticated) { uid, auth ->
        if (auth && uid > 0L) uid else null
    }.flatMapLatest { uid ->
        if (uid != null) repository.identityVerificationRepository.getDocumentsForUser(uid)
        else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allIdentityDocuments: StateFlow<List<IdentityDocument>> = currentUser.flatMapLatest { user ->
        if (user?.role == UserRole.ADMIN) repository.identityVerificationRepository.getAllDocumentsForAdmin()
        else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val identityReviewLogs: StateFlow<List<IdentityReviewLog>> = combine(
        _currentUserId,
        currentUser,
        _isAuthenticated
    ) { uid, user, auth ->
        Triple(uid, user, auth)
    }.flatMapLatest { (uid, user, auth) ->
        if (!auth || uid <= 0L) flowOf(emptyList())
        else if (user?.role == UserRole.ADMIN) repository.identityVerificationRepository.getAllReviewLogs()
        else repository.identityVerificationRepository.getReviewLogsForUser(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _openedPrivateIdentityDoc = MutableStateFlow<SecureIdentityDocumentContent?>(null)
    val openedPrivateIdentityDoc: StateFlow<SecureIdentityDocumentContent?> = _openedPrivateIdentityDoc.asStateFlow()

    private val _isIdentityBusy = MutableStateFlow(false)
    val isIdentityBusy: StateFlow<Boolean> = _isIdentityBusy.asStateFlow()

    fun closePrivateIdentityDocumentPreview() {
        _openedPrivateIdentityDoc.value = null
    }

    fun openPrivateIdentityDocument(documentId: Long) {
        val actorId = _currentUserId.value
        if (!_isAuthenticated.value || actorId <= 0L) {
            _uiMessage.value = "Veuillez vous connecter pour consulter vos pièces d'identité."
            return
        }
        viewModelScope.launch {
            _isIdentityBusy.value = true
            repository.identityVerificationRepository.openPrivateIdentityDocument(actorId, documentId)
                .onSuccess { _openedPrivateIdentityDoc.value = it }
                .onFailure { _uiMessage.value = it.message ?: "Accès refusé à cette pièce d'identité." }
            _isIdentityBusy.value = false
        }
    }

    fun submitIdentityDocumentFromUri(
        documentType: IdentityDocType,
        documentNumber: String,
        professionalReference: String,
        uri: Uri,
        context: Context,
        onSuccess: () -> Unit = {}
    ) {
        val user = currentUser.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _isIdentityBusy.value = true
            try {
                val (displayName, mimeType, bytes) = readUriPayload(uri, context)
                repository.identityVerificationRepository.submitIdentityDocument(
                    actorUserId = user.id,
                    documentType = documentType,
                    documentNumber = documentNumber,
                    professionalReference = professionalReference,
                    originalFileName = displayName,
                    declaredMimeType = mimeType,
                    fileBytes = bytes
                ).onSuccess {
                    _uiMessage.value = "Pièce « ${documentType.label} » enregistrée dans le coffre privé pour vérification."
                    onSuccess()
                }.onFailure { err ->
                    _uiMessage.value = err.message ?: "Échec de l'envoi de la pièce d'identité."
                }
            } catch (e: Exception) {
                _uiMessage.value = e.message ?: "Impossible de lire le fichier sélectionné."
            } finally {
                _isIdentityBusy.value = false
            }
        }
    }

    fun reviewIdentityDocument(documentId: Long, approve: Boolean, notes: String) {
        val adminId = _currentUserId.value
        viewModelScope.launch {
            repository.identityVerificationRepository.reviewIdentityDocument(adminId, documentId, approve, notes)
                .onSuccess {
                    _uiMessage.value = if (approve) "Pièce d'identité approuvée et profil vérifié." else "Pièce d'identité refusée."
                }
                .onFailure { err ->
                    _uiMessage.value = err.message ?: "Erreur lors de l'examen KYC."
                }
        }
    }

    fun submitVerificationDocuments(
        idCardNumber: String,
        professionalLicense: String,
        documentUrl: String
    ) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            repository.submitVerificationDocuments(user.id, idCardNumber, professionalLicense, documentUrl)
            _uiMessage.value = "Dossier justificatif transmis. En cours d'analyse par l'administration MadaImmo."
        }
    }

    fun reviewUserVerification(targetUserId: Long, approve: Boolean, notes: String) {
        viewModelScope.launch {
            try {
                repository.reviewUserVerification(currentUser.value, targetUserId, approve, notes)
                _uiMessage.value = if (approve) "Dossier professionnel approuvé et certifié." else "Dossier professionnel refusé."
            } catch (e: Exception) {
                _uiMessage.value = e.message ?: "Erreur de vérification"
            }
        }
    }

    private fun readUriPayload(uri: Uri, context: Context): Triple<String, String?, ByteArray> {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri)
        var displayName = "document"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0) {
                    displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                }
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    val reportedSize = cursor.getLong(sizeIdx)
                    if (reportedSize > LegalDocumentSecurityValidator.MAX_DOCUMENT_SIZE_BYTES) {
                        throw IllegalArgumentException("Le document dépasse la taille maximale autorisée de 15 Mo.")
                    }
                }
            }
        }
        if (!displayName.contains('.')) {
            val guessedExt = when (mimeType?.lowercase()) {
                "application/pdf" -> "pdf"
                "image/png" -> "png"
                else -> "jpg"
            }
            displayName = "$displayName.$guessedExt"
        }

        val bytes = resolver.openInputStream(uri)?.use { input ->
            val maxBytes = LegalDocumentSecurityValidator.MAX_DOCUMENT_SIZE_BYTES.toInt() + 1
            val buffer = ByteArray(8192)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException("Le document dépasse la taille maximale autorisée de 15 Mo.")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        } ?: throw IOException("Impossible de lire le document sélectionné.")

        return Triple(displayName, mimeType, bytes)
    }

    val legalDossierSummaries: StateFlow<List<LegalDossierSummaryItem>> = combine(_currentUserId, _isAuthenticated) { uid, auth ->
        if (auth && uid > 0L) uid else null
    }.flatMapLatest { actorId ->
        repository.legalDossierRepository.getDossierSummariesForActor(actorId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedPropertyPublicLegalSummary: StateFlow<LegalDossierPublicSummary?> = _selectedPropertyId
        .flatMapLatest { propId ->
            if (propId != null) repository.legalDossierRepository.getPublicSummaryForProperty(propId) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedPropertyAuthorizedLegalDossier: StateFlow<PropertyLegalDossierDetail?> = combine(
        _selectedPropertyId,
        _currentUserId,
        _isAuthenticated
    ) { propId, uid, auth ->
        Triple(propId, uid, auth)
    }.flatMapLatest { (propId, uid, auth) ->
        if (propId != null && auth && uid > 0L) {
            repository.legalDossierRepository.getAuthorizedDossierForProperty(propId, uid)
        } else {
            flowOf(null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun observeAuthorizedDossierForProperty(propertyId: Long): Flow<PropertyLegalDossierDetail?> {
        return combine(_currentUserId, _isAuthenticated) { uid, auth ->
            if (auth && uid > 0L) uid else null
        }.flatMapLatest { uid ->
            repository.legalDossierRepository.getAuthorizedDossierForProperty(propertyId, uid)
        }
    }

    private val _openedSecureDocumentPreview = MutableStateFlow<SecureDocumentContent?>(null)
    val openedSecureDocumentPreview: StateFlow<SecureDocumentContent?> = _openedSecureDocumentPreview.asStateFlow()

    private val _isLegalDocumentBusy = MutableStateFlow(false)
    val isLegalDocumentBusy: StateFlow<Boolean> = _isLegalDocumentBusy.asStateFlow()

    fun closeSecureDocumentPreview() {
        _openedSecureDocumentPreview.value = null
    }

    fun openSecureLegalDocument(documentId: Long) {
        val actorId = if (_isAuthenticated.value) _currentUserId.value else null
        viewModelScope.launch {
            _isLegalDocumentBusy.value = true
            repository.legalDossierRepository.openSecureDocumentContent(actorId, documentId)
                .onSuccess { content ->
                    _openedSecureDocumentPreview.value = content
                }
                .onFailure { err ->
                    _uiMessage.value = err.message ?: "Impossible d'ouvrir ce document confidentiel."
                }
            _isLegalDocumentBusy.value = false
        }
    }

    fun uploadLegalDocumentFromUri(
        propertyId: Long,
        categoryCode: String,
        uri: Uri,
        context: Context,
        title: String,
        description: String,
        issuedAt: Long,
        expiresAt: Long?,
        onSuccess: () -> Unit = {}
    ) {
        val actorId = if (_isAuthenticated.value) _currentUserId.value else null
        viewModelScope.launch(Dispatchers.IO) {
            _isLegalDocumentBusy.value = true
            try {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri)
                var displayName = "document"
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            val reportedSize = cursor.getLong(sizeIdx)
                            if (reportedSize > LegalDocumentSecurityValidator.MAX_DOCUMENT_SIZE_BYTES) {
                                _uiMessage.value = "Le document dépasse la taille maximale autorisée de 15 Mo."
                                return@launch
                            }
                        }
                    }
                }
                if (!displayName.contains('.')) {
                    val guessedExt = when (mimeType?.lowercase()) {
                        "application/pdf" -> "pdf"
                        "image/png" -> "png"
                        else -> "jpg"
                    }
                    displayName = "$displayName.$guessedExt"
                }

                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val maxBytes = LegalDocumentSecurityValidator.MAX_DOCUMENT_SIZE_BYTES.toInt() + 1
                    val buffer = ByteArray(8192)
                    val out = java.io.ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) {
                            _uiMessage.value = "Le document dépasse la taille maximale autorisée de 15 Mo."
                            return@launch
                        }
                        out.write(buffer, 0, read)
                    }
                    out.toByteArray()
                } ?: throw IOException("Impossible de lire le document sélectionné.")

                repository.legalDossierRepository.uploadOrReplaceDocument(
                    actorUserId = actorId,
                    propertyId = propertyId,
                    categoryCode = categoryCode,
                    originalFileName = displayName,
                    declaredMimeType = mimeType,
                    fileBytes = bytes,
                    title = title,
                    description = description,
                    issuedAt = issuedAt,
                    expiresAt = expiresAt
                ).onSuccess { saved ->
                    _uiMessage.value = "Document « ${saved.fileName} » enregistré en coffre privé (v${saved.version})."
                    onSuccess()
                }.onFailure { err ->
                    _uiMessage.value = err.message ?: "Échec du téléversement du document."
                }
            } catch (e: Exception) {
                _uiMessage.value = e.message ?: "Erreur lors de la lecture du document."
            } finally {
                _isLegalDocumentBusy.value = false
            }
        }
    }

    fun deleteLegalDocument(documentId: Long) {
        val actorId = if (_isAuthenticated.value) _currentUserId.value else null
        viewModelScope.launch {
            repository.legalDossierRepository.deleteDocument(actorId, documentId)
                .onSuccess {
                    _uiMessage.value = "Document supprimé du dossier juridique."
                }
                .onFailure { err ->
                    _uiMessage.value = err.message ?: "Suppression refusée."
                }
        }
    }

    fun updatePropertyLegalProfile(
        propertyId: Long,
        tenureRegime: LegalTenureRegime,
        isCoOwnership: Boolean,
        isExistingConstruction: Boolean
    ) {
        val actorId = if (_isAuthenticated.value) _currentUserId.value else null
        viewModelScope.launch {
            repository.legalDossierRepository.updatePropertyLegalProfile(
                actorUserId = actorId,
                propertyId = propertyId,
                tenureRegime = tenureRegime,
                isCoOwnership = isCoOwnership,
                isExistingConstruction = isExistingConstruction
            ).onSuccess {
                _uiMessage.value = "Statut juridique du bien mis à jour (${tenureRegime.label})."
            }.onFailure { err ->
                _uiMessage.value = err.message ?: "Impossible de modifier le statut juridique."
            }
        }
    }

    fun updateLegalCategoryApplicability(
        propertyId: Long,
        categoryCode: String,
        isApplicable: Boolean,
        isRequired: Boolean
    ) {
        val actorId = if (_isAuthenticated.value) _currentUserId.value else null
        viewModelScope.launch {
            repository.legalDossierRepository.updateCategoryApplicability(
                actorUserId = actorId,
                propertyId = propertyId,
                categoryCode = categoryCode,
                isApplicable = isApplicable,
                isRequired = isRequired
            ).onSuccess {
                _uiMessage.value = if (isApplicable) "Catégorie activée dans le dossier." else "Catégorie marquée non applicable."
            }.onFailure { err ->
                _uiMessage.value = err.message ?: "Modification non autorisée."
            }
        }
    }

    fun approveLegalDocument(propertyId: Long, categoryCode: String, adminNotes: String = "") {
        val adminId = if (_isAuthenticated.value) _currentUserId.value else null
        viewModelScope.launch {
            repository.legalDossierRepository.approveDocument(adminId, propertyId, categoryCode, adminNotes)
                .onSuccess {
                    _uiMessage.value = "Document juridique vérifié et validé."
                }
                .onFailure { err ->
                    _uiMessage.value = err.message ?: "Erreur lors de la validation."
                }
        }
    }

    fun rejectLegalDocument(propertyId: Long, categoryCode: String, rejectionReason: String) {
        val adminId = if (_isAuthenticated.value) _currentUserId.value else null
        viewModelScope.launch {
            repository.legalDossierRepository.rejectDocument(adminId, propertyId, categoryCode, rejectionReason)
                .onSuccess {
                    _uiMessage.value = "Document refusé. Le déposant a été notifié."
                }
                .onFailure { err ->
                    _uiMessage.value = err.message ?: "Erreur lors du refus."
                }
        }
    }

    fun requestAdditionalLegalDocument(propertyId: Long, categoryCode: String, requestNote: String) {
        val adminId = if (_isAuthenticated.value) _currentUserId.value else null
        viewModelScope.launch {
            repository.legalDossierRepository.requestAdditionalDocument(adminId, propertyId, categoryCode, requestNote)
                .onSuccess {
                    _uiMessage.value = "Demande de pièce complémentaire transmise au déposant."
                }
                .onFailure { err ->
                    _uiMessage.value = err.message ?: "Erreur lors de la demande."
                }
        }
    }
}
