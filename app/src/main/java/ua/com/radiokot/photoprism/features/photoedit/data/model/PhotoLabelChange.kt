package ua.com.radiokot.photoprism.features.photoedit.data.model

/**
 * A change to the labels of a photo, applied on saving.
 */
sealed interface PhotoLabelChange {
    data class Add(val name: String) : PhotoLabelChange

    data class Remove(val labelId: Long) : PhotoLabelChange

    /**
     * Confirms a suggested label or brings back a removed one.
     */
    data class Confirm(val labelId: Long) : PhotoLabelChange
}
