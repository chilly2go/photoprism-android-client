package ua.com.radiokot.photoprism.api.photos.model

import com.fasterxml.jackson.annotation.JsonProperty

/**
 * Adds a label to a photo, creating the label if there is none with this name.
 * The priority is what the web app uses.
 */
class PhotoPrismPhotoLabelAdd(
    @JsonProperty("Name")
    val name: String,
    @JsonProperty("Priority")
    val priority: Int = 10,
)
