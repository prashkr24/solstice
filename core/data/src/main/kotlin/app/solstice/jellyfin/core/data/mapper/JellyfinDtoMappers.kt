package app.solstice.jellyfin.core.data.mapper

import android.os.Build
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AssPlaybackMode
import app.solstice.jellyfin.core.model.ChapterInfo
import app.solstice.jellyfin.core.model.ExternalUrl
import app.solstice.jellyfin.core.model.ExtraType
import app.solstice.jellyfin.core.model.HdrOverrideMode
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.LibrarySortField
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaSegment
import app.solstice.jellyfin.core.model.MediaSegmentType
import app.solstice.jellyfin.core.model.MediaSourceInfo
import app.solstice.jellyfin.core.model.MediaStreamInfo
import app.solstice.jellyfin.core.model.MediaStreamType
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.MusicTrack
import app.solstice.jellyfin.core.model.PersonCredit
import app.solstice.jellyfin.core.model.PhotoItem
import app.solstice.jellyfin.core.model.ProgramCategory
import app.solstice.jellyfin.core.model.RecordingItem
import app.solstice.jellyfin.core.model.RecordingTimer
import app.solstice.jellyfin.core.model.SeriesTimer
import app.solstice.jellyfin.core.model.SortDirection
import app.solstice.jellyfin.core.model.SubtitleDeliveryMethod
import app.solstice.jellyfin.core.model.SubtitleSearchResult
import app.solstice.jellyfin.core.model.SyncedLyricLine
import app.solstice.jellyfin.core.model.SyncedLyrics
import app.solstice.jellyfin.core.model.TrailerInfo
import app.solstice.jellyfin.core.model.TrickplayInfo
import app.solstice.jellyfin.core.model.TvChannel
import app.solstice.jellyfin.core.model.TvProgram
import app.solstice.jellyfin.core.model.UserItemData
import app.solstice.jellyfin.core.model.VideoRangeType
import app.solstice.jellyfin.core.model.sanitizeChapters
import app.solstice.jellyfin.core.network.image.JellyfinImageUrlBuilder
import app.solstice.jellyfin.core.network.jellyfin.JellyfinVersionPolicy
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CodecType
import org.jellyfin.sdk.model.api.DeviceProfile
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.EncodingContext
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.LyricDto
import org.jellyfin.sdk.model.api.MediaSegmentDto
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.ProfileConditionValue
import org.jellyfin.sdk.model.api.RemoteSubtitleInfo
import org.jellyfin.sdk.model.api.SeriesTimerInfoDto
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.TimerInfoDto
import org.jellyfin.sdk.model.deviceprofile.buildDeviceProfile
import java.time.ZoneOffset
import org.jellyfin.sdk.model.api.ExtraType as SdkExtraType
import org.jellyfin.sdk.model.api.MediaSegmentType as SdkMediaSegmentType
import org.jellyfin.sdk.model.api.MediaSourceInfo as SdkMediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStream as SdkMediaStream
import org.jellyfin.sdk.model.api.MediaStreamType as SdkMediaStreamType
import org.jellyfin.sdk.model.api.PlayMethod as SdkPlayMethod
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod as SdkSubtitleDeliveryMethod
import org.jellyfin.sdk.model.api.VideoRangeType as SdkVideoRangeType

fun BaseItemKind?.toMediaType(): MediaType =
    when (this) {
        BaseItemKind.MOVIE -> MediaType.MOVIE
        BaseItemKind.SERIES -> MediaType.SERIES
        BaseItemKind.SEASON -> MediaType.SEASON
        BaseItemKind.EPISODE -> MediaType.EPISODE
        BaseItemKind.BOX_SET -> MediaType.BOX_SET
        BaseItemKind.PLAYLIST -> MediaType.PLAYLIST
        BaseItemKind.MUSIC_ALBUM -> MediaType.MUSIC_ALBUM
        BaseItemKind.MUSIC_ARTIST -> MediaType.MUSIC_ARTIST
        BaseItemKind.AUDIO -> MediaType.AUDIO
        BaseItemKind.PHOTO -> MediaType.PHOTO
        BaseItemKind.VIDEO, BaseItemKind.MUSIC_VIDEO -> MediaType.HOME_VIDEO
        BaseItemKind.TV_CHANNEL, BaseItemKind.LIVE_TV_CHANNEL -> MediaType.LIVE_TV_CHANNEL
        BaseItemKind.PROGRAM, BaseItemKind.LIVE_TV_PROGRAM -> MediaType.LIVE_TV_PROGRAM
        BaseItemKind.FOLDER, BaseItemKind.COLLECTION_FOLDER, BaseItemKind.PHOTO_ALBUM -> MediaType.FOLDER
        BaseItemKind.PERSON -> MediaType.PERSON
        BaseItemKind.GENRE, BaseItemKind.MUSIC_GENRE -> MediaType.GENRE
        BaseItemKind.STUDIO -> MediaType.STUDIO
        else -> MediaType.UNKNOWN
    }

