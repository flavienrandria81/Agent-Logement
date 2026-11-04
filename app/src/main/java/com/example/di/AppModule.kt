package com.example.di

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.InteractionDao
import com.example.data.local.PropertyDao
import com.example.data.local.UserDao
import com.example.data.repository.PropertyRepository
import com.example.data.repository.RealEstateRepository

/**
 * Module d'injection de dépendances principal pour l'application MadaImmo.
 * Fournit l'accès centralisé à la base Room [AppDatabase], aux DAOs et aux Repositories.
 */
object AppModule {

    /**
     * Fournit le Singleton de la base de données Room [AppDatabase].
     */
    fun provideDatabase(context: Context): AppDatabase =
        DatabaseModule.provideDatabase(context)

    /**
     * Fournit le DAO [PropertyDao] pour la gestion des annonces immobilières.
     */
    fun providePropertyDao(context: Context): PropertyDao =
        DatabaseModule.providePropertyDao(context)

    /**
     * Fournit le DAO [UserDao].
     */
    fun provideUserDao(context: Context): UserDao =
        DatabaseModule.provideUserDao(context)

    /**
     * Fournit le DAO [InteractionDao].
     */
    fun provideInteractionDao(context: Context): InteractionDao =
        DatabaseModule.provideInteractionDao(context)

    /**
     * Fournit le Repository [PropertyRepository].
     */
    fun providePropertyRepository(context: Context): PropertyRepository =
        DatabaseModule.providePropertyRepository(context)

    /**
     * Fournit le Repository global [RealEstateRepository].
     */
    fun provideRealEstateRepository(context: Context): RealEstateRepository =
        DatabaseModule.provideRealEstateRepository(context)
}
