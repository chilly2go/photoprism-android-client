package ua.com.radiokot.photoprism.features.photoedit.view

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.format.DateUtils
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.disposables.Disposable
import io.reactivex.rxjava3.kotlin.subscribeBy
import org.koin.android.ext.android.getKoin
import ua.com.radiokot.photoprism.R
import ua.com.radiokot.photoprism.databinding.ItemPhotoInfoRowBinding
import ua.com.radiokot.photoprism.databinding.SheetPhotoInfoBinding
import ua.com.radiokot.photoprism.di.DI_SCOPE_SESSION
import ua.com.radiokot.photoprism.env.data.model.SessionCapabilities
import ua.com.radiokot.photoprism.env.data.storage.SessionCapabilitiesRepository
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoDateTime
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoInfo
import ua.com.radiokot.photoprism.features.photoedit.logic.GetPhotoInfoUseCase
import ua.com.radiokot.photoprism.features.photoedit.logic.PhotoCoordinates
import java.text.DateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Shows what is known about a photo, read only.
 * Opens [PhotoEditActivity] to change it.
 */
class PhotoInfoSheet : BottomSheetDialogFragment() {
    private val log = kLogger("PhotoInfoSheet")

    private var view: SheetPhotoInfoBinding? = null
    private var loadingDisposable: Disposable? = null
    private var info: PhotoInfo? = null

    private val sessionScope by lazy {
        getKoin().getScopeOrNull(DI_SCOPE_SESSION)
    }
    private val getPhotoInfoUseCase: GetPhotoInfoUseCase? by lazy {
        sessionScope?.getOrNull()
    }
    private val capabilities: SessionCapabilities
        get() = sessionScope?.getOrNull<SessionCapabilitiesRepository>()?.current
            ?: SessionCapabilities.ASSUMED

    private val photoUid: String
        get() = requireArguments().getString(PHOTO_UID_KEY)!!

    private val editLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            load()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = SheetPhotoInfoBinding.inflate(inflater, container, false)
        .also { view = it }
        .root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        (dialog as? BottomSheetDialog)?.behavior?.apply {
            skipCollapsed = false
            state = BottomSheetBehavior.STATE_COLLAPSED
        }

        this.view?.retryButton?.setOnClickListener { load() }
        this.view?.editButton?.setOnClickListener { openEdit() }

