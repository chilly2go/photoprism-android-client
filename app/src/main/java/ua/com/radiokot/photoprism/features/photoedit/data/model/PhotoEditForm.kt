package ua.com.radiokot.photoprism.features.photoedit.data.model

/**
 * Values of the edit screen.
 */
data class PhotoEditForm(
    val title: String,
    val caption: String,
    val dateTime: PhotoDateTime?,
    val timeZone: String,
    val location: PhotoInfo.Location?,
    val keywords: String,
    val notes: String,
    val artist: String,
    val copyright: String,
) {
    companion object {
        fun fromInfo(info: PhotoInfo) = PhotoEditForm(
            title = info.title,
            caption = info.caption,
            dateTime = info.dateTime,
            timeZone = info.timeZone,
            location = info.location,
            keywords = info.keywords,
            notes = info.notes,
            artist = info.artist,
            copyright = info.copyright,
        )
    }
}