fun MediaType.toSdkBaseItemKind(): BaseItemKind? =
    when (this) {
        MediaType.MOVIE -> BaseItemKind.MOVIE
        MediaType.SERIES -> BaseItemKind.SERIES
        MediaType.SEASON -> BaseItemKind.SEASON
        MediaType.EPISODE -> BaseItemKind.EPISODE
        MediaType.BOX_SET -> BaseItemKind.BOX_SET
        MediaType.PLAYLIST -> BaseItemKind.PLAYLIST
        MediaType.MUSIC_ALBUM -> BaseItemKind.MUSIC_ALBUM
        MediaType.MUSIC_ARTIST -> BaseItemKind.MUSIC_ARTIST
        MediaType.AUDIO -> BaseItemKind.AUDIO
        MediaType.PHOTO -> BaseItemKind.PHOTO
        MediaType.HOME_VIDEO -> BaseItemKind.VIDEO
        MediaType.LIVE_TV_CHANNEL -> BaseItemKind.TV_CHANNEL
        MediaType.LIVE_TV_PROGRAM -> BaseItemKind.PROGRAM
        MediaType.FOLDER -> BaseItemKind.FOLDER
        MediaType.PERSON -> BaseItemKind.PERSON
        MediaType.GENRE -> BaseItemKind.GENRE
        MediaType.STUDIO -> BaseItemKind.STUDIO
        MediaType.UNKNOWN -> null
    }

fun LibrarySortField.toSdkItemSortBy(): ItemSortBy =
    when (this) {
        LibrarySortField.SORT_NAME -> ItemSortBy.SORT_NAME
        LibrarySortField.PREMIERE_DATE -> ItemSortBy.PREMIERE_DATE
        LibrarySortField.DATE_CREATED -> ItemSortBy.DATE_CREATED
        LibrarySortField.DATE_PLAYED -> ItemSortBy.DATE_PLAYED
        LibrarySortField.COMMUNITY_RATING -> ItemSortBy.COMMUNITY_RATING
        LibrarySortField.CRITIC_RATING -> ItemSortBy.CRITIC_RATING
        LibrarySortField.RUNTIME -> ItemSortBy.RUNTIME
        LibrarySortField.OFFICIAL_RATING -> ItemSortBy.OFFICIAL_RATING
        LibrarySortField.PLAY_COUNT -> ItemSortBy.PLAY_COUNT
        LibrarySortField.RANDOM -> ItemSortBy.RANDOM
        LibrarySortField.INDEX_NUMBER -> ItemSortBy.INDEX_NUMBER
        LibrarySortField.PARENT_INDEX_NUMBER -> ItemSortBy.PARENT_INDEX_NUMBER
        LibrarySortField.ALBUM -> ItemSortBy.ALBUM
        LibrarySortField.ALBUM_ARTIST -> ItemSortBy.ALBUM_ARTIST
        LibrarySortField.ARTIST -> ItemSortBy.ARTIST
        LibrarySortField.PRODUCTION_YEAR -> ItemSortBy.PRODUCTION_YEAR
    }

fun SortDirection.toSdkSortOrder(): SortOrder =
    when (this) {
        SortDirection.ASCENDING -> SortOrder.ASCENDING
        SortDirection.DESCENDING -> SortOrder.DESCENDING
    }

fun app.solstice.jellyfin.core.model.PlayMethod.toSdkPlayMethod(): SdkPlayMethod =
    when (this) {
        app.solstice.jellyfin.core.model.PlayMethod.DIRECT_PLAY -> SdkPlayMethod.DIRECT_PLAY
        app.solstice.jellyfin.core.model.PlayMethod.DIRECT_STREAM -> SdkPlayMethod.DIRECT_STREAM
        app.solstice.jellyfin.core.model.PlayMethod.TRANSCODE -> SdkPlayMethod.TRANSCODE
        app.solstice.jellyfin.core.model.PlayMethod.EXTERNAL -> SdkPlayMethod.DIRECT_PLAY
    }

fun SdkVideoRangeType?.toDomainVideoRange(): VideoRangeType {
    val rawName = this?.serialName ?: return VideoRangeType.UNKNOWN
    return when (rawName) {
        "SDR" -> VideoRangeType.SDR
        "HDR10" -> VideoRangeType.HDR10
        "HDR10Plus" -> VideoRangeType.HDR10_PLUS
        "HLG" -> VideoRangeType.HLG
        "DOVI" -> VideoRangeType.DOVI
        "DOVIWithHDR10" -> VideoRangeType.DOVI_WITH_HDR10
        "DOVIWithHLG" -> VideoRangeType.DOVI_WITH_HLG
        "DOVIWithSDR" -> VideoRangeType.DOVI_WITH_SDR
        "DOVIWithEL" -> VideoRangeType.DOVI_WITH_EL
        "DOVIWithHDR10Plus" -> VideoRangeType.DOVI_WITH_HDR10_PLUS
        "DOVIWithELHDR10Plus" -> VideoRangeType.DOVI_WITH_EL_HDR10_PLUS
        "DOVIInvalid" -> VideoRangeType.DOVI_INVALID
        else -> VideoRangeType.UNKNOWN
    }
}

fun SdkSubtitleDeliveryMethod?.toDomainDeliveryMethod(): SubtitleDeliveryMethod? =
    when (this) {
        SdkSubtitleDeliveryMethod.EMBED -> SubtitleDeliveryMethod.EMBED
        SdkSubtitleDeliveryMethod.EXTERNAL -> SubtitleDeliveryMethod.EXTERNAL
        SdkSubtitleDeliveryMethod.ENCODE -> SubtitleDeliveryMethod.ENCODE
        SdkSubtitleDeliveryMethod.HLS -> SubtitleDeliveryMethod.HLS
        SdkSubtitleDeliveryMethod.DROP -> SubtitleDeliveryMethod.DROP
        null -> null
    }

