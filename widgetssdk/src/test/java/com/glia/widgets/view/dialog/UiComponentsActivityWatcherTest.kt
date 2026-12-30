package com.glia.widgets.view.dialog

import android.mock
import android.mockkOneTimeEvent
import android.unMock
import android.view.View
import androidx.appcompat.app.AlertDialog
import com.glia.widgets.call.CallActivity
import com.glia.widgets.chat.Intention
import com.glia.widgets.helper.GliaActivityManager
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.OneTimeEvent
import com.glia.widgets.launcher.ActivityLauncher
import com.glia.widgets.view.Dialogs
import com.glia.widgets.view.snackbar.SnackBarDelegate
import com.glia.widgets.view.snackbar.SnackBarDelegateFactory
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkConstructor
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import io.mockk.verify
import io.reactivex.rxjava3.android.plugins.RxAndroidPlugins
import io.reactivex.rxjava3.processors.PublishProcessor
import io.reactivex.rxjava3.schedulers.Schedulers
import org.junit.After
import org.junit.Before
import org.junit.Test

internal class UiComponentsActivityWatcherTest {
    lateinit var activityManager: GliaActivityManager
    lateinit var dispatcher: UiComponentsDispatcher
    lateinit var watcher: UiComponentsActivityWatcher
    lateinit var activityLauncher: ActivityLauncher
    lateinit var stateFlowable: PublishProcessor<OneTimeEvent<UiComponentsDispatcher.State>>

    @Before
    fun setUp() {
        RxAndroidPlugins.setInitMainThreadSchedulerHandler { Schedulers.trampoline() }

        Logger.mock()
        mockkObject(Dialogs)

        stateFlowable = PublishProcessor.create()

        activityManager = mockk(relaxUnitFun = true)
        dispatcher = mockk(relaxUnitFun = true) {
            every { state } returns stateFlowable
        }

        activityLauncher = mockk(relaxUnitFun = true)

        watcher = UiComponentsActivityWatcher(
            activityManager,
            dispatcher,
            mockk(),
            mockk(relaxed = true),
            activityLauncher
        )
    }

    @After
    fun tearDown() {
        RxAndroidPlugins.reset()

        Logger.unMock()
        unmockkObject(Dialogs)
    }

    private val skippingMatcher: (String) -> Boolean = { it.contains("skipping..") }

    @Test
    fun `handleState will skip when event is already consumed`() {
        val activity = mockkActivity()
        val event = mockkOneTimeEvent(UiComponentsDispatcher.State.DismissDialog, isConsumed = true)
        stateFlowable.onNext(event)
        watcher.onActivityResumed(activity)

        verify { event.consumed }
        verify { Logger.d(any(), match(skippingMatcher)) }
    }

    @Test
    fun `handleState will skip when activity is finishing`() {
        val activity = mockkActivity(isFinishing = true)
        watcher.onActivityResumed(activity)
        val event = mockkOneTimeEvent(UiComponentsDispatcher.State.NotificationPermissionDialog({ }))
        stateFlowable.onNext(event)

        verify { event.consumed }
        verify { activity.isFinishing }
        verify { Logger.d(any(), match(skippingMatcher)) }
    }

    @Test
    fun `handleState will skip when activity is null`() {
        val activity = mockkActivity()
        val resumedActivity = watcher.resumedActivity.test()
        watcher.onActivityResumed(activity)
        resumedActivity.values().forEach { it.clear() }

        val event = mockkOneTimeEvent(UiComponentsDispatcher.State.NotificationPermissionDialog({ }))
        stateFlowable.onNext(event)

        verify { event.consumed }
        verify { Logger.d(any(), match(skippingMatcher)) }
    }

    @Test
    fun `handleState will show permissions dialog when state is NotificationPermissionDialog`() {
        val activity = mockkActivity()

        val dialog: AlertDialog = mockk(relaxed = true)
        val positiveButtonSlot = slot<View.OnClickListener>()
        every { Dialogs.showPushNotificationsPermissionDialog(any(), any()) } returns dialog

        watcher.onActivityResumed(activity)
        val onAllow = mockk<() -> Unit>(relaxed = true)
        val event = mockkOneTimeEvent(UiComponentsDispatcher.State.NotificationPermissionDialog(onAllow))
        stateFlowable.onNext(event)

        verify(exactly = 0) { Logger.d(any(), match(skippingMatcher)) }
        verify { Dialogs.showPushNotificationsPermissionDialog(any(), capture(positiveButtonSlot)) }

        positiveButtonSlot.captured.onClick(mockk(relaxed = true))
        verify { event.markConsumed() }
        verify { dialog.dismiss() }
        verify { onAllow() }
    }

