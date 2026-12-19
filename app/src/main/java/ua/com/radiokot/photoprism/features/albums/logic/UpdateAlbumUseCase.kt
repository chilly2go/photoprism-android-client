package ua.com.radiokot.photoprism.features.albums.logic

import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Single
import ua.com.radiokot.photoprism.api.albums.model.PhotoPrismAlbumUpdate
import ua.com.radiokot.photoprism.features.albums.data.model.Album
import ua.com.radiokot.photoprism.features.albums.data.storage.AlbumsRepository

/**
 * Changes an album: title and description, favorite, cover.
 */
class UpdateAlbumUseCase(
    private val albumsRepositoryFactory: AlbumsRepository.Factory,
) {
    private val albumsRepository: AlbumsRepository
        get() = albumsRepositoryFactory.albums

    fun edit(
        albumUid: String,
        title: String,
        description: String,
    ): Single<Album> =
        albumsRepository.updateAlbum(
            albumUid = albumUid,
            update = PhotoPrismAlbumUpdate(
                title = title.trim(),
                description = description.trim(),
            ),
        )

    fun setFavorite(
        albumUid: String,
        isFavorite: Boolean,
    ): Completable =
        albumsRepository.setFavorite(
            albumUid = albumUid,
            isFavorite = isFavorite,
        )

    /**
     * @param fileHash hash of the photo's primary file,
     * which is the preview image for videos.
     */
    fun setCover(
        albumUid: String,
        fileHash: String,
    ): Completable =
        albumsRepository.updateAlbum(
            albumUid = albumUid,
            update = PhotoPrismAlbumUpdate(
                thumb = fileHash,
                thumbSrc = PhotoPrismAlbumUpdate.THUMB_SRC_MANUAL,
            ),
        ).ignoreElement()
}