fun SdkExtraType?.toDomainExtraType(): ExtraType? =
    when (this) {
        SdkExtraType.TRAILER -> ExtraType.TRAILER
        SdkExtraType.BEHIND_THE_SCENES -> ExtraType.BEHIND_THE_SCENES
        SdkExtraType.DELETED_SCENE -> ExtraType.DELETED_SCENE
        SdkExtraType.INTERVIEW -> ExtraType.INTERVIEW
        SdkExtraType.SCENE -> ExtraType.SCENE
        SdkExtraType.SAMPLE -> ExtraType.SAMPLE
        SdkExtraType.THEME_SONG -> ExtraType.THEME_SONG
        SdkExtraType.THEME_VIDEO -> ExtraType.THEME_VIDEO
        SdkExtraType.FEATURETTE -> ExtraType.FEATURETTE
        SdkExtraType.SHORT -> ExtraType.SHORT
        SdkExtraType.CLIP -> ExtraType.CLIP
        SdkExtraType.UNKNOWN -> ExtraType.UNKNOWN
        null -> null
    }

fun BaseItemDto.toMediaItem(
    baseUrl: String?,
    imageBuilder: JellyfinImageUrlBuilder,
): MediaItem {
    val itemId = id.toString()
    val primaryTag = imageTags?.get(ImageType.PRIMARY)
    val thumbTag = imageTags?.get(ImageType.THUMB)
    val logoTag = imageTags?.get(ImageType.LOGO)
    val backdropTag = backdropImageTags?.firstOrNull()

    val primaryUrl = when {
        !primaryTag.isNullOrBlank() -> imageBuilder.primaryUrl(itemId, tag = primaryTag, baseUrl = baseUrl)
        seriesId != null && !seriesPrimaryImageTag.isNullOrBlank() ->
            imageBuilder.primaryUrl(seriesId.toString(), tag = seriesPrimaryImageTag, baseUrl = baseUrl)
        albumId != null && !albumPrimaryImageTag.isNullOrBlank() ->
            imageBuilder.primaryUrl(albumId.toString(), tag = albumPrimaryImageTag, baseUrl = baseUrl)
        else -> null
    }

    val backdropUrl = when {
        !backdropTag.isNullOrBlank() -> imageBuilder.backdropUrl(itemId, tag = backdropTag, baseUrl = baseUrl)
        parentBackdropItemId != null && !parentBackdropImageTags.isNullOrEmpty() ->
            imageBuilder.backdropUrl(
                parentBackdropItemId.toString(),
                tag = parentBackdropImageTags?.firstOrNull(),
                baseUrl = baseUrl,
            )
        seriesId != null -> imageBuilder.backdropUrl(seriesId.toString(), baseUrl = baseUrl)
        else -> null
    }

    val thumbUrl = when {
        !thumbTag.isNullOrBlank() -> imageBuilder.thumbUrl(itemId, tag = thumbTag, baseUrl = baseUrl)
        parentThumbItemId != null && !parentThumbImageTag.isNullOrBlank() ->
            imageBuilder.thumbUrl(parentThumbItemId.toString(), tag = parentThumbImageTag, baseUrl = baseUrl)
        else -> backdropUrl ?: primaryUrl
    }

    val logoUrl = when {
        !logoTag.isNullOrBlank() -> imageBuilder.logoUrl(itemId, tag = logoTag, baseUrl = baseUrl)
        parentLogoItemId != null && !parentLogoImageTag.isNullOrBlank() ->
            imageBuilder.logoUrl(parentLogoItemId.toString(), tag = parentLogoImageTag, baseUrl = baseUrl)
        else -> null
    }

    val blurHash = primaryTag?.let { tag ->
        imageBlurHashes?.get(ImageType.PRIMARY)?.get(tag)
    }

    val mappedSources = mediaSources.orEmpty().map { it.toDomainMediaSource(baseUrl) }
    val effectiveRuntimeTicks = runTimeTicks?.takeIf { it > 0L }
        ?: mappedSources.firstNotNullOfOrNull { it.runTimeTicks?.takeIf { r -> r > 0L } }
    val rawChapters = chapters.orEmpty().mapIndexed { idx, ch ->
        ChapterInfo(
            index = idx,
            name = ch.name?.takeIf { it.isNotBlank() } ?: "Chapter ${idx + 1}",
            startPositionTicks = ch.startPositionTicks,
            imageUrl = ch.imageTag?.let { tag ->
                imageBuilder.chapterImageUrl(itemId, chapterIndex = idx, tag = tag, baseUrl = baseUrl)
            },
        )
    }
    val mappedChapters = sanitizeChapters(rawChapters, effectiveRuntimeTicks)

    val mappedTrickplay = trickplay?.entries?.firstOrNull()?.let { (sourceKey, byWidth) ->
        byWidth?.entries?.maxByOrNull { it.key.toIntOrNull() ?: 0 }?.value?.let { info ->
            TrickplayInfo(
                width = info.width,
                height = info.height,
                tileWidth = info.tileWidth,
                tileHeight = info.tileHeight,
                thumbnailCount = info.thumbnailCount,
                intervalMs = info.interval,
                bandwidth = info.bandwidth,
                mediaSourceId = sourceKey,
            )
        }
    }

    val mappedPeople = people.orEmpty().map { person ->
        PersonCredit(
            id = person.id.toString(),
            name = person.name.orEmpty(),
            role = person.role,
            type = person.type.serialName,
            imageUrl = person.primaryImageTag?.let { tag ->
                imageBuilder.primaryUrl(person.id.toString(), tag = tag, maxWidth = 360, baseUrl = baseUrl)
            },
        )
    }

    return MediaItem(
        id = itemId,
        serverId = serverId,
        name = name.orEmpty().ifBlank { "Untitled" },
        originalTitle = originalTitle,
        sortName = sortName,
        type = type.toMediaType(),
        collectionType = collectionType?.serialName,
        overview = overview,
        tagline = taglines?.firstOrNull(),
        productionYear = productionYear,
        premiereDate = premiereDate?.toString(),
        endDate = endDate?.toString(),
        runTimeTicks = runTimeTicks,
        officialRating = officialRating,
        communityRating = communityRating,
        criticRating = criticRating,
        primaryImageUrl = primaryUrl,
        backdropImageUrl = backdropUrl,
        thumbImageUrl = thumbUrl,
        logoImageUrl = logoUrl,
        blurHash = blurHash,
        genres = genres.orEmpty(),
        studios = studios.orEmpty().mapNotNull { it.name },
        tags = tags.orEmpty(),
        people = mappedPeople,
        seriesId = seriesId?.toString(),
        seriesName = seriesName,
        seasonId = seasonId?.toString(),
        seasonName = seasonName,
        seasonNumber = parentIndexNumber,
        episodeNumber = indexNumber,
        albumId = albumId?.toString(),
        albumName = album,
        albumArtist = albumArtist,
        artists = artists.orEmpty(),
        trackNumber = indexNumber,
        discNumber = parentIndexNumber,
        parentId = parentId?.toString(),
        childCount = childCount,
        mediaSources = mappedSources,
        chapters = mappedChapters,
        trickplay = mappedTrickplay,
        externalUrls = externalUrls.orEmpty().mapNotNull { u ->
            val name = u.name ?: return@mapNotNull null
            val url = u.url ?: return@mapNotNull null
            ExternalUrl(name = name, url = url)
        },
        userData = UserItemData(
            played = userData?.played == true,
            playbackPositionTicks = userData?.playbackPositionTicks ?: 0L,
            isFavorite = userData?.isFavorite == true,
            unplayedItemCount = userData?.unplayedItemCount,
            playedPercentage = userData?.playedPercentage,
            playCount = userData?.playCount ?: 0,
            lastPlayedEpochMs = userData?.lastPlayedDate?.toInstant(ZoneOffset.UTC)?.toEpochMilli(),
        ),
        extraType = extraType.toDomainExtraType(),
        canDelete = canDelete == true,
        versionCount = mappedSources.size.coerceAtLeast(1),
        dateAddedEpochMs = dateCreated?.toInstant(ZoneOffset.UTC)?.toEpochMilli(),
        channelNumber = channelNumber,
        channelName = channelName,
        path = path,
    )
}

