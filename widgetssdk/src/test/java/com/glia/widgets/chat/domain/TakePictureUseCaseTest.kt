package com.glia.widgets.chat.domain

import android.content.Context
import android.net.Uri
import io.mockk.every
import io.mockk.mockk
import io.reactivex.rxjava3.schedulers.Schedulers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
internal class TakePictureUseCaseTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val cameraDir: File = File(context.filesDir, CAMERA_DIR)
    private val hostPhoto: File = File(context.filesDir, "IMG_20260101_120000_1.jpg")
    private val createdFiles: MutableList<File> = mutableListOf()

    private lateinit var useCase: TakePictureUseCase

    @Before
    fun setUp() {
        val fileProviderUseCase = mockk<FileProviderUseCase> {
            every { getUriForFile(capture(createdFiles)) } answers { Uri.fromFile(firstArg()) }
        }
        useCase = TakePictureUseCaseImpl(context, fileProviderUseCase, mockk(), mockk(), Schedulers.trampoline())
    }

    @After
    fun tearDown() {
        cameraDir.deleteRecursively()
        hostPhoto.delete()
    }

    @Test
    fun `prepare creates the photo in the SDK folder`() {
        useCase.prepare { }

        assertEquals(cameraDir, createdFiles.single().parentFile)
        assertTrue(createdFiles.single().exists())
    }

    @Test
    fun `deleteAll deletes the photos and keeps the host app files`() {
        hostPhoto.writeText("host")
        useCase.prepare { }
        useCase.prepare { }

        useCase.deleteAll().test().assertComplete()

        assertFalse(cameraDir.exists())
        assertTrue(hostPhoto.exists())
    }

    @Test
    fun `deleteAll completes when no photo was taken`() {
        useCase.deleteAll().test().assertComplete()
    }

    @Test
    fun `prepare works again after deleteAll`() {
        useCase.prepare { }
        useCase.deleteAll().test().assertComplete()

        useCase.prepare { }

        assertTrue(createdFiles.last().exists())
    }
}
