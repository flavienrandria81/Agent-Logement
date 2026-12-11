package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.auth.DataStoreTokenStorage
import com.example.data.local.AppDatabase
import com.example.data.local.InteractionDao
import com.example.data.local.PropertyDao
import com.example.data.local.UserDao
import com.example.data.remote.MadaImmoApiClient
import com.example.data.remote.SyncManager
import com.example.data.repository.PropertyRepository
import com.example.data.repository.RealEstateRepository
import com.example.notifications.FcmTokenManager

object DatabaseModule {

    @Volatile
    private var instance: AppDatabase? = null

    @Volatile
    private var tokenStorageInstance: DataStoreTokenStorage? = null

    @Volatile
    private var apiClientInstance: MadaImmoApiClient? = null

    @Volatile
    private var syncManagerInstance: SyncManager? = null

    @Volatile
    private var fcmTokenManagerInstance: FcmTokenManager? = null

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
            .addMigrations(
                com.example.data.local.DatabaseMigrations.MIGRATION_13_14,
                com.example.data.local.DatabaseMigrations.MIGRATION_14_15,
                com.example.data.local.DatabaseMigrations.MIGRATION_15_16
            )
            .build()
    }

    fun providePropertyDao(database: AppDatabase): PropertyDao = database.propertyDao()

    fun providePropertyDao(context: Context): PropertyDao = provideDatabase(context).propertyDao()

    fun provideUserDao(database: AppDatabase): UserDao = database.userDao()

    fun provideUserDao(context: Context): UserDao = provideDatabase(context).userDao()

    fun provideInteractionDao(database: AppDatabase): InteractionDao = database.interactionDao()

    fun provideInteractionDao(context: Context): InteractionDao = provideDatabase(context).interactionDao()

    fun provideSecurityDao(database: AppDatabase): com.example.data.local.SecurityDao = database.securityDao()

    fun provideSecurityDao(context: Context): com.example.data.local.SecurityDao = provideDatabase(context).securityDao()

    fun provideGeoDao(database: AppDatabase): com.example.data.local.GeoDao = database.geoDao()

    fun provideGeoDao(context: Context): com.example.data.local.GeoDao = provideDatabase(context).geoDao()

    fun provideLegalDocumentDao(database: AppDatabase): com.example.data.local.LegalDocumentDao = database.legalDocumentDao()

    fun provideLegalDocumentDao(context: Context): com.example.data.local.LegalDocumentDao = provideDatabase(context).legalDocumentDao()

    fun provideExtensionDao(database: AppDatabase): com.example.data.local.ExtensionDao = database.extensionDao()

    fun provideExtensionDao(context: Context): com.example.data.local.ExtensionDao = provideDatabase(context).extensionDao()

    fun providePropertyRepository(context: Context): PropertyRepository {
        val db = provideDatabase(context)
        return PropertyRepository(
            propertyDao = db.propertyDao(),
            userDao = db.userDao(),
            interactionDao = db.interactionDao()
        )
    }

    fun provideRealEstateRepository(context: Context): RealEstateRepository {
        return RealEstateRepository(context.applicationContext)
    }

    fun provideTokenStorage(context: Context): DataStoreTokenStorage {
        return tokenStorageInstance ?: synchronized(this) {
            tokenStorageInstance ?: DataStoreTokenStorage(context.applicationContext).also { tokenStorageInstance = it }
        }
    }

    fun provideApiClient(context: Context): MadaImmoApiClient {
        return apiClientInstance ?: synchronized(this) {
            apiClientInstance ?: MadaImmoApiClient(tokenStorage = provideTokenStorage(context)).also {
                apiClientInstance = it
            }
        }
    }

    fun provideSyncManager(context: Context): SyncManager {
        return syncManagerInstance ?: synchronized(this) {
            syncManagerInstance ?: SyncManager(
                database = provideDatabase(context),
                apiClient = provideApiClient(context),
                tokenStorage = provideTokenStorage(context),
                fcmTokenManager = provideFcmTokenManager(context)
            ).also { syncManagerInstance = it }
        }
    }

    fun provideFcmTokenManager(context: Context): FcmTokenManager {
        return fcmTokenManagerInstance ?: synchronized(this) {
            fcmTokenManagerInstance ?: FcmTokenManager(
                context = context.applicationContext,
                apiClient = provideApiClient(context),
                tokenStorage = provideTokenStorage(context)
            ).also { fcmTokenManagerInstance = it }
        }
    }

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
            apiClientInstance = null
            syncManagerInstance = null
            tokenStorageInstance = null
            fcmTokenManagerInstance = null
        }
    }

    internal fun setInstanceForTesting(database: AppDatabase) {
        synchronized(this) {
            instance = database
        }
    }
}
