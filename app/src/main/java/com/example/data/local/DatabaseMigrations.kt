package com.example.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseMigrations {

    val MIGRATION_13_14: Migration = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {

            db.execSQL("ALTER TABLE property_contracts ADD COLUMN clientUserId INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE property_contracts ADD COLUMN agentId INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE property_contracts ADD COLUMN commissionRate REAL NOT NULL DEFAULT 0.0")
            db.execSQL("ALTER TABLE property_contracts ADD COLUMN clientConfirmedAt INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE property_contracts ADD COLUMN completedAt INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE property_contracts ADD COLUMN cancellationReason TEXT NOT NULL DEFAULT ''")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_property_contracts_clientUserId ON property_contracts(clientUserId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_property_contracts_agentId ON property_contracts(agentId)")

            db.execSQL("ALTER TABLE visit_requests ADD COLUMN completedNotes TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE visit_requests ADD COLUMN cancellationReason TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE visit_requests ADD COLUMN rescheduledFromVisitId INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE visit_requests ADD COLUMN completedAt INTEGER DEFAULT NULL")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS contract_events (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    contractId INTEGER NOT NULL,
                    propertyId INTEGER NOT NULL,
                    actorUserId INTEGER NOT NULL,
                    actorName TEXT NOT NULL,
                    actorRole TEXT NOT NULL,
                    eventType TEXT NOT NULL,
                    previousStatus TEXT NOT NULL,
                    newStatus TEXT NOT NULL,
                    description TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    FOREIGN KEY(contractId) REFERENCES property_contracts(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_contract_events_contractId ON contract_events(contractId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_contract_events_propertyId ON contract_events(propertyId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_contract_events_timestamp ON contract_events(timestamp)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS rent_schedules (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    contractId INTEGER NOT NULL,
                    propertyId INTEGER NOT NULL,
                    payerUserId INTEGER DEFAULT NULL,
                    payerEmail TEXT NOT NULL,
                    ownerId INTEGER NOT NULL,
                    agentId INTEGER DEFAULT NULL,
                    installmentNumber INTEGER NOT NULL,
                    periodLabel TEXT NOT NULL,
                    dueDateMillis INTEGER NOT NULL,
                    dueDateLabel TEXT NOT NULL,
                    amountMga REAL NOT NULL,
                    status TEXT NOT NULL,
                    paidAt INTEGER DEFAULT NULL,
                    createdAt INTEGER NOT NULL,
                    FOREIGN KEY(contractId) REFERENCES property_contracts(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_rent_schedules_contractId ON rent_schedules(contractId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_rent_schedules_propertyId ON rent_schedules(propertyId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_rent_schedules_payerUserId ON rent_schedules(payerUserId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_rent_schedules_ownerId ON rent_schedules(ownerId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_rent_schedules_agentId ON rent_schedules(agentId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_rent_schedules_status ON rent_schedules(status)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS payment_transactions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    scheduleId INTEGER NOT NULL,
                    contractId INTEGER NOT NULL,
                    propertyId INTEGER NOT NULL,
                    payerUserId INTEGER NOT NULL,
                    beneficiaryUserId INTEGER NOT NULL,
                    amountMga REAL NOT NULL,
                    paymentMethod TEXT NOT NULL,
                    referenceCode TEXT NOT NULL,
                    note TEXT NOT NULL,
                    status TEXT NOT NULL,
                    submittedAt INTEGER NOT NULL,
                    confirmedByUserId INTEGER DEFAULT NULL,
                    confirmedAt INTEGER DEFAULT NULL,
                    rejectionReason TEXT NOT NULL,
                    FOREIGN KEY(scheduleId) REFERENCES rent_schedules(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_scheduleId ON payment_transactions(scheduleId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_contractId ON payment_transactions(contractId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_propertyId ON payment_transactions(propertyId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_payerUserId ON payment_transactions(payerUserId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_beneficiaryUserId ON payment_transactions(beneficiaryUserId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_status ON payment_transactions(status)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS payment_receipts (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    receiptNumber TEXT NOT NULL,
                    transactionId INTEGER NOT NULL,
                    scheduleId INTEGER NOT NULL,
                    contractId INTEGER NOT NULL,
                    propertyId INTEGER NOT NULL,
                    payerUserId INTEGER NOT NULL,
                    payerName TEXT NOT NULL,
                    beneficiaryName TEXT NOT NULL,
                    propertyTitle TEXT NOT NULL,
                    periodLabel TEXT NOT NULL,
                    amountMga REAL NOT NULL,
                    paymentMethod TEXT NOT NULL,
                    referenceCode TEXT NOT NULL,
                    issuedAt INTEGER NOT NULL,
                    FOREIGN KEY(transactionId) REFERENCES payment_transactions(id) ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_payment_receipts_receiptNumber ON payment_receipts(receiptNumber)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_receipts_transactionId ON payment_receipts(transactionId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_receipts_contractId ON payment_receipts(contractId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_receipts_payerUserId ON payment_receipts(payerUserId)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS financial_audit_logs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    contractId INTEGER NOT NULL,
                    scheduleId INTEGER DEFAULT NULL,
                    transactionId INTEGER DEFAULT NULL,
                    actorUserId INTEGER NOT NULL,
                    actorRole TEXT NOT NULL,
                    action TEXT NOT NULL,
                    details TEXT NOT NULL,
                    amountMga REAL NOT NULL,
                    timestamp INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_audit_logs_contractId ON financial_audit_logs(contractId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_audit_logs_transactionId ON financial_audit_logs(transactionId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_audit_logs_timestamp ON financial_audit_logs(timestamp)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS identity_documents (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    userId INTEGER NOT NULL,
                    userRole TEXT NOT NULL,
                    documentType TEXT NOT NULL,
                    documentNumber TEXT NOT NULL,
                    professionalReference TEXT NOT NULL,
                    originalFileName TEXT NOT NULL,
                    storedFilePath TEXT NOT NULL,
                    mimeType TEXT NOT NULL,
                    fileSizeBytes INTEGER NOT NULL,
                    sha256Checksum TEXT NOT NULL,
                    status TEXT NOT NULL,
                    reviewNotes TEXT NOT NULL,
                    reviewedByAdminId INTEGER DEFAULT NULL,
                    reviewedAt INTEGER DEFAULT NULL,
                    submittedAt INTEGER NOT NULL,
                    FOREIGN KEY(userId) REFERENCES users(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_identity_documents_userId ON identity_documents(userId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_identity_documents_status ON identity_documents(status)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS identity_review_logs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    documentId INTEGER NOT NULL,
                    targetUserId INTEGER NOT NULL,
                    actorUserId INTEGER NOT NULL,
                    actorRole TEXT NOT NULL,
                    action TEXT NOT NULL,
                    previousStatus TEXT NOT NULL,
                    newStatus TEXT NOT NULL,
                    notes TEXT NOT NULL,
                    timestamp INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_identity_review_logs_targetUserId ON identity_review_logs(targetUserId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_identity_review_logs_documentId ON identity_review_logs(documentId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_identity_review_logs_timestamp ON identity_review_logs(timestamp)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS commission_config (
                    id INTEGER PRIMARY KEY NOT NULL,
                    saleRatePercent REAL NOT NULL,
                    rentRatePercent REAL NOT NULL,
                    agentSharePercent REAL NOT NULL,
                    platformSharePercent REAL NOT NULL,
                    updatedByAdminId INTEGER DEFAULT NULL,
                    updatedAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO commission_config (id, saleRatePercent, rentRatePercent, agentSharePercent, platformSharePercent, updatedByAdminId, updatedAt)
                VALUES (1, 5.0, 10.0, 70.0, 30.0, NULL, ${System.currentTimeMillis()})
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS commission_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    contractId INTEGER NOT NULL,
                    propertyId INTEGER NOT NULL,
                    paymentTransactionId INTEGER DEFAULT NULL,
                    agentId INTEGER NOT NULL,
                    ownerId INTEGER NOT NULL,
                    transactionType TEXT NOT NULL,
                    baseAmountMga REAL NOT NULL,
                    ratePercent REAL NOT NULL,
                    totalCommissionMga REAL NOT NULL,
                    agentAmountMga REAL NOT NULL,
                    platformAmountMga REAL NOT NULL,
                    status TEXT NOT NULL,
                    payoutReference TEXT NOT NULL,
                    validatedByAdminId INTEGER DEFAULT NULL,
                    validatedAt INTEGER DEFAULT NULL,
                    paidByAdminId INTEGER DEFAULT NULL,
                    paidAt INTEGER DEFAULT NULL,
                    notes TEXT NOT NULL,
                    createdAt INTEGER NOT NULL,
                    FOREIGN KEY(contractId) REFERENCES property_contracts(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_commission_records_contractId ON commission_records(contractId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_commission_records_propertyId ON commission_records(propertyId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_commission_records_agentId ON commission_records(agentId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_commission_records_status ON commission_records(status)")
        }
    }

    val MIGRATION_14_15: Migration = object : Migration(14, 15) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val syncedTables = listOf(
                "users",
                "properties",
                "visit_requests",
                "conversations",
                "messages",
                "notifications",
                "reports",
                "property_inquiries",
                "property_contracts",
                "rent_schedules",
                "payment_transactions",
                "payment_receipts",
                "commission_records"
            )
            syncedTables.forEach { table ->
                db.execSQL("ALTER TABLE $table ADD COLUMN serverId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE $table ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY'")
                db.execSQL("ALTER TABLE $table ADD COLUMN lastSyncedAt INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE $table ADD COLUMN clientMutationUuid TEXT DEFAULT NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_${table}_serverId ON $table(serverId)")
            }

            listOf("properties", "visit_requests", "property_inquiries").forEach { table ->
                db.execSQL("CREATE INDEX IF NOT EXISTS index_${table}_syncStatus ON $table(syncStatus)")
            }
        }
    }

    val MIGRATION_15_16: Migration = object : Migration(15, 16) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("PRAGMA foreign_keys=OFF")
            try {
                // 1. Rebuild payment_transactions with nullable scheduleId
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS payment_transactions_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        scheduleId INTEGER DEFAULT NULL,
                        contractId INTEGER NOT NULL,
                        propertyId INTEGER NOT NULL,
                        payerUserId INTEGER NOT NULL,
                        beneficiaryUserId INTEGER NOT NULL,
                        amountMga REAL NOT NULL,
                        paymentMethod TEXT NOT NULL,
                        referenceCode TEXT NOT NULL,
                        note TEXT NOT NULL,
                        status TEXT NOT NULL,
                        submittedAt INTEGER NOT NULL,
                        confirmedByUserId INTEGER DEFAULT NULL,
                        confirmedAt INTEGER DEFAULT NULL,
                        rejectionReason TEXT NOT NULL,
                        serverId INTEGER DEFAULT NULL,
                        syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                        lastSyncedAt INTEGER DEFAULT NULL,
                        clientMutationUuid TEXT DEFAULT NULL,
                        FOREIGN KEY(scheduleId) REFERENCES rent_schedules(id) ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO payment_transactions_new (
                        id, scheduleId, contractId, propertyId, payerUserId, beneficiaryUserId,
                        amountMga, paymentMethod, referenceCode, note, status, submittedAt,
                        confirmedByUserId, confirmedAt, rejectionReason, serverId, syncStatus,
                        lastSyncedAt, clientMutationUuid
                    )
                    SELECT
                        id, scheduleId, contractId, propertyId, payerUserId, beneficiaryUserId,
                        amountMga, paymentMethod, referenceCode, note, status, submittedAt,
                        confirmedByUserId, confirmedAt, rejectionReason, serverId, syncStatus,
                        lastSyncedAt, clientMutationUuid
                    FROM payment_transactions
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE payment_transactions")
                db.execSQL("ALTER TABLE payment_transactions_new RENAME TO payment_transactions")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_scheduleId ON payment_transactions(scheduleId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_contractId ON payment_transactions(contractId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_propertyId ON payment_transactions(propertyId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_payerUserId ON payment_transactions(payerUserId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_beneficiaryUserId ON payment_transactions(beneficiaryUserId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_status ON payment_transactions(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_transactions_serverId ON payment_transactions(serverId)")

                // 2. Rebuild payment_receipts with nullable scheduleId
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS payment_receipts_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        receiptNumber TEXT NOT NULL,
                        transactionId INTEGER NOT NULL,
                        scheduleId INTEGER DEFAULT NULL,
                        contractId INTEGER NOT NULL,
                        propertyId INTEGER NOT NULL,
                        payerUserId INTEGER NOT NULL,
                        payerName TEXT NOT NULL,
                        beneficiaryName TEXT NOT NULL,
                        propertyTitle TEXT NOT NULL,
                        periodLabel TEXT NOT NULL,
                        amountMga REAL NOT NULL,
                        paymentMethod TEXT NOT NULL,
                        referenceCode TEXT NOT NULL,
                        issuedAt INTEGER NOT NULL,
                        serverId INTEGER DEFAULT NULL,
                        syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                        lastSyncedAt INTEGER DEFAULT NULL,
                        clientMutationUuid TEXT DEFAULT NULL,
                        FOREIGN KEY(transactionId) REFERENCES payment_transactions(id) ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO payment_receipts_new (
                        id, receiptNumber, transactionId, scheduleId, contractId, propertyId,
                        payerUserId, payerName, beneficiaryName, propertyTitle, periodLabel,
                        amountMga, paymentMethod, referenceCode, issuedAt, serverId, syncStatus,
                        lastSyncedAt, clientMutationUuid
                    )
                    SELECT
                        id, receiptNumber, transactionId, scheduleId, contractId, propertyId,
                        payerUserId, payerName, beneficiaryName, propertyTitle, periodLabel,
                        amountMga, paymentMethod, referenceCode, issuedAt, serverId, syncStatus,
                        lastSyncedAt, clientMutationUuid
                    FROM payment_receipts
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE payment_receipts")
                db.execSQL("ALTER TABLE payment_receipts_new RENAME TO payment_receipts")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_payment_receipts_receiptNumber ON payment_receipts(receiptNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_receipts_transactionId ON payment_receipts(transactionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_receipts_contractId ON payment_receipts(contractId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_receipts_payerUserId ON payment_receipts(payerUserId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payment_receipts_serverId ON payment_receipts(serverId)")

                // 3. Rebuild commission_records with nullable agentId
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS commission_records_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        contractId INTEGER NOT NULL,
                        propertyId INTEGER NOT NULL,
                        paymentTransactionId INTEGER DEFAULT NULL,
                        agentId INTEGER DEFAULT NULL,
                        ownerId INTEGER NOT NULL,
                        transactionType TEXT NOT NULL,
                        baseAmountMga REAL NOT NULL,
                        ratePercent REAL NOT NULL,
                        totalCommissionMga REAL NOT NULL,
                        agentAmountMga REAL NOT NULL,
                        platformAmountMga REAL NOT NULL,
                        status TEXT NOT NULL,
                        payoutReference TEXT NOT NULL,
                        validatedByAdminId INTEGER DEFAULT NULL,
                        validatedAt INTEGER DEFAULT NULL,
                        paidByAdminId INTEGER DEFAULT NULL,
                        paidAt INTEGER DEFAULT NULL,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        serverId INTEGER DEFAULT NULL,
                        syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                        lastSyncedAt INTEGER DEFAULT NULL,
                        clientMutationUuid TEXT DEFAULT NULL,
                        FOREIGN KEY(contractId) REFERENCES property_contracts(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO commission_records_new (
                        id, contractId, propertyId, paymentTransactionId, agentId, ownerId,
                        transactionType, baseAmountMga, ratePercent, totalCommissionMga,
                        agentAmountMga, platformAmountMga, status, payoutReference,
                        validatedByAdminId, validatedAt, paidByAdminId, paidAt, notes,
                        createdAt, serverId, syncStatus, lastSyncedAt, clientMutationUuid
                    )
                    SELECT
                        id, contractId, propertyId, paymentTransactionId, agentId, ownerId,
                        transactionType, baseAmountMga, ratePercent, totalCommissionMga,
                        agentAmountMga, platformAmountMga, status, payoutReference,
                        validatedByAdminId, validatedAt, paidByAdminId, paidAt, notes,
                        createdAt, serverId, syncStatus, lastSyncedAt, clientMutationUuid
                    FROM commission_records
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE commission_records")
                db.execSQL("ALTER TABLE commission_records_new RENAME TO commission_records")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_commission_records_contractId ON commission_records(contractId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_commission_records_propertyId ON commission_records(propertyId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_commission_records_agentId ON commission_records(agentId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_commission_records_status ON commission_records(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_commission_records_serverId ON commission_records(serverId)")
            } finally {
                db.execSQL("PRAGMA foreign_keys=ON")
            }
        }
    }
}

