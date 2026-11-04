package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

/**
 * Custom Application class for Logement.
 * Configures Coil's ImageLoader with optimized memory and disk caches,
 * avoiding repeated image downloads and bitmap re-decodings that cause frame drops.
 */
class LogementApplication : Application(), ImageLoaderFactory {
    val database: com.example.data.local.AppDatabase by lazy {
        com.example.di.DatabaseModule.provideDatabase(this)
    }

    val propertyRepository: com.example.data.repository.PropertyRepository by lazy {
        com.example.di.DatabaseModule.providePropertyRepository(this)
    }

    val realEstateRepository: com.example.data.repository.RealEstateRepository by lazy {
        com.example.di.DatabaseModule.provideRealEstateRepository(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024 * 1024) // 50 MB
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }
}
