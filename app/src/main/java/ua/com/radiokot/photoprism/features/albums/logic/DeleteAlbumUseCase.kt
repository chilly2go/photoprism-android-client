package ua.com.radiokot.photoprism.features.albums.logic

import io.reactivex.rxjava3.core.Completable
import ua.com.radiokot.photoprism.features.albums.data.storage.AlbumsRepository

/**
 * Deletes a manually created album. Its photos stay in the library,
 * its share links are removed by the server.
 */
class DeleteAlbumUseCase(
    private val albumsRepositoryFactory: AlbumsRepository.Factory,
) {
    operator fun invoke(albumUid: String): Completable =
        albumsRepositoryFactory.albums.deleteAlbum(albumUid)
}
