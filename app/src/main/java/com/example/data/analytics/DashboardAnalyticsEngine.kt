package com.example.data.analytics

import com.example.data.model.AccountStatus
import com.example.data.model.CommissionRecord
import com.example.data.model.CommissionStatus
import com.example.data.model.ContractStatus
import com.example.data.model.InquiryStatus
import com.example.data.model.InquiryType
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PaymentTransactionStatus
import com.example.data.model.Property
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyInquiry
import com.example.data.model.PropertyInquiryWithDetails
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.PropertyWithDetails
import com.example.data.model.RentSchedule
import com.example.data.model.RentScheduleStatus
import com.example.data.model.ReportStatus
import com.example.data.model.ReportWithDetails
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.VisitRequest
import com.example.data.model.VisitRequestWithDetails
import com.example.data.model.VisitStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AnalyticsTimePoint(
    val label: String,
    val value: Float,
    val timestamp: Long
)

data class TimestampedValue(
    val timestamp: Long,
    val value: Double
)

data class RealizedTransactionEvent(
    val propertyId: Long,
    val transactionType: TransactionType,
    val amountMga: Double,
    val timestamp: Long
)

data class VisitStatusCounts(
    val total: Int = 0,
    val pending: Int = 0,
    val accepted: Int = 0,
    val completed: Int = 0,
    val rejected: Int = 0,
    val cancelled: Int = 0
) {
    val activeScheduled: Int get() = pending + accepted
    val declinedOrCancelled: Int get() = rejected + cancelled
}

data class PropertyStatusCounts(
    val total: Int = 0,
    val available: Int = 0,
    val rented: Int = 0,
    val sold: Int = 0,
    val pending: Int = 0,
    val rejected: Int = 0,
    val archivedOrDraft: Int = 0
)

data class PropertyCategoryCounts(
    val houses: Int = 0,
    val apartments: Int = 0,
    val lands: Int = 0,
    val commercial: Int = 0
)

data class CommissionSummaryMetrics(
    val totalGrossMga: Double = 0.0,
    val totalAgentMga: Double = 0.0,
    val totalPlatformMga: Double = 0.0,
    val calculatedMga: Double = 0.0,
    val validatedMga: Double = 0.0,
    val paidMga: Double = 0.0,
    val count: Int = 0
)

data class ProfessionalPerformance(
    val user: User,
    val propertiesCount: Int,
    val requestsCount: Int
)

data class AdminDashboardSnapshot(
    val totalUsers: Int = 0,
    val ownersCount: Int = 0,
    val approvedOwnersCount: Int = 0,
    val agentsCount: Int = 0,
    val approvedAgentsCount: Int = 0,
    val regularUsersCount: Int = 0,
    val adminsCount: Int = 0,
    val pendingProApprovalsCount: Int = 0,
    val propertyStatusCounts: PropertyStatusCounts = PropertyStatusCounts(),
    val propertyCategoryCounts: PropertyCategoryCounts = PropertyCategoryCounts(),
    val visitStatusCounts: VisitStatusCounts = VisitStatusCounts(),
    val pendingReportsCount: Int = 0,
    val registrationSeries: List<AnalyticsTimePoint> = emptyList(),
    val publishedPropertiesSeries: List<AnalyticsTimePoint> = emptyList(),
    val transactionsSeries: List<AnalyticsTimePoint> = emptyList(),
    val visitsSeries: List<AnalyticsTimePoint> = emptyList(),
    val confirmedRentalsInPeriod: Int = 0,
    val confirmedSalesInPeriod: Int = 0,
    val revenueSeries: List<AnalyticsTimePoint> = emptyList(),
    val totalRevenueInPeriodMga: Double = 0.0,
    val commissionsSeries: List<AnalyticsTimePoint> = emptyList(),
    val commissionSummary: CommissionSummaryMetrics = CommissionSummaryMetrics(),
    val topProfessionals: List<ProfessionalPerformance> = emptyList()
)

