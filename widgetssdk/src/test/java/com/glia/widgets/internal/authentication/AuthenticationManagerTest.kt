package com.glia.widgets.internal.authentication

import android.assertRethrownOnMainThread
import android.mock
import android.runOnCoreThread
import android.unMock
import com.glia.androidsdk.GliaException
import com.glia.widgets.GliaWidgetsException
import com.glia.widgets.authentication.Authentication
import com.glia.widgets.callbacks.OnComplete
import com.glia.widgets.callbacks.OnError
import com.glia.widgets.di.Dependencies
import com.glia.widgets.engagement.EngagementRepository
import com.glia.widgets.helper.Logger
import com.glia.widgets.internal.secureconversations.SecureConversationsRepository
import com.glia.widgets.push.notifications.PushClickHandlerController
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import io.reactivex.rxjava3.schedulers.TestScheduler
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertTrue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.glia.androidsdk.visitor.Authentication as CoreAuthentication

@RunWith(RobolectricTestRunner::class)
internal class AuthenticationManagerTest {

    private lateinit var coreAuthentication: CoreAuthentication
    private var authenticationRequests: Int = 0

    private lateinit var secureConversationsRepository: SecureConversationsRepository
    private lateinit var engagementRepository: EngagementRepository

    private lateinit var authenticationManager: AuthenticationManager
    private lateinit var pushClickHandlerController: PushClickHandlerController
    private val mainScheduler: TestScheduler = TestScheduler()


    @Before
    fun setUp() {
        coreAuthentication = mockk(relaxUnitFun = true)
        secureConversationsRepository = mockk(relaxUnitFun = true)
        engagementRepository = mockk(relaxUnitFun = true)
        pushClickHandlerController = mockk(relaxUnitFun = true)
        Logger.mock()
        Dependencies.mock()

        every { Dependencies.repositoryFactory.secureConversationsRepository } returns secureConversationsRepository
        every { Dependencies.repositoryFactory.engagementRepository } returns engagementRepository
        every { Dependencies.controllerFactory.pushClickHandlerController } returns pushClickHandlerController
        every { coreAuthentication.isAuthenticated } returns false

        authenticationManager = AuthenticationManager(coreAuthentication, { authenticationRequests++ }, mainScheduler)
    }

    @After
    fun tearDown() {
        Logger.unMock()
        Dependencies.unMock()
    }

    @Test
    fun `setTokenExpiredListener calls the listener on the main thread when Core reports an expired token`() {
        val coreListener = slot<CoreAuthentication.TokenExpiredListener>()
        every { coreAuthentication.setTokenExpiredListener(capture(coreListener)) } just Runs
        var heard = 0
        authenticationManager.setTokenExpiredListener { heard++ }

        coreListener.captured.onTokenExpired()
        assertEquals(0, heard)
        mainScheduler.triggerActions()

        assertEquals(1, heard)
    }

    @Test
    fun `setTokenExpiredListener re-throws on the main thread when the integrator listener throws`() {
        val coreListener = slot<CoreAuthentication.TokenExpiredListener>()
        every { coreAuthentication.setTokenExpiredListener(capture(coreListener)) } just Runs
        val integratorBug = IllegalStateException("integrator bug")
        authenticationManager.setTokenExpiredListener { throw integratorBug }

        runOnCoreThread { coreListener.captured.onTokenExpired() }
        mainScheduler.triggerActions()

        assertRethrownOnMainThread(integratorBug)
    }

    @Test
    fun `setTokenExpiredListener with null removes the Core listener`() {
        authenticationManager.setTokenExpiredListener(null)

        verify(exactly = 1) { coreAuthentication.setTokenExpiredListener(null) }
    }

    @Test
    fun `isAuthenticated calls corresponding function from core`() {
        every { coreAuthentication.isAuthenticated } returns true
        assertTrue(authenticationManager.isAuthenticated)
        verify { coreAuthentication.isAuthenticated }
    }

    @Test
    fun `setBehavior calls corresponding core function`() {
        authenticationManager.setBehavior(Authentication.Behavior.ALLOWED_DURING_ENGAGEMENT)
        verify { coreAuthentication.setBehavior(eq(CoreAuthentication.Behavior.ALLOWED_DURING_ENGAGEMENT)) }
    }

