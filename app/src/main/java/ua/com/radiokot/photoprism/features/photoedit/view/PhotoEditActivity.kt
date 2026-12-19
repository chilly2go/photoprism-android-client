package ua.com.radiokot.photoprism.features.photoedit.view

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.chip.Chip
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import org.koin.androidx.viewmodel.ext.android.viewModel
import ua.com.radiokot.photoprism.R
import ua.com.radiokot.photoprism.base.view.BaseActivity
import ua.com.radiokot.photoprism.databinding.ActivityPhotoEditBinding
import ua.com.radiokot.photoprism.extension.autoDispose
import ua.com.radiokot.photoprism.extension.barsAndCutout
import ua.com.radiokot.photoprism.extension.barsAndCutoutPadding
import ua.com.radiokot.photoprism.extension.ime
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoDateTime
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoEditForm
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoInfo
import ua.com.radiokot.photoprism.features.photoedit.logic.PhotoCoordinates
import ua.com.radiokot.photoprism.features.photoedit.view.model.PhotoEditViewModel
import ua.com.radiokot.photoprism.features.photoedit.view.model.PhotoEditViewModel.LabelItem
import ua.com.radiokot.photoprism.view.ErrorView
import java.text.DateFormat
import java.util.TimeZone

/**
 * Edits the details and labels of a photo. Only the changes are saved.
 */
class PhotoEditActivity : BaseActivity() {
    private val log = kLogger("PhotoEditActivity")

    private lateinit var view: ActivityPhotoEditBinding
    private val viewModel: PhotoEditViewModel by viewModel()
    private var locatingSignal: CancellationSignal? = null

    private val dateFormat: DateFormat by lazy {
        DateFormat.getDateInstance(DateFormat.MEDIUM).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }
    private val timeFormat: DateFormat by lazy {
        DateFormat.getTimeInstance(DateFormat.SHORT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.any { it }) {
            locate()
        } else {
            showSnackbar(R.string.photo_edit_location_permission_denied)
        }
    }

    private val backPressedCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            // A form that is not valid has been changed for sure.
            val form = collectForm(validate = false)
            if (viewModel.isFormFilled && (form == null || viewModel.hasChanges(form))) {
                MaterialAlertDialogBuilder(this@PhotoEditActivity)
                    .setTitle(R.string.photo_edit_discard_title)
                    .setPositiveButton(R.string.photo_edit_discard) { _, _ -> finish() }
                    .setNegativeButton(R.string.photo_edit_keep_editing, null)
                    .show()
            } else {
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (goToEnvConnectionIfNoSession()) {
            return
        }

        view = ActivityPhotoEditBinding.inflate(layoutInflater)
        setContentView(view.root)

        viewModel.initOnce(
            photoUid = checkNotNull(intent.getStringExtra(PHOTO_UID_EXTRA)) {
                "No photo UID specified"
            }
        )

        setSupportActionBar(view.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        view.toolbar.barsAndCutoutPadding()
        // Keep the fields above the navigation bar and the keyboard.
        ViewCompat.setOnApplyWindowInsetsListener(view.scrollView) { scrollView, insets ->
            val safe = insets.barsAndCutout()
            scrollView.updatePadding(
                left = safe.left,
                right = safe.right,
                bottom = maxOf(safe.bottom, insets.ime().bottom),
            )
            insets
        }

        initForm()
        subscribeToData()
        subscribeToEvents()

        onBackPressedDispatcher.addCallback(this, backPressedCallback)
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.photo_edit, menu)
        return super.onCreateOptionsMenu(menu)
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.save)?.isEnabled =
            viewModel.photo.value != null && viewModel.isSaving.value != true
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.save -> {
            viewModel.onSaveClicked(collectForm(validate = true))
            true
        }

        android.R.id.home -> {
            backPressedCallback.handleOnBackPressed()
            true
        }