data class AgentDashboardSnapshot(
    val agentId: Long = 0L,
    val propertyStatusCounts: PropertyStatusCounts = PropertyStatusCounts(),
    val propertyCategoryCounts: PropertyCategoryCounts = PropertyCategoryCounts(),
    val rentMandatesCount: Int = 0,
    val saleMandatesCount: Int = 0,
    val visitStatusCounts: VisitStatusCounts = VisitStatusCounts(),
    val pendingInquiriesCount: Int = 0,
    val acceptedInquiriesCount: Int = 0,
    val rejectedInquiriesCount: Int = 0,
    val assignedInquiriesCount: Int = 0,
    val processedInquiriesCount: Int = 0,
    val publishedSeries: List<AnalyticsTimePoint> = emptyList(),
    val inquiriesSeries: List<AnalyticsTimePoint> = emptyList(),
    val visitsSeries: List<AnalyticsTimePoint> = emptyList(),
    val realizedTransactionsSeries: List<AnalyticsTimePoint> = emptyList(),
    val realizedRentalsCount: Int = 0,
    val realizedSalesCount: Int = 0,
    val totalRealizedTransactionVolumeMga: Double = 0.0,
    val commissionsSeries: List<AnalyticsTimePoint> = emptyList(),
    val commissionSummary: CommissionSummaryMetrics = CommissionSummaryMetrics(),
    val collectedPaymentsMga: Double = 0.0
)

data class OwnerDashboardSnapshot(
    val ownerId: Long = 0L,
    val propertyStatusCounts: PropertyStatusCounts = PropertyStatusCounts(),
    val propertyCategoryCounts: PropertyCategoryCounts = PropertyCategoryCounts(),
    val rentPropertiesCount: Int = 0,
    val salePropertiesCount: Int = 0,
    val visitStatusCounts: VisitStatusCounts = VisitStatusCounts(),
    val rentalInquiriesCount: Int = 0,
    val purchaseInquiriesCount: Int = 0,
    val pendingInquiriesCount: Int = 0,
    val acceptedInquiriesCount: Int = 0,
    val rejectedInquiriesCount: Int = 0,
    val listingsSeries: List<AnalyticsTimePoint> = emptyList(),
    val inquiriesSeries: List<AnalyticsTimePoint> = emptyList(),
    val visitsSeries: List<AnalyticsTimePoint> = emptyList(),
    val rentalsAndSalesSeries: List<AnalyticsTimePoint> = emptyList(),
    val realizedRentalsCount: Int = 0,
    val realizedSalesCount: Int = 0,
    val paymentHistorySeries: List<AnalyticsTimePoint> = emptyList(),
    val totalCollectedIncomeMga: Double = 0.0,
    val pendingSchedulesAmountMga: Double = 0.0,
    val paidSchedulesCount: Int = 0,
    val dueSchedulesCount: Int = 0,
    val lateSchedulesCount: Int = 0,
    val pendingValidationSchedulesCount: Int = 0,
    val upcomingSchedulesCount: Int = 0,
    val activeContractsCount: Int = 0,
    val completedContractsCount: Int = 0
)

object DashboardAnalyticsEngine {
    private const val DAY_MS = 86_400_000L

