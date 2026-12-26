package com.cinefin.tv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.cinefin.tv.data.api.JellyfinRepository
import com.cinefin.tv.data.local.SessionPreferences

class CinefinApp : Application(), ImageLoaderFactory {

    lateinit var preferences: SessionPreferences
        private set

    lateinit var repository: JellyfinRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = SessionPreferences(this)
        repository = JellyfinRepository(preferences, cacheDir)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(repository.okHttpClient)
            .allowRgb565(true) // Halves decoded bitmap memory on Android TV boxes
            .bitmapFactoryMaxParallelism(4)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.28)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("cinefin_image_cache"))
                    .maxSizeBytes(250L * 1024L * 1024L)
                    .build()
            }
            .crossfade(120)
            .respectCacheHeaders(false)
            .build()
    }
}
