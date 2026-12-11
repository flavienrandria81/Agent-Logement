package com.madaimmo.backend.db.tables

import org.jetbrains.exposed.sql.Table

object SchemaRegistry {
    val bootstrapTables: List<Table> = listOf(
        BackendBootstrapMetadataTable
    )

    val domainTables: List<Table> = listOf(
        // Domaine 1 : Utilisateurs, Agences, KYC & Sécurité (5)
        AgenciesTable,
        UsersTable,
        IdentityDocumentsTable,
        IdentityReviewLogsTable,
        SecurityAuditLogsTable,
        RefreshTokensTable,
        PasswordResetTokensTable,
        UserFcmTokensTable,
        // Domaine 2 : Biens immobiliers, Images & Historique (3)
        PropertiesTable,
        PropertyImagesTable,
        PropertyChangeLogsTable,
        // Domaine 3 : Offres, Visites, Messagerie, Notifications, Favoris, Alertes, Vues & Signalements (11)
        PropertyInquiriesTable,
        VisitRequestsTable,
        ConversationsTable,
        ConversationParticipantsTable,
        MessagesTable,
        NotificationsTable,
        NotificationDeliveryLogsTable,
        FavoritesTable,
        PropertyAlertsTable,
        PropertyViewsTable,
        ReportsTable,
        // Domaine 4 : Contrats, Échéanciers, Paiements, Quittances & Commissions (8)
        PropertyContractsTable,
        ContractEventsTable,
        RentSchedulesTable,
        PaymentTransactionsTable,
        PaymentReceiptsTable,
        FinancialAuditLogsTable,
        CommissionConfigTable,
        CommissionRecordsTable,
        // Domaine 5 : Dossiers Juridiques Fonciers (6)
        DocumentCategoriesTable,
        PropertyLegalProfilesTable,
        PropertyLegalConfigsTable,
        PropertyDocumentsTable,
        DocumentVerificationsTable,
        DocumentVerificationHistoryTable,
        // Domaine 6 : Référentiel Géographique Madagascar (7)
        GeoRegionsTable,
        GeoDistrictsTable,
        GeoCommunesTable,
        GeoFokontanyTable,
        GeoQuartiersTable,
        GeoSyncMetadataTable,
        MadagascarLocationsTable
    )

    val allTables: List<Table> = bootstrapTables + domainTables
}