    fun computeAdminSnapshot(
        allProperties: List<PropertyWithDetails>,
        allUsers: List<User>,
        allVisits: List<VisitRequest>,
        allInquiries: List<PropertyInquiry>,
        allContracts: List<PropertyContract>,
        allPaymentTransactions: List<PaymentTransaction>,
        allPaymentReceipts: List<PaymentReceipt>,
        allCommissions: List<CommissionRecord>,
        reports: List<ReportWithDetails> = emptyList(),
        periodDays: Int = 30,
        isAllTime: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): AdminDashboardSnapshot {
        val props = allProperties.map { it.property }
        val propStatus = countPropertyStatuses(props)
        val propCategories = countPropertyCategories(props)
        val visitCounts = countVisits(allVisits)

        val owners = allUsers.filter { it.role == UserRole.OWNER }
        val agents = allUsers.filter { it.role == UserRole.AGENT }
        val pendingPro = allUsers.count {
            it.accountStatus == AccountStatus.PENDING_APPROVAL ||
                (!it.isApproved && (it.role == UserRole.OWNER || it.role == UserRole.AGENT))
        }

        val registrationSeries = buildCountSeries(
            timestamps = allUsers.map { it.createdAt },
            periodDays = periodDays,
            isAllTime = isAllTime,
            nowMillis = nowMillis
        )

        val publishedProps = props.filter { it.status == PropertyStatus.PUBLISHED }
        val publishedPropertiesSeries = buildCountSeries(
            timestamps = publishedProps.map { it.createdAt },
            periodDays = periodDays,
            isAllTime = isAllTime,
            nowMillis = nowMillis
        )

        val realizedEvents = extractRealizedTransactionEvents(
            properties = props,
            contracts = allContracts,
            inquiries = allInquiries
        )
        val periodEvents = filterByWindow(realizedEvents, periodDays, isAllTime, nowMillis) { it.timestamp }
        val transactionsSeries = buildCountSeries(
            timestamps = realizedEvents.map { it.timestamp },
            periodDays = periodDays,
            isAllTime = isAllTime,
            nowMillis = nowMillis
        )

        val visitsSeries = buildCountSeries(
            timestamps = allVisits.map { it.createdAt },
            periodDays = periodDays,
            isAllTime = isAllTime,
            nowMillis = nowMillis
        )

        val revenueEvents = extractRevenueEvents(
            properties = props,
            contracts = allContracts,
            transactions = allPaymentTransactions,
            receipts = allPaymentReceipts,
            inquiries = allInquiries
        )
        val periodRevenueEvents = filterByWindow(revenueEvents, periodDays, isAllTime, nowMillis) { it.timestamp }
        val revenueSeries = buildAmountSeries(
            events = revenueEvents,
            periodDays = periodDays,
            isAllTime = isAllTime,
            nowMillis = nowMillis
        )

        val activeCommissions = allCommissions.filter { it.status != CommissionStatus.CANCELLED }
        val periodCommissions = filterByWindow(activeCommissions, periodDays, isAllTime, nowMillis) { it.createdAt }
        val commissionsSeries = buildAmountSeries(
            events = activeCommissions.map { TimestampedValue(it.createdAt, it.totalCommissionMga) },
            periodDays = periodDays,
            isAllTime = isAllTime,
            nowMillis = nowMillis
        )
        val commissionSummary = summarizeCommissions(periodCommissions, useAgentShareForBuckets = false)

        val professionals = (owners + agents).map { pro ->
            val ownedOrManagedProps = props.filter { p ->
                if (pro.role == UserRole.AGENT) p.managedByAgentId == pro.id else p.ownerId == pro.id
            }
            val propIds = ownedOrManagedProps.map { it.id }.toSet()
            val reqCount = allInquiries.count { it.propertyId in propIds } + allVisits.count { it.propertyId in propIds }
            ProfessionalPerformance(
                user = pro,
                propertiesCount = ownedOrManagedProps.size,
                requestsCount = reqCount
            )
        }.sortedWith(
            compareByDescending<ProfessionalPerformance> { it.propertiesCount }
                .thenByDescending { it.requestsCount }
        )

        return AdminDashboardSnapshot(
            totalUsers = allUsers.size,
            ownersCount = owners.size,
            approvedOwnersCount = owners.count { it.isApproved && !it.isSuspended },
            agentsCount = agents.size,
            approvedAgentsCount = agents.count { it.isApproved && !it.isSuspended },
            regularUsersCount = allUsers.count { it.role == UserRole.USER },
            adminsCount = allUsers.count { it.role == UserRole.ADMIN },
            pendingProApprovalsCount = pendingPro,
            propertyStatusCounts = propStatus,
            propertyCategoryCounts = propCategories,
            visitStatusCounts = visitCounts,
            pendingReportsCount = reports.count { it.report.status == ReportStatus.PENDING },
            registrationSeries = registrationSeries,
            publishedPropertiesSeries = publishedPropertiesSeries,
            transactionsSeries = transactionsSeries,
            visitsSeries = visitsSeries,
            confirmedRentalsInPeriod = periodEvents.count { it.transactionType == TransactionType.RENT },
            confirmedSalesInPeriod = periodEvents.count { it.transactionType == TransactionType.SALE },
            revenueSeries = revenueSeries,
            totalRevenueInPeriodMga = periodRevenueEvents.sumOf { it.value },
            commissionsSeries = commissionsSeries,
            commissionSummary = commissionSummary,
            topProfessionals = professionals
        )
    }

