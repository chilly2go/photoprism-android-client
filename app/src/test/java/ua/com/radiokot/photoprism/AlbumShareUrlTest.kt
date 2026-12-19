package ua.com.radiokot.photoprism

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert
import org.junit.Test
import ua.com.radiokot.photoprism.features.albums.logic.AlbumShareUrl

class AlbumShareUrlTest {
    private val rootUrl = "https://user:secret@photos.example.com/pp/".toHttpUrl()

    @Test
    fun usesSiteUrlWithSlug() {
        Assert.assertEquals(
            "https://share.example.com/s/abc123defg/summer-2026",
            AlbumShareUrl.build(
                siteUrl = "https://share.example.com/",
                rootUrl = rootUrl,
                token = "abc123defg",
                slug = "summer-2026",
                shareUid = "aqxyz",
            )
        )
    }

    @Test
    fun keepsSiteUrlPath() {
        Assert.assertEquals(
            "https://share.example.com/photos/s/abc123defg/summer-2026",
            AlbumShareUrl.build(
                siteUrl = "https://share.example.com/photos/",
                rootUrl = rootUrl,
                token = "abc123defg",
                slug = "summer-2026",
                shareUid = "aqxyz",
            )
        )
    }

    @Test
    fun usesShareUidWithoutSlug() {
        Assert.assertEquals(
            "https://share.example.com/s/abc123defg/aqxyz",
            AlbumShareUrl.build(
                siteUrl = "https://share.example.com",
                rootUrl = rootUrl,
                token = "abc123defg",
                slug = "",
                shareUid = "aqxyz",
            )
        )
    }

    @Test
    fun fallsBackToRootUrlWithoutCredentials() {
        Assert.assertEquals(
            "https://photos.example.com/pp/s/abc123defg/summer-2026",
            AlbumShareUrl.build(
                siteUrl = null,
                rootUrl = rootUrl,
                token = "abc123defg",
                slug = "summer-2026",
                shareUid = "aqxyz",
            )
        )
        Assert.assertEquals(
            "https://photos.example.com/pp/s/abc123defg/summer-2026",
            AlbumShareUrl.build(
                siteUrl = "",
                rootUrl = rootUrl,
                token = "abc123defg",
                slug = "summer-2026",
                shareUid = "aqxyz",
            )
        )
    }
}
