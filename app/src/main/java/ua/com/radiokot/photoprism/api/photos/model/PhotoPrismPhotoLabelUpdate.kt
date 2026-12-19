package ua.com.radiokot.photoprism.api.photos.model

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty

/**
 * Changes a label of a photo. Uncertainty 0 confirms it.
 * Renaming is left out on purpose: it renames the label for all the photos.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
class PhotoPrismPhotoLabelUpdate(
    @JsonProperty("Uncertainty")
    val uncertainty: Int? = null,
)