    fun computeAgentSnapshot(
        agentId: Long,
        managedProperties: List<PropertyWithDetails>,
        inquiries: List<PropertyInquiryWithDetails>,
        visits: List<VisitRequestWithDetails>,
        contracts: List<PropertyContract>,
        paymentTransactions: List<PaymentTransaction>,
        paymentReceipts: List<PaymentReceipt>,
        commissions: List<CommissionRecord>,
        periodInquiriesDays: Int = 3650,
        isAllInquiries: Boolean = true,
        periodVisitsDays: Int = 3650,
        isAllVisits: Boolean = true,
        periodPublishesDays: Int = 3650,
        isAllPublishes: Boolean = true,
        periodFinanceDays: Int = 3650,
        isAllFinance: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): AgentDashboardSnapshot {
        val scopedProps = managedProperties.map { it.property }.filter { it.managedByAgentId == agentId }
        val scopedPropIds = scopedProps.map { it.id }.toSet()
        val scopedInquiries = inquiries.map { it.inquiry }.filter { it.propertyId in scopedPropIds }
        val scopedVisits = visits.map { it.request }.filter { it.propertyId in scopedPropIds }
        val scopedContracts = contracts.filter { it.agentId == agentId || it.propertyId in scopedPropIds }
        val scopedContractIds = scopedContracts.map { it.id }.toSet()
        val scopedTx = paymentTransactions.filter { it.propertyId in scopedPropIds || it.contractId in scopedContractIds }
        val scopedReceipts = paymentReceipts.filter { it.propertyId in scopedPropIds || it.contractId in scopedContractIds }
        val scopedCommissions = commissions.filter { it.agentId == agentId && it.status != CommissionStatus.CANCELLED }

        val propStatus = countPropertyStatuses(scopedProps)
        val propCategories = countPropertyCategories(scopedProps)
        val visitCounts = countVisits(scopedVisits)

        val publishedSeries = buildCountSeries(
            timestamps = scopedProps.filter { it.status == PropertyStatus.PUBLISHED }.map { it.createdAt },
            periodDays = periodPublishesDays,
            isAllTime = isAllPublishes,
            nowMillis = nowMillis
        )
        val inquiriesSeries = buildCountSeries(
            timestamps = scopedInquiries.map { it.createdAt },
            periodDays = periodInquiriesDays,
            isAllTime = isAllInquiries,
            nowMillis = nowMillis
        )
        val visitsSeries = buildCountSeries(
            timestamps = scopedVisits.map { it.createdAt },
            periodDays = periodVisitsDays,
            isAllTime = isAllVisits,
            nowMillis = nowMillis
        )

        val realizedEvents = extractRealizedTransactionEvents(
            properties = scopedProps,
            contracts = scopedContracts,
            inquiries = scopedInquiries
        )
        val realizedTransactionsSeries = buildCountSeries(
            timestamps = realizedEvents.map { it.timestamp },
            periodDays = periodFinanceDays,
            isAllTime = isAllFinance,
            nowMillis = nowMillis
        )

        val periodCommissions = filterByWindow(scopedCommissions, periodFinanceDays, isAllFinance, nowMillis) { it.createdAt }
        val commissionsSeries = buildAmountSeries(
            events = scopedCommissions.map { TimestampedValue(it.createdAt, it.agentAmountMga) },
            periodDays = periodFinanceDays,
            isAllTime = isAllFinance,
            nowMillis = nowMillis
        )

        val confirmedPaymentsTotal = computeCollectedPaymentsTotal(scopedTx, scopedReceipts)
        val pendInqs = scopedInquiries.count { it.status == InquiryStatus.PENDING }
        val processedInqs = scopedInquiries.count { it.status == InquiryStatus.ACCEPTED || it.status == InquiryStatus.REJECTED }

        return AgentDashboardSnapshot(
            agentId = agentId,
            propertyStatusCounts = propStatus,
            propertyCategoryCounts = propCategories,
            rentMandatesCount = scopedProps.count { it.transactionType == TransactionType.RENT },
            saleMandatesCount = scopedProps.count { it.transactionType == TransactionType.SALE },
            visitStatusCounts = visitCounts,
            pendingInquiriesCount = pendInqs,
            acceptedInquiriesCount = scopedInquiries.count { it.status == InquiryStatus.ACCEPTED },
            rejectedInquiriesCount = scopedInquiries.count { it.status == InquiryStatus.REJECTED },
            assignedInquiriesCount = scopedInquiries.size,
            processedInquiriesCount = processedInqs,
            publishedSeries = publishedSeries,
            inquiriesSeries = inquiriesSeries,
            visitsSeries = visitsSeries,
            realizedTransactionsSeries = realizedTransactionsSeries,
            realizedRentalsCount = realizedEvents.count { it.transactionType == TransactionType.RENT },
            realizedSalesCount = realizedEvents.count { it.transactionType == TransactionType.SALE },
            totalRealizedTransactionVolumeMga = realizedEvents.sumOf { it.amountMga },
            commissionsSeries = commissionsSeries,
            commissionSummary = summarizeCommissions(periodCommissions, useAgentShareForBuckets = true),
            collectedPaymentsMga = confirmedPaymentsTotal
        )
    }

