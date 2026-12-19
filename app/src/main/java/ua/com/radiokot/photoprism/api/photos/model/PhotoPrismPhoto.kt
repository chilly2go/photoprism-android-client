package ua.com.radiokot.photoprism.api.photos.model

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import ua.com.radiokot.photoprism.api.markers.model.PhotoPrismMarker

/**
 * Details of a photo from GET photos/{uid}.
 * Unlike the merged search results, its files have their markers.
 * Everything but the UID is optional to be safe with other server versions.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
data class PhotoPrismPhoto
@JsonCreator
constructor(
    @JsonProperty("UID")
    val uid: String,
    @JsonProperty("Files")
    val files: List<File>? = null,
    /**
     * Numeric ID, needed to edit the details.
     */
    @JsonProperty("ID")
    val id: Long? = null,
    @JsonProperty("Type")
    val type: String? = null,
    @JsonProperty("Title")
    val title: String? = null,
    @JsonProperty("TitleSrc")
    val titleSrc: String? = null,
    @JsonProperty("Caption")
    val caption: String? = null,
    @JsonProperty("CaptionSrc")
    val captionSrc: String? = null,
    /**
     * Older name of the [caption].
     */
    @JsonProperty("Description")
    val description: String? = null,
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
    @JsonProperty("TakenSrc")
    val takenSrc: String? = null,
    /**
     * IANA time zone name, "Local" if unknown, or "UTC".
     */
    @JsonProperty("TimeZone")
    val timeZone: String? = null,
    /**
     * -1 if unknown.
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
    @JsonProperty("Altitude")
    val altitude: Int? = null,
    @JsonProperty("PlaceSrc")
    val placeSrc: String? = null,
    @JsonProperty("Country")
    val country: String? = null,
    @JsonProperty("Place")
    val place: Place? = null,
    @JsonProperty("Camera")
    val camera: Device? = null,
    @JsonProperty("Lens")
    val lens: Device? = null,
    @JsonProperty("Iso")
    val iso: Int? = null,
    @JsonProperty("Exposure")
    val exposure: String? = null,
    @JsonProperty("FNumber")
    val fNumber: Double? = null,
    @JsonProperty("FocalLength")
    val focalLength: Int? = null,
    @JsonProperty("OriginalName")
    val originalName: String? = null,
    @JsonProperty("Name")
    val name: String? = null,
    @JsonProperty("Details")
    val details: Details? = null,
    @JsonProperty("Labels")
    val labels: List<PhotoLabel>? = null,
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    data class File
    @JsonCreator
    constructor(
        @JsonProperty("UID")
        val uid: String,
        @JsonProperty("Hash")
        val hash: String? = null,
        @JsonProperty("Primary")
        val primary: Boolean? = null,
        @JsonProperty("Width")
        val width: Int? = null,
        @JsonProperty("Height")
        val height: Int? = null,
        @JsonProperty("Orientation")
        val orientation: Int? = null,
        /**
         * Areas of the file, like faces, relative to the oriented image.
         */
        @JsonProperty("Markers")
        val markers: List<PhotoPrismMarker>? = null,
        @JsonProperty("Name")
        val name: String? = null,
        @JsonProperty("Size")
        val size: Long? = null,
        @JsonProperty("FileType")
        val fileType: String? = null,
        @JsonProperty("Mime")
        val mime: String? = null,
        @JsonProperty("Video")
        val video: Boolean? = null,
        /**
         * In nanoseconds.
         */
        @JsonProperty("Duration")
        val duration: Long? = null,
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Details
    @JsonCreator
    constructor(
        @JsonProperty("PhotoID")
        val photoId: Long? = null,
        @JsonProperty("Keywords")
        val keywords: String? = null,
        @JsonProperty("KeywordsSrc")
        val keywordsSrc: String? = null,
        @JsonProperty("Notes")
        val notes: String? = null,
        @JsonProperty("NotesSrc")
        val notesSrc: String? = null,
        @JsonProperty("Subject")
        val subject: String? = null,
        @JsonProperty("SubjectSrc")
        val subjectSrc: String? = null,
        @JsonProperty("Artist")
        val artist: String? = null,
        @JsonProperty("ArtistSrc")
        val artistSrc: String? = null,
        @JsonProperty("Copyright")
        val copyright: String? = null,
        @JsonProperty("CopyrightSrc")
        val copyrightSrc: String? = null,
        @JsonProperty("License")
        val license: String? = null,
        @JsonProperty("LicenseSrc")
        val licenseSrc: String? = null,
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class PhotoLabel
    @JsonCreator
    constructor(
        @JsonProperty("LabelID")
        val labelId: Long? = null,
        @JsonProperty("LabelSrc")
        val labelSrc: String? = null,
        /**
         * 0 to 100, 100 means removed from the photo.
         */
        @JsonProperty("Uncertainty")
        val uncertainty: Int? = null,
        @JsonProperty("Label")
        val label: Label? = null,
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Label
    @JsonCreator
    constructor(
        @JsonProperty("ID")
        val id: Long? = null,
        @JsonProperty("UID")
        val uid: String? = null,
        @JsonProperty("Name")
        val name: String? = null,
        @JsonProperty("Slug")
        val slug: String? = null,
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Place
    @JsonCreator
    constructor(
        @JsonProperty("PlaceID")
        val placeId: String? = null,
        @JsonProperty("Label")
        val label: String? = null,
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Device
    @JsonCreator
    constructor(
        @JsonProperty("ID")
        val id: Long? = null,
        @JsonProperty("Name")
        val name: String? = null,
        @JsonProperty("Make")
        val make: String? = null,
        @JsonProperty("Model")
        val model: String? = null,
    )
}
