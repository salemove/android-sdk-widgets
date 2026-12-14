package com.glia.widgets.internal.chathead.domain

import com.glia.widgets.engagement.MediaType
import com.glia.widgets.engagement.domain.EngagementTypeUseCase
import com.glia.widgets.engagement.domain.IsQueueingOrLiveEngagementUseCase
import com.glia.widgets.internal.chathead.BubbleContext
import com.glia.widgets.internal.chathead.BubbleContext.AppInBackground
import com.glia.widgets.internal.chathead.BubbleContext.InApp
import com.glia.widgets.internal.chathead.BubbleRenderTarget
import com.glia.widgets.internal.chathead.BubbleRenderTarget.APPLICATION
import com.glia.widgets.internal.chathead.BubbleRenderTarget.NONE
import com.glia.widgets.internal.chathead.BubbleRenderTarget.SERVICE
import com.glia.widgets.internal.chathead.VisibleScreen.CALL
import com.glia.widgets.internal.chathead.VisibleScreen.CHAT
import com.glia.widgets.internal.chathead.VisibleScreen.DIALOG_HOLDER
import com.glia.widgets.internal.chathead.VisibleScreen.IMAGE_PREVIEW
import com.glia.widgets.internal.chathead.VisibleScreen.MESSAGE_CENTER
import com.glia.widgets.internal.chathead.VisibleScreen.OTHER
import com.glia.widgets.internal.chathead.domain.DecideBubbleRenderTargetUseCaseTest.Engagement.CHAT_ENGAGEMENT
import com.glia.widgets.internal.chathead.domain.DecideBubbleRenderTargetUseCaseTest.Engagement.CV_WITHOUT_MEDIA
import com.glia.widgets.internal.chathead.domain.DecideBubbleRenderTargetUseCaseTest.Engagement.CV_WITH_MEDIA
import com.glia.widgets.internal.chathead.domain.DecideBubbleRenderTargetUseCaseTest.Engagement.MEDIA
import com.glia.widgets.internal.chathead.domain.DecideBubbleRenderTargetUseCaseTest.Engagement.MEDIA_BEFORE_OPERATOR
import com.glia.widgets.internal.chathead.domain.DecideBubbleRenderTargetUseCaseTest.Engagement.NO_ENGAGEMENT
import com.glia.widgets.internal.chathead.domain.DecideBubbleRenderTargetUseCaseTest.Engagement.QUEUEING
import com.glia.widgets.internal.chathead.domain.DecideBubbleRenderTargetUseCaseTest.Engagement.RETAINED_UNREAD
import com.glia.widgets.internal.permissions.PermissionManager
import com.glia.widgets.launcher.ConfigurationManager
import io.mockk.every
import io.mockk.mockk
import io.reactivex.rxjava3.core.Flowable
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Every row is one situation: where the visitor is, what the engagement is, the two integrator
 * settings and the overlay permission, and what the decision must be.
 */
@RunWith(Parameterized::class)
internal class DecideBubbleRenderTargetUseCaseTest(private val case: Case) {

    internal enum class Engagement(
        val queueing: Boolean = false,
        val live: Boolean = false,
        val hasMedia: Boolean = false,
        val isMediaEngagement: Boolean = false,
        val callVisualizer: Boolean = false,
        val retainedUnread: Boolean = false
    ) {
        NO_ENGAGEMENT,
        QUEUEING(queueing = true),
        CHAT_ENGAGEMENT(live = true),
        MEDIA(live = true, hasMedia = true, isMediaEngagement = true),

        /** Media is flowing, but the operator has not connected, so it is not a media engagement yet. */
        MEDIA_BEFORE_OPERATOR(live = true, hasMedia = true),
        CV_WITHOUT_MEDIA(live = true, callVisualizer = true),
        CV_WITH_MEDIA(live = true, hasMedia = true, isMediaEngagement = true, callVisualizer = true),

        /** Ended with `EndAction.Retain`, so the repositories report no engagement. */
        RETAINED_UNREAD(retainedUnread = true)
    }