    @Test
    fun `authenticate triggers only the success callback when core authentication succeeds`() {
        every { Dependencies.destroyControllersAndResetQueueing() } just Runs
        val token = "just token"
        val externalAccessToken = "external"
        val onComplete = mockk<OnComplete>(relaxUnitFun = true)
        val onError = mockk<OnError>(relaxUnitFun = true)
        val onSuccessSlot = slot<() -> Unit>()
        val onFailureSlot = slot<(GliaException) -> Unit>()

        authenticationManager.authenticate(token, externalAccessToken, onComplete, onError)

        assertEquals(1, authenticationRequests)
        verify { Dependencies.destroyControllersAndResetQueueing() }
        verify { Logger.i(any(), any()) }

        verify {
            coreAuthentication.authenticate(eq(token), eq(externalAccessToken), capture(onSuccessSlot), capture(onFailureSlot))
        }

        //verify that all the business logic is inside callback

        //callback
        verify(exactly = 0) { pushClickHandlerController.onAuthenticationAttempt() }

        //success
        verify(exactly = 0) { secureConversationsRepository.subscribe() }
        verify(exactly = 0) { onComplete.onComplete() }

        //error
        verify(exactly = 0) { onError.onError(any()) }

        onSuccessSlot.captured()

        //callback
        verify { pushClickHandlerController.onAuthenticationAttempt() }

        //success
        verify { secureConversationsRepository.subscribe() }
        verify { onComplete.onComplete() }

        //error
        verify(exactly = 0) { onError.onError(any()) }
    }

    @Test
    fun `authenticate triggers only the error callback when core authentication fails`() {
        every { Dependencies.destroyControllersAndResetQueueing() } just Runs
        val token = "just token"
        val externalAccessToken = "external"
        val onComplete = mockk<OnComplete>(relaxUnitFun = true)
        val onError = mockk<OnError>(relaxUnitFun = true)
        val onSuccessSlot = slot<() -> Unit>()
        val onFailureSlot = slot<(GliaException) -> Unit>()

        authenticationManager.authenticate(token, externalAccessToken, onComplete, onError)

        assertEquals(1, authenticationRequests)
        verify { Dependencies.destroyControllersAndResetQueueing() }
        verify { Logger.i(any(), any()) }

        verify {
            coreAuthentication.authenticate(eq(token), eq(externalAccessToken), capture(onSuccessSlot), capture(onFailureSlot))
        }

        //verify that all the business logic is inside callback

        //callback
        verify(exactly = 0) { pushClickHandlerController.onAuthenticationAttempt() }

        //success
        verify(exactly = 0) { secureConversationsRepository.subscribe() }
        verify(exactly = 0) { onComplete.onComplete() }

        //error
        verify(exactly = 0) { onError.onError(any()) }

        onFailureSlot.captured(GliaException("error", GliaException.Cause.INVALID_INPUT))

        //callback
        verify { pushClickHandlerController.onAuthenticationAttempt() }

        verify(exactly = 0) { secureConversationsRepository.subscribe() }
        verify(exactly = 0) { onComplete.onComplete() }

        verify { onError.onError(any()) }
    }

    @Test
    fun `authenticate of an anonymous visitor tears the screens down before it calls Core`() {
        every { Dependencies.destroyControllersAndResetQueueing() } just Runs

        authenticationManager.authenticate("token", "external", mockk(relaxUnitFun = true), mockk(relaxUnitFun = true))

        assertEquals(1, authenticationRequests)
        verifyOrder {
            Dependencies.destroyControllersAndResetQueueing()
            coreAuthentication.authenticate("token", "external", any(), any())
        }
    }

    @Test
    fun `authenticate of a logged-in visitor tears nothing down and reports Core's refusal as invalid input`() {
        every { coreAuthentication.isAuthenticated } returns true
        every { Dependencies.destroyControllersAndResetQueueing() } just Runs
        val onComplete = mockk<OnComplete>(relaxUnitFun = true)
        val onError = mockk<OnError>(relaxUnitFun = true)
        val onFailureSlot = slot<(GliaException) -> Unit>()
        val error = slot<GliaWidgetsException>()
        every { onError.onError(capture(error)) } just Runs

        authenticationManager.authenticate("token", "external", onComplete, onError)

        assertEquals(0, authenticationRequests)
        verify(exactly = 0) { Dependencies.destroyControllersAndResetQueueing() }
        verify(exactly = 1) { coreAuthentication.authenticate("token", "external", any(), capture(onFailureSlot)) }

        onFailureSlot.captured(GliaException("Visitor is already authenticated", GliaException.Cause.ALREADY_AUTHENTICATED))

        verify(exactly = 1) { onError.onError(any()) }
        assertEquals("Visitor is already authenticated", error.captured.debugMessage)
        assertEquals(GliaWidgetsException.Cause.INVALID_INPUT.name, error.captured.gliaCause.name)
        verify(exactly = 1) { pushClickHandlerController.onAuthenticationAttempt() }
        verify(exactly = 0) { onComplete.onComplete() }
        verify(exactly = 0) { secureConversationsRepository.subscribe() }
    }

