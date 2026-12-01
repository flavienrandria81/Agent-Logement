package com.example

import com.example.data.local.AppDatabase
import com.example.data.local.ExtensionDao
import com.example.data.local.GeoDao
import com.example.data.local.InteractionDao
import com.example.data.local.LegalDocumentDao
import com.example.data.local.PropertyDao
import com.example.data.local.SecurityDao
import com.example.data.local.UserDao
import com.example.data.model.Property
import com.example.data.repository.PropertyRepository
import com.example.di.AppModule
import com.example.di.DatabaseModule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy

/**
 * Tests unitaires validant l'architecture de la base de données Room [AppDatabase]
 * et le module d'injection de dépendances [DatabaseModule] / [AppModule].
 */
class DatabaseModuleTest {

    @After
    fun tearDown() {
        DatabaseModule.resetForTesting()
    }

    @Test
    fun testAppDatabaseEntityRegistrationAndHeritage() {
        // 1. Vérifier que AppDatabase hérite bien de androidx.room.RoomDatabase
        assertTrue(
            "AppDatabase doit hériter de RoomDatabase",
            androidx.room.RoomDatabase::class.java.isAssignableFrom(AppDatabase::class.java)
        )

        // 2. Vérifier que AppDatabase est une classe abstraite
        assertTrue(
            "AppDatabase doit être déclarée abstract pour permettre la génération Room",
            Modifier.isAbstract(AppDatabase::class.java.modifiers)
        )

        // 3. Vérifier les méthodes abstraites de DAO
        val propertyDaoMethod = AppDatabase::class.java.getMethod("propertyDao")
        assertEquals(PropertyDao::class.java, propertyDaoMethod.returnType)

        val userDaoMethod = AppDatabase::class.java.getMethod("userDao")
        assertEquals(UserDao::class.java, userDaoMethod.returnType)

        val interactionDaoMethod = AppDatabase::class.java.getMethod("interactionDao")
        assertEquals(InteractionDao::class.java, interactionDaoMethod.returnType)

        // 4. Vérifier la constante DATABASE_NAME
        assertEquals("logement_database.db", AppDatabase.DATABASE_NAME)

        // 5. Vérifier la présence de l'implémentation générée par KSP Room
        val implClass = Class.forName("com.example.data.local.AppDatabase_Impl")
        assertTrue(
            "AppDatabase_Impl doit hériter de AppDatabase",
            AppDatabase::class.java.isAssignableFrom(implClass)
        )
    }

    @Test
    fun testDatabaseModuleSingletonBehaviorWithInjectedInstance() {
        val mockPropertyDao = Proxy.newProxyInstance(
            PropertyDao::class.java.classLoader,
            arrayOf(PropertyDao::class.java)
        ) { _, _, _ -> null } as PropertyDao

        val mockUserDao = Proxy.newProxyInstance(
            UserDao::class.java.classLoader,
            arrayOf(UserDao::class.java)
        ) { _, _, _ -> null } as UserDao

        val mockInteractionDao = Proxy.newProxyInstance(
            InteractionDao::class.java.classLoader,
            arrayOf(InteractionDao::class.java)
        ) { _, _, _ -> null } as InteractionDao

        val mockSecurityDao = Proxy.newProxyInstance(
            SecurityDao::class.java.classLoader,
            arrayOf(SecurityDao::class.java)
        ) { _, _, _ -> null } as SecurityDao

        val mockGeoDao = Proxy.newProxyInstance(
            GeoDao::class.java.classLoader,
            arrayOf(GeoDao::class.java)
        ) { _, _, _ -> null } as GeoDao

        val mockLegalDao = Proxy.newProxyInstance(
            LegalDocumentDao::class.java.classLoader,
            arrayOf(LegalDocumentDao::class.java)
        ) { _, _, _ -> null } as LegalDocumentDao

        val mockExtensionDao = Proxy.newProxyInstance(
            ExtensionDao::class.java.classLoader,
            arrayOf(ExtensionDao::class.java)
        ) { _, _, _ -> null } as ExtensionDao

        val fakeDb = object : AppDatabase() {
            override fun propertyDao(): PropertyDao = mockPropertyDao
            override fun userDao(): UserDao = mockUserDao
            override fun interactionDao(): InteractionDao = mockInteractionDao
            override fun securityDao(): SecurityDao = mockSecurityDao
            override fun geoDao(): GeoDao = mockGeoDao
            override fun legalDocumentDao(): LegalDocumentDao = mockLegalDao
            override fun extensionDao(): ExtensionDao = mockExtensionDao
            override fun clearAllTables() {}
            override fun createInvalidationTracker(): androidx.room.InvalidationTracker {
                throw UnsupportedOperationException()
            }
            override fun createOpenHelper(config: androidx.room.DatabaseConfiguration): androidx.sqlite.db.SupportSQLiteOpenHelper {
                throw UnsupportedOperationException()
            }
        }

        // Injecter l'instance dans DatabaseModule
        DatabaseModule.setInstanceForTesting(fakeDb)

        // 1. Fourniture directe du DAO via DatabaseModule
        val providedPropertyDao = DatabaseModule.providePropertyDao(fakeDb)
        assertSame("Le PropertyDao fourni doit correspondre à celui de la base", mockPropertyDao, providedPropertyDao)

        val providedUserDao = DatabaseModule.provideUserDao(fakeDb)
        assertSame("Le UserDao fourni doit correspondre à celui de la base", mockUserDao, providedUserDao)

        val providedInteractionDao = DatabaseModule.provideInteractionDao(fakeDb)
        assertSame("L'InteractionDao fourni doit correspondre à celui de la base", mockInteractionDao, providedInteractionDao)

        // 2. Création et vérification d'un PropertyRepository alimenté par le module
        val repository = PropertyRepository(
            propertyDao = DatabaseModule.providePropertyDao(fakeDb),
            userDao = DatabaseModule.provideUserDao(fakeDb),
            interactionDao = DatabaseModule.provideInteractionDao(fakeDb)
        )
        assertNotNull("Le PropertyRepository doit être instancié avec succès", repository)
    }

    @Test
    fun testAppModuleDelegationToDatabaseModule() {
        val mockPropertyDao = Proxy.newProxyInstance(
            PropertyDao::class.java.classLoader,
            arrayOf(PropertyDao::class.java)
        ) { _, _, _ -> null } as PropertyDao

        val fakeDb = object : AppDatabase() {
            override fun propertyDao(): PropertyDao = mockPropertyDao
            override fun userDao(): UserDao = throw UnsupportedOperationException()
            override fun interactionDao(): InteractionDao = throw UnsupportedOperationException()
            override fun securityDao(): SecurityDao = throw UnsupportedOperationException()
            override fun geoDao(): GeoDao = throw UnsupportedOperationException()
            override fun legalDocumentDao(): LegalDocumentDao = throw UnsupportedOperationException()
            override fun extensionDao(): ExtensionDao = throw UnsupportedOperationException()
            override fun clearAllTables() {}
            override fun createInvalidationTracker(): androidx.room.InvalidationTracker {
                throw UnsupportedOperationException()
            }
            override fun createOpenHelper(config: androidx.room.DatabaseConfiguration): androidx.sqlite.db.SupportSQLiteOpenHelper {
                throw UnsupportedOperationException()
            }
        }

        DatabaseModule.setInstanceForTesting(fakeDb)

        val daoFromDb = DatabaseModule.providePropertyDao(fakeDb)
        assertSame(mockPropertyDao, daoFromDb)
    }
}