    @Test
    fun `handleState will Dismiss the dialog when state is dismissDialog`() {
        val activity = mockkActivity()

        val dialog: AlertDialog = mockk(relaxed = true)
        every { Dialogs.showPushNotificationsPermissionDialog(any(), any()) } returns dialog

        watcher.onActivityResumed(activity)
        val onAllow = mockk<() -> Unit>(relaxed = true)
        val event = mockkOneTimeEvent(UiComponentsDispatcher.State.NotificationPermissionDialog(onAllow))
        stateFlowable.onNext(event)

        verify(exactly = 0) { Logger.d(any(), match(skippingMatcher)) }
        verify { Dialogs.showPushNotificationsPermissionDialog(any(), any()) }

        val dismissEvent = mockkOneTimeEvent(UiComponentsDispatcher.State.DismissDialog)
        every { dismissEvent.consume(captureLambda()) } answers {
            firstArg<UiComponentsDispatcher.State.DismissDialog.() -> Unit>().invoke(UiComponentsDispatcher.State.DismissDialog)
        }
        stateFlowable.onNext(dismissEvent)
        verify { dialog.dismiss() }
        verify(exactly = 0) { onAllow() }
    }

    @Test
    fun `handleState will show the snackbar when state is ShowSnackBar`() {
        val resId = 1234
        val snackBarDelegate = mockk<SnackBarDelegate>(relaxed = true)

        mockkConstructor(SnackBarDelegateFactory::class)

        every { anyConstructed<SnackBarDelegateFactory>().createDelegate() } returns snackBarDelegate

        val activity = mockkActivity()

        watcher.onActivityResumed(activity)
        val event = mockkOneTimeEvent(UiComponentsDispatcher.State.ShowSnackBar(resId))

        stateFlowable.onNext(event)

        verify { anyConstructed<SnackBarDelegateFactory>().createDelegate() }
        verify { snackBarDelegate.show() }

        unmockkConstructor(SnackBarDelegateFactory::class)
    }

    @Test
    fun `handleState will launch the the Chat with provided intention when state is LaunchChatScreen`() {
        val activity = mockkActivity()

        watcher.onActivityResumed(activity)
        val event = mockkOneTimeEvent(UiComponentsDispatcher.State.LaunchChatScreen(Intention.SC_CHAT))

        stateFlowable.onNext(event)

        verify { activityLauncher.launchChat(activity, Intention.SC_CHAT) }
    }

    @Test
    fun `handleState will dismiss the dialog and finish activities when state is FinishActivities`() {
        val dialog: AlertDialog = mockk(relaxed = true)
        every { Dialogs.showPushNotificationsPermissionDialog(any(), any()) } returns dialog
        watcher.onActivityResumed(mockkActivity())
        stateFlowable.onNext(mockkOneTimeEvent(UiComponentsDispatcher.State.NotificationPermissionDialog({ })))

        stateFlowable.onNext(mockkOneTimeEvent(UiComponentsDispatcher.State.FinishActivities))

        verify { dialog.dismiss() }
        verify(exactly = 1) { activityManager.finishActivities() }
    }

    @Test
    fun `handleState will finish activities when the app is in the background`() {
        val activity = mockkActivity()
        watcher.onActivityResumed(activity)
        watcher.onActivityPaused(activity)

        stateFlowable.onNext(mockkOneTimeEvent(UiComponentsDispatcher.State.FinishActivities))

        verify(exactly = 1) { activityManager.finishActivities() }
    }

    @Test
    fun `handleState will finish activities when the resumed activity is finishing`() {
        watcher.onActivityResumed(mockkActivity(isFinishing = true))

        stateFlowable.onNext(mockkOneTimeEvent(UiComponentsDispatcher.State.FinishActivities))

        verify(exactly = 1) { activityManager.finishActivities() }
    }

    @Test
    fun `handleState will not finish activities again when another screen is opened later`() {
        watcher.onActivityResumed(mockkActivity())
        stateFlowable.onNext(OneTimeEvent(UiComponentsDispatcher.State.FinishActivities))

        watcher.onActivityResumed(mockkActivity())

        verify(exactly = 1) { activityManager.finishActivities() }
    }

    private fun mockkActivity(isFinishing: Boolean = false) = mockk<CallActivity>(relaxed = true) {
        every { this@mockk.isFinishing } returns isFinishing
    }

}