    @Test
    fun `deauthenticate triggers success callback only when the core deauthentication succeeds`() {
        val stopPushNotifications = true
        every { Dependencies.destroyControllersAndResetEngagementData() } just Runs

        val onComplete = mockk<OnComplete>(relaxUnitFun = true)
        val onError = mockk<OnError>(relaxUnitFun = true)
        val onSuccessSlot = slot<() -> Unit>()
        val onFailureSlot = slot<(GliaException) -> Unit>()

        authenticationManager.deauthenticate(stopPushNotifications, onComplete, onError)

        verify { Logger.i(any(), any()) }
        verify { engagementRepository.cancelQueuing() }
        verify {
            coreAuthentication.deauthenticate(eq(stopPushNotifications), capture(onSuccessSlot), capture(onFailureSlot))
        }

        onSuccessSlot.captured()

        verify { Dependencies.destroyControllersAndResetEngagementData() }
        verify { secureConversationsRepository.unsubscribeAndResetData() }
        verify { onComplete.onComplete() }

        verify(exactly = 0) { onError.onError(any()) }
    }

    @Test
    fun `deauthenticate triggers error callback only when the core deauthentication fails`() {
        val stopPushNotifications = true
        every { Dependencies.destroyControllersAndResetEngagementData() } just Runs

        val onComplete = mockk<OnComplete>(relaxUnitFun = true)
        val onError = mockk<OnError>(relaxUnitFun = true)
        val onSuccessSlot = slot<() -> Unit>()
        val onFailureSlot = slot<(GliaException) -> Unit>()

        authenticationManager.deauthenticate(stopPushNotifications, onComplete, onError)

        verify { Logger.i(any(), any()) }
        verify { engagementRepository.cancelQueuing() }
        verify {
            coreAuthentication.deauthenticate(eq(stopPushNotifications), capture(onSuccessSlot), capture(onFailureSlot))
        }

        onFailureSlot.captured(GliaException("error", GliaException.Cause.INVALID_INPUT))

        verify(exactly = 0) { onComplete.onComplete() }
        verify(exactly = 0) { Dependencies.destroyControllersAndResetEngagementData() }
        verify(exactly = 0) { secureConversationsRepository.unsubscribeAndResetData() }

        verify { onError.onError(any()) }
    }

    @Test
    fun `refresh triggers only the success callback when core refresh succeeds`() {
        every { Dependencies.destroyControllersAndResetQueueing() } just Runs
        val jwtToken = "just token"
        val externalAccessToken = "external"

        val onComplete = mockk<OnComplete>(relaxUnitFun = true)
        val onError = mockk<OnError>(relaxUnitFun = true)
        val onSuccessSlot = slot<() -> Unit>()
        val onFailureSlot = slot<(GliaException) -> Unit>()

        authenticationManager.refresh(jwtToken, externalAccessToken, onComplete, onError)

        verify { Logger.i(any(), any()) }
        verify {
            coreAuthentication.refresh(eq(jwtToken), eq(externalAccessToken), capture(onSuccessSlot), capture(onFailureSlot))
        }

        //verify that all the business logic is inside callback
        verify(exactly = 0) { onComplete.onComplete() }
        verify(exactly = 0) { onError.onError(any()) }

        onSuccessSlot.captured()

        verify { onComplete.onComplete() }
        verify(exactly = 0) { onError.onError(any()) }
    }

    @Test
    fun `refresh triggers only the error callback when core refresh fails`() {
        every { Dependencies.destroyControllersAndResetQueueing() } just Runs
        val jwtToken = "just token"
        val externalAccessToken = "external"

        val onComplete = mockk<OnComplete>(relaxUnitFun = true)
        val onError = mockk<OnError>(relaxUnitFun = true)
        val onSuccessSlot = slot<() -> Unit>()
        val onFailureSlot = slot<(GliaException) -> Unit>()

        authenticationManager.refresh(jwtToken, externalAccessToken, onComplete, onError)

        verify { Logger.i(any(), any()) }
        verify {
            coreAuthentication.refresh(eq(jwtToken), eq(externalAccessToken), capture(onSuccessSlot), capture(onFailureSlot))
        }

        //verify that all the business logic is inside callback
        verify(exactly = 0) { onComplete.onComplete() }
        verify(exactly = 0) { onError.onError(any()) }

        onFailureSlot.captured(GliaException("error", GliaException.Cause.INVALID_INPUT))

        verify(exactly = 0) { onComplete.onComplete() }
        verify(exactly = 1) { onError.onError(any()) }
    }

