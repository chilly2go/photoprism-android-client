package ua.com.radiokot.photoprism.features.photoedit.logic

import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.schedulers.Schedulers
import ua.com.radiokot.photoprism.api.photos.model.PhotoPrismPhoto
import ua.com.radiokot.photoprism.api.photos.model.PhotoPrismPhotoEdit
import ua.com.radiokot.photoprism.api.photos.model.PhotoPrismPhotoLabelAdd
import ua.com.radiokot.photoprism.api.photos.model.PhotoPrismPhotoLabelUpdate
import ua.com.radiokot.photoprism.api.photos.service.PhotoPrismPhotosService
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.extension.toSingle
import ua.com.radiokot.photoprism.features.gallery.data.storage.SimpleGalleryMediaRepository
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoInfo
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoLabelChange

/**
 * Saves the details first, then the label changes one by one.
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
        labelChanges: List<PhotoLabelChange>,
    ): Single<PhotoInfo> = {
        var photo: PhotoPrismPhoto? = null

        if (edit != null) {
            log.debug {
                "invoke(): editing:" +
                        "\nphotoUid=$photoUid," +
                        "\nedit=$edit"
            }
            photo = photoPrismPhotosService.editPhoto(photoUid, edit)
        }

        labelChanges.forEach { change ->
            log.debug {
                "invoke(): changing_label:" +
                        "\nphotoUid=$photoUid," +
                        "\nchange=$change"
            }
            photo = when (change) {
                is PhotoLabelChange.Add ->
                    photoPrismPhotosService.addLabel(
                        photoUid = photoUid,
                        label = PhotoPrismPhotoLabelAdd(name = change.name),
                    )

                is PhotoLabelChange.Remove ->
                    photoPrismPhotosService.removeLabel(
                        photoUid = photoUid,
                        labelId = change.labelId,
                    )

                is PhotoLabelChange.Confirm ->
                    photoPrismPhotosService.updateLabel(
                        photoUid = photoUid,
                        labelId = change.labelId,
                        update = PhotoPrismPhotoLabelUpdate(uncertainty = 0),
                    )
            }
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
