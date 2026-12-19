package ua.com.radiokot.photoprism.api.albums.model

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonProperty

/**
 * A share link, opened as `{siteUrl}/s/{token}/{slug}`.
 */
data class PhotoPrismLink
@JsonCreator
constructor(
    @JsonProperty("UID")
    val uid: String,
    @JsonProperty("ShareUID")
    val shareUid: String,
    @JsonProperty("Slug")
    val slug: String?,
    @JsonProperty("Token")
    val token: String,
    /**
     * Seconds since the last change, 0 for never.
     */
    @JsonProperty("Expires")
    val expires: Int?,
    @JsonProperty("Views")
    val views: Int?,
)