    fun computeOwnerSnapshot(
        ownerId: Long,
        myProperties: List<PropertyWithDetails>,
        inquiries: List<PropertyInquiryWithDetails>,
        visits: List<VisitRequestWithDetails>,
        contracts: List<PropertyContract>,
        rentSchedules: List<RentSchedule>,
        paymentTransactions: List<PaymentTransaction>,
        paymentReceipts: List<PaymentReceipt>,
        periodListingsDays: Int = 3650,
        isAllListings: Boolean = true,
        periodInquiriesDays: Int = 3650,
        isAllInquiries: Boolean = true,
        periodVisitsDays: Int = 3650,
        isAllVisits: Boolean = true,
        periodFinanceDays: Int = 3650,
        isAllFinance: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): OwnerDashboardSnapshot {
        val scopedProps = myProperties.map { it.property }.filter { it.ownerId == ownerId }
        val scopedPropIds = scopedProps.map { it.id }.toSet()
        val scopedInquiries = inquiries.map { it.inquiry }.filter { it.propertyId in scopedPropIds }
        val scopedVisits = visits.map { it.request }.filter { it.propertyId in scopedPropIds }
        val scopedContracts = contracts.filter { it.ownerId == ownerId || it.propertyId in scopedPropIds }
        val scopedContractIds = scopedContracts.map { it.id }.toSet()
        val scopedSchedules = rentSchedules.filter { it.ownerId == ownerId || it.propertyId in scopedPropIds || it.contractId in scopedContractIds }
        val scopedTx = paymentTransactions.filter { it.propertyId in scopedPropIds || it.contractId in scopedContractIds }
        val scopedReceipts = paymentReceipts.filter { it.propertyId in scopedPropIds || it.contractId in scopedContractIds }

        val propStatus = countPropertyStatuses(scopedProps)
        val propCategories = countPropertyCategories(scopedProps)
        val visitCounts = countVisits(scopedVisits)

        val listingsSeries = buildCountSeries(
            timestamps = scopedProps.map { it.createdAt },
            periodDays = periodListingsDays,
            isAllTime = isAllListings,
            nowMillis = nowMillis
        )
        val inquiriesSeries = buildCountSeries(
            timestamps = scopedInquiries.map { it.createdAt },
            periodDays = periodInquiriesDays,
            isAllTime = isAllInquiries,
            nowMillis = nowMillis
        )
        val visitsSeries = buildCountSeries(
            timestamps = scopedVisits.map { it.createdAt },
            periodDays = periodVisitsDays,
            isAllTime = isAllVisits,
            nowMillis = nowMillis
        )

        val realizedEvents = extractRealizedTransactionEvents(
            properties = scopedProps,
            contracts = scopedContracts,
            inquiries = scopedInquiries
        )
        val rentalsAndSalesSeries = buildCountSeries(
            timestamps = realizedEvents.map { it.timestamp },
            periodDays = periodFinanceDays,
            isAllTime = isAllFinance,
            nowMillis = nowMillis
        )

        val paymentEvents = extractPaymentHistoryEvents(scopedTx, scopedReceipts)
        val paymentHistorySeries = buildAmountSeries(
            events = paymentEvents,
            periodDays = periodFinanceDays,
            isAllTime = isAllFinance,
            nowMillis = nowMillis
        )
        val totalCollected = computeCollectedPaymentsTotal(scopedTx, scopedReceipts)
        val pendingSchedulesAmt = scopedSchedules
            .filter { it.status == RentScheduleStatus.DUE || it.status == RentScheduleStatus.LATE || it.status == RentScheduleStatus.PENDING_CONFIRMATION }
            .sumOf { it.amountMga }

        return OwnerDashboardSnapshot(
            ownerId = ownerId,
            propertyStatusCounts = propStatus,
            propertyCategoryCounts = propCategories,
            rentPropertiesCount = scopedProps.count { it.transactionType == TransactionType.RENT },
            salePropertiesCount = scopedProps.count { it.transactionType == TransactionType.SALE },
            visitStatusCounts = visitCounts,
            rentalInquiriesCount = scopedInquiries.count { it.inquiryType == InquiryType.RENTAL },
            purchaseInquiriesCount = scopedInquiries.count { it.inquiryType == InquiryType.PURCHASE },
            pendingInquiriesCount = scopedInquiries.count { it.status == InquiryStatus.PENDING },
            acceptedInquiriesCount = scopedInquiries.count { it.status == InquiryStatus.ACCEPTED },
            rejectedInquiriesCount = scopedInquiries.count { it.status == InquiryStatus.REJECTED },
            listingsSeries = listingsSeries,
            inquiriesSeries = inquiriesSeries,
            visitsSeries = visitsSeries,
            rentalsAndSalesSeries = rentalsAndSalesSeries,
            realizedRentalsCount = realizedEvents.count { it.transactionType == TransactionType.RENT },
            realizedSalesCount = realizedEvents.count { it.transactionType == TransactionType.SALE },
            paymentHistorySeries = paymentHistorySeries,
            totalCollectedIncomeMga = totalCollected,
            pendingSchedulesAmountMga = pendingSchedulesAmt,
            paidSchedulesCount = scopedSchedules.count { it.status == RentScheduleStatus.PAID },
            dueSchedulesCount = scopedSchedules.count { it.status == RentScheduleStatus.DUE },
            lateSchedulesCount = scopedSchedules.count { it.status == RentScheduleStatus.LATE },
            pendingValidationSchedulesCount = scopedSchedules.count { it.status == RentScheduleStatus.PENDING_CONFIRMATION },
            upcomingSchedulesCount = scopedSchedules.count { it.status == RentScheduleStatus.UPCOMING },
            activeContractsCount = scopedContracts.count { it.status == ContractStatus.ACTIVE },
            completedContractsCount = scopedContracts.count { it.status == ContractStatus.COMPLETED }
        )
    }

