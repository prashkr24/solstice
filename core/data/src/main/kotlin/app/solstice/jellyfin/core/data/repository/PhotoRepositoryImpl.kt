package app.solstice.jellyfin.core.data.repository

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.data.demo.DemoCinemaState
import app.solstice.jellyfin.core.data.mapper.toPhotoItem
import app.solstice.jellyfin.core.database.dao.PhotoFilterDao
import app.solstice.jellyfin.core.database.toFilterConfig
import app.solstice.jellyfin.core.database.toPhotoFilterEntity
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.PhotoItem
import app.solstice.jellyfin.core.model.VideoFilterConfig
import app.solstice.jellyfin.core.model.repository.PhotoRepository
import app.solstice.jellyfin.core.network.image.JellyfinImageUrlBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemSortBy
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhotoRepositoryImpl @Inject constructor(
    private val sessionContext: SessionContext,
    private val photoFilterDao: PhotoFilterDao,
    private val imageBuilder: JellyfinImageUrlBuilder,
    private val demoState: DemoCinemaState,
) : PhotoRepository {

    override suspend fun getFolderPhotos(folderId: String): AppResult<List<PhotoItem>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            return@withContext AppResult.Success(DemoCinemaCatalog.photos)
        }
        runRepoCall("Failed to load photos") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
            val parentUuid = sessionContext.parseUuidOrNull(folderId)
            sessionContext.apiClient.libraryApi.getItems(
                userId = userUuid,
                parentId = parentUuid,
                recursive = false,
                includeItemTypes = listOf(BaseItemKind.PHOTO, BaseItemKind.VIDEO),
                sortBy = listOf(ItemSortBy.PREMIERE_DATE, ItemSortBy.SORT_NAME),
                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
            ).content.items.map { it.toPhotoItem(sessionContext.activeBaseUrl, imageBuilder) }
        }
    }

    override suspend fun getPhotoFilter(itemId: String, albumId: String?): VideoFilterConfig {
        if (sessionContext.isDemoMode()) {
            return demoState.getPhotoFilter("item:$itemId")
                ?: albumId?.let { demoState.getPhotoFilter("album:$it") }
                ?: VideoFilterConfig()
        }
        val serverId = sessionContext.activeServerId()
        val userId = sessionContext.activeUserId()
        return photoFilterDao.getFilter(serverId, userId, itemId, isAlbumDefault = false)?.toFilterConfig()
            ?: albumId?.let {
                photoFilterDao.getFilter(serverId, userId, it, isAlbumDefault = true)?.toFilterConfig()
            }
            ?: VideoFilterConfig()
    }

    override suspend fun savePhotoFilter(
        itemId: String,
        filter: VideoFilterConfig,
        applyToAlbum: Boolean,
    ) {
        if (sessionContext.isDemoMode()) {
            val key = if (applyToAlbum) "album:$itemId" else "item:$itemId"
            demoState.savePhotoFilter(key, filter)
            return
        }
        photoFilterDao.upsert(
            filter.toPhotoFilterEntity(
                serverId = sessionContext.activeServerId(),
                userId = sessionContext.activeUserId(),
                targetId = itemId,
                isAlbumDefault = applyToAlbum,
            ),
        )
    }
}