fun SdkMediaSourceInfo.toDomainMediaSource(baseUrl: String?): MediaSourceInfo {
    val cleanBase = baseUrl?.trimEnd('/')
    return MediaSourceInfo(
        id = id.orEmpty(),
        name = name.orEmpty().ifBlank { container?.uppercase() ?: "Default Source" },
        container = container,
        path = path,
        sizeBytes = size,
        bitRateBps = bitrate,
        runTimeTicks = runTimeTicks,
        supportsDirectPlay = supportsDirectPlay,
        supportsDirectStream = supportsDirectStream,
        supportsTranscoding = supportsTranscoding,
        isRemote = isRemote,
        mediaStreams = mediaStreams.orEmpty().map { it.toDomainMediaStream(cleanBase) },
        defaultAudioStreamIndex = defaultAudioStreamIndex,
        defaultSubtitleStreamIndex = defaultSubtitleStreamIndex,
        eTag = eTag,
        liveStreamId = liveStreamId,
        transcodingUrl = transcodingUrl?.let { raw ->
            if (raw.startsWith("http://") || raw.startsWith("https://")) raw
            else if (!cleanBase.isNullOrBlank()) "$cleanBase/${raw.trimStart('/')}" else raw
        },
    )
}

fun SdkMediaStream.toDomainMediaStream(cleanBaseUrl: String?): MediaStreamInfo {
    val streamType = when (type) {
        SdkMediaStreamType.VIDEO -> MediaStreamType.VIDEO
        SdkMediaStreamType.AUDIO -> MediaStreamType.AUDIO
        SdkMediaStreamType.SUBTITLE -> MediaStreamType.SUBTITLE
        SdkMediaStreamType.EMBEDDED_IMAGE -> MediaStreamType.EMBEDDED_IMAGE
        else -> MediaStreamType.DATA
    }
    val resolvedDeliveryUrl = deliveryUrl?.let { raw ->
        if (raw.startsWith("http://") || raw.startsWith("https://")) raw
        else if (!cleanBaseUrl.isNullOrBlank()) "$cleanBaseUrl/${raw.trimStart('/')}" else raw
    }
    return MediaStreamInfo(
        index = index,
        type = streamType,
        codec = codec,
        profile = profile,
        language = language,
        displayTitle = displayTitle,
        title = title,
        width = width,
        height = height,
        aspectRatio = aspectRatio,
        averageFrameRate = averageFrameRate,
        realFrameRate = realFrameRate,
        bitRateBps = bitRate,
        bitDepth = bitDepth,
        videoRangeType = videoRangeType.toDomainVideoRange(),
        channels = channels,
        channelLayout = channelLayout,
        sampleRateHz = sampleRate,
        isDefault = isDefault,
        isForced = isForced,
        isHearingImpaired = isHearingImpaired,
        isExternal = isExternal,
        deliveryMethod = deliveryMethod.toDomainDeliveryMethod(),
        deliveryUrl = resolvedDeliveryUrl,
        path = path,
    )
}

