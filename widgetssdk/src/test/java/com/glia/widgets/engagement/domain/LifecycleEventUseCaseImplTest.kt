package com.glia.widgets.engagement.domain

import com.glia.widgets.engagement.EndAction
import com.glia.widgets.engagement.MediaType
import com.glia.widgets.engagement.State
import com.glia.widgets.lifecycle.LifecycleEvent
import io.mockk.every
import io.mockk.mockk
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.processors.PublishProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LifecycleEventUseCaseImplTest {

    private lateinit var engagementStateUseCase: EngagementStateUseCase
    private lateinit var engagementTypeUseCase: EngagementTypeUseCase
    private lateinit var useCase: LifecycleEventUseCaseImpl

    @Before
    fun setUp() {
        engagementStateUseCase = mockk()
        engagementTypeUseCase = mockk()
        every { engagementStateUseCase() } returns Flowable.empty()
        every { engagementTypeUseCase() } returns Flowable.empty()
        useCase = LifecycleEventUseCaseImpl(engagementStateUseCase, engagementTypeUseCase)
    }

    @Test
    fun `invoke emits EngagementStarted when engagement started`() {
        every { engagementStateUseCase() } returns Flowable.just(State.EngagementStarted(isCallVisualizer = false))

        val result = useCase().blockingFirst()

        assertEquals(LifecycleEvent.EngagementStarted, result)
    }

    @Test
    fun `invoke emits EngagementEnded when engagement ended`() {
        every { engagementStateUseCase() } returns Flowable.just(State.EngagementEnded(EndAction.ClearStateRegular))

        val result = useCase().blockingFirst()

        assertEquals(LifecycleEvent.EngagementEnded, result)
    }

    @Test
    fun `invoke emits one EngagementEnded when the survey follows the end`() {
        every { engagementStateUseCase() } returns Flowable.just<State>(
            State.EngagementStarted(isCallVisualizer = false),
            State.EngagementEnded(EndAction.ClearStateRegular),
            State.EngagementEnded(EndAction.ShowEndDialog)
        )

        val result = useCase().toList().blockingGet()

        assertEquals(listOf(LifecycleEvent.EngagementStarted, LifecycleEvent.EngagementEnded), result)
    }

    @Test
    fun `invoke emits one EngagementStarted when authentication restarts the engagement`() {
        every { engagementStateUseCase() } returns Flowable.just<State>(
            State.EngagementStarted(isCallVisualizer = false),
            State.EngagementStarted(isCallVisualizer = false),
            State.EngagementEnded(EndAction.ShowEndDialog)
        )

        val result = useCase().toList().blockingGet()

        assertEquals(listOf(LifecycleEvent.EngagementStarted, LifecycleEvent.EngagementEnded), result)
    }

    @Test
    fun `invoke emits started and ended events for a Call Visualizer engagement`() {
        every { engagementStateUseCase() } returns Flowable.just<State>(
            State.EngagementStarted(isCallVisualizer = true),
            State.EngagementEnded(EndAction.ClearStateCallVisualizer)
        )

        val result = useCase().toList().blockingGet()

        assertEquals(listOf(LifecycleEvent.EngagementStarted, LifecycleEvent.EngagementEnded), result)
    }

    @Test
    fun `invoke emits every event of consecutive engagements`() {
        every { engagementStateUseCase() } returns Flowable.just<State>(
            State.EngagementStarted(isCallVisualizer = false),
            State.EngagementEnded(EndAction.ShowEndDialog),
            State.EngagementStarted(isCallVisualizer = false),
            State.EngagementEnded(EndAction.ShowEndDialog)
        )

        val result = useCase().toList().blockingGet()

        assertEquals(
            listOf(
                LifecycleEvent.EngagementStarted,
                LifecycleEvent.EngagementEnded,
                LifecycleEvent.EngagementStarted,
                LifecycleEvent.EngagementEnded
            ),
            result
        )
    }

    @Test
    fun `invoke emits nothing for states with no lifecycle event mapping`() {
        every { engagementStateUseCase() } returns Flowable.just<State>(
            State.NoEngagement,
            State.Queuing("ticketId", MediaType.AUDIO),
            State.PreQueuing(MediaType.AUDIO),
            State.QueueingCanceled,
            State.TransferredToSecureConversation,
            State.QueueUnstaffed,
            State.UnexpectedErrorHappened
        )

        val result = useCase().toList().blockingGet()

        assertTrue(result.isEmpty())
    }

    @Test
    fun `invoke emits EngagementOngoing for each media type change`() {
        every { engagementTypeUseCase() } returns Flowable.just(MediaType.TEXT, MediaType.AUDIO, MediaType.VIDEO)

        val result = useCase().toList().blockingGet()

        assertEquals(
            listOf(
                LifecycleEvent.EngagementOngoing(MediaType.TEXT),
                LifecycleEvent.EngagementOngoing(MediaType.AUDIO),
                LifecycleEvent.EngagementOngoing(MediaType.VIDEO)
            ),
            result
        )
    }

    @Test
    fun `invoke does not emit EngagementOngoing for UNKNOWN media type`() {
        // UNKNOWN is emitted when there's no ongoing engagement at all (e.g. right after SDK
        // init, or after an engagement ends) - it must not be reported as "ongoing".
        every { engagementTypeUseCase() } returns Flowable.just(MediaType.UNKNOWN, MediaType.AUDIO, MediaType.UNKNOWN)

        val result = useCase().toList().blockingGet()

        assertEquals(listOf(LifecycleEvent.EngagementOngoing(MediaType.AUDIO)), result)
    }

    @Test
    fun `invoke does not emit duplicate consecutive EngagementOngoing events`() {
        every { engagementTypeUseCase() } returns Flowable.just(MediaType.AUDIO, MediaType.AUDIO, MediaType.VIDEO)

        val result = useCase().toList().blockingGet()

        assertEquals(
            listOf(
                LifecycleEvent.EngagementOngoing(MediaType.AUDIO),
                LifecycleEvent.EngagementOngoing(MediaType.VIDEO)
            ),
            result
        )
    }

    @Test
    fun `invoke emits EngagementOngoing for consecutive engagements with the same media type`() {
        val states = PublishProcessor.create<State>()
        val mediaTypes = PublishProcessor.create<MediaType>()
        every { engagementStateUseCase() } returns states
        every { engagementTypeUseCase() } returns mediaTypes

        val events = useCase().test()
        repeat(2) {
            states.onNext(State.EngagementStarted(isCallVisualizer = false))
            mediaTypes.onNext(MediaType.TEXT)
            // The repository resets the media state before it sends the ended state.
            mediaTypes.onNext(MediaType.UNKNOWN)
            states.onNext(State.EngagementEnded(EndAction.ShowEndDialog))
        }

        events.assertValues(
            LifecycleEvent.EngagementStarted,
            LifecycleEvent.EngagementOngoing(MediaType.TEXT),
            LifecycleEvent.EngagementEnded,
            LifecycleEvent.EngagementStarted,
            LifecycleEvent.EngagementOngoing(MediaType.TEXT),
            LifecycleEvent.EngagementEnded
        )
    }

    @Test
    fun `invoke emits one EngagementOngoing when authentication restarts a call`() {
        val states = PublishProcessor.create<State>()
        val mediaTypes = PublishProcessor.create<MediaType>()
        every { engagementStateUseCase() } returns states
        every { engagementTypeUseCase() } returns mediaTypes

        val events = useCase().test()
        states.onNext(State.EngagementStarted(isCallVisualizer = false))
        mediaTypes.onNext(MediaType.AUDIO)
        // A restart resets the media state without an ended state in between.
        mediaTypes.onNext(MediaType.UNKNOWN)
        states.onNext(State.EngagementStarted(isCallVisualizer = false))
        mediaTypes.onNext(MediaType.AUDIO)

        events.assertValues(
            LifecycleEvent.EngagementStarted,
            LifecycleEvent.EngagementOngoing(MediaType.AUDIO)
        )
    }
}