    @Test
    fun `all widgets authentication behaviors correspond to core authentication behaviors`() {
        val allCoreAuthBehaviors = CoreAuthentication.Behavior.entries
        val allWidgetsAuthBehaviors = Authentication.Behavior.entries

        assertEquals(allCoreAuthBehaviors.size, allWidgetsAuthBehaviors.size)
        allWidgetsAuthBehaviors.forEachIndexed { index, item ->
            val coreBehavior = item.toCoreType()

            assertNotNull(coreBehavior)
            assertEquals(coreBehavior.name, allWidgetsAuthBehaviors[index].name)
        }
    }

    @Test
    fun `authenticate finishes its own work when the integrator onComplete throws`() {
        every { Dependencies.destroyControllersAndResetQueueing() } just Runs
        val integratorBug = IllegalStateException("integrator bug")
        val onError = mockk<OnError>(relaxUnitFun = true)
        val onSuccessSlot = slot<() -> Unit>()
        val onFailureSlot = slot<(GliaException) -> Unit>()
        authenticationManager.authenticate("token", null, { throw integratorBug }, onError)
        verify { coreAuthentication.authenticate(any(), any(), capture(onSuccessSlot), capture(onFailureSlot)) }

        runOnCoreThread { onSuccessSlot.captured() }

        verify { pushClickHandlerController.onAuthenticationAttempt() }
        verify(exactly = 0) { onError.onError(any()) }
        assertRethrownOnMainThread(integratorBug)
    }

    @Test
    fun `authenticate finishes its own work when the integrator onError throws`() {
        every { Dependencies.destroyControllersAndResetQueueing() } just Runs
        val integratorBug = IllegalStateException("integrator bug")
        val onComplete = mockk<OnComplete>(relaxUnitFun = true)
        val onSuccessSlot = slot<() -> Unit>()
        val onFailureSlot = slot<(GliaException) -> Unit>()
        authenticationManager.authenticate("token", null, onComplete) { throw integratorBug }
        verify { coreAuthentication.authenticate(any(), any(), capture(onSuccessSlot), capture(onFailureSlot)) }

        runOnCoreThread { onFailureSlot.captured(GliaException("error", GliaException.Cause.INVALID_INPUT)) }

        verify { pushClickHandlerController.onAuthenticationAttempt() }
        verify(exactly = 0) { onComplete.onComplete() }
        assertRethrownOnMainThread(integratorBug)
    }

    @Test
    fun `deauthenticate re-throws on the main thread when the integrator onComplete throws`() {
        every { Dependencies.destroyControllersAndResetEngagementData() } just Runs
        val integratorBug = IllegalStateException("integrator bug")
        val onError = mockk<OnError>(relaxUnitFun = true)
        val onSuccessSlot = slot<() -> Unit>()
        val onFailureSlot = slot<(GliaException) -> Unit>()
        authenticationManager.deauthenticate(true, { throw integratorBug }, onError)
        verify { coreAuthentication.deauthenticate(any(), capture(onSuccessSlot), capture(onFailureSlot)) }

        runOnCoreThread { onSuccessSlot.captured() }

        verify(exactly = 0) { onError.onError(any()) }
        assertRethrownOnMainThread(integratorBug)
    }

    @Test
    fun `refresh re-throws on the main thread when the integrator onError throws`() {
        val integratorBug = IllegalStateException("integrator bug")
        val onComplete = mockk<OnComplete>(relaxUnitFun = true)
        val onSuccessSlot = slot<() -> Unit>()
        val onFailureSlot = slot<(GliaException) -> Unit>()
        authenticationManager.refresh("token", null, onComplete) { throw integratorBug }
        verify { coreAuthentication.refresh(any(), any(), capture(onSuccessSlot), capture(onFailureSlot)) }

        runOnCoreThread { onFailureSlot.captured(GliaException("error", GliaException.Cause.INVALID_INPUT)) }

        verify(exactly = 0) { onComplete.onComplete() }
        assertRethrownOnMainThread(integratorBug)
    }
}
