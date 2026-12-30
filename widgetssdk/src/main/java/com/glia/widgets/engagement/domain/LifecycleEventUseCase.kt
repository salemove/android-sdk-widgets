package com.glia.widgets.engagement.domain

import com.glia.widgets.engagement.MediaType
import com.glia.widgets.engagement.State
import com.glia.widgets.lifecycle.LifecycleEvent
import io.reactivex.rxjava3.core.Flowable

internal interface LifecycleEventUseCase {
    operator fun invoke(): Flowable<LifecycleEvent>
}

internal class LifecycleEventUseCaseImpl(
    private val engagementStateUseCase: EngagementStateUseCase,
    private val engagementTypeUseCase: EngagementTypeUseCase
) : LifecycleEventUseCase {

    override fun invoke(): Flowable<LifecycleEvent> {
        val stateEvents = engagementStateUseCase().flatMap { state ->
            when (state) {
                is State.EngagementStarted -> Flowable.just(LifecycleEvent.EngagementStarted)

                is State.EngagementEnded -> Flowable.just(LifecycleEvent.EngagementEnded)

                else -> Flowable.empty()
            }
        }
            // The survey path ends with two ended states, and an authentication restarts the
            // engagement with a second started state. Integrators get one event for each.
            .distinctUntilChanged()

        // UNKNOWN is EngagementTypeUseCase's fallback for "no chat/audio/video media" - which
        // includes having no ongoing engagement at all (e.g. right after SDK init, or after an
        // engagement ends). Filtered out so idle state doesn't get reported as "ongoing".
        val knownMediaTypes = engagementTypeUseCase().filter { it != MediaType.UNKNOWN }

        // Only an ended state lets the same media type be reported again, for the next engagement.
        // EngagementTypeUseCase's own UNKNOWN can't do that: it also comes within one engagement,
        // for example when an authentication restarts a call.
        val mediaTypeResets = engagementStateUseCase()
            .filter { it is State.EngagementEnded }
            .map { MediaType.UNKNOWN }

        val mediaTypeEvents = Flowable.merge(mediaTypeResets, knownMediaTypes)
            .distinctUntilChanged()
            .filter { it != MediaType.UNKNOWN }
            .map<LifecycleEvent> { LifecycleEvent.EngagementOngoing(it) }

        return Flowable.merge(stateEvents, mediaTypeEvents)
    }
}
