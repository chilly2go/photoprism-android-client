package ua.com.radiokot.photoprism.features.photoedit.view.model

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.core.Observable
import io.reactivex.rxjava3.disposables.Disposable
import io.reactivex.rxjava3.kotlin.subscribeBy
import io.reactivex.rxjava3.subjects.PublishSubject
import retrofit2.HttpException
import ua.com.radiokot.photoprism.env.data.model.SessionCapabilities
import ua.com.radiokot.photoprism.env.data.storage.SessionCapabilitiesRepository
import ua.com.radiokot.photoprism.extension.autoDispose
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoDateTime
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoEditForm
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoInfo
import ua.com.radiokot.photoprism.features.photoedit.logic.GetPhotoInfoUseCase
import ua.com.radiokot.photoprism.features.photoedit.logic.PhotoEditBuilder
import ua.com.radiokot.photoprism.features.photoedit.logic.SavePhotoChangesUseCase

class PhotoEditViewModel(
    private val getPhotoInfoUseCase: GetPhotoInfoUseCase,
    private val savePhotoChangesUseCase: SavePhotoChangesUseCase,
    private val sessionCapabilitiesRepository: SessionCapabilitiesRepository?,
) : ViewModel() {
    private val log = kLogger("PhotoEditVM")

    private lateinit var photoUid: String
    private var isInitialized = false
    private var loadingDisposable: Disposable? = null

    /**
     * The photo as it was loaded, the changes are made against it.
     */
    var original: PhotoInfo? = null
        private set

    /**
     * Whether the text fields have got their values from [original].
     * They keep their own state afterwards, also when the screen is recreated.
     */
    var isFormFilled = false
        private set

    val isLoading = MutableLiveData(false)
    val isSaving = MutableLiveData(false)
    val loadingError = MutableLiveData<Throwable?>(null)
    val photo = MutableLiveData<PhotoInfo?>(null)
    val dateTime = MutableLiveData<PhotoDateTime?>(null)
    val timeZone = MutableLiveData(PhotoDateTime.ZONE_LOCAL)

    private val capabilities: SessionCapabilities
        get() = sessionCapabilitiesRepository?.current ?: SessionCapabilities.ASSUMED
    val canEditDetails: Boolean
        get() = capabilities.canEditPhotos

    private val eventsSubject = PublishSubject.create<Event>()
    val events: Observable<Event> = eventsSubject.observeOn(AndroidSchedulers.mainThread())

    fun initOnce(photoUid: String) {
        if (isInitialized) {
            return
        }
        this.photoUid = photoUid
        isInitialized = true

        load()
    }

    private fun load() {
        loadingDisposable?.dispose()
        loadingDisposable = getPhotoInfoUseCase(photoUid)
            .observeOn(AndroidSchedulers.mainThread())
            .doOnSubscribe {
                isLoading.value = true
                loadingError.value = null
            }
            .doFinally { isLoading.value = false }
            .subscribeBy(
                onSuccess = { info ->
                    original = info
                    dateTime.value = info.dateTime
                    timeZone.value = info.timeZone
                    photo.value = info
                },
                onError = { error ->
                    log.error(error) { "load(): failed" }
                    loadingError.value = error
                }
            )
            .autoDispose(this)
    }

    fun onRetryClicked() {
        load()
    }

    fun onFormFilled() {
        isFormFilled = true
    }

    fun onDatePicked(year: Int, month: Int, day: Int) {
        val current = dateTime.value ?: PhotoDateTime(year, month, day, 12, 0)
        dateTime.value = current.copy(year = year, month = month, day = day)
    }

    fun onTimePicked(hour: Int, minute: Int) {
        val current = dateTime.value
            ?: return
        dateTime.value = current.copy(hour = hour, minute = minute, second = 0)
    }

    /**
     * @return whether the zone is known
     */
    fun onTimeZoneEntered(name: String): Boolean {
        val zone = name.trim()
        val isKnown = zone == PhotoDateTime.ZONE_LOCAL
                || zone == PhotoDateTime.ZONE_UTC
                || zone in PhotoDateTime.availableZoneNames
        if (isKnown) {
            timeZone.value = zone
        }
        return isKnown
    }

    fun hasChanges(form: PhotoEditForm?): Boolean {
        val info = original
            ?: return false
        return form != null && canEditDetails && PhotoEditBuilder.build(info, form) != null
    }

    /**
     * @param form the form with the text fields, or null if they are not valid
     */
    fun onSaveClicked(form: PhotoEditForm?) {
        val info = original
        if (info == null || form == null || isSaving.value == true) {
            return
        }

        val edit =
            if (canEditDetails)
                PhotoEditBuilder.build(info, form)
            else
                null

        if (edit == null) {
            log.debug { "onSaveClicked(): nothing_changed" }
            eventsSubject.onNext(Event.Finish(isChanged = false))
            return
        }

        savePhotoChangesUseCase(
            photoUid = photoUid,
            edit = edit,
        )
            .observeOn(AndroidSchedulers.mainThread())
            .doOnSubscribe { isSaving.value = true }
            .doFinally { isSaving.value = false }
            .subscribeBy(
                onSuccess = {
                    log.debug { "onSaveClicked(): saved" }
                    eventsSubject.onNext(Event.Finish(isChanged = true))
                },
                onError = { error ->
                    log.error(error) { "onSaveClicked(): failed" }
                    val code = (error as? HttpException)?.code()
                    val isNoPermission = code == 401 || code == 403
                    if (isNoPermission) {
                        sessionCapabilitiesRepository?.update()
                    }
                    eventsSubject.onNext(Event.ShowSaveFailed(isNoPermission))
                }
            )
            .autoDispose(this)
    }

    sealed interface Event {
        class Finish(val isChanged: Boolean) : Event
        class ShowSaveFailed(val isNoPermission: Boolean) : Event
    }
}
