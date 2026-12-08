package com.madaimmo.backend.db.tables

import java.math.BigDecimal
import org.jetbrains.exposed.dao.id.LongIdTable
import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone

object PropertyContractsTable : LongIdTable("property_contracts") {
    val contractReference = varchar("contract_reference", 80).uniqueIndex("uq_contracts_reference")
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val sourceInquiryId = reference("source_inquiry_id", PropertyInquiriesTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val ownerId = reference("owner_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val clientUserId = reference("client_user_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val agentId = reference("agent_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val clientName = varchar("client_name", 180)
    val clientEmail = varchar("client_email", 180)
    val clientPhone = varchar("client_phone", 40).default("")
    val contractType = varchar("contract_type", 20).default("RENT")
    val amount = decimal("amount", 18, 2)
    val depositAmount = decimal("deposit_amount", 18, 2).default(BigDecimal.ZERO)
    val commissionRate = decimal("commission_rate", 5, 2).default(BigDecimal.ZERO)
    val startDate = date("start_date")
    val endDate = date("end_date").nullable()
    val specialTerms = text("special_terms").default("")
    val status = varchar("status", 20).default("ACTIVE")
    val clientConfirmedAt = timestampWithTimeZone("client_confirmed_at").nullable()
    val completedAt = timestampWithTimeZone("completed_at").nullable()
    val cancellationReason = text("cancellation_reason").default("")
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}

object ContractEventsTable : LongIdTable("contract_events") {
    val contractId = reference("contract_id", PropertyContractsTable, onDelete = ReferenceOption.RESTRICT)
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val actorUserId = reference("actor_user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val actorName = varchar("actor_name", 180)
    val actorRole = varchar("actor_role", 20)
    val eventType = varchar("event_type", 64)
    val previousStatus = varchar("previous_status", 30).default("")
    val newStatus = varchar("new_status", 30).default("")
    val description = text("description")
    val timestamp = timestampWithTimeZone("timestamp")
}

object RentSchedulesTable : LongIdTable("rent_schedules") {
    val contractId = reference("contract_id", PropertyContractsTable, onDelete = ReferenceOption.RESTRICT)
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val payerUserId = reference("payer_user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val payerEmail = varchar("payer_email", 180).default("")
    val ownerId = reference("owner_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val agentId = reference("agent_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val installmentNumber = integer("installment_number")
    val periodLabel = varchar("period_label", 120)
    val dueDate = date("due_date")
    val amountMga = decimal("amount_mga", 18, 2)
    val status = varchar("status", 30).default("DUE")
    val paidAt = timestampWithTimeZone("paid_at").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")

    init {
        uniqueIndex("uq_rent_schedules_contract_installment", contractId, installmentNumber)
    }
}

object PaymentTransactionsTable : LongIdTable("payment_transactions") {
    val scheduleId = reference("schedule_id", RentSchedulesTable, onDelete = ReferenceOption.RESTRICT).nullable()
    val contractId = reference("contract_id", PropertyContractsTable, onDelete = ReferenceOption.RESTRICT)
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val payerUserId = reference("payer_user_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val beneficiaryUserId = reference("beneficiary_user_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val amountMga = decimal("amount_mga", 18, 2)
    val paymentMethod = varchar("payment_method", 30).default("MVOLA")
    val referenceCode = varchar("reference_code", 120)
    val note = text("note").default("")
    val status = varchar("status", 30).default("PENDING_CONFIRMATION")
    val submittedAt = timestampWithTimeZone("submitted_at")
    val confirmedByUserId = reference("confirmed_by_user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val confirmedAt = timestampWithTimeZone("confirmed_at").nullable()
    val rejectionReason = text("rejection_reason").default("")
    val clientMutationUuid = uuid("client_mutation_uuid").uniqueIndex("uq_payments_mutation_uuid").nullable()
    val updatedAt = timestampWithTimeZone("updated_at")
}

object PaymentReceiptsTable : LongIdTable("payment_receipts") {
    val receiptNumber = varchar("receipt_number", 80).uniqueIndex("uq_receipts_number")
    val transactionId = reference("transaction_id", PaymentTransactionsTable, onDelete = ReferenceOption.RESTRICT)
        .uniqueIndex("uq_receipts_transaction_id")
    val scheduleId = reference("schedule_id", RentSchedulesTable, onDelete = ReferenceOption.RESTRICT).nullable()
    val contractId = reference("contract_id", PropertyContractsTable, onDelete = ReferenceOption.RESTRICT)
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val payerUserId = reference("payer_user_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val payerName = varchar("payer_name", 180)
    val beneficiaryName = varchar("beneficiary_name", 180)
    val propertyTitle = varchar("property_title", 255)
    val periodLabel = varchar("period_label", 120)
    val amountMga = decimal("amount_mga", 18, 2)
    val paymentMethod = varchar("payment_method", 30)
    val referenceCode = varchar("reference_code", 120)
    val issuedAt = timestampWithTimeZone("issued_at")
}

object FinancialAuditLogsTable : LongIdTable("financial_audit_logs") {
    val contractId = reference("contract_id", PropertyContractsTable, onDelete = ReferenceOption.RESTRICT)
    val scheduleId = reference("schedule_id", RentSchedulesTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val transactionId = reference("transaction_id", PaymentTransactionsTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val actorUserId = reference("actor_user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val actorRole = varchar("actor_role", 20)
    val action = varchar("action", 64)
    val details = text("details")
    val amountMga = decimal("amount_mga", 18, 2).default(BigDecimal.ZERO)
    val timestamp = timestampWithTimeZone("timestamp")
}

object CommissionConfigTable : Table("commission_config") {
    val id = short("id").default(1)
    val saleRatePercent = decimal("sale_rate_percent", 5, 2).default(BigDecimal("5.00"))
    val rentRatePercent = decimal("rent_rate_percent", 5, 2).default(BigDecimal("10.00"))
    val agentSharePercent = decimal("agent_share_percent", 5, 2).default(BigDecimal("70.00"))
    val platformSharePercent = decimal("platform_share_percent", 5, 2).default(BigDecimal("30.00"))
    val updatedByAdminId = reference("updated_by_admin_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val updatedAt = timestampWithTimeZone("updated_at")

    override val primaryKey = PrimaryKey(id)
}

object CommissionRecordsTable : LongIdTable("commission_records") {
    val contractId = reference("contract_id", PropertyContractsTable, onDelete = ReferenceOption.RESTRICT)
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val paymentTransactionId = reference("payment_transaction_id", PaymentTransactionsTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val agentId = reference("agent_id", UsersTable, onDelete = ReferenceOption.RESTRICT).nullable()
    val ownerId = reference("owner_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val transactionType = varchar("transaction_type", 20)
    val baseAmountMga = decimal("base_amount_mga", 18, 2)
    val ratePercent = decimal("rate_percent", 5, 2)
    val totalCommissionMga = decimal("total_commission_mga", 18, 2)
    val agentAmountMga = decimal("agent_amount_mga", 18, 2)
    val platformAmountMga = decimal("platform_amount_mga", 18, 2)
    val status = varchar("status", 20).default("CALCULATED")
    val payoutReference = varchar("payout_reference", 120).default("")
    val validatedByAdminId = reference("validated_by_admin_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val validatedAt = timestampWithTimeZone("validated_at").nullable()
    val paidByAdminId = reference("paid_by_admin_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val paidAt = timestampWithTimeZone("paid_at").nullable()
    val notes = text("notes").default("")
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}