fun BaseItemDto.toLibraryInfo(
    baseUrl: String?,
    imageBuilder: JellyfinImageUrlBuilder,
    sortOrder: Int,
    isPinned: Boolean = true,
    isRecordingFolder: Boolean = false,
): LibraryInfo {
    val itemId = id.toString()
    val primaryTag = imageTags?.get(ImageType.PRIMARY)
    return LibraryInfo(
        id = itemId,
        name = name.orEmpty().ifBlank { "Library" },
        collectionType = collectionType?.serialName,
        primaryImageUrl = primaryTag?.let { imageBuilder.primaryUrl(itemId, tag = it, baseUrl = baseUrl) },
        itemCount = childCount,
        isPinned = isPinned,
        sortOrder = sortOrder,
        isRecordingFolder = isRecordingFolder,
    )
}

fun MediaSegmentDto.toDomainSegment(): MediaSegment {
    val segType = when (type) {
        SdkMediaSegmentType.INTRO -> MediaSegmentType.INTRO
        SdkMediaSegmentType.OUTRO -> MediaSegmentType.OUTRO
        SdkMediaSegmentType.RECAP -> MediaSegmentType.RECAP
        SdkMediaSegmentType.PREVIEW -> MediaSegmentType.PREVIEW
        SdkMediaSegmentType.COMMERCIAL -> MediaSegmentType.COMMERCIAL
        else -> MediaSegmentType.UNKNOWN
    }
    return MediaSegment(
        id = id.toString(),
        itemId = itemId.toString(),
        type = segType,
        startTicks = startTicks,
        endTicks = endTicks,
    )
}

fun RemoteSubtitleInfo.toDomainSubtitleSearch(): SubtitleSearchResult =
    SubtitleSearchResult(
        id = id.orEmpty(),
        name = name.orEmpty().ifBlank { "Subtitle" },
        language = threeLetterIsoLanguageName,
        format = format,
        author = author,
        comment = comment,
        communityRating = communityRating,
        downloadCount = downloadCount,
        isHashMatch = isHashMatch == true,
        isForced = forced == true,
        isHearingImpaired = hearingImpaired == true,
        providerName = providerName,
    )

fun BaseItemDto.toTvProgram(
    baseUrl: String?,
    imageBuilder: JellyfinImageUrlBuilder,
): TvProgram {
    val itemId = id.toString()
    val startMs = startDate?.toInstant(ZoneOffset.UTC)?.toEpochMilli() ?: 0L
    val endMs = endDate?.toInstant(ZoneOffset.UTC)?.toEpochMilli()
        ?: (startMs + (runTimeTicks ?: (30L * 60L * 1000L * 10_000L)) / 10_000L)
    val cats = buildList {
        if (isMovie == true) add(ProgramCategory.MOVIE)
        if (isSports == true) add(ProgramCategory.SPORTS)
        if (isNews == true) add(ProgramCategory.NEWS)
        if (isKids == true) add(ProgramCategory.KIDS)
        if (isSeries == true) add(ProgramCategory.SERIES)
        if (isLive == true) add(ProgramCategory.LIVE)
        if (isPremiere == true) add(ProgramCategory.PREMIERE)
        if (isRepeat == true) add(ProgramCategory.REPEAT)
        if (isEmpty()) add(ProgramCategory.OTHER)
    }
    return TvProgram(
        id = itemId,
        channelId = channelId?.toString().orEmpty(),
        channelNumber = channelNumber,
        channelName = channelName,
        title = name.orEmpty().ifBlank { "Program" },
        episodeTitle = episodeTitle,
        overview = overview,
        startEpochMs = startMs,
        endEpochMs = endMs,
        imageUrl = imageTags?.get(ImageType.PRIMARY)?.let { imageBuilder.primaryUrl(itemId, tag = it, baseUrl = baseUrl) }
            ?: imageTags?.get(ImageType.THUMB)?.let { imageBuilder.thumbUrl(itemId, tag = it, baseUrl = baseUrl) },
        primaryCategory = cats.first(),
        categories = cats,
        isLive = isLive == true,
        isPremiere = isPremiere == true,
        isRepeat = isRepeat == true,
        isSeries = isSeries == true,
        isMovie = isMovie == true,
        isNews = isNews == true,
        isSports = isSports == true,
        isKids = isKids == true,
        timerId = timerId,
        seriesTimerId = seriesTimerId,
        officialRating = officialRating,
        productionYear = productionYear,
    )
}

fun BaseItemDto.toTvChannel(
    baseUrl: String?,
    imageBuilder: JellyfinImageUrlBuilder,
): TvChannel {
    val itemId = id.toString()
    return TvChannel(
        id = itemId,
        number = channelNumber ?: number,
        name = name.orEmpty().ifBlank { "Channel" },
        logoUrl = imageTags?.get(ImageType.PRIMARY)?.let { imageBuilder.primaryUrl(itemId, tag = it, maxWidth = 300, baseUrl = baseUrl) },
        currentProgram = currentProgram?.toTvProgram(baseUrl, imageBuilder),
        isFavorite = userData?.isFavorite == true,
        lastWatchedEpochMs = userData?.lastPlayedDate?.toInstant(ZoneOffset.UTC)?.toEpochMilli(),
    )
}

fun TimerInfoDto.toDomainTimer(): RecordingTimer =
    RecordingTimer(
        id = id.orEmpty(),
        programId = programId,
        channelId = channelId.toString(),
        channelName = channelName,
        name = name.orEmpty().ifBlank { "Recording" },
        overview = overview,
        startEpochMs = startDate?.toInstant(ZoneOffset.UTC)?.toEpochMilli() ?: 0L,
        endEpochMs = endDate?.toInstant(ZoneOffset.UTC)?.toEpochMilli() ?: 0L,
        prePaddingSeconds = prePaddingSeconds ?: 0,
        postPaddingSeconds = postPaddingSeconds ?: 0,
        status = status?.serialName ?: "New",
        seriesTimerId = seriesTimerId,
        isInProgress = status?.serialName?.equals("InProgress", ignoreCase = true) == true,
    )

