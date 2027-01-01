package app.solstice.jellyfin.core.network.image

import app.solstice.jellyfin.core.model.TrickplayInfo
import app.solstice.jellyfin.core.network.http.ActiveSessionCredentialsProvider
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jellyfin.sdk.model.api.ImageFormat
import org.jellyfin.sdk.model.api.ImageType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Standard TMDB artwork size buckets used across Seerr / Jellyseerr Discover surfaces.
 */
enum class TmdbImageSize(val segment: String) {
    W92("w92"),
    W154("w154"),
    W185("w185"),
    W300("w300"),
    W342("w342"),
    W500("w500"),
    W780("w780"),
    W1280("w1280"),
    ORIGINAL("original"),
}

/**
 * Exact sprite-sheet slice coordinates for a Trickplay scrubbing preview (Edge Case #14).
 */
data class TrickplayTileSlice(
    val sheetIndex: Int,
    val col: Int,
    val row: Int,
    val leftPx: Int,
    val topPx: Int,
    val widthPx: Int,
    val heightPx: Int,
)

/**
 * Builds normalized, cache-friendly URLs for all Jellyfin artwork types, Trickplay tile sheets,
 * original media downloads, and TMDB/Seerr proxied artwork (Edge Cases #14 & #22).
 */
@Singleton
class JellyfinImageUrlBuilder @Inject constructor(
    private val credentialsProvider: ActiveSessionCredentialsProvider,
) {
    fun primaryUrl(
        itemId: String,
        tag: String? = null,
        maxWidth: Int? = 600,
        maxHeight: Int? = null,
        quality: Int = DEFAULT_IMAGE_QUALITY,
        format: ImageFormat? = null,
        baseUrl: String? = credentialsProvider.activeBaseUrl,
    ): String? = itemImageUrl(
        baseUrl = baseUrl,
        itemId = itemId,
        imageType = ImageType.PRIMARY,
        tag = tag,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        quality = quality,
        format = format,
    )

    fun backdropUrl(
        itemId: String,
        tag: String? = null,
        imageIndex: Int = 0,
        maxWidth: Int? = 1920,
        maxHeight: Int? = 1080,
        quality: Int = DEFAULT_BACKDROP_QUALITY,
        format: ImageFormat? = null,
        baseUrl: String? = credentialsProvider.activeBaseUrl,
    ): String? = itemImageUrl(
        baseUrl = baseUrl,
        itemId = itemId,
        imageType = ImageType.BACKDROP,
        tag = tag,
        imageIndex = imageIndex,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        quality = quality,
        format = format,
    )

    fun logoUrl(
        itemId: String,
        tag: String? = null,
        maxWidth: Int? = 800,
        maxHeight: Int? = 320,
        quality: Int = DEFAULT_LOGO_QUALITY,
        format: ImageFormat? = ImageFormat.PNG,
        baseUrl: String? = credentialsProvider.activeBaseUrl,
    ): String? = itemImageUrl(
        baseUrl = baseUrl,
        itemId = itemId,
        imageType = ImageType.LOGO,
        tag = tag,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        quality = quality,
        format = format,
    )

    fun thumbUrl(
        itemId: String,
        tag: String? = null,
        maxWidth: Int? = 960,
        maxHeight: Int? = null,
        quality: Int = DEFAULT_IMAGE_QUALITY,
        format: ImageFormat? = null,
        baseUrl: String? = credentialsProvider.activeBaseUrl,
    ): String? = itemImageUrl(
        baseUrl = baseUrl,
        itemId = itemId,
        imageType = ImageType.THUMB,
        tag = tag,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        quality = quality,
        format = format,
    )

    fun bannerUrl(
        itemId: String,
        tag: String? = null,
        maxWidth: Int? = 1200,
        maxHeight: Int? = null,
        quality: Int = DEFAULT_IMAGE_QUALITY,
        format: ImageFormat? = null,
        baseUrl: String? = credentialsProvider.activeBaseUrl,
    ): String? = itemImageUrl(
        baseUrl = baseUrl,
        itemId = itemId,
        imageType = ImageType.BANNER,
        tag = tag,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        quality = quality,
        format = format,
    )

    fun chapterImageUrl(
        itemId: String,
        chapterIndex: Int,
        tag: String? = null,
        maxWidth: Int? = 480,
        maxHeight: Int? = null,
        quality: Int = DEFAULT_CHAPTER_QUALITY,
        format: ImageFormat? = null,
        baseUrl: String? = credentialsProvider.activeBaseUrl,
    ): String? = buildChapterImageUrl(
        baseUrl = baseUrl,
        itemId = itemId,
        chapterIndex = chapterIndex,
        tag = tag,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        quality = quality,
        format = format,
    )

    fun userAvatarUrl(
        userId: String,
        tag: String? = null,
        maxWidth: Int? = 320,
        maxHeight: Int? = 320,
        quality: Int = DEFAULT_IMAGE_QUALITY,
        format: ImageFormat? = null,
        baseUrl: String? = credentialsProvider.activeBaseUrl,
    ): String? = buildUserAvatarUrl(
        baseUrl = baseUrl,
        userId = userId,
        tag = tag,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        quality = quality,
        format = format,
    )

    fun trickplayTileUrl(
        itemId: String,
        width: Int,
        sheetIndex: Int,
        mediaSourceId: String? = null,
        baseUrl: String? = credentialsProvider.activeBaseUrl,
    ): String? = buildTrickplayTileUrl(
        baseUrl = baseUrl,
        itemId = itemId,
        width = width,
        sheetIndex = sheetIndex,
        mediaSourceId = mediaSourceId,
    )

    fun trickplayTileUrlForPosition(
        itemId: String,
        trickplay: TrickplayInfo,
        positionMs: Long,
        baseUrl: String? = credentialsProvider.activeBaseUrl,
    ): String? = buildTrickplayTileUrl(
        baseUrl = baseUrl,
        itemId = itemId,
        width = trickplay.width,
        sheetIndex = trickplay.sheetIndexFor(positionMs),
        mediaSourceId = trickplay.mediaSourceId,
    )

    fun itemDownloadUrl(
        itemId: String,
        includeApiKeyQuery: Boolean = false,
        baseUrl: String? = credentialsProvider.activeBaseUrl,
        apiKey: String? = if (includeApiKeyQuery) credentialsProvider.activeAccessToken else null,
    ): String? = buildItemDownloadUrl(
        baseUrl = baseUrl,
        itemId = itemId,
        apiKey = apiKey,
    )

    fun itemImageUrl(
        baseUrl: String? = credentialsProvider.activeBaseUrl,
        itemId: String,
        imageType: ImageType,
        tag: String? = null,
        imageIndex: Int? = null,
        maxWidth: Int? = null,
        maxHeight: Int? = null,
        fillWidth: Int? = null,
        fillHeight: Int? = null,
        quality: Int? = DEFAULT_IMAGE_QUALITY,
        format: ImageFormat? = null,
        blur: Int? = null,
    ): String? = buildItemImageUrl(
        baseUrl = baseUrl,
        itemId = itemId,
        imageType = imageType,
        tag = tag,
        imageIndex = imageIndex,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        fillWidth = fillWidth,
        fillHeight = fillHeight,
        quality = quality,
        format = format,
        blur = blur,
    )

    fun tmdbImageUrl(
        path: String?,
        size: TmdbImageSize = TmdbImageSize.W500,
        seerrBaseUrl: String? = null,
        useSeerrImageProxy: Boolean = false,
    ): String? = buildTmdbImageUrl(
        path = path,
        size = size,
        seerrBaseUrl = seerrBaseUrl,
        useSeerrImageProxy = useSeerrImageProxy,
    )

    companion object {
        const val DEFAULT_IMAGE_QUALITY = 90
        const val DEFAULT_BACKDROP_QUALITY = 85
        const val DEFAULT_LOGO_QUALITY = 95
        const val DEFAULT_CHAPTER_QUALITY = 85
        const val TMDB_IMAGE_BASE_URL = "https://image.tmdb.org"

        fun buildItemImageUrl(
            baseUrl: String?,
            itemId: String,
            imageType: ImageType,
            tag: String? = null,
            imageIndex: Int? = null,
            maxWidth: Int? = null,
            maxHeight: Int? = null,
            fillWidth: Int? = null,
            fillHeight: Int? = null,
            quality: Int? = DEFAULT_IMAGE_QUALITY,
            format: ImageFormat? = null,
            blur: Int? = null,
        ): String? {
            val normalizedBase = normalizeBaseUrl(baseUrl) ?: return null
            val cleanItemId = itemId.trim()
            if (cleanItemId.isEmpty()) return null

            val builder = normalizedBase.newBuilder()
                .addPathSegment("Items")
                .addPathSegment(cleanItemId)
                .addPathSegment("Images")
                .addPathSegment(imageType.serialName)

            if (imageIndex != null) {
                builder.addPathSegment(imageIndex.coerceAtLeast(0).toString())
            }

            if (!tag.isNullOrBlank()) builder.addQueryParameter("tag", tag)
            if (fillWidth != null && fillWidth > 0) builder.addQueryParameter("fillWidth", fillWidth.toString())
            if (fillHeight != null && fillHeight > 0) builder.addQueryParameter("fillHeight", fillHeight.toString())
            if (maxWidth != null && maxWidth > 0) builder.addQueryParameter("maxWidth", maxWidth.toString())
            if (maxHeight != null && maxHeight > 0) builder.addQueryParameter("maxHeight", maxHeight.toString())
            if (quality != null && quality in 1..100) builder.addQueryParameter("quality", quality.toString())
            if (format != null) builder.addQueryParameter("format", format.serialName)
            if (blur != null && blur > 0) builder.addQueryParameter("blur", blur.toString())

            return builder.build().toString()
        }

        fun buildChapterImageUrl(
            baseUrl: String?,
            itemId: String,
            chapterIndex: Int,
            tag: String? = null,
            maxWidth: Int? = 480,
            maxHeight: Int? = null,
            quality: Int? = DEFAULT_CHAPTER_QUALITY,
            format: ImageFormat? = null,
        ): String? = buildItemImageUrl(
            baseUrl = baseUrl,
            itemId = itemId,
            imageType = ImageType.CHAPTER,
            tag = tag,
            imageIndex = chapterIndex.coerceAtLeast(0),
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            quality = quality,
            format = format,
        )

        fun buildUserAvatarUrl(
            baseUrl: String?,
            userId: String,
            tag: String? = null,
            maxWidth: Int? = 320,
            maxHeight: Int? = 320,
            quality: Int? = DEFAULT_IMAGE_QUALITY,
            format: ImageFormat? = null,
        ): String? {
            val normalizedBase = normalizeBaseUrl(baseUrl) ?: return null
            val cleanUserId = userId.trim()
            if (cleanUserId.isEmpty()) return null

            val builder = normalizedBase.newBuilder()
                .addPathSegment("Users")
                .addPathSegment(cleanUserId)
                .addPathSegment("Images")
                .addPathSegment(ImageType.PRIMARY.serialName)

            if (!tag.isNullOrBlank()) builder.addQueryParameter("tag", tag)
            if (maxWidth != null && maxWidth > 0) builder.addQueryParameter("maxWidth", maxWidth.toString())
            if (maxHeight != null && maxHeight > 0) builder.addQueryParameter("maxHeight", maxHeight.toString())
            if (quality != null && quality in 1..100) builder.addQueryParameter("quality", quality.toString())
            if (format != null) builder.addQueryParameter("format", format.serialName)

            return builder.build().toString()
        }

        /**
         * Builds the Jellyfin Trickplay tile sprite sheet URL:
         * `{baseUrl}/Videos/{itemId}/Trickplay/{width}/{sheetIndex}.jpg?mediaSourceId={mediaSourceId}`
         * (Edge Case #14).
         */
        fun buildTrickplayTileUrl(
            baseUrl: String?,
            itemId: String,
            width: Int,
            sheetIndex: Int,
            mediaSourceId: String? = null,
        ): String? {
            val normalizedBase = normalizeBaseUrl(baseUrl) ?: return null
            val cleanItemId = itemId.trim()
            if (cleanItemId.isEmpty() || width <= 0 || sheetIndex < 0) return null

            val builder = normalizedBase.newBuilder()
                .addPathSegment("Videos")
                .addPathSegment(cleanItemId)
                .addPathSegment("Trickplay")
                .addPathSegment(width.toString())
                .addPathSegment("$sheetIndex.jpg")

            if (!mediaSourceId.isNullOrBlank()) {
                builder.addQueryParameter("mediaSourceId", mediaSourceId)
            }

            return builder.build().toString()
        }

        /**
         * Computes the exact sprite sheet index and pixel crop rectangle for a Trickplay frame
         * at [positionMs] (Edge Case #14).
         */
        fun computeTrickplaySlice(
            trickplay: TrickplayInfo,
            positionMs: Long,
        ): TrickplayTileSlice {
            val sheetIndex = trickplay.sheetIndexFor(positionMs)
            val (col, row) = trickplay.tileCoordinatesFor(positionMs)
            return TrickplayTileSlice(
                sheetIndex = sheetIndex,
                col = col,
                row = row,
                leftPx = col * trickplay.width,
                topPx = row * trickplay.height,
                widthPx = trickplay.width,
                heightPx = trickplay.height,
            )
        }

        /**
         * Full-resolution original media download URL (used by Photo Slideshow & full-res viewing).
         */
        fun buildItemDownloadUrl(
            baseUrl: String?,
            itemId: String,
            apiKey: String? = null,
        ): String? {
            val normalizedBase = normalizeBaseUrl(baseUrl) ?: return null
            val cleanItemId = itemId.trim()
            if (cleanItemId.isEmpty()) return null

            val builder = normalizedBase.newBuilder()
                .addPathSegment("Items")
                .addPathSegment(cleanItemId)
                .addPathSegment("Download")

            if (!apiKey.isNullOrBlank()) {
                builder.addQueryParameter("api_key", apiKey)
            }

            return builder.build().toString()
        }

        /**
         * Builds a TMDB artwork URL, transparently rewriting through Seerr's image proxy
         * (`{seerrBaseUrl}/imageproxy/tmdb/t/p/{size}/{path}`) when `cacheImages` is enabled
         * on the Seerr server (Edge Case #22).
         */
        fun buildTmdbImageUrl(
            path: String?,
            size: TmdbImageSize = TmdbImageSize.W500,
            seerrBaseUrl: String? = null,
            useSeerrImageProxy: Boolean = false,
        ): String? {
            val raw = path?.trim().orEmpty()
            if (raw.isEmpty()) return null

            // Handle full URLs passed directly (either keep external URL or extract TMDB `/t/p/...` suffix for proxy)
            if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
                if (!useSeerrImageProxy || seerrBaseUrl.isNullOrBlank()) {
                    return raw
                }
                val tmdbMarker = "/t/p/"
                val idx = raw.indexOf(tmdbMarker)
                if (idx < 0) return raw
                val afterTp = raw.substring(idx + tmdbMarker.length).trimStart('/')
                val slashIdx = afterTp.indexOf('/')
                if (slashIdx <= 0) return raw
                val sizeSegment = afterTp.substring(0, slashIdx)
                val fileSegment = afterTp.substring(slashIdx + 1)
                val proxyBase = normalizeBaseUrl(seerrBaseUrl) ?: return raw
                return proxyBase.newBuilder()
                    .addPathSegment("imageproxy")
                    .addPathSegment("tmdb")
                    .addPathSegment("t")
                    .addPathSegment("p")
                    .addPathSegment(sizeSegment)
                    .addPathSegments(fileSegment)
                    .build()
                    .toString()
            }

            val cleanPath = raw.trimStart('/')
            if (useSeerrImageProxy && !seerrBaseUrl.isNullOrBlank()) {
                val proxyBase = normalizeBaseUrl(seerrBaseUrl)
                if (proxyBase != null) {
                    return proxyBase.newBuilder()
                        .addPathSegment("imageproxy")
                        .addPathSegment("tmdb")
                        .addPathSegment("t")
                        .addPathSegment("p")
                        .addPathSegment(size.segment)
                        .addPathSegments(cleanPath)
                        .build()
                        .toString()
                }
            }

            return "$TMDB_IMAGE_BASE_URL/t/p/${size.segment}/$cleanPath"
        }

        private fun normalizeBaseUrl(baseUrl: String?) =
            baseUrl?.trim()?.trimEnd('/')?.toHttpUrlOrNull()
    }
}
