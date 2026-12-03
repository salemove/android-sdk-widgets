package com.glia.widgets.launcher

import org.junit.Before
import org.junit.Test
import java.util.Optional

class ConfigurationManagerTest {

    private lateinit var configurationManager: ConfigurationManager

    @Before
    fun setUp() {
        configurationManager = ConfigurationManagerImpl()
    }

    @Test
    fun `queueIdObservable does not emit before a queue ID is set`() {
        configurationManager.queueIdObservable.test().assertNoValues()
    }

    @Test
    fun `setQueueId emits the queue ID`() {
        configurationManager.setQueueId("queueId")

        configurationManager.queueIdObservable.test().assertValue(Optional.of("queueId"))
    }

    @Test
    fun `setQueueId with null emits an empty Optional`() {
        configurationManager.setQueueId(null)

        configurationManager.queueIdObservable.test().assertValue(Optional.empty())
    }

    @Test
    fun `setQueueId replaces the previous queue ID`() {
        configurationManager.setQueueId("first")
        configurationManager.setQueueId("second")

        configurationManager.queueIdObservable.test().assertValue(Optional.of("second"))
    }
}
