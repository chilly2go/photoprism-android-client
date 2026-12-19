package ua.com.radiokot.photoprism.features.albums.logic

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Builds share link URLs like the web app does:
 * `{siteUrl}/s/{token}/{slug}`, or with the album UID when there is no slug.
 */
object AlbumShareUrl {
    /**
     * @param siteUrl public URL of the library from its config, if known
     * @param rootUrl library root URL the app connects to, used when [siteUrl] is missing.
     * Credentials in it are left out.
     */
    fun build(
        siteUrl: String?,
        rootUrl: HttpUrl,
        token: String,
        slug: String?,
        shareUid: String,
    ): String {
        val base = siteUrl
            ?.takeIf(String::isNotBlank)
            ?.toHttpUrlOrNull()
            ?: rootUrl

        return base.newBuilder()
            .username("")
            .password("")
            .query(null)
            .fragment(null)
            .apply {
                // Drop the trailing empty segment, if any.
                val segments = base.pathSegments
                if (segments.lastOrNull() == "") {
                    removePathSegment(segments.size - 1)
                }
            }
            .addPathSegment("s")
            .addPathSegment(token)
            .addPathSegment(slug?.takeIf(String::isNotEmpty) ?: shareUid)
            .build()
            .toString()
    }
}
