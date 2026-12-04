package com.glia.widgets.internal.notification.device

import android.app.Application
import android.mock
import android.os.Build
import android.os.Looper
import android.unMock
import com.glia.androidsdk.comms.MediaDirection
import com.glia.widgets.di.Dependencies
import com.glia.widgets.di.UseCaseFactory
import com.glia.widgets.engagement.EngagementRepository
import com.glia.widgets.engagement.domain.EndEngagementUseCaseImpl
import com.glia.widgets.helper.Logger
import com.glia.widgets.internal.notification.NotificationFactory
import com.glia.widgets.internal.notification.domain.CallNotification
import com.glia.widgets.internal.notification.domain.CallNotification.Phase
import com.glia.widgets.locale.LocaleProvider
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
class EndCallReceiverTest {
    private lateinit var application: Application
    private val engagementRepository: EngagementRepository = mockk(relaxUnitFun = true)

    @Before
    fun setUp() {
        Logger.mock()
        application = RuntimeEnvironment.getApplication()
        Dependencies.localeProvider = mockk<LocaleProvider>(relaxed = true)
        Dependencies.useCaseFactory = mockk<UseCaseFactory> {
            every { endEngagementUseCase } answers { EndEngagementUseCaseImpl(engagementRepository) }
        }
    }

    @After
    fun tearDown() {
        Logger.unMock()
    }

    @Test
    fun `end during a live call ends the engagement and does not leave a queue`() {
        every { engagementRepository.isQueueing } returns false

        tapNotificationAction(Phase.LIVE)

        verify(exactly = 1) { engagementRepository.endEngagement() }
        verify(exactly = 0) { engagementRepository.cancelQueuing() }
    }

    @Test
    fun `cancel while waiting leaves the queue and does not end an engagement`() {
        every { engagementRepository.isQueueing } returns true

        tapNotificationAction(Phase.WAITING)

        verify(exactly = 1) { engagementRepository.cancelQueuing() }
        verify(exactly = 0) { engagementRepository.endEngagement() }
    }

    private fun tapNotificationAction(phase: Phase) {
        val call = CallNotification(phase, MediaDirection.NONE, hasAudio = true)
        NotificationFactory.createCallNotification(application, call).actions.single().actionIntent.send()
        shadowOf(Looper.getMainLooper()).idle()
    }
}
