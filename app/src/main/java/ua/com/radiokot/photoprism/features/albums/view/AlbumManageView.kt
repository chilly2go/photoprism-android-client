package ua.com.radiokot.photoprism.features.albums.view

import android.content.Intent
import android.view.View
import android.view.WindowManager
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.kotlin.subscribeBy
import org.koin.core.scope.Scope
import retrofit2.HttpException
import ua.com.radiokot.photoprism.R
import ua.com.radiokot.photoprism.databinding.DialogAlbumEditBinding
import ua.com.radiokot.photoprism.env.data.model.SessionCapabilities
import ua.com.radiokot.photoprism.env.data.storage.SessionCapabilitiesRepository
import ua.com.radiokot.photoprism.extension.autoDispose
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.features.albums.data.model.Album
import ua.com.radiokot.photoprism.features.albums.logic.DeleteAlbumUseCase
import ua.com.radiokot.photoprism.features.albums.logic.ShareAlbumUseCase
import ua.com.radiokot.photoprism.features.albums.logic.UpdateAlbumUseCase
import ua.com.radiokot.photoprism.features.people.view.withSmallVerticalInsets

/**
 * Actions on a manually created album, offered on long press:
 * edit the title and description, favorite, share a link, delete.
 */
class AlbumManageView(
    private val activity: AppCompatActivity,
    private val snackbarView: View,
    private val sessionScope: Scope,
) {
    private val log = kLogger("AlbumManageView")

    private val updateAlbumUseCase: UpdateAlbumUseCase? by lazy {
        sessionScope.getOrNull()
    }
    private val deleteAlbumUseCase: DeleteAlbumUseCase? by lazy {
        sessionScope.getOrNull()
    }
    private val shareAlbumUseCase: ShareAlbumUseCase? by lazy {
        sessionScope.getOrNull()
    }
    private val sessionCapabilitiesRepository: SessionCapabilitiesRepository? by lazy {
        sessionScope.getOrNull()
    }
    private val capabilities: SessionCapabilities
        get() = sessionCapabilitiesRepository?.current
            ?: SessionCapabilities.ASSUMED

    /**
     * @return true if there are actions for the album and they are shown.
     */
    fun showActions(album: Album): Boolean {
        if (album.type != Album.TypeName.ALBUM) {
            return false
        }

        val capabilities = capabilities
        val actions = buildList {
            if (capabilities.canUpdateAlbums) {
                add(activity.getString(R.string.album_manage_edit) to { showEditDialog(album) })
                add(
                    activity.getString(
                        if (album.isFavorite)
                            R.string.remove_from_favorites
                        else
                            R.string.add_to_favorites
                    ) to { setFavorite(album, !album.isFavorite) }
                )
            }
            if (capabilities.canShareAlbums) {
                add(activity.getString(R.string.album_manage_share) to { shareLink(album) })
            }
            if (capabilities.canDeleteAlbums) {
                add(activity.getString(R.string.album_manage_delete) to { confirmDelete(album) })
            }
        }

        if (actions.isEmpty()) {
            return false
        }

        MaterialAlertDialogBuilder(activity)
            .setTitle(album.title)
            .setItems(actions.map { it.first }.toTypedArray()) { _, which ->
                actions[which].second.invoke()
            }
            .show()

        return true
    }

    /**
     * Makes the photo the album cover, so the server no longer picks it.
     *
     * @param fileHash hash of the photo's primary file
     */
    fun setCover(
        albumUid: String,
        fileHash: String,
    ) {
        val useCase = updateAlbumUseCase
            ?: return

        run(
            action = useCase.setCover(
                albumUid = albumUid,
                fileHash = fileHash,
            ),
            doneMessage = R.string.album_manage_cover_set,
            logTag = "cover",
        )
    }

    private fun showEditDialog(album: Album) {
        val dialogView = DialogAlbumEditBinding.inflate(activity.layoutInflater)
        with(dialogView.titleEditText) {
            setText(album.title)
            setSelection(text?.length ?: 0)
            doAfterTextChanged {
                dialogView.titleTextInput.error = null
            }
        }
        dialogView.descriptionEditText.setText(album.description)

        val dialog = MaterialAlertDialogBuilder(activity)
            .withSmallVerticalInsets()
            .setTitle(R.string.album_manage_edit)
            .setView(dialogView.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .show()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        // Not closing on empty title.
        dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val title = dialogView.titleEditText.text?.toString()?.trim().orEmpty()
            val description = dialogView.descriptionEditText.text?.toString()?.trim().orEmpty()

            if (title.isEmpty()) {
                dialogView.titleTextInput.error =
                    activity.getString(R.string.album_manage_title_required)
                return@setOnClickListener
            }

            dialog.dismiss()

            if (title == album.title && description == album.description) {
                return@setOnClickListener
            }

            val useCase = updateAlbumUseCase
                ?: return@setOnClickListener

            run(
                action = useCase.edit(
                    albumUid = album.uid,
                    title = title,
                    description = description,
                ).ignoreElement(),
                doneMessage = R.string.album_manage_saved,
                logTag = "edit",
            )
        }
    }

    private fun setFavorite(album: Album, isFavorite: Boolean) {
        val useCase = updateAlbumUseCase
            ?: return

        run(
            action = useCase.setFavorite(
                albumUid = album.uid,
                isFavorite = isFavorite,
            ),
            doneMessage = null,
            logTag = "favorite",
        )
    }

    private fun shareLink(album: Album) {
        val useCase = shareAlbumUseCase
            ?: return

        useCase
            .getLink(
                album = album,
                createIfMissing = true,
            )
            .observeOn(AndroidSchedulers.mainThread())
            .subscribeBy(
                onSuccess = { link ->
                    log.debug { "shareLink(): got_link:\nlinkUid=${link.uid}" }
                    showLinkDialog(album, link)
                },
                onError = ::onError,
            )
            .autoDispose(activity)
    }

    private fun showLinkDialog(
        album: Album,
        link: ShareAlbumUseCase.Link,
    ) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.album_manage_share_title)
            .setMessage(
                activity.getString(R.string.album_manage_share_message, link.url)
            )
            .setPositiveButton(R.string.album_manage_share_send) { _, _ ->
                activity.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, album.title)
                            .putExtra(Intent.EXTRA_TEXT, link.url),
                        album.title,
                    )
                )
            }
            .setNeutralButton(R.string.album_manage_share_delete) { _, _ ->
                confirmDeleteLink(album, link)
            }
            .setNegativeButton(R.string.album_manage_share_close, null)
            .show()
    }

    private fun confirmDeleteLink(
        album: Album,
        link: ShareAlbumUseCase.Link,
    ) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.album_manage_share_delete_title)
            .setMessage(R.string.album_manage_share_delete_message)
            .setPositiveButton(R.string.album_manage_share_delete) { _, _ ->
                val useCase = shareAlbumUseCase
                    ?: return@setPositiveButton

                run(
                    action = useCase.deleteLink(
                        albumUid = album.uid,
                        linkUid = link.uid,
                    ),
                    doneMessage = R.string.album_manage_share_deleted,
                    logTag = "delete_link",
                )
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmDelete(album: Album) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(activity.getString(R.string.album_manage_delete_title, album.title))
            .setMessage(R.string.album_manage_delete_message)
            .setPositiveButton(R.string.album_manage_delete) { _, _ ->
                val useCase = deleteAlbumUseCase
                    ?: return@setPositiveButton

                run(
                    action = useCase(album.uid),
                    doneMessage = R.string.album_manage_deleted,
                    logTag = "delete",
                )
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun run(
        action: Completable,
        @StringRes
        doneMessage: Int?,
        logTag: String,
    ) {
        action
            .observeOn(AndroidSchedulers.mainThread())
            .subscribeBy(
                onComplete = {
                    log.debug { "run(): done:\naction=$logTag" }

                    if (doneMessage != null) {
                        showSnackbar(doneMessage)
                    }
                },
                onError = { error ->
                    log.debug { "run(): failed:\naction=$logTag" }
                    onError(error)
                }
            )
            .autoDispose(activity)
    }

    private fun onError(error: Throwable) {
        log.error(error) { "onError(): failed" }

        val code = (error as? HttpException)?.code()
        if (code == 401 || code == 403) {
            sessionCapabilitiesRepository?.update()
            showSnackbar(R.string.album_manage_not_allowed)
        } else {
            showSnackbar(R.string.album_manage_failed)
        }
    }

    private fun showSnackbar(@StringRes message: Int) =
        Snackbar.make(snackbarView, message, Snackbar.LENGTH_SHORT).show()
}