    internal data class Case(
        val context: BubbleContext,
        val engagement: Engagement,
        val outsideApp: Boolean,
        val overlayPermission: Boolean,
        val insideApp: Boolean,
        val target: BubbleRenderTarget,
        val serviceNeeded: Boolean
    )

    @Test
    fun `decides the render target`() {
        assertEquals(case.target, useCase(case.context, case.engagement.retainedUnread))
    }

    @Test
    fun `decides whether the overlay service is needed`() {
        assertEquals(case.serviceNeeded, useCase.isOverlayServiceNeeded(case.engagement.retainedUnread))
    }

    private val useCase: DecideBubbleRenderTargetUseCase
        get() = DecideBubbleRenderTargetUseCase(
            permissionManager = mockk<PermissionManager> { every { hasOverlayPermission() } returns case.overlayPermission },
            configurationManager = mockk<ConfigurationManager> {
                every { enableBubbleOutsideApp } returns case.outsideApp
                every { enableBubbleInsideApp } returns case.insideApp
            },
            isQueueingOrLiveEngagementUseCase = FakeQueueingOrLiveEngagement(case.engagement),
            engagementTypeUseCase = FakeEngagementType(case.engagement)
        )

    private class FakeQueueingOrLiveEngagement(engagement: Engagement) : IsQueueingOrLiveEngagementUseCase {
        override val hasOngoingLiveEngagement: Boolean = engagement.live
        override val isQueueing: Boolean = engagement.queueing
        override val isQueueingForMedia: Boolean get() = error("Not read by the decision")
        override val isQueueingForAudio: Boolean get() = error("Not read by the decision")
        override val isQueueingForVideo: Boolean get() = error("Not read by the decision")
        override val isQueueingForLiveChat: Boolean get() = error("Not read by the decision")
        override fun invoke(): Boolean = error("Not read by the decision")
    }

    private class FakeEngagementType(engagement: Engagement) : EngagementTypeUseCase {
        override val hasMedia: Boolean = engagement.hasMedia
        override val isMediaEngagement: Boolean = engagement.isMediaEngagement
        override val isCallVisualizer: Boolean = engagement.callVisualizer
        override val isAudioEngagement: Boolean get() = error("Not read by the decision")
        override val isVideoEngagement: Boolean get() = error("Not read by the decision")
        override val isChatEngagement: Boolean get() = error("Not read by the decision")
        override val hasVideo: Boolean get() = error("Not read by the decision")
        override fun invoke(): Flowable<MediaType> = error("Not read by the decision")
    }