    fun countPropertyStatuses(properties: List<Property>): PropertyStatusCounts {
        return PropertyStatusCounts(
            total = properties.size,
            available = properties.count { it.status == PropertyStatus.PUBLISHED },
            rented = properties.count { it.status == PropertyStatus.RENTED },
            sold = properties.count { it.status == PropertyStatus.SOLD },
            pending = properties.count { it.status == PropertyStatus.PENDING },
            rejected = properties.count { it.status == PropertyStatus.REJECTED },
            archivedOrDraft = properties.count {
                it.status == PropertyStatus.ARCHIVED ||
                    it.status == PropertyStatus.DRAFT ||
                    it.status == PropertyStatus.RESERVED
            }
        )
    }

    fun countPropertyCategories(properties: List<Property>): PropertyCategoryCounts {
        return PropertyCategoryCounts(
            houses = properties.count { it.propertyType == PropertyType.HOUSE || it.propertyType == PropertyType.VILLA },
            apartments = properties.count { it.propertyType == PropertyType.APARTMENT || it.propertyType == PropertyType.STUDIO },
            lands = properties.count { it.propertyType == PropertyType.LAND },
            commercial = properties.count { it.propertyType == PropertyType.COMMERCIAL }
        )
    }

    fun countVisits(visits: List<VisitRequest>): VisitStatusCounts {
        return VisitStatusCounts(
            total = visits.size,
            pending = visits.count { it.status == VisitStatus.PENDING },
            accepted = visits.count { it.status == VisitStatus.ACCEPTED },
            completed = visits.count { it.status == VisitStatus.COMPLETED },
            rejected = visits.count { it.status == VisitStatus.REJECTED },
            cancelled = visits.count { it.status == VisitStatus.CANCELLED }
        )
    }

