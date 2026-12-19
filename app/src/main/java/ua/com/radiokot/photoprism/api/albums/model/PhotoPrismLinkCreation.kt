package ua.com.radiokot.photoprism.api.albums.model

import com.fasterxml.jackson.annotation.JsonProperty

/**
 * The server makes up the token.
 */
class PhotoPrismLinkCreation(
    @JsonProperty("Slug")
    val slug: String,
    /**
     * Seconds, 0 for never.
     */
    @JsonProperty("Expires")
    val expires: Int = 0,
)