    companion object {
        private fun row(
            context: BubbleContext,
            engagement: Engagement,
            target: BubbleRenderTarget,
            serviceNeeded: Boolean,
            outsideApp: Boolean = true,
            overlayPermission: Boolean = true,
            insideApp: Boolean = true
        ): Array<Any> = arrayOf(Case(context, engagement, outsideApp, overlayPermission, insideApp, target, serviceNeeded))

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any>> = listOf(
            // What counts as something to return to
            row(InApp(OTHER), NO_ENGAGEMENT, NONE, serviceNeeded = false),
            row(InApp(OTHER), QUEUEING, APPLICATION, serviceNeeded = true),
            row(InApp(OTHER), CHAT_ENGAGEMENT, APPLICATION, serviceNeeded = true),
            row(InApp(OTHER), MEDIA, APPLICATION, serviceNeeded = true),
            row(InApp(OTHER), MEDIA_BEFORE_OPERATOR, APPLICATION, serviceNeeded = true),
            row(InApp(OTHER), CV_WITHOUT_MEDIA, NONE, serviceNeeded = false),
            row(InApp(OTHER), CV_WITH_MEDIA, APPLICATION, serviceNeeded = true),
            row(InApp(OTHER), RETAINED_UNREAD, APPLICATION, serviceNeeded = true),

            // Glia screens already show the engagement. The service still runs for when the app is backgrounded.
            row(InApp(CHAT), CHAT_ENGAGEMENT, NONE, serviceNeeded = true),
            row(InApp(CALL), CHAT_ENGAGEMENT, NONE, serviceNeeded = true),
            row(InApp(MESSAGE_CENTER), CHAT_ENGAGEMENT, NONE, serviceNeeded = true),
            row(InApp(IMAGE_PREVIEW), CHAT_ENGAGEMENT, NONE, serviceNeeded = true),
            row(InApp(DIALOG_HOLDER), CHAT_ENGAGEMENT, NONE, serviceNeeded = true),
            row(InApp(CHAT), RETAINED_UNREAD, NONE, serviceNeeded = true),
            row(InApp(CALL), MEDIA, NONE, serviceNeeded = true),

            // The chat screen during a media engagement shows the bubble, whatever the settings
            row(InApp(CHAT), MEDIA, APPLICATION, serviceNeeded = true),
            row(InApp(CHAT), MEDIA, APPLICATION, serviceNeeded = true, insideApp = false),
            row(InApp(CHAT), MEDIA, APPLICATION, serviceNeeded = false, outsideApp = false, overlayPermission = false, insideApp = false),
            row(InApp(CHAT), CV_WITH_MEDIA, APPLICATION, serviceNeeded = true, insideApp = false),
            row(InApp(CHAT), MEDIA_BEFORE_OPERATOR, NONE, serviceNeeded = true),
            row(InApp(CHAT), MEDIA_BEFORE_OPERATOR, NONE, serviceNeeded = true, insideApp = false),

            // enableBubbleInsideApp governs only the bubble drawn inside the app
            row(InApp(OTHER), CHAT_ENGAGEMENT, NONE, serviceNeeded = true, insideApp = false),
            row(InApp(CHAT), CHAT_ENGAGEMENT, NONE, serviceNeeded = true, insideApp = false),
            row(InApp(OTHER), RETAINED_UNREAD, NONE, serviceNeeded = true, insideApp = false),
            row(AppInBackground, CHAT_ENGAGEMENT, SERVICE, serviceNeeded = true, insideApp = false),

            // enableBubbleOutsideApp and the overlay permission govern only the overlay
            row(InApp(OTHER), CHAT_ENGAGEMENT, APPLICATION, serviceNeeded = false, outsideApp = false),
            row(InApp(OTHER), CHAT_ENGAGEMENT, APPLICATION, serviceNeeded = false, overlayPermission = false),
            row(InApp(OTHER), NO_ENGAGEMENT, NONE, serviceNeeded = false, overlayPermission = false),
            row(InApp(CHAT), MEDIA, APPLICATION, serviceNeeded = false, outsideApp = false),
            row(InApp(OTHER), CHAT_ENGAGEMENT, NONE, serviceNeeded = false, outsideApp = false, insideApp = false),

            // In the background only the overlay can be seen
            row(AppInBackground, NO_ENGAGEMENT, NONE, serviceNeeded = false),
            row(AppInBackground, QUEUEING, SERVICE, serviceNeeded = true),
            row(AppInBackground, CHAT_ENGAGEMENT, SERVICE, serviceNeeded = true),
            row(AppInBackground, MEDIA, SERVICE, serviceNeeded = true),
            row(AppInBackground, CV_WITHOUT_MEDIA, NONE, serviceNeeded = false),
            row(AppInBackground, CV_WITH_MEDIA, SERVICE, serviceNeeded = true),
            row(AppInBackground, RETAINED_UNREAD, SERVICE, serviceNeeded = true),
            row(AppInBackground, CHAT_ENGAGEMENT, NONE, serviceNeeded = false, overlayPermission = false),
            row(AppInBackground, CHAT_ENGAGEMENT, NONE, serviceNeeded = false, outsideApp = false),
            row(AppInBackground, RETAINED_UNREAD, NONE, serviceNeeded = false, overlayPermission = false),
            row(AppInBackground, CHAT_ENGAGEMENT, NONE, serviceNeeded = false, outsideApp = false, insideApp = false)
        )
    }
}
