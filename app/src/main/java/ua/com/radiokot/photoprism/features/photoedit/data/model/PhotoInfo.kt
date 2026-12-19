package ua.com.radiokot.photoprism.features.photoedit.data.model

import ua.com.radiokot.photoprism.api.photos.model.PhotoPrismPhoto

/**
 * What is known about a photo, for showing and editing it.
 */
data class PhotoInfo(
    val uid: String,
    /**
     * Numeric ID, the details can't be edited without it.
     */
    val id: Long?,
    val title: String,
    val caption: String,
    /**
     * Wall clock time in the [timeZone].
     */
    val dateTime: PhotoDateTime?,
    /**
     * Whether the year, month or day is unknown to the library.
     */
    val isDateUncertain: Boolean,
    /**
     * IANA name, [PhotoDateTime.ZONE_LOCAL] if unknown, or UTC.
     */
    val timeZone: String,
    val takenSrc: String,
    val location: Location?,
    val placeLabel: String?,
    val camera: String?,
    val lens: String?,
    val exposure: String?,
    val file: File?,
    val originalName: String?,
    val keywords: String,
    val notes: String,
    val artist: String,
    val copyright: String,
    val labels: List<Label>,
    val people: List<String>,
    /**
     * All the stored details with their sources,
     * as editing one means sending all of them.
     */
    val details: Details = Details(),
) {
    data class Details(
        val keywords: String = "",
        val keywordsSrc: String = "",
        val notes: String = "",
        val notesSrc: String = "",
        val subject: String = "",
        val subjectSrc: String = "",
        val artist: String = "",
        val artistSrc: String = "",
        val copyright: String = "",
        val copyrightSrc: String = "",
        val license: String = "",
        val licenseSrc: String = "",
    )

    data class Location(
        val lat: Double,
        val lng: Double,
    )

    data class File(
        val name: String?,
        val width: Int?,
        val height: Int?,
        val size: Long?,
        val type: String?,
        val durationSeconds: Long? = null,
    )

    data class Label(
        val id: Long,
        val name: String,
        /**
         * 0 to 100, 100 means removed.
         */
        val uncertainty: Int,
        val source: String,
    ) {
        val isRemoved: Boolean
            get() = uncertainty >= 100

        /**
         * Added or confirmed by someone, not just recognized.
         */
        val isConfirmed: Boolean
            get() = !isRemoved
                    && (source == SRC_MANUAL || source == SRC_BATCH || uncertainty == 0)

        val isSuggestion: Boolean
            get() = !isRemoved && !isConfirmed

        val confidencePercent: Int
            get() = (100 - uncertainty).coerceIn(0, 100)
    }

    companion object {
        private const val SRC_MANUAL = "manual"
        private const val SRC_BATCH = "batch"
        private const val UNKNOWN = "Unknown"
        private const val TYPE_VIDEO = "video"

        fun fromPhotoPrism(photo: PhotoPrismPhoto): PhotoInfo {
            val primaryFile = photo.files?.find { it.primary == true }
                ?: photo.files?.firstOrNull()
            // For a video, the primary file is its preview image,
            // but the video file is the one to show.
            val shownFile =
                if (photo.type == TYPE_VIDEO)
                    photo.files?.find { it.video == true } ?: primaryFile
                else
                    primaryFile
            val year = photo.year ?: -1
            val month = photo.month ?: -1
            val day = photo.day ?: -1

            return PhotoInfo(
                uid = photo.uid,
                id = photo.id,
                title = photo.title.orEmpty(),
                caption = (photo.caption?.takeIf(String::isNotEmpty) ?: photo.description).orEmpty(),
                dateTime = PhotoDateTime.parse(photo.takenAtLocal),
                isDateUncertain = year <= 0 || month <= 0 || day <= 0,
                timeZone = photo.timeZone?.takeIf(String::isNotEmpty) ?: PhotoDateTime.ZONE_LOCAL,
                takenSrc = photo.takenSrc.orEmpty(),
                location =
                    if (photo.lat != null && photo.lng != null && (photo.lat != 0.0 || photo.lng != 0.0))
                        Location(photo.lat, photo.lng)
                    else
                        null,
                placeLabel = photo.place?.label?.takeIf { it.isNotBlank() && it != UNKNOWN },
                camera = photo.camera?.deviceName(),
                lens = photo.lens?.deviceName(),
                exposure = listOfNotNull(
                    photo.iso?.takeIf { it > 0 }?.let { "ISO $it" },
                    photo.exposure?.takeIf(String::isNotBlank),
                    photo.fNumber?.takeIf { it > 0 }?.let { "ƒ/" + formatNumber(it) },
                    photo.focalLength?.takeIf { it > 0 }?.let { "$it mm" },
                ).joinToString(" · ").takeIf(String::isNotEmpty),
                file = shownFile?.let { file ->
                    File(
                        name = file.name?.substringAfterLast('/'),
                        width = file.width,
                        height = file.height,
                        size = file.size,
                        type = file.fileType ?: file.mime,
                        durationSeconds = file.duration
                            ?.takeIf { it > 0 }
                            ?.let { (it + 500_000_000L) / 1_000_000_000L },
                    )
                },
                originalName = photo.originalName?.takeIf(String::isNotBlank),
                keywords = photo.details?.keywords.orEmpty(),
                notes = photo.details?.notes.orEmpty(),
                artist = photo.details?.artist.orEmpty(),
                copyright = photo.details?.copyright.orEmpty(),
                labels = photo.labels
                    .orEmpty()
                    .mapNotNull { photoLabel ->
                        Label(
                            id = photoLabel.labelId ?: photoLabel.label?.id ?: return@mapNotNull null,
                            name = photoLabel.label?.name ?: return@mapNotNull null,
                            uncertainty = photoLabel.uncertainty ?: 0,
                            source = photoLabel.labelSrc.orEmpty(),
                        )
                    },
                people = primaryFile
                    ?.markers
                    .orEmpty()
                    .filter { marker ->
                        marker.type == "face" && marker.invalid != true && !marker.name.isNullOrBlank()
                    }
                    .sortedBy { it.x ?: 0f }
                    .mapNotNull { it.name }
                    .distinct(),
                details = photo.details.let { details ->
                    Details(
                        keywords = details?.keywords.orEmpty(),
                        keywordsSrc = details?.keywordsSrc.orEmpty(),
                        notes = details?.notes.orEmpty(),
                        notesSrc = details?.notesSrc.orEmpty(),
                        subject = details?.subject.orEmpty(),
                        subjectSrc = details?.subjectSrc.orEmpty(),
                        artist = details?.artist.orEmpty(),
                        artistSrc = details?.artistSrc.orEmpty(),
                        copyright = details?.copyright.orEmpty(),
                        copyrightSrc = details?.copyrightSrc.orEmpty(),
                        license = details?.license.orEmpty(),
                        licenseSrc = details?.licenseSrc.orEmpty(),
                    )
                },
            )
        }

        private fun PhotoPrismPhoto.Device.deviceName(): String? {
            val name = name?.takeIf { it.isNotBlank() && it != UNKNOWN }
                ?: listOfNotNull(make, model)
                    .filter { it.isNotBlank() && it != UNKNOWN }
                    .joinToString(" ")
                    .takeIf(String::isNotEmpty)
            return name
        }

        private fun formatNumber(value: Double): String =
            if (value % 1.0 == 0.0)
                value.toInt().toString()
            else
                value.toString()
    }
}
