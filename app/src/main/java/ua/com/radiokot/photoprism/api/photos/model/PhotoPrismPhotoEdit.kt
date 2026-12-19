package ua.com.radiokot.photoprism.api.photos.model

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty

/**
 * Changes to a photo for PUT photos/{uid}.
 * The server starts from the stored values, so only the changed fields are sent.
 * Each changed field must come with its source set to [SRC_MANUAL],
 * otherwise the next indexing may overwrite it.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
data class PhotoPrismPhotoEdit(
    @JsonProperty("Title")
    val title: String? = null,
    @JsonProperty("TitleSrc")
    val titleSrc: String? = null,
    @JsonProperty("Caption")
    val caption: String? = null,
    @JsonProperty("CaptionSrc")
    val captionSrc: String? = null,
    /**
     * UTC time, like "2020-10-06T20:03:26Z".
     */
    @JsonProperty("TakenAt")
    val takenAt: String? = null,
    /**
     * Local time in the [timeZone], written as if it was UTC, like "2020-10-06T22:03:26Z".
     */
    @JsonProperty("TakenAtLocal")
    val takenAtLocal: String? = null,
    @JsonProperty("TimeZone")
    val timeZone: String? = null,
    @JsonProperty("TakenSrc")
    val takenSrc: String? = null,
    /**
     * With a manual date, the server doesn't take the date parts from the time.
     */
    @JsonProperty("Year")
    val year: Int? = null,
    @JsonProperty("Month")
    val month: Int? = null,
    @JsonProperty("Day")
    val day: Int? = null,
    @JsonProperty("Lat")
    val lat: Double? = null,
    @JsonProperty("Lng")
    val lng: Double? = null,
    /**
     * "zz" with no coordinates removes the location.
     */
    @JsonProperty("Country")
    val country: String? = null,
    @JsonProperty("PlaceSrc")
    val placeSrc: String? = null,
    @JsonProperty("Details")
    val details: Details? = null,
) {
    /**
     * The server only takes the details if [photoId] is the ID of the photo,
     * and then replaces all of them: unlike the photo fields,
     * they are not filled from the stored values first. So all are sent.
     */
    data class Details(
        @JsonProperty("PhotoID")
        val photoId: Long,
        @JsonProperty("Keywords")
        val keywords: String,
        @JsonProperty("KeywordsSrc")
        val keywordsSrc: String,
        @JsonProperty("Notes")
        val notes: String,
        @JsonProperty("NotesSrc")
        val notesSrc: String,
        @JsonProperty("Subject")
        val subject: String,
        @JsonProperty("SubjectSrc")
        val subjectSrc: String,
        @JsonProperty("Artist")
        val artist: String,
        @JsonProperty("ArtistSrc")
        val artistSrc: String,
        @JsonProperty("Copyright")
        val copyright: String,
        @JsonProperty("CopyrightSrc")
        val copyrightSrc: String,
        @JsonProperty("License")
        val license: String,
        @JsonProperty("LicenseSrc")
        val licenseSrc: String,
    )

    companion object {
        const val SRC_MANUAL = "manual"
    }
}
