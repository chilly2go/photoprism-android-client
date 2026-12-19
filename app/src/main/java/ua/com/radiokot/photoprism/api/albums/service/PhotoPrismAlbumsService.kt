package ua.com.radiokot.photoprism.api.albums.service

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import ua.com.radiokot.photoprism.api.albums.model.PhotoPrismAlbum
import ua.com.radiokot.photoprism.api.albums.model.PhotoPrismAlbumCreation
import ua.com.radiokot.photoprism.api.albums.model.PhotoPrismAlbumUpdate
import ua.com.radiokot.photoprism.api.albums.model.PhotoPrismLink
import ua.com.radiokot.photoprism.api.albums.model.PhotoPrismLinkCreation
import ua.com.radiokot.photoprism.api.photos.model.PhotoPrismBatchPhotoUids
import java.io.IOException

interface PhotoPrismAlbumsService {
    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @GET("v1/albums")
    fun getAlbums(
        @Query("count")
        count: Int,
        @Query("offset")
        offset: Int,
        @Query("type")
        type: String,
        @Query("q")
        q: String? = null,
    ): List<PhotoPrismAlbum>

    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @POST("v1/albums")
    fun createAlbum(
        @Body
        creation: PhotoPrismAlbumCreation,
    ): PhotoPrismAlbum

    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @POST("v1/albums/{albumUid}/photos")
    fun addPhotos(
        @Path("albumUid")
        albumUid: String,
        @Body
        batchPhotoUids: PhotoPrismBatchPhotoUids,
    ): Any


    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    // This annotation is used instead of DELETE to allow body.
    @HTTP(
        method = "DELETE",
        path = "v1/albums/{albumUid}/photos",
        hasBody = true,
    )
    fun deletePhotos(
        @Path("albumUid")
        albumUid: String,
        @Body
        batchPhotoUids: PhotoPrismBatchPhotoUids,
    ): Any

    /**
     * Changes only the fields that are set, the rest stay as they are.
     */
    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @PUT("v1/albums/{albumUid}")
    fun updateAlbum(
        @Path("albumUid")
        albumUid: String,
        @Body
        update: PhotoPrismAlbumUpdate,
    ): PhotoPrismAlbum

    /**
     * For a manually created album, only the album is deleted (soft),
     * its photos stay in the library. Share links of the album are removed.
     */
    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @DELETE("v1/albums/{albumUid}")
    fun deleteAlbum(
        @Path("albumUid")
        albumUid: String,
    ): PhotoPrismAlbum

    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @POST("v1/albums/{albumUid}/like")
    fun likeAlbum(
        @Path("albumUid")
        albumUid: String,
    ): Any

    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @DELETE("v1/albums/{albumUid}/like")
    fun dislikeAlbum(
        @Path("albumUid")
        albumUid: String,
    ): Any

    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @GET("v1/albums/{albumUid}/links")
    fun getAlbumLinks(
        @Path("albumUid")
        albumUid: String,
    ): List<PhotoPrismLink>

    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @POST("v1/albums/{albumUid}/links")
    fun createAlbumLink(
        @Path("albumUid")
        albumUid: String,
        @Body
        creation: PhotoPrismLinkCreation,
    ): PhotoPrismLink

    @kotlin.jvm.Throws(IOException::class)
    @Headers("Accept: application/json")
    @DELETE("v1/albums/{albumUid}/links/{linkUid}")
    fun deleteAlbumLink(
        @Path("albumUid")
        albumUid: String,
        @Path("linkUid")
        linkUid: String,
    ): PhotoPrismLink
}