fun SeriesTimerInfoDto.toDomainSeriesTimer(): SeriesTimer =
    SeriesTimer(
        id = id.orEmpty(),
        name = name.orEmpty().ifBlank { "Series Timer" },
        channelId = channelId.toString(),
        channelName = channelName,
        recordAnyTime = recordAnyTime ?: false,
        recordAnyChannel = recordAnyChannel ?: false,
        recordNewOnly = recordNewOnly ?: true,
        keepUpTo = keepUpTo ?: 0,
        prePaddingSeconds = prePaddingSeconds ?: 0,
        postPaddingSeconds = postPaddingSeconds ?: 0,
        days = days.orEmpty().map { it.serialName },
    )

fun BaseItemDto.toRecordingItem(
    baseUrl: String?,
    imageBuilder: JellyfinImageUrlBuilder,
): RecordingItem {
    val itemId = id.toString()
    return RecordingItem(
        id = itemId,
        name = name.orEmpty().ifBlank { "Recording" },
        episodeTitle = episodeTitle,
        channelName = channelName,
        startEpochMs = startDate?.toInstant(ZoneOffset.UTC)?.toEpochMilli(),
        runTimeTicks = runTimeTicks,
        overview = overview,
        imageUrl = imageTags?.get(ImageType.PRIMARY)?.let { imageBuilder.primaryUrl(itemId, tag = it, baseUrl = baseUrl) }
            ?: imageTags?.get(ImageType.THUMB)?.let { imageBuilder.thumbUrl(itemId, tag = it, baseUrl = baseUrl) },
        seriesId = seriesId?.toString(),
        status = status,
        isActiveRecording = status.equals("InProgress", ignoreCase = true),
        filePath = path,
        canDelete = canDelete == true,
    )
}

fun BaseItemDto.toMusicTrack(
    baseUrl: String?,
    accessToken: String?,
    imageBuilder: JellyfinImageUrlBuilder,
): MusicTrack {
    val itemId = id.toString()
    val cleanBase = baseUrl?.trimEnd('/')
    val streamUrl = if (!cleanBase.isNullOrBlank()) {
        val tokenPart = accessToken?.takeIf { it.isNotBlank() }?.let { "&api_key=$it" }.orEmpty()
        "$cleanBase/Audio/$itemId/universal?container=opus,webm|opus,mp3,aac,m4a|aac,m4b|aac,flac,webma,webm|webma,wav,ogg&transcodingContainer=ts&transcodingProtocol=hls&audioCodec=aac$tokenPart"
    } else {
        null
    }
    val artworkUrl = imageTags?.get(ImageType.PRIMARY)?.let { imageBuilder.primaryUrl(itemId, tag = it, baseUrl = baseUrl) }
        ?: albumId?.let { aId -> imageBuilder.primaryUrl(aId.toString(), tag = albumPrimaryImageTag, baseUrl = baseUrl) }
    val backdrops = buildList {
        backdropImageTags.orEmpty().forEachIndexed { idx, tag ->
            imageBuilder.backdropUrl(itemId, tag = tag, imageIndex = idx, baseUrl = baseUrl)?.let(::add)
        }
        parentBackdropItemId?.let { pId ->
            parentBackdropImageTags.orEmpty().forEachIndexed { idx, tag ->
                imageBuilder.backdropUrl(pId.toString(), tag = tag, imageIndex = idx, baseUrl = baseUrl)?.let(::add)
            }
        }
    }
    return MusicTrack(
        id = itemId,
        title = name.orEmpty().ifBlank { "Track" },
        artists = artists.orEmpty(),
        albumArtist = albumArtist,
        albumId = albumId?.toString(),
        albumName = album,
        trackNumber = indexNumber,
        discNumber = parentIndexNumber,
        durationMs = (runTimeTicks ?: 0L) / 10_000L,
        streamUrl = streamUrl,
        artworkUrl = artworkUrl,
        backdropUrls = backdrops,
        hasLyrics = hasLyrics == true,
        isFavorite = userData?.isFavorite == true,
    )
}

fun LyricDto.toDomainLyrics(trackId: String): SyncedLyrics {
    val lines = lyrics.map { line ->
        SyncedLyricLine(
            startMs = line.start?.div(10_000L),
            text = line.text,
        )
    }
    return SyncedLyrics(
        trackId = trackId,
        offsetMs = metadata.offset?.div(10_000L) ?: 0L,
        isSynced = lines.any { it.startMs != null },
        lines = lines,
    )
}

fun BaseItemDto.toPhotoItem(
    baseUrl: String?,
    imageBuilder: JellyfinImageUrlBuilder,
): PhotoItem {
    val itemId = id.toString()
    val isVideo = type == BaseItemKind.VIDEO
    return PhotoItem(
        id = itemId,
        name = name.orEmpty().ifBlank { "Photo" },
        parentId = parentId?.toString(),
        thumbnailUrl = imageTags?.get(ImageType.PRIMARY)?.let {
            imageBuilder.primaryUrl(itemId, tag = it, maxWidth = 720, baseUrl = baseUrl)
        },
        fullResolutionUrl = imageBuilder.itemDownloadUrl(itemId, baseUrl = baseUrl),
        isVideo = isVideo,
        dateTakenEpochMs = premiereDate?.toInstant(ZoneOffset.UTC)?.toEpochMilli()
            ?: dateCreated?.toInstant(ZoneOffset.UTC)?.toEpochMilli(),
        width = width,
        height = height,
        cameraModel = cameraModel,
        isFavorite = userData?.isFavorite == true,
    )
}

