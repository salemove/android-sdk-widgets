package com.glia.widgets.engagement.domain

import android.annotation.SuppressLint
import com.glia.widgets.chat.domain.TakePictureUseCase
import com.glia.widgets.filepreview.data.GliaFileRepository
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.TAG
import com.glia.widgets.internal.fileupload.domain.GetShareableLocalAttachmentUriUseCase
import com.glia.widgets.internal.notification.device.INotificationManager
import com.glia.widgets.internal.secureconversations.domain.ResetMessageCenterUseCase

/**
 * Clears what the outgoing visitor left in the SDK, so the next visitor on the device can't see or send it.
 */
internal interface ClearVisitorDataUseCase {
    operator fun invoke()
}

internal class ClearVisitorDataUseCaseImpl(
    private val resetMessageCenterUseCase: ResetMessageCenterUseCase,
    private val gliaFileRepository: GliaFileRepository,
    private val getShareableLocalAttachmentUriUseCase: GetShareableLocalAttachmentUriUseCase,
    private val takePictureUseCase: TakePictureUseCase,
    private val notificationManager: INotificationManager
) : ClearVisitorDataUseCase {
    @SuppressLint("CheckResult")
    override fun invoke() {
        // Unsent attachments are shared by the chat and Message Center, so this clears both
        resetMessageCenterUseCase()
        // Message notifications show the message text
        notificationManager.removeMessageNotifications()
        gliaFileRepository.clearImageCache()
        getShareableLocalAttachmentUriUseCase.clearCache().subscribe({}, {
            Logger.w(TAG, "Failed to clear shared attachments cache: ${it.javaClass.simpleName}")
        })
        takePictureUseCase.deleteAll().subscribe({}, {
            Logger.w(TAG, "Failed to delete camera photos: ${it.javaClass.simpleName}")
        })
    }
}
