package ua.com.radiokot.photoprism.features.photoedit.logic

import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.schedulers.Schedulers
import ua.com.radiokot.photoprism.api.photos.model.PhotoPrismPhotoEdit
import ua.com.radiokot.photoprism.api.photos.service.PhotoPrismPhotosService
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.extension.toSingle
import ua.com.radiokot.photoprism.features.gallery.data.storage.SimpleGalleryMediaRepository
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoInfo

/**
 * Saves the changed details.
 * Afterwards, the lists are outdated as titles, dates and places could change.
 */
class SavePhotoChangesUseCase(
    private val photoPrismPhotosService: PhotoPrismPhotosService,
    private val galleryMediaRepositoryFactory: SimpleGalleryMediaRepository.Factory,
) {
    private val log = kLogger("SavePhotoChangesUseCase")

    operator fun invoke(
        photoUid: String,
        edit: PhotoPrismPhotoEdit?,
    ): Single<PhotoInfo> = {
        val photo = if (edit != null) {
            log.debug {
                "invoke(): editing:" +
                        "\nphotoUid=$photoUid," +
                        "\nedit=$edit"
            }
            photoPrismPhotosService.editPhoto(photoUid, edit)
        } else {
            null
        }

        PhotoInfo.fromPhotoPrism(photo ?: photoPrismPhotosService.getPhoto(photoUid))
    }
        .toSingle()
        .subscribeOn(Schedulers.io())
        .doFinally {
            // Even a partial save changes the lists.
            galleryMediaRepositoryFactory.invalidateAllCached()
        }
}
