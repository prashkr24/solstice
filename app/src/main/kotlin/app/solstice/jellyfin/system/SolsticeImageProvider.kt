package app.solstice.jellyfin.system

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import app.solstice.jellyfin.core.network.di.AuthOkHttpClient
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.Executors

/**
 * Read-only ContentProvider that proxies authenticated/LAN Jellyfin artwork as WebP over a
 * `content://` pipe so Android TV Home Screen Watch Next & Preview Channel cards can render
 * images from private homelab servers without exposing auth headers (Edge Case #18).
 */
class SolsticeImageProvider : ContentProvider() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ImageProviderEntryPoint {
        @AuthOkHttpClient
        fun authOkHttpClient(): OkHttpClient
    }

    private val ioExecutor = Executors.newFixedThreadPool(MAX_CONCURRENT_STREAMS)

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String = MIME_WEBP

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (!mode.startsWith("r")) {
            throw SecurityException("SolsticeImageProvider is read-only")
        }

        val targetUrl = uri.getQueryParameter(QUERY_URL)?.trim()
            ?: throw FileNotFoundException("Missing '$QUERY_URL' query parameter")

        val parsed = targetUrl.toHttpUrlOrNull()
        if (parsed == null || (parsed.scheme != "http" && parsed.scheme != "https")) {
            throw SecurityException("Unsupported artwork URL scheme")
        }

        val appContext = context?.applicationContext
            ?: throw FileNotFoundException("Application context unavailable")

        val okHttpClient = EntryPointAccessors.fromApplication(
            appContext,
            ImageProviderEntryPoint::class.java,
        ).authOkHttpClient()

        val pipe = try {
            ParcelFileDescriptor.createPipe()
        } catch (e: IOException) {
            throw FileNotFoundException("Could not create artwork stream pipe: ${e.message}")
        }

        val readEnd = pipe[0]
        val writeEnd = pipe[1]

        ioExecutor.execute {
            streamArtworkToPipe(
                okHttpClient = okHttpClient,
                targetUrl = parsed.toString(),
                writeEnd = writeEnd,
            )
        }

        return readEnd
    }

    private fun streamArtworkToPipe(
        okHttpClient: OkHttpClient,
        targetUrl: String,
        writeEnd: ParcelFileDescriptor,
    ) {
        try {
            ParcelFileDescriptor.AutoCloseOutputStream(writeEnd).use { output ->
                val request = Request.Builder()
                    .url(targetUrl)
                    .get()
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Timber.w("ImageProvider HTTP %d for %s", response.code, targetUrl)
                        return
                    }
                    val bytes = response.body.bytes()
                    if (bytes.isEmpty()) return

                    val bitmap = decodeBoundedBitmap(bytes)
                    if (bitmap != null) {
                        try {
                            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                Bitmap.CompressFormat.WEBP_LOSSY
                            } else {
                                @Suppress("DEPRECATION")
                                Bitmap.CompressFormat.WEBP
                            }
                            bitmap.compress(format, WEBP_QUALITY, output)
                        } finally {
                            bitmap.recycle()
                        }
                    } else {
                        // Pass through raw image bytes if format isn't Bitmap-decodable
                        output.write(bytes)
                    }
                    output.flush()
                }
            }
        } catch (t: Throwable) {
            Timber.w(t, "Failed streaming proxied TV artwork: %s", targetUrl)
            runCatching { writeEnd.close() }
        }
    }

    private fun decodeBoundedBitmap(rawBytes: ByteArray): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOptions)
        val srcW = boundsOptions.outWidth
        val srcH = boundsOptions.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var sampleSize = 1
        while (srcW / sampleSize > MAX_ARTWORK_DIMENSION_PX || srcH / sampleSize > MAX_ARTWORK_DIMENSION_PX) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOptions)
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("SolsticeImageProvider is read-only")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("SolsticeImageProvider is read-only")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException("SolsticeImageProvider is read-only")

    companion object {
        private const val AUTHORITY_SUFFIX = ".imageprovider"
        private const val PATH_IMAGE = "image"
        private const val QUERY_URL = "url"
        private const val MIME_WEBP = "image/webp"
        private const val WEBP_QUALITY = 88
        private const val MAX_ARTWORK_DIMENSION_PX = 1280
        private const val MAX_CONCURRENT_STREAMS = 4

        fun authorityFor(context: Context): String = "${context.packageName}$AUTHORITY_SUFFIX"

        fun buildProxyUri(context: Context, imageUrl: String?): Uri? {
            val cleaned = imageUrl?.trim().orEmpty()
            if (cleaned.isEmpty()) return null
            val parsed = cleaned.toHttpUrlOrNull() ?: return null
            if (parsed.scheme != "http" && parsed.scheme != "https") return null

            return Uri.Builder()
                .scheme("content")
                .authority(authorityFor(context))
                .appendPath(PATH_IMAGE)
                .appendQueryParameter(QUERY_URL, cleaned)
                .build()
        }
    }
}
