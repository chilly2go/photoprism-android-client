package ua.com.radiokot.photoprism.api.albums.model

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty

/**
 * Album changes. The server fills the form from the album first,
 * so only the fields to change need to be set.
 *
 * The web app edits [description]; [caption] is a separate, shorter field.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
class PhotoPrismAlbumUpdate(
    @JsonProperty("Title")
    val title: String? = null,
    @JsonProperty("Description")
    val description: String? = null,
    @JsonProperty("Favorite")
    val favorite: Boolean? = null,
    /**
     * Hash of the file to show as the cover.
     */
    @JsonProperty("Thumb")
    val thumb: String? = null,
    /**
     * "manual" keeps the cover, empty lets the server pick it.
     */
    @JsonProperty("ThumbSrc")
    val thumbSrc: String? = null,
) {
    companion object {
        const val THUMB_SRC_MANUAL = "manual"
    }
}
