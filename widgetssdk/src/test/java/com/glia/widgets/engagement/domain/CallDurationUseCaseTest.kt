package com.glia.widgets.engagement.domain

import com.glia.widgets.engagement.EngagementRepository
import com.glia.widgets.helper.Data
import io.mockk.every
import io.mockk.mockk
import io.reactivex.rxjava3.processors.BehaviorProcessor
import io.reactivex.rxjava3.schedulers.TestScheduler
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.TimeUnit

// Robolectric: the duration is formatted with android.text.format.DateUtils.
@RunWith(RobolectricTestRunner::class)
class CallDurationUseCaseTest {
    private val scheduler: TestScheduler = TestScheduler()
    private val connectedAtMs: BehaviorProcessor<Data<Long>> = BehaviorProcessor.create()
    private val engagementRepository: EngagementRepository = mockk {
        every { callConnectedAtMs } returns connectedAtMs
    }
    private val useCase: CallDurationUseCase = CallDurationUseCase(
        engagementRepository,
        { scheduler.now(TimeUnit.MILLISECONDS) },
        scheduler
    )

    @Test
    fun `a screen opened during the call ticks from the connect time on whole seconds`() {
        connectedAtMs.onNext(Data.Value(1_000L))
        scheduler.advanceTimeTo(40_500, TimeUnit.MILLISECONDS)

        val duration = useCase().test()
        scheduler.advanceTimeTo(42_000, TimeUnit.MILLISECONDS)

        duration.assertValuesOnly(Data.Value("00:39"), Data.Value("00:40"), Data.Value("00:41"))
    }

    @Test
    fun `the end of the call stops the ticks`() {
        connectedAtMs.onNext(Data.Value(0L))
        val duration = useCase().test()
        scheduler.advanceTimeTo(1_000, TimeUnit.MILLISECONDS)

        connectedAtMs.onNext(Data.Empty)
        scheduler.advanceTimeTo(10_000, TimeUnit.MILLISECONDS)

        duration.assertValuesOnly(Data.Value("00:00"), Data.Value("00:01"), Data.Empty)
    }

    @Test
    fun `nothing ticks while there is no call`() {
        connectedAtMs.onNext(Data.Empty)

        val duration = useCase().test()
        scheduler.advanceTimeTo(10_000, TimeUnit.MILLISECONDS)

        duration.assertValuesOnly(Data.Empty)
    }
}
