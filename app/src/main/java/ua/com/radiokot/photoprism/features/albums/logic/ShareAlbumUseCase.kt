package ua.com.radiokot.photoprism.features.albums.logic

import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.schedulers.Schedulers
import okhttp3.HttpUrl
import ua.com.radiokot.photoprism.api.albums.model.PhotoPrismLink
import ua.com.radiokot.photoprism.api.albums.model.PhotoPrismLinkCreation
import ua.com.radiokot.photoprism.api.albums.service.PhotoPrismAlbumsService
import ua.com.radiokot.photoprism.api.config.service.PhotoPrismClientConfigService
import ua.com.radiokot.photoprism.extension.toSingle
import ua.com.radiokot.photoprism.features.albums.data.model.Album

/**
 * Gets a share link for an album: the existing one, or a new one that never expires.
 */
class ShareAlbumUseCase(
    private val albumsService: PhotoPrismAlbumsService,
    private val configService: PhotoPrismClientConfigService,
    private val rootUrl: HttpUrl,
) {
    /**
     * @param createIfMissing whether to create a link when the album has none
     *
     * @return the link or null if there is none and [createIfMissing] is false
     */
    fun getLink(
        album: Album,
        createIfMissing: Boolean,
    ): Single<Link> = {
        val link: PhotoPrismLink? =
            albumsService.getAlbumLinks(album.uid).firstOrNull()
                ?: if (createIfMissing)
                    albumsService.createAlbumLink(
                        albumUid = album.uid,
                        creation = PhotoPrismLinkCreation(
                            slug = album.slug,
                        ),
                    )
                else
                    null

        if (link == null) {
            Link.NONE
        } else {
            val siteUrl = runCatching { configService.getClientConfig().siteUrl }.getOrNull()

            Link(
                uid = link.uid,
                url = AlbumShareUrl.build(
                    siteUrl = siteUrl,
                    rootUrl = rootUrl,
                    token = link.token,
                    slug = link.slug,
                    shareUid = link.shareUid,
                ),
            )
        }
    }.toSingle().subscribeOn(Schedulers.io())

    /**
     * Removes the link, so it can no longer be opened.
     */
    fun deleteLink(
        albumUid: String,
        linkUid: String,
    ): Completable = Completable.fromAction {
        albumsService.deleteAlbumLink(
            albumUid = albumUid,
            linkUid = linkUid,
        )
    }.subscribeOn(Schedulers.io())

    class Link(
        val uid: String,
        val url: String,
    ) {
        val exists: Boolean
            get() = uid.isNotEmpty()

        companion object {
            val NONE = Link(uid = "", url = "")
        }
    }
}
