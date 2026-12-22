package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.core.common.DeviceCapabilities
import com.example.core.common.DeviceCapabilityChecker
import com.example.core.database.AppDatabase
import com.example.core.datastore.PreferencesRepository
import com.example.data.repository.IptvRepository
import java.io.File

class IptvApplication : Application(), ImageLoaderFactory {
    lateinit var database: AppDatabase
        private set
    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var repository: IptvRepository
        private set
    lateinit var deviceCapabilities: DeviceCapabilities
        private set

    override fun onCreate() {
        super.onCreate()
        deviceCapabilities = DeviceCapabilityChecker.inspect(this)
        database = AppDatabase.getInstance(this)
        preferencesRepository = PreferencesRepository(this)
        repository = IptvRepository(this, database, preferencesRepository)
    }

    override fun newImageLoader(): ImageLoader {
        // Memory-safe Coil configuration tailored for low-end 1GB RAM devices
        val memFraction = if (deviceCapabilities.isLowRamDevice) 0.10 else 0.18
        val diskBytes = if (deviceCapabilities.isLowRamDevice) 16L * 1024L * 1024L else 48L * 1024L * 1024L
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(memFraction)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "channel_logos"))
                    .maxSizeBytes(diskBytes)
                    .build()
            }
            .crossfade(!deviceCapabilities.isLowRamDevice)
            .respectCacheHeaders(false)
            .build()
    }
}
