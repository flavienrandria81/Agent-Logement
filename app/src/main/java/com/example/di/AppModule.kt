package com.example.di

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.InteractionDao
import com.example.data.local.PropertyDao
import com.example.data.local.UserDao
import com.example.data.repository.PropertyRepository
import com.example.data.repository.RealEstateRepository

object AppModule {

    fun provideDatabase(context: Context): AppDatabase =
        DatabaseModule.provideDatabase(context)

    fun providePropertyDao(context: Context): PropertyDao =
        DatabaseModule.providePropertyDao(context)

    fun provideUserDao(context: Context): UserDao =
        DatabaseModule.provideUserDao(context)

    fun provideInteractionDao(context: Context): InteractionDao =
        DatabaseModule.provideInteractionDao(context)

    fun providePropertyRepository(context: Context): PropertyRepository =
        DatabaseModule.providePropertyRepository(context)

    fun provideRealEstateRepository(context: Context): RealEstateRepository =
        DatabaseModule.provideRealEstateRepository(context)

    fun provideApiClient(context: Context): com.example.data.remote.MadaImmoApiClient =
        DatabaseModule.provideApiClient(context)

    fun provideSyncManager(context: Context): com.example.data.remote.SyncManager =
        DatabaseModule.provideSyncManager(context)
}
