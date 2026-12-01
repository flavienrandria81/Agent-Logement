package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.AppDatabase
import com.example.data.local.InteractionDao
import com.example.data.local.PropertyDao
import com.example.data.local.UserDao
import com.example.data.repository.PropertyRepository
import com.example.data.repository.RealEstateRepository

/**
 * Module d'injection de dépendances pour la base de données Room et les DAOs/Repositories associés.
 * Assure la gestion d'un Singleton thread-safe (double-check locking) pour [AppDatabase].
 */
object DatabaseModule {

    @Volatile
    private var instance: AppDatabase? = null

    /**
     * Fournit l'instance unique (Singleton) de [AppDatabase].
     * Utilise le contexte d'application pour éviter les fuites de mémoire.
     */
    fun provideDatabase(context: Context): AppDatabase {
        return instance ?: synchronized(this) {
            instance ?: buildDatabase(context.applicationContext).also { instance = it }
        }
    }

    private fun buildDatabase(context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .addMigrations(com.example.data.local.DatabaseMigrations.MIGRATION_13_14)
            .build()
    }

    /**
     * Fournit le DAO des biens immobiliers [PropertyDao] à partir de la base.
     */
    fun providePropertyDao(database: AppDatabase): PropertyDao = database.propertyDao()

    /**
     * Fournit le DAO des biens immobiliers [PropertyDao] à partir du contexte.
     */
    fun providePropertyDao(context: Context): PropertyDao = provideDatabase(context).propertyDao()

    /**
     * Fournit le DAO des utilisateurs [UserDao] à partir de la base.
     */
    fun provideUserDao(database: AppDatabase): UserDao = database.userDao()

    /**
     * Fournit le DAO des utilisateurs [UserDao] à partir du contexte.
     */
    fun provideUserDao(context: Context): UserDao = provideDatabase(context).userDao()

    /**
     * Fournit le DAO des interactions [InteractionDao] à partir de la base.
     */
    fun provideInteractionDao(database: AppDatabase): InteractionDao = database.interactionDao()

    /**
     * Fournit le DAO des interactions [InteractionDao] à partir du contexte.
     */
    fun provideInteractionDao(context: Context): InteractionDao = provideDatabase(context).interactionDao()

    /**
     * Fournit le DAO de sécurité [SecurityDao] à partir de la base.
     */
    fun provideSecurityDao(database: AppDatabase): com.example.data.local.SecurityDao = database.securityDao()

    /**
     * Fournit le DAO de sécurité [SecurityDao] à partir du contexte.
     */
    fun provideSecurityDao(context: Context): com.example.data.local.SecurityDao = provideDatabase(context).securityDao()

    /**
     * Fournit le DAO géographique [GeoDao] à partir de la base.
     */
    fun provideGeoDao(database: AppDatabase): com.example.data.local.GeoDao = database.geoDao()

    /**
     * Fournit le DAO géographique [GeoDao] à partir du contexte.
     */
    fun provideGeoDao(context: Context): com.example.data.local.GeoDao = provideDatabase(context).geoDao()

    /**
     * Fournit le DAO des dossiers juridiques [LegalDocumentDao] à partir de la base.
     */
    fun provideLegalDocumentDao(database: AppDatabase): com.example.data.local.LegalDocumentDao = database.legalDocumentDao()

    /**
     * Fournit le DAO des dossiers juridiques [LegalDocumentDao] à partir du contexte.
     */
    fun provideLegalDocumentDao(context: Context): com.example.data.local.LegalDocumentDao = provideDatabase(context).legalDocumentDao()

    /**
     * Fournit le DAO des modules d'extension métier [ExtensionDao].
     */
    fun provideExtensionDao(database: AppDatabase): com.example.data.local.ExtensionDao = database.extensionDao()

    fun provideExtensionDao(context: Context): com.example.data.local.ExtensionDao = provideDatabase(context).extensionDao()

    /**
     * Fournit une instance de [PropertyRepository] configurée avec les DAOs Room.
     */
    fun providePropertyRepository(context: Context): PropertyRepository {
        val db = provideDatabase(context)
        return PropertyRepository(
            propertyDao = db.propertyDao(),
            userDao = db.userDao(),
            interactionDao = db.interactionDao()
        )
    }

    /**
     * Fournit une instance de [RealEstateRepository] pour les opérations globales de MadaImmo.
     */
    fun provideRealEstateRepository(context: Context): RealEstateRepository {
        return RealEstateRepository(context.applicationContext)
    }

    /**
     * Réinitialise l'instance Singleton (utile pour l'isolation des tests unitaires).
     */
    internal fun resetForTesting() {
        synchronized(this) {
            try {
                if (instance?.isOpen == true) {
                    instance?.close()
                }
            } catch (_: Throwable) {
                // Ignore failure on closed or mock instance in unit tests
            }
            instance = null
        }
    }

    /**
     * Injecte une instance spécifique (ex: base in-memory pour les tests).
     */
    internal fun setInstanceForTesting(database: AppDatabase) {
        synchronized(this) {
            instance = database
        }
    }
}
