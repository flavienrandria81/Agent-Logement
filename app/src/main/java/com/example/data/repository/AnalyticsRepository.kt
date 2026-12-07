package com.example.data.repository

import com.example.data.analytics.AdminDashboardSnapshot
import com.example.data.analytics.AgentDashboardSnapshot
import com.example.data.analytics.DashboardAnalyticsEngine
import com.example.data.analytics.OwnerDashboardSnapshot
import com.example.data.local.AppDatabase
import com.example.data.model.Property
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyWithDetails
import com.example.data.model.ReportWithDetails
import com.example.data.model.User
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn

class AnalyticsRepository(
    private val database: AppDatabase,
    private val realEstateRepository: RealEstateRepository
) {
    private val userDao = database.userDao()
    private val propertyDao = database.propertyDao()
    private val interactionDao = database.interactionDao()
    private val extensionDao = database.extensionDao()

    fun observeAdminDashboard(
        actor: User?,
        periodDays: Int = 30,
        isAllTime: Boolean = false
    ): Flow<AdminDashboardSnapshot> {
        if (actor == null || actor.role != UserRole.ADMIN || actor.isSuspended) {
            return flowOf(AdminDashboardSnapshot())
        }
        return combine(
            realEstateRepository.getAllPropertiesWithDetails(),
            userDao.getAllUsers(),
            interactionDao.getAllVisits(),
            interactionDao.getAllInquiries(),
            interactionDao.getAllContracts(),
            extensionDao.getAllPaymentTransactions(),
            extensionDao.getAllPaymentReceipts(),
            extensionDao.getAllCommissions(),
            realEstateRepository.getAllReportsWithDetails()
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val props = values[0] as List<PropertyWithDetails>
            @Suppress("UNCHECKED_CAST")
            val users = values[1] as List<User>
            @Suppress("UNCHECKED_CAST")
            val visits = values[2] as List<com.example.data.model.VisitRequest>
            @Suppress("UNCHECKED_CAST")
            val inquiries = values[3] as List<com.example.data.model.PropertyInquiry>
            @Suppress("UNCHECKED_CAST")
            val contracts = values[4] as List<PropertyContract>
            @Suppress("UNCHECKED_CAST")
            val txs = values[5] as List<com.example.data.model.PaymentTransaction>
            @Suppress("UNCHECKED_CAST")
            val receipts = values[6] as List<com.example.data.model.PaymentReceipt>
            @Suppress("UNCHECKED_CAST")
            val commissions = values[7] as List<com.example.data.model.CommissionRecord>
            @Suppress("UNCHECKED_CAST")
            val reports = values[8] as List<ReportWithDetails>

            DashboardAnalyticsEngine.computeAdminSnapshot(
                allProperties = props,
                allUsers = users,
                allVisits = visits,
                allInquiries = inquiries,
                allContracts = contracts,
                allPaymentTransactions = txs,
                allPaymentReceipts = receipts,
                allCommissions = commissions,
                reports = reports,
                periodDays = periodDays,
                isAllTime = isAllTime
            )
        }.flowOn(Dispatchers.IO)
    }

    fun observeAgentDashboard(
        actor: User?,
        periodInquiriesDays: Int = 3650,
        isAllInquiries: Boolean = true,
        periodVisitsDays: Int = 3650,
        isAllVisits: Boolean = true,
        periodPublishesDays: Int = 3650,
        isAllPublishes: Boolean = true,
        periodFinanceDays: Int = 3650,
        isAllFinance: Boolean = true
    ): Flow<AgentDashboardSnapshot> {
        if (actor == null || actor.role != UserRole.AGENT || !actor.isApproved || actor.isSuspended) {
            return flowOf(AgentDashboardSnapshot())
        }
        return combine(
            realEstateRepository.getPropertiesForAgent(actor.id),
            realEstateRepository.getInquiriesWithDetails(actor.id, UserRole.AGENT),
            realEstateRepository.getVisitsWithDetails(actor.id, UserRole.AGENT),
            interactionDao.getContractsForAgent(actor.id),
            extensionDao.getPaymentTransactionsForAgent(actor.id),
            extensionDao.getPaymentReceiptsForAgent(actor.id),
            extensionDao.getCommissionsForAgent(actor.id)
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val props = values[0] as List<PropertyWithDetails>
            @Suppress("UNCHECKED_CAST")
            val inquiries = values[1] as List<com.example.data.model.PropertyInquiryWithDetails>
            @Suppress("UNCHECKED_CAST")
            val visits = values[2] as List<com.example.data.model.VisitRequestWithDetails>
            @Suppress("UNCHECKED_CAST")
            val contracts = values[3] as List<PropertyContract>
            @Suppress("UNCHECKED_CAST")
            val txs = values[4] as List<com.example.data.model.PaymentTransaction>
            @Suppress("UNCHECKED_CAST")
            val receipts = values[5] as List<com.example.data.model.PaymentReceipt>
            @Suppress("UNCHECKED_CAST")
            val commissions = values[6] as List<com.example.data.model.CommissionRecord>

            DashboardAnalyticsEngine.computeAgentSnapshot(
                agentId = actor.id,
                managedProperties = props,
                inquiries = inquiries,
                visits = visits,
                contracts = contracts,
                paymentTransactions = txs,
                paymentReceipts = receipts,
                commissions = commissions,
                periodInquiriesDays = periodInquiriesDays,
                isAllInquiries = isAllInquiries,
                periodVisitsDays = periodVisitsDays,
                isAllVisits = isAllVisits,
                periodPublishesDays = periodPublishesDays,
                isAllPublishes = isAllPublishes,
                periodFinanceDays = periodFinanceDays,
                isAllFinance = isAllFinance
            )
        }.flowOn(Dispatchers.IO)
    }

    fun observeOwnerDashboard(
        actor: User?,
        periodListingsDays: Int = 3650,
        isAllListings: Boolean = true,
        periodInquiriesDays: Int = 3650,
        isAllInquiries: Boolean = true,
        periodVisitsDays: Int = 3650,
        isAllVisits: Boolean = true,
        periodFinanceDays: Int = 3650,
        isAllFinance: Boolean = true
    ): Flow<OwnerDashboardSnapshot> {
        if (actor == null || actor.role != UserRole.OWNER || !actor.isApproved || actor.isSuspended) {
            return flowOf(OwnerDashboardSnapshot())
        }
        return combine(
            realEstateRepository.getPropertiesForOwner(actor.id),
            realEstateRepository.getInquiriesWithDetails(actor.id, UserRole.OWNER),
            realEstateRepository.getVisitsWithDetails(actor.id, UserRole.OWNER),
            interactionDao.getContractsForOwner(actor.id),
            extensionDao.getRentSchedulesForOwner(actor.id),
            extensionDao.getPaymentTransactionsForOwner(actor.id),
            extensionDao.getPaymentReceiptsForOwner(actor.id)
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val props = values[0] as List<PropertyWithDetails>
            @Suppress("UNCHECKED_CAST")
            val inquiries = values[1] as List<com.example.data.model.PropertyInquiryWithDetails>
            @Suppress("UNCHECKED_CAST")
            val visits = values[2] as List<com.example.data.model.VisitRequestWithDetails>
            @Suppress("UNCHECKED_CAST")
            val contracts = values[3] as List<PropertyContract>
            @Suppress("UNCHECKED_CAST")
            val schedules = values[4] as List<com.example.data.model.RentSchedule>
            @Suppress("UNCHECKED_CAST")
            val txs = values[5] as List<com.example.data.model.PaymentTransaction>
            @Suppress("UNCHECKED_CAST")
            val receipts = values[6] as List<com.example.data.model.PaymentReceipt>

            DashboardAnalyticsEngine.computeOwnerSnapshot(
                ownerId = actor.id,
                myProperties = props,
                inquiries = inquiries,
                visits = visits,
                contracts = contracts,
                rentSchedules = schedules,
                paymentTransactions = txs,
                paymentReceipts = receipts,
                periodListingsDays = periodListingsDays,
                isAllListings = isAllListings,
                periodInquiriesDays = periodInquiriesDays,
                isAllInquiries = isAllInquiries,
                periodVisitsDays = periodVisitsDays,
                isAllVisits = isAllVisits,
                periodFinanceDays = periodFinanceDays,
                isAllFinance = isAllFinance
            )
        }.flowOn(Dispatchers.IO)
    }
}