fun BaseItemDto.extractRemoteTrailers(): List<TrailerInfo> =
    remoteTrailers.orEmpty()
        .mapIndexedNotNull { idx, dto ->
            val url = dto.url?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
            val title = dto.name?.takeIf { it.isNotBlank() } ?: "Trailer ${idx + 1}"
            TrailerInfo(
                id = "remote-$id-$idx",
                name = title,
                url = url,
                isLocal = false,
            )
        }
        .sortedBy { trailer ->
            val lower = trailer.name.lowercase()
            when {
                lower.contains("official") && lower.contains("trailer") -> 0
                lower.contains("trailer") -> 1
                lower.contains("teaser") -> 2
                else -> 3
            }
        }

/**
 * Builds a Wholphin-grade Jellyfin [DeviceProfile] honoring ALL critical API edge cases:
 * - Edge Case #1: Explicit `maxAudioChannels` on video transcoding profile (prevents 128kbps 5.1 trap)
 * - Edge Case #2: HDR `VIDEO_RANGE_TYPE notEquals` paired with `applyConditions`
 * - Edge Case #3: Jellyfin 10.10 vs 10.11+ `VideoRangeType` compatibility
 * - Edge Case #4: Known Fire TV hardware defects (`AFTKA`, `AFTKM`, `AFTKRT`)
 * - Edge Case #5: HLS subtitles restricted strictly to WebVTT (`vtt`/`webvtt`)
 */
object SolsticeDeviceProfileBuilder {

    private val FIRE_TV_DOVI_HDR10_PLUS_BUG_MODELS = setOf("AFTKA", "AFTKM")
    private val FIRE_TV_EAC3_TS_BUG_MODELS = setOf("AFTKRT")

    private val ALL_AUDIO_CODECS = arrayOf(
        "aac", "aac_latm", "ac3", "alac", "dca", "dts", "eac3", "flac",
        "mlp", "mp2", "mp3", "opus", "pcm_alaw", "pcm_mulaw",
        "pcm_s16le", "pcm_s20le", "pcm_s24le", "truehd", "vorbis",
    )
    private val DOWNMIX_AUDIO_CODECS = arrayOf("aac", "mp2", "mp3")