    fun extractRealizedTransactionEvents(
        properties: List<Property>,
        contracts: List<PropertyContract>,
        inquiries: List<PropertyInquiry>
    ): List<RealizedTransactionEvent> {
        val propsById = properties.associateBy { it.id }
        val activeOrCompletedContracts = contracts.filter {
            it.status == ContractStatus.ACTIVE || it.status == ContractStatus.COMPLETED
        }
        val contractEvents = activeOrCompletedContracts.map { contract ->
            RealizedTransactionEvent(
                propertyId = contract.propertyId,
                transactionType = contract.contractType,
                amountMga = contract.amount,
                timestamp = contract.completedAt ?: contract.createdAt
            )
        }
        val contractedPropIds = activeOrCompletedContracts.map { it.propertyId }.toSet()

        val finalizedProps = properties.filter {
            (it.status == PropertyStatus.SOLD || it.status == PropertyStatus.RENTED) &&
                it.id !in contractedPropIds
        }
        val propertyEvents = finalizedProps.map { prop ->
            val txType = prop.finalizedTransactionType ?: if (prop.status == PropertyStatus.SOLD) {
                TransactionType.SALE
            } else {
                TransactionType.RENT
            }
            RealizedTransactionEvent(
                propertyId = prop.id,
                transactionType = txType,
                amountMga = prop.finalPrice ?: prop.price,
                timestamp = prop.transactionDate ?: prop.archivedAt ?: prop.updatedAt
            )
        }
        val coveredPropIds = contractedPropIds + finalizedProps.map { it.id }.toSet()

        val acceptedInquiries = inquiries.filter {
            it.status == InquiryStatus.ACCEPTED && it.propertyId !in coveredPropIds
        }
        val inquiryEvents = acceptedInquiries.map { inq ->
            val matchedProp = propsById[inq.propertyId]
            val txType = when (inq.inquiryType) {
                InquiryType.PURCHASE -> TransactionType.SALE
                InquiryType.RENTAL -> TransactionType.RENT
                InquiryType.INFORMATION -> matchedProp?.transactionType ?: TransactionType.RENT
            }
            RealizedTransactionEvent(
                propertyId = inq.propertyId,
                transactionType = txType,
                amountMga = inq.proposedPrice ?: matchedProp?.price ?: 0.0,
                timestamp = inq.updatedAt
            )
        }

        return contractEvents + propertyEvents + inquiryEvents
    }

    private fun extractPaymentHistoryEvents(
        transactions: List<PaymentTransaction>,
        receipts: List<PaymentReceipt>
    ): List<TimestampedValue> {
        val confirmedTx = transactions.filter { it.status == PaymentTransactionStatus.CONFIRMED }
        val txIds = confirmedTx.map { it.id }.toSet()
        val txEvents = confirmedTx.map { tx ->
            TimestampedValue(
                timestamp = tx.confirmedAt ?: tx.submittedAt,
                value = tx.amountMga
            )
        }
        val extraReceipts = receipts.filter { it.transactionId !in txIds }.map { receipt ->
            TimestampedValue(
                timestamp = receipt.issuedAt,
                value = receipt.amountMga
            )
        }
        return txEvents + extraReceipts
    }

    private fun computeCollectedPaymentsTotal(
        transactions: List<PaymentTransaction>,
        receipts: List<PaymentReceipt>
    ): Double {
        return extractPaymentHistoryEvents(transactions, receipts).sumOf { it.value }
    }

    private fun extractRevenueEvents(
        properties: List<Property>,
        contracts: List<PropertyContract>,
        transactions: List<PaymentTransaction>,
        receipts: List<PaymentReceipt>,
        inquiries: List<PropertyInquiry>
    ): List<TimestampedValue> {
        val paymentEvents = extractPaymentHistoryEvents(transactions, receipts)
        val paidContractIds = transactions
            .filter { it.status == PaymentTransactionStatus.CONFIRMED }
            .map { it.contractId }
            .toSet()
        val paidPropIds = transactions
            .filter { it.status == PaymentTransactionStatus.CONFIRMED }
            .map { it.propertyId }
            .toSet()

        val completedContracts = contracts.filter {
            (it.status == ContractStatus.COMPLETED || (it.status == ContractStatus.ACTIVE && it.contractType == TransactionType.SALE)) &&
                it.id !in paidContractIds
        }
        val contractRevEvents = completedContracts.map {
            TimestampedValue(it.completedAt ?: it.createdAt, it.amount)
        }
        val coveredPropIds = paidPropIds + completedContracts.map { it.propertyId }.toSet()

        val soldOrRentedProps = properties.filter {
            (it.status == PropertyStatus.SOLD || it.status == PropertyStatus.RENTED) &&
                it.id !in coveredPropIds
        }
        val propRevEvents = soldOrRentedProps.map { prop ->
            TimestampedValue(
                timestamp = prop.transactionDate ?: prop.archivedAt ?: prop.updatedAt,
                value = prop.finalPrice ?: prop.price
            )
        }
        val allCoveredPropIds = coveredPropIds + soldOrRentedProps.map { it.id }.toSet()

        val propsById = properties.associateBy { it.id }
        val acceptedInqEvents = inquiries
            .filter { it.status == InquiryStatus.ACCEPTED && it.propertyId !in allCoveredPropIds }
            .map { inq ->
                TimestampedValue(
                    timestamp = inq.updatedAt,
                    value = inq.proposedPrice ?: propsById[inq.propertyId]?.price ?: 0.0
                )
            }

        return paymentEvents + contractRevEvents + propRevEvents + acceptedInqEvents
    }

