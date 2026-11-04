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
        SecurityAuditLog::class
    ],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun propertyDao(): PropertyDao
    abstract fun interactionDao(): InteractionDao
    abstract fun securityDao(): SecurityDao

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
