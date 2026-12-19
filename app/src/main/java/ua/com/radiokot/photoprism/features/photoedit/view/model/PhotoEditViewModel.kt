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
import ua.com.radiokot.photoprism.features.labels.data.storage.LabelsRepository
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoDateTime
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoEditForm
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoInfo
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoLabelChange
import ua.com.radiokot.photoprism.features.photoedit.logic.GetPhotoInfoUseCase
import ua.com.radiokot.photoprism.features.photoedit.logic.PhotoEditBuilder
import ua.com.radiokot.photoprism.features.photoedit.logic.SavePhotoChangesUseCase

class PhotoEditViewModel(
    private val getPhotoInfoUseCase: GetPhotoInfoUseCase,
    private val savePhotoChangesUseCase: SavePhotoChangesUseCase,
    private val labelsRepositoryFactory: LabelsRepository.Factory,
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
    val labelItems = MutableLiveData<List<LabelItem>>(emptyList())
    val labelSuggestions = MutableLiveData<List<String>>(emptyList())

    private val capabilities: SessionCapabilities
        get() = sessionCapabilitiesRepository?.current ?: SessionCapabilities.ASSUMED
    val canEditDetails: Boolean
        get() = capabilities.canEditPhotos
    val canEditLabels: Boolean
        get() = capabilities.canEditLabels

    private val addedLabelNames = mutableListOf<String>()
    private val removedLabelIds = mutableSetOf<Long>()
    private val confirmedLabelIds = mutableSetOf<Long>()

    private val eventsSubject = PublishSubject.create<Event>()
    val events: Observable<Event> = eventsSubject.observeOn(AndroidSchedulers.mainThread())

    fun initOnce(photoUid: String) {
        if (isInitialized) {
            return
        }
        this.photoUid = photoUid
        isInitialized = true

        load()
        loadLabelSuggestions()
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
                    postLabelItems()
                },
                onError = { error ->
                    log.error(error) { "load(): failed" }
                    loadingError.value = error
                }
            )
            .autoDispose(this)
    }

    private fun loadLabelSuggestions() {
        if (!canEditLabels) {
            return
        }
        val repository = labelsRepositoryFactory.get(isAllLabels = true)
        repository.items
            .map { labels -> labels.map { it.name }.distinct().sortedBy(String::lowercase) }
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(labelSuggestions::setValue)
            .autoDispose(this)
        repository.updateIfNotFresh()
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

    fun onLabelAddSubmitted(rawName: String) {
        val name = rawName.trim()
        val info = original
        if (name.isEmpty() || info == null) {
            return
        }

        val existing = info.labels.find { it.name.equals(name, ignoreCase = true) }
        when {
            existing != null && existing.id in removedLabelIds && !existing.isRemoved -> {
                // Removing it was a mistake.
                removedLabelIds -= existing.id
            }

            existing != null && (existing.isRemoved || existing.isSuggestion) -> {
                removedLabelIds -= existing.id
                confirmedLabelIds += existing.id
            }

            existing != null ->
                Unit

            addedLabelNames.none { it.equals(name, ignoreCase = true) } ->
                addedLabelNames += name
        }
        postLabelItems()
    }

    fun onLabelRemoveClicked(item: LabelItem) {
        when (item.kind) {
            LabelItem.Kind.ADDED ->
                addedLabelNames.removeAll { it == item.name }

            else -> item.labelId?.also { id ->
                confirmedLabelIds -= id
                removedLabelIds += id
            }
        }
        postLabelItems()
    }

    fun onLabelConfirmClicked(item: LabelItem) {
        item.labelId?.also { id ->
            removedLabelIds -= id
            confirmedLabelIds += id
        }
        postLabelItems()
    }

    private fun postLabelItems() {
        val info = original
            ?: return

        val items = info.labels.mapNotNull { label ->
            when {
                label.id in confirmedLabelIds ->
                    LabelItem(label.id, label.name, LabelItem.Kind.CONFIRMED, null)

                label.id in removedLabelIds ->
                    // The server deletes labels added by someone,
                    // the recognized ones are kept as removed.
                    if (label.isConfirmed && label.source == SRC_MANUAL)
                        null
                    else
                        LabelItem(label.id, label.name, LabelItem.Kind.REMOVED, null)

                label.isRemoved ->
                    LabelItem(label.id, label.name, LabelItem.Kind.REMOVED, null)

                label.isSuggestion ->
                    LabelItem(label.id, label.name, LabelItem.Kind.SUGGESTION, label.confidencePercent)

                else ->
                    LabelItem(label.id, label.name, LabelItem.Kind.CONFIRMED, null)
            }
        } + addedLabelNames.map { name ->
            LabelItem(null, name, LabelItem.Kind.ADDED, null)
        }

        labelItems.value = items
    }

    private val labelChanges: List<PhotoLabelChange>
        get() = confirmedLabelIds.map(PhotoLabelChange::Confirm) +
                removedLabelIds.map(PhotoLabelChange::Remove) +
                addedLabelNames.map(PhotoLabelChange::Add)

    fun hasChanges(form: PhotoEditForm?): Boolean {
        val info = original
            ?: return false
        return labelChanges.isNotEmpty()
                || (form != null && canEditDetails && PhotoEditBuilder.build(info, form) != null)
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
        val labelChanges = if (canEditLabels) labelChanges else emptyList()

        if (edit == null && labelChanges.isEmpty()) {
            log.debug { "onSaveClicked(): nothing_changed" }
            eventsSubject.onNext(Event.Finish(isChanged = false))
            return
        }

        savePhotoChangesUseCase(
            photoUid = photoUid,
            edit = edit,
            labelChanges = labelChanges,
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
                    // Some changes may be saved already: compare against what the server has now.
                    // The typed texts stay, the label changes start over.
                    removedLabelIds.clear()
                    confirmedLabelIds.clear()
                    addedLabelNames.clear()
                    load()
                    eventsSubject.onNext(Event.ShowSaveFailed(isNoPermission))
                }
            )
            .autoDispose(this)
    }

    data class LabelItem(
        val labelId: Long?,
        val name: String,
        val kind: Kind,
        val confidencePercent: Int?,
    ) {
        enum class Kind {
            CONFIRMED,
            SUGGESTION,
            REMOVED,

            /**
             * Not on the server yet.
             */
            ADDED,
        }
    }

    sealed interface Event {
        class Finish(val isChanged: Boolean) : Event
        class ShowSaveFailed(val isNoPermission: Boolean) : Event
    }

    private companion object {
        private const val SRC_MANUAL = "manual"
    }
}