        else ->
            super.onOptionsItemSelected(item)
    }

    private fun initForm() {
        view.dateEditText.setOnClickListener { pickDate() }
        view.timeEditText.setOnClickListener { pickTime() }

        val zones = listOf(PhotoDateTime.ZONE_LOCAL, PhotoDateTime.ZONE_UTC) +
                PhotoDateTime.availableZoneNames
        view.timeZoneEditText.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, zones)
        )
        view.timeZoneEditText.setOnItemClickListener { _, _, _, _ ->
            onTimeZoneEntered()
        }
        view.timeZoneEditText.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                onTimeZoneEntered()
            }
        }
        view.timeZoneEditText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                onTimeZoneEntered()
            }
            false
        }

        view.coordinatesEditText.doAfterTextChanged {
            view.coordinatesInputLayout.error = null
            updateRemoveLocationButton()
        }
        view.currentLocationButton.setOnClickListener { onCurrentLocationClicked() }
        view.removeLocationButton.setOnClickListener {
            view.coordinatesEditText.setText("")
        }

        view.labelEditText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitLabel()
                true
            } else {
                false
            }
        }
        view.labelEditText.setOnItemClickListener { _, _, _, _ ->
            submitLabel()
        }
        view.labelAddButton.setOnClickListener { submitLabel() }

    }

    private fun subscribeToData() {
        viewModel.isLoading.observe(this) { isLoading ->
            updateProgress()
            if (isLoading && viewModel.photo.value == null) {
                view.scrollView.isVisible = false
            }
        }
        viewModel.isSaving.observe(this) { isSaving ->
            updateProgress()
            setFormEnabled(!isSaving)
            invalidateOptionsMenu()
        }
        viewModel.loadingError.observe(this) { error ->
            if (error != null && viewModel.photo.value == null) {
                view.scrollView.isVisible = false
                view.errorView.showError(
                    ErrorView.Error.General(
                        message = getString(R.string.photo_info_loading_failed),
                        retryButtonText = getString(R.string.try_again),
                        retryButtonClickListener = viewModel::onRetryClicked,
                    )
                )
            } else {
                view.errorView.hide()
            }
        }
        viewModel.photo.observe(this) { info ->
            if (info != null) {
                view.errorView.hide()
                view.scrollView.isVisible = true
                fillFormOnce(info)
                invalidateOptionsMenu()
            }
        }
        viewModel.dateTime.observe(this) { dateTime ->
            view.dateEditText.setText(dateTime?.let { dateFormat.format(it.toUtcMillis()) })
            view.timeEditText.setText(dateTime?.let { timeFormat.format(it.toUtcMillis()) })
        }
        viewModel.timeZone.observe(this) { zone ->
            if (view.timeZoneEditText.text.toString() != zone) {
                view.timeZoneEditText.setText(zone, false)
            }
            view.timeZoneInputLayout.error = null
            view.timeZoneInputLayout.helperText =
                if (zone == PhotoDateTime.ZONE_LOCAL)
                    getString(R.string.photo_edit_time_zone_local) + "\n" +
                            getString(R.string.photo_edit_date_hint)
                else
                    getString(R.string.photo_edit_date_hint)
        }
        viewModel.labelItems.observe(this, ::showLabels)
        viewModel.labelSuggestions.observe(this) { names ->
            view.labelEditText.setAdapter(
                ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, names)
            )
        }
    }

    private fun subscribeToEvents() = viewModel.events.subscribe { event ->
        log.debug { "subscribeToEvents(): received_new_event:\nevent=$event" }

        when (event) {
            is PhotoEditViewModel.Event.Finish -> {
                if (event.isChanged) {
                    Toast.makeText(this, R.string.photo_edit_saved, Toast.LENGTH_SHORT).show()
                    setResult(Activity.RESULT_OK)
                }
                finish()
            }

            is PhotoEditViewModel.Event.ShowSaveFailed ->
                showSnackbar(
                    if (event.isNoPermission)
                        R.string.photo_edit_no_permission
                    else
                        R.string.photo_edit_save_failed
                )
        }
    }.autoDispose(this)

    private fun fillFormOnce(info: PhotoInfo) {
        if (!viewModel.isFormFilled) {
            view.titleEditText.setText(info.title)
            view.captionEditText.setText(info.caption)
            view.coordinatesEditText.setText(info.location?.let(PhotoCoordinates::format))
            view.keywordsEditText.setText(info.keywords)
            view.notesEditText.setText(info.notes)
            view.artistEditText.setText(info.artist)
            view.copyrightEditText.setText(info.copyright)
            viewModel.onFormFilled()
        }

        info.placeLabel?.also { place ->
            view.coordinatesInputLayout.helperText =
                place + "\n" + getString(R.string.photo_edit_coordinates_hint)
        }

        val canEditDetails = viewModel.canEditDetails
        val canEditLabels = viewModel.canEditLabels
        view.readOnlyTextView.isVisible = !canEditDetails || !canEditLabels
        view.readOnlyTextView.setText(
            when {
                !canEditDetails && !canEditLabels -> R.string.photo_edit_no_permission
                !canEditDetails -> R.string.photo_edit_details_read_only
                else -> R.string.photo_edit_labels_read_only
            }
        )
        setFormEnabled(viewModel.isSaving.value != true)
    }

    private fun setFormEnabled(isEnabled: Boolean) {
        val details = isEnabled && viewModel.canEditDetails
        listOf(
            view.titleInputLayout,
            view.captionInputLayout,
            view.dateInputLayout,
            view.timeInputLayout,
            view.timeZoneInputLayout,
            view.coordinatesInputLayout,
            view.keywordsInputLayout,
            view.notesInputLayout,
            view.artistInputLayout,
            view.copyrightInputLayout,
        ).forEach { it.isEnabled = details }
        view.dateEditText.isEnabled = details
        view.timeEditText.isEnabled = details
        view.currentLocationButton.isEnabled = details
        updateRemoveLocationButton()

        val labels = isEnabled && viewModel.canEditLabels
        view.labelAddLayout.isVisible = viewModel.canEditLabels
        view.labelInputLayout.isEnabled = labels
        view.labelAddButton.isEnabled = labels
        view.labelsHintTextView.isVisible = viewModel.canEditLabels
        showLabels(viewModel.labelItems.value.orEmpty())
    }

    private fun updateProgress() {
        view.progressIndicator.isVisible =
            viewModel.isLoading.value == true || viewModel.isSaving.value == true
    }

    private fun pickDate() {
        val current = viewModel.dateTime.value
        MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.photo_edit_field_date)
            .apply {
                if (current != null) {
                    setSelection(current.toUtcMillis())
                }
            }
            .build()
            .apply {
                addOnPositiveButtonClickListener { utcMillis ->
                    val picked = PhotoDateTime.fromUtcMillis(utcMillis)
                    viewModel.onDatePicked(picked.year, picked.month, picked.day)
                }
            }
            .show(supportFragmentManager, "date")
    }

    private fun pickTime() {
        val current = viewModel.dateTime.value
            ?: return
        val is24h = android.text.format.DateFormat.is24HourFormat(this)
        MaterialTimePicker.Builder()
            .setTitleText(R.string.photo_edit_field_time)
            .setTimeFormat(if (is24h) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H)
            .setHour(current.hour)
            .setMinute(current.minute)
            .build()
            .apply {
                addOnPositiveButtonClickListener {
                    viewModel.onTimePicked(hour, minute)
                }
            }
            .show(supportFragmentManager, "time")
    }

    private fun onTimeZoneEntered() {
        val text = view.timeZoneEditText.text.toString()
        if (!viewModel.onTimeZoneEntered(text)) {
            view.timeZoneInputLayout.error = getString(R.string.photo_edit_time_zone_invalid)
        }
    }

    private fun submitLabel() {
        val name = view.labelEditText.text.toString()
        if (name.isNotBlank()) {
            viewModel.onLabelAddSubmitted(name)
            view.labelEditText.setText("")
        }
    }

    private fun showLabels(items: List<LabelItem>) {
        val canEdit = viewModel.canEditLabels && viewModel.isSaving.value != true

        view.labelsChipGroup.removeAllViews()
        view.removedLabelsChipGroup.removeAllViews()

        val (removed, active) = items.partition { it.kind == LabelItem.Kind.REMOVED }

        active.forEach { item ->
            val chip = Chip(this)
            chip.text =
                if (item.kind == LabelItem.Kind.SUGGESTION && item.confidencePercent != null)
                    getString(R.string.photo_edit_label_suggestion, item.name, item.confidencePercent)
                else
                    item.name
            chip.isCloseIconVisible = canEdit
            chip.chipIcon =
                if (item.kind == LabelItem.Kind.SUGGESTION)
                    null
                else
                    ContextCompat.getDrawable(this, R.drawable.ic_done)
            chip.isChipIconVisible = item.kind != LabelItem.Kind.SUGGESTION
            chip.setOnCloseIconClickListener {
                viewModel.onLabelRemoveClicked(item)
            }
            if (canEdit && item.kind == LabelItem.Kind.SUGGESTION) {
                chip.setOnClickListener { showSuggestionMenu(chip, item) }
            }
            chip.isClickable = canEdit && item.kind == LabelItem.Kind.SUGGESTION
            view.labelsChipGroup.addView(chip)
        }

        removed.forEach { item ->
            val chip = Chip(this)
            chip.text = item.name
            chip.chipIcon = ContextCompat.getDrawable(this, R.drawable.ic_plus_circle)
            chip.isChipIconVisible = canEdit
            chip.isEnabled = canEdit
            chip.setOnClickListener {
                viewModel.onLabelConfirmClicked(item)
            }
            view.removedLabelsChipGroup.addView(chip)
        }

        view.labelsEmptyTextView.isVisible = active.isEmpty()
        view.removedLabelsTitleTextView.isVisible = removed.isNotEmpty() && viewModel.canEditLabels
        view.removedLabelsChipGroup.isVisible = removed.isNotEmpty() && viewModel.canEditLabels
    }

    private fun showSuggestionMenu(anchor: View, item: LabelItem) {
        androidx.appcompat.widget.PopupMenu(this, anchor).apply {
            menu.add(0, 1, 0, R.string.photo_edit_label_confirm)
            menu.add(0, 2, 1, R.string.photo_edit_label_remove)
            setOnMenuItemClickListener { menuItem ->
                when (menuItem.itemId) {
                    1 -> viewModel.onLabelConfirmClicked(item)
                    2 -> viewModel.onLabelRemoveClicked(item)
                }
                true
            }
            show()
        }
    }

    /**
     * @param validate whether to show the field errors
     * @return the form, or null if a field is not valid
     */
    private fun collectForm(validate: Boolean): PhotoEditForm? {
        val coordinatesText = view.coordinatesEditText.text?.toString().orEmpty()
        val location =
            if (coordinatesText.isBlank())
                null
            else
                PhotoCoordinates.parse(coordinatesText)
                    ?: run {
                        if (validate) {
                            view.coordinatesInputLayout.error =
                                getString(R.string.photo_edit_coordinates_invalid)
                            view.coordinatesInputLayout.requestFocus()
                        }
                        return null
                    }

        if (validate && view.timeZoneEditText.text.toString() != viewModel.timeZone.value) {
            onTimeZoneEntered()
            if (view.timeZoneInputLayout.error != null) {
                return null
            }
        }

        return PhotoEditForm(
            title = view.titleEditText.text?.toString().orEmpty(),
            caption = view.captionEditText.text?.toString().orEmpty(),
            dateTime = viewModel.dateTime.value,
            timeZone = viewModel.timeZone.value ?: PhotoDateTime.ZONE_LOCAL,
            location = location,
            keywords = view.keywordsEditText.text?.toString().orEmpty(),
            notes = view.notesEditText.text?.toString().orEmpty(),
            artist = view.artistEditText.text?.toString().orEmpty(),
            copyright = view.copyrightEditText.text?.toString().orEmpty(),
        )
    }

    private fun onCurrentLocationClicked() {
        val permissions = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        if (permissions.any {
                ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
            }
        ) {
            locate()
        } else {
            locationPermissionLauncher.launch(permissions)
        }
    }

    @Suppress("MissingPermission")
    private fun locate() {
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { provider ->
                try {
                    locationManager.isProviderEnabled(provider)
                } catch (_: Exception) {
                    false
                }
            }
        if (provider == null) {
            showSnackbar(R.string.photo_edit_location_failed)
            return
        }

        locatingSignal?.cancel()
        val signal = CancellationSignal()
        locatingSignal = signal
        view.currentLocationButton.isEnabled = false
        view.currentLocationButton.setText(R.string.photo_edit_locating)

        try {
            LocationManagerCompat.getCurrentLocation(
                locationManager,
                provider,
                signal,
                ContextCompat.getMainExecutor(this),
            ) { location ->
                if (signal.isCanceled || isFinishing) {
                    return@getCurrentLocation
                }
                view.currentLocationButton.setText(R.string.photo_edit_current_location)
                view.currentLocationButton.isEnabled = viewModel.canEditDetails
                if (location != null) {
                    view.coordinatesEditText.setText(
                        PhotoCoordinates.format(PhotoInfo.Location(location.latitude, location.longitude))
                    )
                } else {
                    showSnackbar(R.string.photo_edit_location_failed)
                }
            }
        } catch (e: SecurityException) {
            log.warn(e) { "locate(): no_permission" }
            view.currentLocationButton.setText(R.string.photo_edit_current_location)
            view.currentLocationButton.isEnabled = viewModel.canEditDetails
            showSnackbar(R.string.photo_edit_location_permission_denied)
        }
    }

    override fun onDestroy() {
        locatingSignal?.cancel()
        super.onDestroy()
    }

    private fun showSnackbar(textRes: Int) =
        Snackbar.make(view.root, textRes, Snackbar.LENGTH_LONG).show()

    companion object {
        private const val PHOTO_UID_EXTRA = "photo_uid"

        fun getBundle(photoUid: String) = Bundle().apply {
            putString(PHOTO_UID_EXTRA, photoUid)
        }
    }

    private fun updateRemoveLocationButton() {
        view.removeLocationButton.isVisible =
            !view.coordinatesEditText.text.isNullOrBlank()
        view.removeLocationButton.isEnabled =
            view.currentLocationButton.isEnabled
    }
}
