package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.Agency
import com.example.data.model.Conversation
import com.example.data.model.ConversationParticipant
import com.example.data.model.Favorite
import com.example.data.model.Message
import com.example.data.model.Notification
import com.example.data.model.Property
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyInquiry
import com.example.data.model.PropertyView
import com.example.data.model.Report
import com.example.data.model.SecurityAuditLog
import com.example.data.model.User
import com.example.data.model.VisitRequest

import com.example.data.model.GeoCommune
import com.example.data.model.GeoDistrict
import com.example.data.model.GeoFokontany
import com.example.data.model.GeoQuartier
import com.example.data.model.GeoRegion
import com.example.data.model.GeoSyncMetadata
import com.example.data.model.MadagascarLocation
import com.example.data.model.PropertyAlert
import com.example.data.model.PropertyChangeLog
import com.example.data.model.PropertyContract
import com.example.data.model.CommissionConfig
import com.example.data.model.CommissionRecord
import com.example.data.model.ContractEvent
import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentVerification
import com.example.data.model.DocumentVerificationHistory
import com.example.data.model.FinancialAuditLog
import com.example.data.model.IdentityDocument
import com.example.data.model.IdentityReviewLog
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PropertyDocument
import com.example.data.model.PropertyLegalProfile
import com.example.data.model.PropertyLegalRequirement
import com.example.data.model.RentSchedule

@Database(
    entities = [
        User::class,
        Agency::class,
        Property::class,
        PropertyImage::class,
        Favorite::class,
        VisitRequest::class,
        PropertyInquiry::class,
        Conversation::class,
        ConversationParticipant::class,
        Message::class,
        Notification::class,
        Report::class,
        PropertyView::class,
        SecurityAuditLog::class,
        PropertyAlert::class,
        PropertyContract::class,
        PropertyChangeLog::class,
        MadagascarLocation::class,
        GeoRegion::class,
        GeoDistrict::class,
        GeoCommune::class,
        GeoFokontany::class,
        GeoQuartier::class,
        GeoSyncMetadata::class,
        DocumentCategory::class,
        PropertyLegalProfile::class,
        PropertyLegalRequirement::class,
        PropertyDocument::class,
        DocumentVerification::class,
        DocumentVerificationHistory::class,
        ContractEvent::class,
        RentSchedule::class,
        PaymentTransaction::class,
        PaymentReceipt::class,
        FinancialAuditLog::class,
        IdentityDocument::class,
        IdentityReviewLog::class,
        CommissionConfig::class,
        CommissionRecord::class
    ],
    version = 14,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun propertyDao(): PropertyDao
    abstract fun interactionDao(): InteractionDao
    abstract fun securityDao(): SecurityDao
    abstract fun geoDao(): GeoDao
    abstract fun legalDocumentDao(): LegalDocumentDao
    abstract fun extensionDao(): ExtensionDao

    companion object {
        const val DATABASE_NAME = "logement_database.db"

        /**
         * Délègue la récupération de l'instance unique au module d'injection [com.example.di.DatabaseModule].
         */
        fun getDatabase(context: Context): AppDatabase {
            return com.example.di.DatabaseModule.provideDatabase(context)
        }
    }
}
