package com.glia.widgets.engagement.domain

import com.glia.widgets.engagement.EngagementRepository
import com.glia.widgets.helper.Data
import com.glia.widgets.helper.formatElapsedTime
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.core.Scheduler
import java.util.concurrent.TimeUnit

private const val SECOND_MS: Long = 1000

/**
 * The current call's duration as "mm:ss", once a second, or [Data.Empty] when there is no call.
 * Each subscriber gets its own ticks, so nothing ticks while no screen listens.
 */
internal class CallDurationUseCase(
    private val engagementRepository: EngagementRepository,
    private val elapsedRealtimeMs: () -> Long,
    private val scheduler: Scheduler
) {
    operator fun invoke(): Flowable<Data<String>> = engagementRepository.callConnectedAtMs
        .switchMap { connectedAt ->
            when (connectedAt) {
                is Data.Value -> ticks(connectedAt.result)
                Data.Empty -> Flowable.just<Data<String>>(Data.Empty)
            }
        }

    // Ticks on the call's whole seconds, so the chat and call screens change their value together.
    private fun ticks(connectedAtMs: Long): Flowable<Data<String>> {
        val untilNextSecondMs = SECOND_MS - (elapsedRealtimeMs() - connectedAtMs) % SECOND_MS
        return Flowable.interval(untilNextSecondMs, SECOND_MS, TimeUnit.MILLISECONDS, scheduler)
            .startWithItem(0L)
            .map<Data<String>> { Data.Value(formatElapsedTime(elapsedRealtimeMs() - connectedAtMs)) }
    }
}