    fun build(
        preferences: AppPreferences,
        serverVersion: String?,
        maxBitrateOverrideBps: Long? = null,
    ): DeviceProfile = buildDeviceProfile {
        val playback = preferences.playback
        val overrides = playback.exoPlayerOverrides
        val experimental = preferences.experimental
        val isJellyfin1011 = JellyfinVersionPolicy.supportsJellyfin1011VideoRanges(serverVersion)
        val model = runCatching { Build.MODEL }.getOrDefault("")
        val hasDoviHdr10PlusBug = model in FIRE_TV_DOVI_HDR10_PLUS_BUG_MODELS
        val hasEac3TsBug = model in FIRE_TV_EAC3_TS_BUG_MODELS

        val effectiveBitrate = (maxBitrateOverrideBps ?: playback.maxBitrateBps)
            .coerceIn(500_000L, Int.MAX_VALUE.toLong())
            .toInt()
        val downmixStereo = overrides.downmixStereo
        val ac3Supported = overrides.ac3Supported
        val preferAc3Surround = experimental.enabled && experimental.preferAc3Surround && ac3Supported && !downmixStereo
        val audioChannelLimit = if (downmixStereo) 2 else 8

        val allowedAudioCodecs = when {
            downmixStereo -> DOWNMIX_AUDIO_CODECS
            !ac3Supported -> ALL_AUDIO_CODECS.filterNot { it == "ac3" || it == "eac3" }.toTypedArray()
            else -> ALL_AUDIO_CODECS
        }

        val assDirectPlay = overrides.assPlaybackMode != AssPlaybackMode.TRANSCODE
        val pgsDirectPlay = overrides.directPlayPgs
        val maxRes = playback.maxResolution.heightPx

        name = "Solstice-Android"
        maxStaticBitrate = effectiveBitrate
        maxStreamingBitrate = effectiveBitrate

        // Transcoding profile (Video) — Edge Case #1: explicit maxAudioChannels prevents 128kbps fallback
        transcodingProfile {
            type = DlnaProfileType.VIDEO
            context = EncodingContext.STREAMING
            container = "ts"
            protocol = MediaStreamProtocol.HLS
            videoCodec("hevc", "h264")
            if (preferAc3Surround) {
                audioCodec("ac3")
            } else {
                audioCodec(*allowedAudioCodecs)
            }
            maxAudioChannels = audioChannelLimit.toString()
            copyTimestamps = false
            enableSubtitlesInManifest = true
            if (maxRes > 0) {
                conditions {
                    ProfileConditionValue.HEIGHT lowerThanOrEquals maxRes
                }
            }
        }

        // Transcoding profile (Audio)
        transcodingProfile {
            type = DlnaProfileType.AUDIO
            context = EncodingContext.STREAMING
            container = "ts"
            protocol = MediaStreamProtocol.HLS
            audioCodec(if (preferAc3Surround) "ac3" else "aac")
        }

        // Direct Play profiles
        directPlayProfile {
            type = DlnaProfileType.VIDEO
            container("asf", "dash", "hls", "m4v", "mkv", "mov", "mp4", "ogm", "ogv", "ts", "vob", "webm", "wmv", "xvid")
            videoCodec("av1", "h264", "hevc", "mpeg", "mpeg2video", "vc1", "vp8", "vp9")
            audioCodec(*allowedAudioCodecs)
        }

        directPlayProfile {
            type = DlnaProfileType.AUDIO
            audioCodec(*allowedAudioCodecs)
        }

        // Edge Case #4: Prevent 8ch EAC3 in MPEG-TS on AFTKRT
        if (hasEac3TsBug && "eac3" in allowedAudioCodecs) {
            codecProfile {
                type = CodecType.VIDEO_AUDIO
                container = "ts"
                codec = "eac3"
                conditions {
                    ProfileConditionValue.AUDIO_CHANNELS lowerThanOrEquals 7
                }
            }
        }

        if (maxRes > 0) {
            listOf("h264", "hevc", "av1", "vp9", "vp8", "vc1", "mpeg2video").forEach { codecName ->
                codecProfile {
                    type = CodecType.VIDEO
                    codec = codecName
                    conditions {
                        ProfileConditionValue.HEIGHT lowerThanOrEquals maxRes
                    }
                }
            }
        }

        if (overrides.avcLevelOverride > 0) {
            codecProfile {
                type = CodecType.VIDEO
                codec = "h264"
                conditions {
                    ProfileConditionValue.VIDEO_LEVEL lowerThanOrEquals overrides.avcLevelOverride
                }
            }
        }

        if (overrides.hevcLevelOverride > 0) {
            codecProfile {
                type = CodecType.VIDEO
                codec = "hevc"
                conditions {
                    ProfileConditionValue.VIDEO_LEVEL lowerThanOrEquals overrides.hevcLevelOverride
                }
            }
        }

        // Edge Cases #2 & #3: HDR exclude list with notEquals + applyConditions
        val unsupportedHdr = buildSet {
            if (isJellyfin1011 && !(experimental.enabled && experimental.directPlayInvalidDolbyVision)) {
                add("DOVIInvalid")
            }
            if (overrides.hdr10Override == HdrOverrideMode.FORCE_DISABLE) add("HDR10")
            if (overrides.hdr10PlusOverride == HdrOverrideMode.FORCE_DISABLE) add("HDR10Plus")
            if (overrides.doviProfile5Override == HdrOverrideMode.FORCE_DISABLE) add("DOVI")
            if (overrides.doviProfile7Override == HdrOverrideMode.FORCE_DISABLE && isJellyfin1011) {
                add("DOVIWithEL")
                add("DOVIWithELHDR10Plus")
            }
            if (overrides.doviProfile8Override == HdrOverrideMode.FORCE_DISABLE) {
                add("DOVIWithHDR10")
                if (isJellyfin1011) add("DOVIWithHDR10Plus")
            }
            if (isJellyfin1011 && hasDoviHdr10PlusBug && overrides.doviProfile8Override != HdrOverrideMode.FORCE_ENABLE) {
                add("DOVIWithHDR10Plus")
                add("DOVIWithELHDR10Plus")
            }
        }

        if (unsupportedHdr.isNotEmpty()) {
            listOf("hevc", "av1").forEach { codecName ->
                codecProfile {
                    type = CodecType.VIDEO
                    codec = codecName
                    conditions {
                        ProfileConditionValue.VIDEO_RANGE_TYPE notEquals unsupportedHdr.joinToString("|")
                    }
                    applyConditions {
                        ProfileConditionValue.VIDEO_RANGE_TYPE inCollection unsupportedHdr
                    }
                }
            }
        }

        if (preferAc3Surround) {
            ALL_AUDIO_CODECS.filterNot { it == "ac3" }.forEach { audioCodecName ->
                codecProfile {
                    type = CodecType.VIDEO_AUDIO
                    codec = audioCodecName
                    conditions {
                        ProfileConditionValue.AUDIO_CHANNELS lowerThanOrEquals 2
                    }
                }
            }
        }

        codecProfile {
            type = CodecType.VIDEO_AUDIO
            conditions {
                ProfileConditionValue.AUDIO_CHANNELS lowerThanOrEquals audioChannelLimit
            }
        }

        // Edge Case #5: Only WebVTT subtitles are allowed over HLS
        subtitleProfile("vtt", SdkSubtitleDeliveryMethod.EMBED)
        subtitleProfile("vtt", SdkSubtitleDeliveryMethod.EXTERNAL)
        subtitleProfile("vtt", SdkSubtitleDeliveryMethod.HLS)
        subtitleProfile("webvtt", SdkSubtitleDeliveryMethod.EMBED)
        subtitleProfile("webvtt", SdkSubtitleDeliveryMethod.EXTERNAL)
        subtitleProfile("webvtt", SdkSubtitleDeliveryMethod.HLS)

        listOf("srt", "subrip", "ttml").forEach { fmt ->
            subtitleProfile(fmt, SdkSubtitleDeliveryMethod.EMBED)
            subtitleProfile(fmt, SdkSubtitleDeliveryMethod.EXTERNAL)
        }

        listOf("dvbsub", "dvdsub", "idx").forEach { fmt ->
            subtitleProfile(fmt, SdkSubtitleDeliveryMethod.EMBED)
            subtitleProfile(fmt, SdkSubtitleDeliveryMethod.ENCODE)
        }

        listOf("pgs", "pgssub").forEach { fmt ->
            if (pgsDirectPlay) subtitleProfile(fmt, SdkSubtitleDeliveryMethod.EMBED)
            subtitleProfile(fmt, SdkSubtitleDeliveryMethod.ENCODE)
        }

        listOf("ass", "ssa").forEach { fmt ->
            if (assDirectPlay) {
                subtitleProfile(fmt, SdkSubtitleDeliveryMethod.EMBED)
                subtitleProfile(fmt, SdkSubtitleDeliveryMethod.EXTERNAL)
            }
            subtitleProfile(fmt, SdkSubtitleDeliveryMethod.ENCODE)
        }
    }
}
