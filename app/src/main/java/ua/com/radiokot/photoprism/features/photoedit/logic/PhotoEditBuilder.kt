package ua.com.radiokot.photoprism.features.photoedit.logic

import ua.com.radiokot.photoprism.api.photos.model.PhotoPrismPhotoEdit
import ua.com.radiokot.photoprism.api.photos.model.PhotoPrismPhotoEdit.Companion.SRC_MANUAL
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoEditForm
import ua.com.radiokot.photoprism.features.photoedit.data.model.PhotoInfo
import kotlin.math.abs

/**
 * Makes the request for what changed between the photo and the form.
 * Each changed field gets the manual source, so the indexing keeps it.
 */
object PhotoEditBuilder {
    private const val UNKNOWN_COUNTRY = "zz"
    private const val COORDINATE_TOLERANCE = 0.0000005

    /**
     * @return the edit, or null if nothing changed
     */
    fun build(
        original: PhotoInfo,
        form: PhotoEditForm,
    ): PhotoPrismPhotoEdit? {
        val title = form.title.trim().takeIf { it != original.title.trim() }
        val caption = form.caption.trim().takeIf { it != original.caption.trim() }

        val dateTime = form.dateTime
        val isDateChanged = dateTime != null
                && (dateTime != original.dateTime || form.timeZone != original.timeZone)

        val isLocationChanged = !isSameLocation(original.location, form.location)
        val location = form.location

        val details = original.id?.let { photoId ->
            val keywords = form.keywords.trim().takeIf { it != original.keywords.trim() }
            val notes = form.notes.trim().takeIf { it != original.notes.trim() }
            val artist = form.artist.trim().takeIf { it != original.artist.trim() }
            val copyright = form.copyright.trim().takeIf { it != original.copyright.trim() }

            // The server replaces all the details, so the unchanged ones are sent as they are.
            val stored = original.details
            if (keywords != null || notes != null || artist != null || copyright != null)
                PhotoPrismPhotoEdit.Details(
                    photoId = photoId,
                    keywords = keywords ?: stored.keywords,
                    keywordsSrc = if (keywords != null) SRC_MANUAL else stored.keywordsSrc,
                    notes = notes ?: stored.notes,
                    notesSrc = if (notes != null) SRC_MANUAL else stored.notesSrc,
                    subject = stored.subject,
                    subjectSrc = stored.subjectSrc,
                    artist = artist ?: stored.artist,
                    artistSrc = if (artist != null) SRC_MANUAL else stored.artistSrc,
                    copyright = copyright ?: stored.copyright,
                    copyrightSrc = if (copyright != null) SRC_MANUAL else stored.copyrightSrc,
                    license = stored.license,
                    licenseSrc = stored.licenseSrc,
                )
            else
                null
        }

        if (title == null && caption == null && !isDateChanged && !isLocationChanged && details == null) {
            return null
        }

        return PhotoPrismPhotoEdit(
            title = title,
            titleSrc = title?.let { SRC_MANUAL },
            caption = caption,
            captionSrc = caption?.let { SRC_MANUAL },
            takenAt = if (isDateChanged) dateTime!!.toUtcApiString(form.timeZone) else null,
            takenAtLocal = if (isDateChanged) dateTime!!.toApiString() else null,
            timeZone = if (isDateChanged) form.timeZone else null,
            takenSrc = if (isDateChanged) SRC_MANUAL else null,
            year = if (isDateChanged) dateTime!!.year else null,
            month = if (isDateChanged) dateTime!!.month else null,
            day = if (isDateChanged) dateTime!!.day else null,
            lat = if (isLocationChanged) location?.lat ?: 0.0 else null,
            lng = if (isLocationChanged) location?.lng ?: 0.0 else null,
            country = if (isLocationChanged && location == null) UNKNOWN_COUNTRY else null,
            placeSrc = if (isLocationChanged) SRC_MANUAL else null,
            details = details,
        )
    }

    private fun isSameLocation(a: PhotoInfo.Location?, b: PhotoInfo.Location?): Boolean =
        when {
            a == null && b == null -> true
            a == null || b == null -> false
            else -> abs(a.lat - b.lat) < COORDINATE_TOLERANCE
                    && abs(a.lng - b.lng) < COORDINATE_TOLERANCE
        }
}
