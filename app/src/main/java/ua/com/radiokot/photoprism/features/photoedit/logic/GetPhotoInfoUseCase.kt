package ua.com.radiokot.photoprism.features.photoedit.logic

import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.schedulers.Schedulers
import ua.com.radiokot.photoprism.api.photos.service.PhotoPrismPhotosService
import ua.com.radiokot.photoprism.extension.toSingle
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoInfo

class GetPhotoInfoUseCase(
    private val photoPrismPhotosService: PhotoPrismPhotosService,
) {
    operator fun invoke(photoUid: String): Single<PhotoInfo> = {
        PhotoInfo.fromPhotoPrism(photoPrismPhotosService.getPhoto(photoUid))
    }
        .toSingle()
        .subscribeOn(Schedulers.io())
}