    private fun summarizeCommissions(
        commissions: List<CommissionRecord>,
        useAgentShareForBuckets: Boolean
    ): CommissionSummaryMetrics {
        fun bucketAmount(c: CommissionRecord): Double = if (useAgentShareForBuckets) c.agentAmountMga else c.totalCommissionMga
        return CommissionSummaryMetrics(
            totalGrossMga = commissions.sumOf { it.totalCommissionMga },
            totalAgentMga = commissions.sumOf { it.agentAmountMga },
            totalPlatformMga = commissions.sumOf { it.platformAmountMga },
            calculatedMga = commissions.filter { it.status == CommissionStatus.CALCULATED }.sumOf(::bucketAmount),
            validatedMga = commissions.filter { it.status == CommissionStatus.VALIDATED }.sumOf(::bucketAmount),
            paidMga = commissions.filter { it.status == CommissionStatus.PAID }.sumOf(::bucketAmount),
            count = commissions.size
        )
    }

    fun buildCountSeries(
        timestamps: List<Long>,
        periodDays: Int,
        isAllTime: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AnalyticsTimePoint> {
        return buildAmountSeries(
            events = timestamps.map { TimestampedValue(it, 1.0) },
            periodDays = periodDays,
            isAllTime = isAllTime,
            nowMillis = nowMillis
        )
    }

    fun buildAmountSeries(
        events: List<TimestampedValue>,
        periodDays: Int,
        isAllTime: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AnalyticsTimePoint> {
        val validEvents = events.filter { it.timestamp > 0L }
        if (validEvents.isEmpty()) return emptyList()

        val filtered = if (isAllTime) {
            validEvents
        } else {
            val cutoff = nowMillis - (periodDays.toLong() * DAY_MS)
            validEvents.filter { it.timestamp in cutoff..nowMillis }
        }
        if (filtered.isEmpty()) return emptyList()

        val numSegments = when {
            isAllTime -> 6
            periodDays <= 1 -> 6
            periodDays == 7 -> 7
            periodDays <= 180 -> 6
            else -> 12
        }

        val windowStart = if (isAllTime) {
            val minTs = filtered.minOf { it.timestamp }
            val minWindowStart = nowMillis - (6L * DAY_MS)
            minOf(minTs, minWindowStart)
        } else {
            nowMillis - (periodDays.toLong() * DAY_MS)
        }

        val totalSpan = (nowMillis - windowStart).coerceAtLeast(numSegments.toLong())
        val segmentDuration = totalSpan / numSegments

        val dateFormatPattern = when {
            isAllTime && totalSpan > 180L * DAY_MS -> "MMM yy"
            isAllTime -> "dd MMM"
            periodDays <= 1 -> "HH'h'"
            periodDays == 7 -> "EEE"
            periodDays <= 90 -> "dd MMM"
            else -> "MMM"
        }
        val sdf = SimpleDateFormat(dateFormatPattern, Locale.FRANCE)

        val result = mutableListOf<AnalyticsTimePoint>()
        for (i in 0 until numSegments) {
            val segStart = windowStart + (i * segmentDuration)
            val segEnd = if (i == numSegments - 1) nowMillis else windowStart + ((i + 1) * segmentDuration)
            val bucketTotal = filtered.sumOf { event ->
                val matches = if (i == numSegments - 1) {
                    event.timestamp in segStart..segEnd
                } else {
                    event.timestamp >= segStart && event.timestamp < segEnd
                }
                if (matches) event.value else 0.0
            }
            result.add(
                AnalyticsTimePoint(
                    label = sdf.format(Date(segEnd)),
                    value = bucketTotal.toFloat(),
                    timestamp = segEnd
                )
            )
        }
        return result
    }

    private inline fun <T> filterByWindow(
        items: List<T>,
        periodDays: Int,
        isAllTime: Boolean,
        nowMillis: Long,
        timestampSelector: (T) -> Long
    ): List<T> {
        if (isAllTime) return items
        val cutoff = nowMillis - (periodDays.toLong() * DAY_MS)
        return items.filter { timestampSelector(it) in cutoff..nowMillis }
    }
}