        load()
    }

    private fun load() {
        val useCase = getPhotoInfoUseCase
            ?: return dismiss()
        val view = view
            ?: return

        loadingDisposable?.dispose()
        loadingDisposable = useCase(photoUid)
            .observeOn(AndroidSchedulers.mainThread())
            .doOnSubscribe {
                view.progressIndicator.isVisible = info == null
                view.errorLayout.isVisible = false
            }
            .subscribeBy(
                onSuccess = { info ->
                    this.info = info
                    view.progressIndicator.isVisible = false
                    show(info)
                },
                onError = { error ->
                    log.error(error) { "load(): failed" }
                    view.progressIndicator.isVisible = false
                    if (info == null) {
                        view.errorLayout.isVisible = true
                    }
                }
            )
    }

    private fun show(info: PhotoInfo) {
        val view = view
            ?: return
        val context = requireContext()

        view.contentLayout.isVisible = true
        view.titleTextView.text = info.title.ifBlank { getString(R.string.photo_info_no_title) }
        view.captionTextView.text = info.caption
        view.captionTextView.isVisible = info.caption.isNotBlank()

        view.rowsLayout.removeAllViews()

        // Date.
        val dateTime = info.dateTime
        val dateText =
            if (dateTime == null)
                getString(R.string.photo_info_date_unknown)
            else
                formatDateTime(dateTime).let { formatted ->
                    if (info.isDateUncertain)
                        getString(R.string.photo_info_date_uncertain, formatted)
                    else
                        formatted
                }
        addRow(
            iconRes = R.drawable.ic_calendar,
            primary = dateText,
            secondary =
                if (info.timeZone == PhotoDateTime.ZONE_LOCAL)
                    getString(R.string.photo_info_time_zone_unknown)
                else
                    info.timeZone,
        )

        // Place.
        val location = info.location
        addRow(
            iconRes = R.drawable.ic_map,
            primary = info.placeLabel
                ?: location?.let(PhotoCoordinates::format)
                ?: getString(R.string.photo_info_no_location),
            secondary = location
                ?.takeIf { info.placeLabel != null }
                ?.let(PhotoCoordinates::format),
            actionText = location?.let { getString(R.string.photo_info_show_on_map) },
            onActionClicked = location?.let { { openMap(it, info) } },
        )

        // Camera.
        if (info.camera != null || info.lens != null || info.exposure != null) {
            addRow(
                iconRes = R.drawable.ic_shutter,
                primary = listOfNotNull(info.camera, info.lens).joinToString(" · ")
                    .ifEmpty { info.exposure.orEmpty() },
                secondary = info.exposure
                    ?.takeIf { info.camera != null || info.lens != null },
            )
        }

        // File.
        info.file?.also { file ->
            addRow(
                iconRes = R.drawable.ic_file,
                primary = file.name ?: info.originalName ?: "",
                secondary = listOfNotNull(
                    if (file.width != null && file.height != null && file.width > 0 && file.height > 0)
                        getString(R.string.photo_info_dimensions, file.width, file.height)
                    else
                        null,
                    file.durationSeconds?.let(DateUtils::formatElapsedTime),
                    file.size?.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(context, it) },
                    file.type?.uppercase(Locale.getDefault()),
                    info.originalName
                        ?.takeIf { it.substringAfterLast('/') != file.name }
                        ?.let { getString(R.string.photo_info_original_name, it.substringAfterLast('/')) },
                ).joinToString(" · "),
            )
        }

        // People.
        if (info.people.isNotEmpty()) {
            addRow(
                iconRes = R.drawable.ic_face,
                primary = getString(R.string.photo_info_people),
                chips = info.people,
            )
        }

        // Labels.
        val labels = info.labels.filterNot(PhotoInfo.Label::isRemoved)
        if (labels.isNotEmpty()) {
            addRow(
                iconRes = R.drawable.ic_label,
                primary = getString(R.string.photo_info_labels),
                chips = labels.map { label ->
                    if (label.isSuggestion)
                        getString(R.string.photo_edit_label_suggestion, label.name, label.confidencePercent)
                    else
                        label.name
                },
            )
        }

        if (info.keywords.isNotBlank()) {
            addRow(R.drawable.ic_bookmark, getString(R.string.photo_info_keywords), info.keywords)
        }
        if (info.notes.isNotBlank()) {
            addRow(R.drawable.ic_pencil, getString(R.string.photo_info_notes), info.notes)
        }
        if (info.artist.isNotBlank()) {
            addRow(R.drawable.ic_account, getString(R.string.photo_info_artist), info.artist)
        }
        if (info.copyright.isNotBlank()) {
            addRow(R.drawable.ic_certificate, getString(R.string.photo_info_copyright), info.copyright)
        }

        val capabilities = capabilities
        view.editButton.isVisible = capabilities.canEditPhotos || capabilities.canEditLabels
    }

    private fun addRow(
        @DrawableRes
        iconRes: Int,
        primary: String,
        secondary: String? = null,
        chips: List<String> = emptyList(),
        actionText: String? = null,
        onActionClicked: (() -> Unit)? = null,
    ) {
        val parent = view?.rowsLayout
            ?: return
        val row = ItemPhotoInfoRowBinding.inflate(layoutInflater, parent, false)
        row.iconImageView.setImageResource(iconRes)
        row.primaryTextView.text = primary
        row.secondaryTextView.text = secondary
        row.secondaryTextView.isVisible = !secondary.isNullOrBlank()
        row.chipGroup.isVisible = chips.isNotEmpty()
        chips.forEach { text ->
            row.chipGroup.addView(Chip(requireContext()).apply {
                this.text = text
                isClickable = false
            })
        }
        row.actionButton.isVisible = actionText != null && onActionClicked != null
        row.actionButton.text = actionText
        row.actionButton.setOnClickListener { onActionClicked?.invoke() }
        parent.addView(row.root)
    }

    private fun formatDateTime(dateTime: PhotoDateTime): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(dateTime.toUtcMillis())

    private fun openMap(location: PhotoInfo.Location, info: PhotoInfo) {
        val coordinates = String.format(Locale.ROOT, "%.6f,%.6f", location.lat, location.lng)
        val label = Uri.encode(info.title.ifBlank { coordinates })
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$coordinates?q=$coordinates($label)"))
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.photo_info_no_map_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openEdit() {
        editLauncher.launch(
            Intent(requireContext(), PhotoEditActivity::class.java)
                .putExtras(PhotoEditActivity.getBundle(photoUid))
        )
    }

    override fun onDestroyView() {
        loadingDisposable?.dispose()
        view = null
        super.onDestroyView()
    }

    companion object {
        const val TAG = "photo_info"
        private const val PHOTO_UID_KEY = "photo_uid"

        fun newInstance(photoUid: String) = PhotoInfoSheet().apply {
            arguments = Bundle().apply {
                putString(PHOTO_UID_KEY, photoUid)
            }
        }
    }
}
