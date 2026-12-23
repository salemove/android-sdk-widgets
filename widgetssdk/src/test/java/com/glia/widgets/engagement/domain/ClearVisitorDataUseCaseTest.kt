package com.glia.widgets.engagement.domain

import android.mock
import android.net.Uri
import android.unMock
import coil3.ImageLoader
import com.glia.widgets.chat.domain.TakePictureUseCase
import com.glia.widgets.filepreview.data.GliaFileRepository
import com.glia.widgets.helper.Logger
import com.glia.widgets.internal.fileupload.FileAttachmentRepository
import com.glia.widgets.internal.fileupload.FileAttachmentRepositoryImpl
import com.glia.widgets.internal.fileupload.domain.GetShareableLocalAttachmentUriUseCase
import com.glia.widgets.internal.fileupload.model.LocalAttachment
import com.glia.widgets.internal.notification.device.INotificationManager
import com.glia.widgets.internal.secureconversations.SendMessageRepository
import com.glia.widgets.internal.secureconversations.domain.ResetMessageCenterUseCase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.schedulers.Schedulers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

internal class ClearVisitorDataUseCaseTest {
    private lateinit var fileAttachmentRepository: FileAttachmentRepository
    private lateinit var sendMessageRepository: SendMessageRepository
    private lateinit var gliaFileRepository: GliaFileRepository
    private lateinit var getShareableLocalAttachmentUriUseCase: GetShareableLocalAttachmentUriUseCase
    private lateinit var takePictureUseCase: TakePictureUseCase
    private lateinit var notificationManager: INotificationManager
    private lateinit var imageLoader: ImageLoader
    private lateinit var useCase: ClearVisitorDataUseCase

    @Before
    fun setUp() {
        Logger.mock()
        fileAttachmentRepository = FileAttachmentRepositoryImpl(mockk())
        sendMessageRepository = SendMessageRepository()
        gliaFileRepository = mockk(relaxUnitFun = true)
        getShareableLocalAttachmentUriUseCase = mockk {
            every { clearCache() } returns Completable.complete()
        }
        takePictureUseCase = mockk {
            every { deleteAll() } returns Completable.complete()
        }
        notificationManager = mockk(relaxUnitFun = true)
        imageLoader = mockk(relaxed = true)
        useCase = ClearVisitorDataUseCaseImpl(
            resetMessageCenterUseCase = ResetMessageCenterUseCase(fileAttachmentRepository, sendMessageRepository),
            gliaFileRepository = gliaFileRepository,
            getShareableLocalAttachmentUriUseCase = getShareableLocalAttachmentUriUseCase,
            takePictureUseCase = takePictureUseCase,
            notificationManager = notificationManager,
            imageLoader = imageLoader,
            ioScheduler = Schedulers.trampoline()
        )
    }

    @After
    fun tearDown() {
        Logger.unMock()
    }

    @Test
    fun `invoke removes unsent attachments and the Message Center draft`() {
        val attachment = mockk<LocalAttachment> { every { uri } returns mockk<Uri>() }
        fileAttachmentRepository.attachFile(attachment)
        sendMessageRepository.onNextMessage("draft")

        useCase()

        assertEquals(emptyList<LocalAttachment>(), fileAttachmentRepository.getFileAttachments())
        assertEquals("", sendMessageRepository.value)
    }

    @Test
    fun `invoke clears cached images and shared attachment copies`() {
        useCase()

        verify(exactly = 1) { gliaFileRepository.clearImageCache() }
        verify(exactly = 1) { getShareableLocalAttachmentUriUseCase.clearCache() }
    }

    @Test
    fun `invoke clears the memory and disk caches of the image loader`() {
        useCase()

        verify(exactly = 1) { imageLoader.memoryCache?.clear() }
        verify(exactly = 1) { imageLoader.diskCache?.clear() }
    }

    @Test
    fun `invoke only logs when clearing the image disk cache fails`() {
        every { imageLoader.diskCache?.clear() } throws RuntimeException("/private/path")

        useCase()

        verify(exactly = 1) { Logger.w(any(), match { it.contains("RuntimeException") && !it.contains("/private/path") }) }
    }

    @Test
    fun `invoke removes message notifications`() {
        useCase()

        verify(exactly = 1) { notificationManager.removeMessageNotifications() }
    }

    @Test
    fun `invoke deletes camera photos even when clearing shared attachment copies fails`() {
        var deleted = false
        every { getShareableLocalAttachmentUriUseCase.clearCache() } returns Completable.error(RuntimeException())
        every { takePictureUseCase.deleteAll() } returns Completable.fromAction { deleted = true }

        useCase()

        assertTrue(deleted)
    }

    @Test
    fun `invoke only logs when deleting camera photos fails`() {
        every { takePictureUseCase.deleteAll() } returns Completable.error(RuntimeException("/private/path"))

        useCase()

        verify(exactly = 1) { Logger.w(any(), match { it.contains("RuntimeException") && !it.contains("/private/path") }) }
    }

    @Test
    fun `invoke only logs when clearing shared attachment copies fails`() {
        every { getShareableLocalAttachmentUriUseCase.clearCache() } returns Completable.error(RuntimeException("/private/path"))

        useCase()

        verify(exactly = 1) { Logger.w(any(), match { it.contains("RuntimeException") && !it.contains("/private/path") }) }
    }
}
