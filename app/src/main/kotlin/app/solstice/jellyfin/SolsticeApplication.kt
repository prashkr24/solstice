package app.solstice.jellyfin

import android.app.Application
import android.os.Build
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.solstice.jellyfin.core.data.diagnostics.LogRingBuffer
import app.solstice.jellyfin.core.network.http.CoilNetworkBridge
import app.solstice.jellyfin.system.WatchNextScheduler
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.network.cachecontrol.CacheControlCacheStrategy
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import dagger.hilt.android.HiltAndroidApp
import okio.Path.Companion.toOkioPath
import timber.log.Timber
import javax.inject.Inject

/**
 * Root Solstice [Application] wiring:
 * - Hilt dependency injection (`@HiltAndroidApp`)
 * - WorkManager custom [HiltWorkerFactory]
 * - Coil 3 [SingletonImageLoader.Factory] backed by `@AuthOkHttpClient` ([CoilNetworkBridge]),
 *   25% RAM memory cache, 250 MB disk cache, HTTP cache-control, SVG & animated GIF decoders
 * - Android TV periodic Watch Next & Preview Channel scheduling (clean no-op on Phones).
 */
@HiltAndroidApp
class SolsticeApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var coilNetworkBridge: CoilNetworkBridge

    @Inject
    lateinit var watchNextScheduler: WatchNextScheduler

    @Inject
    lateinit var logRingBuffer: LogRingBuffer

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        Timber.plant(logRingBuffer.createTimberTree())
        watchNextScheduler.schedulePeriodicSync()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { coilNetworkBridge.callFactory },
                        cacheStrategy = { CacheControlCacheStrategy() },
                    ),
                )
                add(SvgDecoder.Factory())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, MEMORY_CACHE_PERCENT)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve(IMAGE_DISK_CACHE_DIR).toOkioPath())
                    .maxSizeBytes(DISK_CACHE_MAX_BYTES)
                    .build()
            }
            .crossfade(true)
            .build()

    companion object {
        private const val MEMORY_CACHE_PERCENT = 0.25
        private const val DISK_CACHE_MAX_BYTES = 250L * 1024L * 1024L // 250 MB
        private const val IMAGE_DISK_CACHE_DIR = "solstice_image_cache"
    }
}
