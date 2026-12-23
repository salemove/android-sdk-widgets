package com.glia.widgets.chat.domain

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.glia.widgets.helper.createTempFileCompat
import com.glia.widgets.internal.fileupload.model.LocalAttachment
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Scheduler
import io.reactivex.rxjava3.schedulers.Schedulers
import java.io.File
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal const val CAMERA_DIR = "glia_camera"
private const val FILE_SUFFIX = ".jpg"
private const val PATTERN = "yyyyMMdd_HHmmss_"

internal interface TakePictureUseCase {
    fun prepare(onFileCreated: (Uri) -> Unit)

    fun onImageCaptured(captured: Boolean, onFileReady: (LocalAttachment) -> Unit)
    fun deleteCurrent()
    fun clearUriReference()

    /** Deletes all photos taken with the SDK camera option. */
    fun deleteAll(): Completable
}

internal class TakePictureUseCaseImpl @JvmOverloads constructor(
    private val context: Context,
    private val fileProviderUseCase: FileProviderUseCase,
    private val uriToFileAttachmentUseCase: UriToFileAttachmentUseCase,
    private val fixCapturedPictureRotationUseCase: FixCapturedPictureRotationUseCase,
    private val ioScheduler: Scheduler = Schedulers.io()
) : TakePictureUseCase {
    private val contentResolver: ContentResolver by lazy { context.contentResolver }
    private val dateFormat: DateFormat by lazy { SimpleDateFormat(PATTERN, Locale.getDefault()) }
    private val fileName: String get() = "IMG_${dateFormat.format(Date())}"

    // The SDK's own folder, so deleting the photos can't touch the host app's files
    private val cameraDir: File get() = File(context.filesDir, CAMERA_DIR)

    private var uri: Uri? = null

    override fun prepare(onFileCreated: (Uri) -> Unit) {
        uri = fileProviderUseCase.getUriForFile(createTempPhotoFile()).also(onFileCreated)
    }

    override fun onImageCaptured(captured: Boolean, onFileReady: (LocalAttachment) -> Unit) {
        if (!captured) {
            deleteCurrent()
            return
        }

        fixCapturedPictureRotationUseCase(uri ?: return)
        uriToFileAttachmentUseCase(uri ?: return, LocalAttachment.Source.CAMERA)?.also(onFileReady)
    }

    override fun deleteCurrent() {
        uri?.also {
            contentResolver.delete(it, null, null)
            uri = null
        }
    }

    override fun clearUriReference() {
        uri = null
    }

    override fun deleteAll(): Completable = Completable.fromAction { cameraDir.deleteRecursively() }.subscribeOn(ioScheduler)

    private fun createTempPhotoFile(): File =
        createTempFileCompat(fileName, FILE_SUFFIX, cameraDir.apply { mkdirs() }).apply { deleteOnExit() }

}
